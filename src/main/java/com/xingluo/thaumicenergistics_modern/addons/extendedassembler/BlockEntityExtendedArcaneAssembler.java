package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.ISegmentedInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.storage.IStorageService;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedInvBlockEntity;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.CombinedInternalInventory;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.TerminalAuraPayment;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternDetails;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * 拓展奥术装配室：以 AE2 分子装配室为蓝本，把 3×3 网格扩成 5×3（左右各 3 个元始显示槽），
 * 并加入 4 个装备槽、1 个法杖槽与 8 页并行合成单元。
 *
 * <p>只接受 {@link ModernArcanePatternDetails}，普通分子装配室的合成样板在这里不会被接受。
 * 元始魔力与 Vis 由魔力访问卡取来——卡是绑定过 Vis 接口的钥匙，走的是与奥术合成终端完全相同的
 * 一条链；网络里另放了灵气存储元件时也能顶替。取到的 centivis 先充进法杖，合成完成时再扣掉。</p>
 */
public class BlockEntityExtendedArcaneAssembler extends AENetworkedInvBlockEntity
        implements IUpgradeableObject, IGridTickable, ICraftingMachine, IPowerChannelState,
        ExtendedAssemblerVisWallet.Host {

    public static final ResourceLocation INV_MAIN = ThaumicEnergisticsModern.id("extended_arcane_assembler");

    public static final int UNITS = 8;
    /** 每个并行单元挂的库存数：网格、元始显示、样板、晶体暂存、输出，顺序见构造器。 */
    private static final int INVENTORIES_PER_UNIT = 5;
    /** 单元之外的两格：装备栏与法杖槽。 */
    private static final int EXTRA_INVENTORIES = 2;
    public static final int GEAR_SLOTS = 4;
    /** 加速卡的安装上限；升级栏总格数比它多一格，那一格留给魔力访问卡。 */
    public static final int UPGRADE_SLOTS = 5;
    /** 升级栏总格数：6 格全是普通升级槽，卡能不能放由 {@code Upgrades} 表按「卡 × 机器」的上限决定。 */
    public static final int TOTAL_UPGRADE_SLOTS = UPGRADE_SLOTS + 1;

    /**
     * 每 tick 推进的进度，下标是加速卡张数。
     *
     * <p>0 卡与 AE2 分子装配室同为 10（10 tick 一件），避免「一台没插卡的机器就已经比原版快一倍」；
     * 满 5 卡 100（一 tick 一件），对齐高效分子装配室的最快档，中间四档按 AE2 的提速比例铺开。</p>
     */
    private static final int[] SPEED_STEPS = { 10, 15, 22, 32, 50, 100 };

    /** 与 {@link #SPEED_STEPS} 一一对应的能耗税率：每推进 1 点进度要多付这么多 AE。 */
    private static final double[] SPEED_TAXES = { 1.0, 1.3, 1.7, 2.0, 2.5, 5.0 };

    /** 手动样板拉料失败后的重试间隔，避免每 tick 都去网络上做一次模拟抽取。 */
    private static final int PULL_RETRY_TICKS = 10;

    private final ExtendedAssemblerUnit[] units = new ExtendedAssemblerUnit[UNITS];
    private final AppEngInternalInventory gearInv = new AppEngInternalInventory(this, GEAR_SLOTS, 1);
    private final AppEngInternalInventory wandInv = new AppEngInternalInventory(this, 1, 1);
    private final IUpgradeInventory upgrades;
    private final CombinedInternalInventory internalInv;

    /** 对外只暴露 8 个真实合成网格：装备槽、法杖槽、元始显示槽都不该被管道摸到。 */
    private final CombinedInternalInventory exposedInv;
    private final appeng.api.networking.security.IActionSource actionSource;
    private final int[] pullCooldown = new int[UNITS];
    /** Vis 补款失败后的重试间隔：网络长期缺血时不必每 tick 都去抽一次再退回。 */
    /** 魔力访问卡周期充能计数：每 20 tick 把法杖补到容量上限，与合成状态无关。 */
    private static final int CHARGE_INTERVAL = 20;

    private int chargeTick;

    private final int[] payCooldown = new int[UNITS];

    /** 法杖钱包：容量判定、两条 Vis 来源、刻度换算与逐要素结算。宿主管编排，钱包管账。 */
    private final ExtendedAssemblerVisWallet wallet = new ExtendedAssemblerVisWallet(this);

    private boolean isPowered;
    /** 刚被 tick 管理器唤醒：下一次回调的 ticksSinceLastCall 要按 1 处理（同 AE2 分子装配室）。 */
    private boolean reboot = true;

    // -- 仅客户端可见的渲染状态（由 writeToStream / readFromStream 同步）--
    private ItemStack clientPreview = ItemStack.EMPTY;
    private boolean clientCrafting;

    // 上一次已广播出去的状态，用来压掉重复的方块更新包。
    private ItemStack lastSentPreview = ItemStack.EMPTY;
    private boolean lastSentCrafting;

    public BlockEntityExtendedArcaneAssembler(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        for (int i = 0; i < UNITS; i++) {
            units[i] = new ExtendedAssemblerUnit(this);
        }
        this.getMainNode()
                .setIdlePowerUsage(0.0)
                .addService(IGridTickable.class, this);
        this.upgrades = UpgradeInventories.forMachine(
                ExtendedAssemblerAddon.BLOCK_ITEM.get(), TOTAL_UPGRADE_SLOTS, this::onUpgradeChanged);
        this.actionSource = appeng.api.networking.security.IActionSource.ofMachine(this);

        InternalInventory[] all = new InternalInventory[UNITS * INVENTORIES_PER_UNIT + EXTRA_INVENTORIES];
        int index = 0;
        for (ExtendedAssemblerUnit unit : units) {
            all[index++] = unit.grid();
            all[index++] = unit.primalDisplay();
            all[index++] = unit.patternInv();
            all[index++] = unit.crystalBuffer();
            all[index++] = unit.output();
        }
        all[index++] = gearInv;
        all[index] = wandInv;
        this.internalInv = new CombinedInternalInventory(all);

        InternalInventory[] grids = new InternalInventory[UNITS];
        for (int i = 0; i < UNITS; i++) {
            grids[i] = units[i].grid();
        }
        this.exposedInv = new CombinedInternalInventory(grids);
    }

    public ExtendedAssemblerUnit unit(int index) {
        return units[ExtendedAssemblerSlots.clampUnit(index)];
    }

    /** 单元在数组里的下标，用来索引按页划分的冷却表。 */
    private int unitIndex(ExtendedAssemblerUnit unit) {
        for (int i = 0; i < units.length; i++) {
            if (units[i] == unit) {
                return i;
            }
        }
        return 0;
    }

    public AppEngInternalInventory gearInv() {
        return gearInv;
    }

    public AppEngInternalInventory wandInv() {
        return wandInv;
    }

    public int unitProgress(int index) {
        return (int) unit(index).progress();
    }

    public int[] unitCosts(int index) {
        return unit(index).costs().clone();
    }

    /** 界面显示的 Vis 减免百分点：法杖倍率与 4 个装备槽合在一起的累计生效值。 */
    public int gearDiscountPercent() {
        return ExtendedAssemblerVis.totalDiscountPercent(wandInv.getStackInSlot(0), gearInv);
    }

    /** 指定页是否正在执行任务（含供应器推来、客户端解不出样板的那种）。 */
    public boolean isUnitExecuting(int index) {
        ExtendedAssemblerUnit unit = unit(index);
        return unit.plan() != null && unit.isAwake();
    }

    public @Nullable ModernArcanePatternDetails currentPattern(int index) {
        ExtendedAssemblerUnit unit = unit(index);
        if (isClientSide()) {
            return unit.clientPlan(getLevel());
        }
        return unit.plan();
    }

    // -- 合成机接口 -------------------------------------------------

    @Override
    public boolean pushPattern(IPatternDetails patternDetails, KeyCounter[] table, Direction where) {
        if (!(patternDetails instanceof ModernArcanePatternDetails arcane)) {
            return false;
        }
        // 铺料是「从供应器交过来的计数器里扣数」，一旦扣了又失败，那份材料就凭空消失了。
        // 所以每一页都在副本上试，只有真正收下这一单时才把余量写回原计数器。
        for (ExtendedAssemblerUnit unit : units) {
            if (!unit.isIdle()) {
                continue;
            }
            KeyCounter[] attempt = new KeyCounter[table.length];
            for (int i = 0; i < table.length; i++) {
                attempt[i] = new KeyCounter();
                attempt[i].addAll(table[i]);
            }
            if (!unit.fillGrid(attempt, arcane, getLevel())) {
                continue;
            }
            refreshCosts(unit);
            // 收单前按当前法杖、魔力中继接口与网络灵气判一次「付不付得起」。付不起直接拒收，
            // 不把材料铺进格子再卡在满进度。零 Vis 配方照样收。
            int[] unitCosts = unit.costs();
            if (!wallet.canStart(unitCosts)) {
                unit.clearGrid();
                unit.resetPlan();
                continue;
            }
            for (int i = 0; i < table.length; i++) {
                table[i].reset();
                table[i].addAll(attempt[i]);
            }
            unit.setPushDirection(where);
            unit.setAwake(true);
            unit.setProgress(0);
            updateSleepiness();
            refreshVisualState();
            saveChanges();
            return true;
        }
        return false;
    }

    /**
     * 只要还有空页就接受推送：样板槽空、网格空、输出槽空——与 {@link ExtendedAssemblerUnit#isIdle()} 同口径，
     * 只是不要求 plan 为空（供应器推来的那份 plan 本来就该在执行中）。
     */
    @Override
    public boolean acceptsPlans() {
        for (ExtendedAssemblerUnit unit : units) {
            if (unit.patternInv().isEmpty() && unit.grid().isEmpty() && unit.output().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public PatternContainerGroup getCraftingMachineInfo() {
        Component name = hasCustomName() ? getCustomName() : ExtendedAssemblerAddon.BLOCK_ITEM.get().getDescription();
        return new PatternContainerGroup(
                AEItemKey.of(ExtendedAssemblerAddon.BLOCK_ITEM.get()), name, List.of());
    }

    // -- 网络 Vis 与法杖缓冲 ------------------------------------------

    @Override
    public @Nullable MEStorage networkStorage() {
        IGridNode node = getMainNode().getNode();
        if (node == null) {
            return null;
        }
        IStorageService storage = node.getGrid().getStorageService();
        return storage == null ? null : storage.getInventory();
    }

    // -- 钱包所需的宿主面 --------------------------------------------

    @Override
    public net.minecraft.world.level.Level level() {
        return getLevel();
    }

    @Override
    public ItemStack visCard() {
        return TerminalAuraPayment.visCard(this);
    }

    /** 卡的频率只在这张网里解析；没有网络时按「没有接口」处理，不回退到别的网。 */
    @Override
    public @Nullable IGrid grid() {
        return getMainNode().getGrid();
    }

    @Override
    public appeng.api.networking.security.IActionSource actionSource() {
        return actionSource;
    }

    @Override
    public void wandChanged() {
        saveChanges();
    }

    /**
     * 升级栏里有没有神秘能源的魔力访问卡。
     *
     * <p>卡只是 Vis 接口那把钥匙：有卡才允许顺着卡上绑定的接口取灵气。网络里的灵气存储
     * （{@link VisKey}）与本卡无关，没卡也照用——两者是并列的两个来源，不是「有卡才放行」。
     *
     * <p>走 TECE 的 {@link TerminalAuraPayment#visConnectionInstalled}，内部同样是
     * {@code IUpgradeInventory#isInstalled}。卡能不能插进来取决于
     * {@code ExtendedAssemblerAddon.onCommonSetup} 里的 {@code Upgrades.add(卡, 方块物品, 1)}；
     * 删掉那一行，UpgradeInvFilter 会直接拒收，这里的判定也恒为 false。</p>
     */
    public boolean hasVisCard() {
        return TerminalAuraPayment.visConnectionInstalled(this);
    }

    // -- Tick ------------------------------------------------------

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        // 照 AE2 分子装配室：先把每一页的 plan 与清醒状态重新摆好，再决定初始睡眠位。
        // awake 不落盘，少了这一步，区块重载后没有任何外部事件会再来叫醒设备，中途任务就永远停在原地。
        for (ExtendedAssemblerUnit unit : units) {
            unit.recalculatePlan(getLevel());
        }
        updateSleepiness();
        // 插了魔力访问卡且法杖没满时不能睡：周期充能挂在 tick 回调上，睡了就永远补不了。
        return new TickingRequest(1, 1, !anyAwake() && !wantsCharging());
    }

    /**
     * 法杖还没满、且卡绑到了可用的输出端接口 → 需要持续 tick 才能周期充能。
     *
     * <p>没插卡时<b>不</b>为了充杖保持清醒：网络灵气只在结算、且法杖差额补不上时才用，
     * 不做常态灌杖。这时设备照常睡，等下一单来了再醒。</p>
     */
    private boolean wantsCharging() {
        return wallet.hasDeficit() && wallet.hasInterface();
    }

    private boolean anyAwake() {
        for (ExtendedAssemblerUnit unit : units) {
            if (unit.isAwake()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        // 设备刚从睡眠被唤醒时，AE2 递进来的 ticksSinceLastCall 是整段沉睡时长。照分子装配室的做法
        // 把它压回 1，否则一次唤醒就会补掉几十刻的进度与电量。
        if (reboot) {
            reboot = false;
            ticksSinceLastCall = 1;
        }
        boolean running = false;
        for (int index = 0; index < UNITS; index++) {
            ExtendedAssemblerUnit unit = units[index];
            // Vis 补款冷却按页递减：漏了这一步，一页补款失败一次就永远停在 100% 等，
            // 因为下面 complete() 只在冷却为 0 时才真正去补。
            if (payCooldown[index] > 0) {
                payCooldown[index]--;
            }

            // 输出槽里还有东西：先送走。送不掉就下一 tick 再试，这一页保持清醒。
            if (!unit.output().getStackInSlot(0).isEmpty()) {
                pushOut(unit);
                unit.setProgress(0);
                if (unit.output().getStackInSlot(0).isEmpty()) {
                    unit.setPushDirection(null);
                    refreshVisualState();
                } else {
                    // 邻居塞不下：别睡，否则等它空出来时没有任何事件能把这一页叫醒。
                    running = true;
                }
            }

            if (unit.plan() == null) {
                // 样板槽里刚放进去的样板在这里补一次解码；空槽不必每 tick 去重置，
                // 否则会把「输出槽还没送完」那一页的 pushDirection 一起清掉。
                if (!unit.patternInv().isEmpty()) {
                    unit.recalculatePlan(getLevel());
                }
                if (unit.plan() == null) {
                    unit.setAwake(false);
                    continue;
                }
                // 刚解码出样板（区块重载、刚插上、供应器单恢复）：按当前法杖与装备重算一次账单。
                // 少了这一步，costs 还是 0，下面的可付性判定会把要 Vis 的单误当成零 Vis 放行。
                refreshCosts(unit);
            }

            // 开工前先确认这一单付不付得起：没有法杖、法杖装不下、且接口与网络都补不上时，
            // 不拉料、不推进，原地等。零 Vis 配方不受这条限制。
            if (!wallet.canStart(unit.costs())) {
                unit.setProgress(0);
                running = true;
                continue;
            }

            boolean manual = !unit.patternInv().isEmpty();
            if (manual) {
                // 手动样板：网格不完整就从网络补，补不齐就停在原地等——绝不拿半份料开工。
                if (!manualGridReady(unit)) {
                    unit.setProgress(0);
                    if (pullCooldown[index] > 0) {
                        pullCooldown[index]--;
                        running = true;
                        continue;
                    }
                    if (!pullFromNetwork(unit)) {
                        pullCooldown[index] = PULL_RETRY_TICKS;
                        running = true;
                        continue;
                    }
                }
            } else if (!unit.hasMats()) {
                // 供应器推来的任务：材料是跟着样板一起推进网格的，少了就是被外力动过，整单退回。
                abort(unit);
                continue;
            }

            // 进度按 AE2 递进来的刻数推进：清醒时恒为 1，被唤醒后的第一次由上面的 reboot 压回 1。
            // 这就是「AE 刻」的口径——一次回调补它代表的那些刻，而不是无条件当成一刻。
            int cards = Math.min(
                    upgrades.getInstalledUpgrades(appeng.core.definitions.AEItems.SPEED_CARD),
                    SPEED_STEPS.length - 1);
            // 已经停在满进度等 Vis 的页不再推进、也不再扣电：否则每 tick 都白发一份 AE。
            if (unit.progress() < ExtendedAssemblerUnit.PROGRESS_MAX) {
                unit.setProgress(Math.min(ExtendedAssemblerUnit.PROGRESS_MAX, unit.progress()
                        + userPower(ticksSinceLastCall, SPEED_STEPS[cards], SPEED_TAXES[cards])));
            }

            if (unit.progress() >= ExtendedAssemblerUnit.PROGRESS_MAX) {
                complete(unit, node);
            }
            running = true;
        }
        // 每 tick 比一次「要展示的产物」：变了才发方块更新包，8 页满速时也不会刷包。
        refreshVisualState();
        // 魔力访问卡不跟合成状态绑定：没在跑单时也照样本 Tick 周期把法杖补满。
        if (++chargeTick >= CHARGE_INTERVAL) {
            chargeTick = 0;
            wallet.chargePeriodically();
        }
        // 法杖没充满就不能报 SLEEP：一旦睡过去，周期充能这条路径再也没有回调可挂，
        // 只有下一次收单唤醒时才会补一次——那正是「卡只在设备运作时生效」的由来。
        return running || wantsCharging() ? TickRateModulation.FASTER : TickRateModulation.SLEEP;
    }

    /**
     * 本 tick 能推进多少进度。
     *
     * <p><b>按 AE2 递进来的刻数乘算。</b> 清醒时 {@code ticksSinceLastCall} 恒为 1，与「每刻一档」等价；
     * 设备被 tick 管理器拉长间隔或排队补刻时，乘算才能补回它代表的那些 AE 刻——AE2 分子装配室就是
     * 这么算的。只除一次税率：早先的写法在调用处又除一遍，实得进度成了 {@code speed / tax²}，
     * 满卡反而比 4 卡更慢，档位曲线整个是反的。</p>
     */
    private int userPower(int ticksPassed, int speed, double tax) {
        var grid = getMainNode().getGrid();
        if (grid == null || ticksPassed <= 0) {
            return 0;
        }
        // 与 AE2 分子装配室一致：整型截断，电量不足时推进量随之下降。
        return (int) (grid.getEnergyService()
                .extractAEPower(ticksPassed * speed * tax, Actionable.MODULATE, PowerMultiplier.CONFIG)
                / tax);
    }

    // -- 手动样板的自动供料 ------------------------------------------

    /**
     * 这一页是否已经可以开工：样板声明的格位都在、物品也对，不属于样板的格位是空的，晶体也齐。
     *
     * <p>遍历顺序必须与 {@link ModernArcanePatternDetails} 构建输入时完全一致（只有能给出候选的格位才占一个
     * 输入序号），否则标签格位会让序号错位，判出来的结果就是错的。</p>
     */
    private boolean manualGridReady(ExtendedAssemblerUnit unit) {
        ModernArcanePatternDetails plan = unit.plan();
        if (plan == null) {
            return false;
        }
        var inputs = plan.getInputs();
        int inputIndex = 0;
        for (int cell = 0; cell < ExtendedAssemblerUnit.GRID_SIZE; cell++) {
            ItemStack current = unit.grid().getStackInSlot(cell);
            if (plan.inputForCell(cell) == null) {
                if (!current.isEmpty()) {
                    return false;
                }
                continue;
            }
            if (inputIndex >= inputs.length || current.isEmpty()) {
                return false;
            }
            var input = inputs[inputIndex++];
            if (!AssemblerSubstitution.isPlacedInput(input, current, getLevel())) {
                return false;
            }
        }
        for (int i = inputIndex; i < inputs.length; i++) {
            if (bufferCount(unit, inputs[i]) < Math.max(1, inputs[i].getMultiplier())) {
                return false;
            }
        }
        return true;
    }

    /**
     * 从 ME 网络把这一页需要的东西补齐。
     *
     * <p><b>要么补齐、要么一格不放。</b> 奥术样板合成时按网格非空物的最小包围盒判形状，只要有一次只填进
     * 一部分、或某格被不属于样板的物品占住，这一页就永远合不出来，料还会一直留在网格里。所以先按 key
     * 汇总整份需求做模拟抽取、再一次性真抽；真抽中途失败就原路退回网络。</p>
     *
     * <p>开了替换的格位与供应器推单同序：先抽替换料（流体按整桶、源质按格位原容器的标量），
     * 包成物品摆进格子，没有替换料才回退到物品候选。</p>
     *
     * @return 网格是否已可开工
     */
    private boolean pullFromNetwork(ExtendedAssemblerUnit unit) {
        ModernArcanePatternDetails plan = unit.plan();
        if (plan == null) {
            return false;
        }
        MEStorage storage = networkStorage();
        if (storage == null) {
            return false;
        }
        var inputs = plan.getInputs();

        GridPick[] wanted = new GridPick[ExtendedAssemblerUnit.GRID_SIZE];
        Map<AEKey, Long> demand = new LinkedHashMap<>();
        int inputIndex = 0;
        for (int cell = 0; cell < ExtendedAssemblerUnit.GRID_SIZE; cell++) {
            if (plan.inputForCell(cell) == null) {
                continue;
            }
            if (inputIndex >= inputs.length) {
                return false;
            }
            var input = inputs[inputIndex++];
            ItemStack current = unit.grid().getStackInSlot(cell);
            // 摆好的替换料是包装物品或源质容器，不是样板声明的那个物品 key，判「已就位」要连包装一起认。
            if (AssemblerSubstitution.isPlacedInput(input, current, getLevel())) {
                continue;
            }
            GridPick pick = pickFor(storage, plan, cell, input);
            if (pick == null) {
                return false;
            }
            wanted[cell] = pick;
            demand.merge(pick.key(), pick.amount(), Long::sum);
        }
        // 同名原料占多格时要连总量一起够：逐格模拟只能回答「这一格有没有一件」，回答不了「够不够两份」。
        for (var entry : demand.entrySet()) {
            if (storage.extract(entry.getKey(), entry.getValue(), Actionable.SIMULATE, actionSource)
                    < entry.getValue()) {
                ejectInvalidCells(unit);
                return false;
            }
        }
        if (!fillCrystals(unit, inputs, inputIndex, storage)) {
            return false;
        }
        ejectInvalidCells(unit);

        List<GridPick> placed = new ArrayList<>();
        List<Integer> placedSlots = new ArrayList<>();
        for (int cell = 0; cell < ExtendedAssemblerUnit.GRID_SIZE; cell++) {
            GridPick pick = wanted[cell];
            if (pick == null) {
                continue;
            }
            if (storage.extract(pick.key(), pick.amount(), Actionable.MODULATE, actionSource) < pick.amount()) {
                for (int back = placed.size() - 1; back >= 0; back--) {
                    GridPick done = placed.get(back);
                    if (storage.insert(done.key(), done.amount(), Actionable.MODULATE, actionSource) > 0) {
                        unit.grid().setItemDirect(placedSlots.get(back), ItemStack.EMPTY);
                    }
                }
                saveChanges();
                return false;
            }
            unit.grid().setItemDirect(cell, pick.stack());
            placed.add(pick);
            placedSlots.add(cell);
        }
        saveChanges();
        return true;
    }

    /** 一格要从网络抽什么：样板声明的主候选优先，不够整份（或网络没有）就回退到原物品候选。 */
    private @Nullable GridPick pickFor(MEStorage storage, ModernArcanePatternDetails plan, int cell,
            IPatternDetails.IInput input) {
        GenericStack primary = plan.slotInput(cell);
        if (primary != null) {
            AEKey key = primary.what();
            long need = Math.max(1, primary.amount());
            if (storage.extract(key, need, Actionable.SIMULATE, actionSource) >= need) {
                if (key instanceof AEItemKey itemKey) {
                    return new GridPick(key, need, itemKey.toStack((int) Math.min(need, 64)));
                }
                ItemStack wrapped = AssemblerSubstitution.wrap(key, need);
                if (wrapped != null && !wrapped.isEmpty()) {
                    return new GridPick(key, need, wrapped);
                }
            }
        }
        for (GenericStack possible : input.getPossibleInputs()) {
            if (possible != null && possible.what() instanceof AEItemKey key
                    && storage.extract(key, 1, Actionable.SIMULATE, actionSource) >= 1) {
                return new GridPick(key, 1, key.toStack(1));
            }
        }
        return null;
    }

    /** 一格的抽取计划：key 与数量用于扣网络，stack 是摆进网格的样子。 */
    private record GridPick(AEKey key, long amount, ItemStack stack) {}

    /** 复合晶体等「vis 付不了、只能当物品给」的输入，补进晶体暂存。 */
    private boolean fillCrystals(ExtendedAssemblerUnit unit, appeng.api.crafting.IPatternDetails.IInput[] inputs,
            int from, MEStorage storage) {
        for (int i = from; i < inputs.length; i++) {
            var input = inputs[i];
            long need = Math.max(1, input.getMultiplier());
            long held = bufferCount(unit, input);
            if (held >= need) {
                continue;
            }
            long missing = need - held;
            AEItemKey pick = firstAvailable(storage, input, missing);
            if (pick == null) {
                return false;
            }
            long got = storage.extract(pick, missing, Actionable.MODULATE, actionSource);
            if (got < missing) {
                if (got > 0) {
                    storage.insert(pick, got, Actionable.MODULATE, actionSource);
                }
                return false;
            }
            ItemStack leftover = unit.crystalBuffer().addItems(pick.toStack((int) got));
            if (!leftover.isEmpty()) {
                storage.insert(pick, leftover.getCount(), Actionable.MODULATE, actionSource);
                return false;
            }
        }
        return true;
    }

    private @Nullable AEItemKey firstAvailable(MEStorage storage,
            appeng.api.crafting.IPatternDetails.IInput input, long need) {
        for (GenericStack possible : input.getPossibleInputs()) {
            if (possible == null) {
                continue;
            }
            if (possible.what() instanceof AEItemKey key
                    && storage.extract(key, need, Actionable.SIMULATE, actionSource) >= need) {
                return key;
            }
        }
        return null;
    }

    private long bufferCount(ExtendedAssemblerUnit unit, appeng.api.crafting.IPatternDetails.IInput input) {
        long total = 0;
        for (int slot = 0; slot < unit.crystalBuffer().size(); slot++) {
            ItemStack stack = unit.crystalBuffer().getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            AEItemKey key = AEItemKey.of(stack);
            if (key != null && input.isValid(key, getLevel())) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** 把不属于当前样板的格位清出去（送不回网络的就丢在机器脚下，绝不静默吞掉）。 */
    private void ejectInvalidCells(ExtendedAssemblerUnit unit) {
        ModernArcanePatternDetails plan = unit.plan();
        if (plan == null) {
            return;
        }
        var inputs = plan.getInputs();
        int inputIndex = 0;
        for (int cell = 0; cell < ExtendedAssemblerUnit.GRID_SIZE; cell++) {
            ItemStack current = unit.grid().getStackInSlot(cell);
            boolean valid = false;
            IPatternDetails.IInput input = plan.inputForCell(cell);
            if (input != null && inputIndex < inputs.length) {
                inputIndex++;
                // 替换料摆进格子的样子不是样板声明的物品，合法性判断要连包装一起认。
                valid = AssemblerSubstitution.isPlacedInput(input, current, getLevel());
            }
            if (valid || current.isEmpty()) {
                continue;
            }
            unit.grid().setItemDirect(cell, ItemStack.EMPTY);
            returnToNetwork(current);
        }
    }

    /** 一件物品回网络；网络塞不下的部分丢在机器脚下。 */
    private void returnToNetwork(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        MEStorage storage = networkStorage();
        ItemStack remaining = stack;
        if (storage != null) {
            AEItemKey key = AEItemKey.of(stack);
            long inserted = key == null ? 0
                    : storage.insert(key, stack.getCount(), Actionable.MODULATE, actionSource);
            if (inserted > 0) {
                remaining = stack.copyWithCount((int) (stack.getCount() - inserted));
            }
        }
        if (!remaining.isEmpty() && getLevel() != null) {
            net.minecraft.world.level.block.Block.popResource(getLevel(), worldPosition, remaining);
        }
    }

    private void complete(ExtendedAssemblerUnit unit, IGridNode node) {
        int[] costs = unit.costs();
        // 零 Vis 的样板（baseVis 与元始晶体都为 0）不需要法杖，别把「没插杖」当成付不出。
        boolean needsVis = ExtendedAssemblerVis.total(costs) > 0;
        ItemStack wand = wandInv.getStackInSlot(0);
        // 到点了但法杖里的 Vis 不够：先把差额补上，补不上就停在 100% 等，进度不清零、材料不回退。
        // 等的是「网络侧把 Vis 供上来」这种外部条件，机器本身没有做错任何事，不该被当作失败。
        if (needsVis && !ExtendedAssemblerVisWallet.covers(wand, costs)) {
            if (payCooldown[unitIndex(unit)] > 0) {
                return;
            }
            if (!wallet.ensureBuffer(costs)
                    || !ExtendedAssemblerVisWallet.covers(wandInv.getStackInSlot(0), costs)) {
                payCooldown[unitIndex(unit)] = PULL_RETRY_TICKS;
                return;
            }
            payCooldown[unitIndex(unit)] = 0;
            wand = wandInv.getStackInSlot(0);
        }

        ItemStack result = unit.assemble();
        if (result.isEmpty()) {
            abort(unit);
            return;
        }
        // 先确认产物真的出来了再扣款：assemble 返回空时扣掉的 Vis 退不回来。
        if (needsVis) {
            ExtendedAssemblerVisWallet.drain(wand, costs);
            wandInv.setItemDirect(0, wand);
        }
        result.onCraftedBySystem(getLevel());
        unit.output().setItemDirect(0, result);
        unit.setAwake(false);
        unit.setProgress(0);
        // 手动样板留在槽里，下一轮继续；供应器推来的任务到此结束。
        boolean manual = !unit.patternInv().isEmpty();
        // resetPlan 会把 pushDirection 一起清掉，但紧跟着的 pushOut 正是靠它把产物送回供应器，
        // 所以先存下来、重置后再放回去；产物送完后才真正清空（见 tick 里的输出槽分支）。
        Direction pushed = unit.pushDirection();
        unit.resetPlan();
        unit.setPushDirection(pushed);
        if (manual) {
            unit.recalculatePlan(getLevel());
            refreshCosts(unit);
        }
        pushOut(unit);
        if (unit.output().getStackInSlot(0).isEmpty()) {
            unit.setPushDirection(null);
        }
        updateSleepiness();
        refreshVisualState();
        saveChanges();
    }

    private void abort(ExtendedAssemblerUnit unit) {
        returnHeldItems(unit);
        unit.resetPlan();
        unit.setAwake(false);
        refreshVisualState();
        saveChanges();
    }

    /**
     * 中止时把网格与晶体暂存里的东西还回去。
     *
     * <p>直接 {@code clearGrid()} 会让玩家手摆进去的材料凭空消失，所以先尝试塞回网络，
     * 塞不下的就地丢在机器脚下——宁可满地物品，也不能静默吞掉。</p>
     */
    private void returnHeldItems(ExtendedAssemblerUnit unit) {
        MEStorage storage = networkStorage();
        for (InternalInventory inv : List.of(unit.grid(), unit.crystalBuffer())) {
            for (int i = 0; i < inv.size(); i++) {
                ItemStack stack = inv.getStackInSlot(i);
                if (stack.isEmpty()) {
                    continue;
                }
                ItemStack remaining = stack;
                if (storage != null) {
                    long inserted = storage.insert(
                            AEItemKey.of(stack), stack.getCount(), Actionable.MODULATE, actionSource);
                    if (inserted > 0) {
                        remaining = stack.copyWithCount((int) (stack.getCount() - inserted));
                    }
                }
                inv.setItemDirect(i, ItemStack.EMPTY);
                if (!remaining.isEmpty() && getLevel() != null) {
                    net.minecraft.world.level.block.Block.popResource(getLevel(), worldPosition, remaining);
                }
            }
        }
        unit.clearGrid();
    }

    /**
     * 升级栏变了：插/拔魔力访问卡直接决定要不要保持清醒充能。
     *
     * <p>升级库存的变更回调只给一个 {@code Runnable}，这里是它唯一的落点——先落盘，
     * 再重算睡眠位，否则往睡着的机器里插卡不会发生任何事，要等下一单收料才醒。</p>
     */
    private void onUpgradeChanged() {
        saveChanges();
        updateSleepiness();
    }

    private void updateSleepiness() {
        // 睡眠位只归服务端管：客户端也有一份方块实体，跟着调会白白改客户端那份状态。
        if (getLevel() != null && getLevel().isClientSide()) {
            return;
        }
        boolean awake = false;
        for (ExtendedAssemblerUnit unit : units) {
            // 手动样板在等料时网格是空的，不能按 hasMats 判睡，否则供应器一停这台机器就再也不拉料了。
            boolean unitAwake = unit.plan() != null || unit.canPush();
            unit.setAwake(unitAwake);
            awake |= unitAwake;
        }
        var grid = getMainNode().getGrid();
        if (grid != null) {
            var node = getMainNode().getNode();
            if (node != null) {
                // 「有活」与「法杖没充满」都算要醒：充能挂在 tick 回调上，睡了就断。
                if (awake || wantsCharging()) {
                    if (grid.getTickManager().wakeDevice(node)) {
                        // 唤醒后的第一次回调可能带着睡眠时长，标记一下让 tick 把它压回 1。
                        reboot = true;
                    }
                } else {
                    grid.getTickManager().sleepDevice(node);
                }
            }
        }
    }

    // -- 外观层：供电呼吸灯与合成预览 ---------------------------------

    /**
     * 把「是否有活干」和「正在做的那件产物」同步给客户端渲染器。
     *
     * <p>只在内容真的变了（产物 key/数量不同、忙碌状态翻转）时广播，避免 8 个单元满速时每 tick
     * 都往客户端推一次方块更新包。</p>
     */
    private void refreshVisualState() {
        ItemStack preview = previewStack();
        boolean crafting = anyPlan();
        if (crafting != lastSentCrafting || !ItemStack.matches(preview, lastSentPreview)) {
            lastSentCrafting = crafting;
            lastSentPreview = preview.copy();
            markForUpdate();
        }
    }

    private boolean anyPlan() {
        for (ExtendedAssemblerUnit unit : units) {
            if (unit.plan() != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * 渲染器要展示的那一件：优先「正在合成中的产物」，其次是还压在输出槽里没送走的东西。
     * 八页并行时只展示第一件，与高效分子装配室同一策略——八件叠在方块中心只会互相穿插。
     */
    private ItemStack previewStack() {
        for (ExtendedAssemblerUnit unit : units) {
            if (unit.plan() != null && unit.isAwake()) {
                return unit.plan().pattern().result();
            }
        }
        for (ExtendedAssemblerUnit unit : units) {
            ItemStack out = unit.output().getStackInSlot(0);
            if (!out.isEmpty()) {
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(isPowered);
        data.writeBoolean(anyPlan());
        ItemStack.OPTIONAL_STREAM_CODEC.encode(data, previewStack());
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        boolean oldPower = isPowered;
        isPowered = data.readBoolean();
        clientCrafting = data.readBoolean();
        clientPreview = ItemStack.OPTIONAL_STREAM_CODEC.decode(data);
        return changed || oldPower != isPowered;
    }

    /** 客户端：是否还有页面在做合成（渲染器据此播放粒子）。 */
    public boolean isCrafting() {
        return clientCrafting;
    }

    /** 客户端：要浮在方块中心展示的那件产物，服务端已解码好。 */
    public ItemStack clientPreview() {
        return clientPreview;
    }

    private void pushOut(ExtendedAssemblerUnit unit) {
        ItemStack out = unit.output().getStackInSlot(0);
        if (!out.isEmpty()) {
            Direction direction = unit.pushDirection();
            if (direction == null) {
                for (Direction d : Direction.values()) {
                    out = pushTo(out, d);
                }
            } else {
                out = pushTo(out, direction);
            }
            unit.output().setItemDirect(0, out);
        }
        for (ItemStack side : unit.takeSideOutputs()) {
            ItemStack remaining = side;
            Direction direction = unit.pushDirection();
            if (direction == null) {
                for (Direction d : Direction.values()) {
                    remaining = pushTo(remaining, d);
                }
            } else {
                remaining = pushTo(remaining, direction);
            }
            if (!remaining.isEmpty()) {
                unit.output().setItemDirect(0, remaining);
            }
        }
    }

    private ItemStack pushTo(ItemStack stack, Direction direction) {
        if (stack.isEmpty()) {
            return stack;
        }
        var target = InternalInventory.wrapExternal(getLevel(), worldPosition.relative(direction), direction.getOpposite());
        if (target == null) {
            return stack;
        }
        int before = stack.getCount();
        ItemStack remaining = target.addItems(stack);
        if ((remaining.isEmpty() ? 0 : remaining.getCount()) != before) {
            saveChanges();
        }
        return remaining;
    }

    // -- 库存 ------------------------------------------------------

    @Override
    public InternalInventory getInternalInventory() {
        return internalInv;
    }

    @Override
    public InternalInventory getSubInventory(ResourceLocation id) {
        if (ISegmentedInventory.UPGRADES.equals(id)) {
            return upgrades;
        }
        if (INV_MAIN.equals(id)) {
            return internalInv;
        }
        return super.getSubInventory(id);
    }

    @Override
    protected InternalInventory getExposedInventoryForSide(Direction side) {
        // 只让外部看到 8 个真实合成网格，元始显示槽/装备/法杖不对外暴露。
        return exposedInv;
    }

    /** 供方块能力注册使用：管道/漏斗只能碰到 8 个合成网格。 */
    public net.neoforged.neoforge.items.IItemHandler exposedItemHandler() {
        return exposedInv.toItemHandler();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        for (ExtendedAssemblerUnit unit : units) {
            if (inv == unit.patternInv()) {
                unit.recalculatePlan(getLevel());
                refreshCosts(unit);
                // 手动放样板 / 手摆材料这条路上没有 pushPattern 来唤醒，只能靠库存变化自己醒。
                updateSleepiness();
                refreshVisualState();
                saveChanges();
                return;
            }
            if (inv == unit.grid()) {
                updateSleepiness();
                saveChanges();
                return;
            }
            if (inv == unit.crystalBuffer() || inv == unit.output()) {
                saveChanges();
                return;
            }
        }
        if (inv == gearInv || inv == wandInv) {
            for (ExtendedAssemblerUnit unit : units) {
                refreshCosts(unit);
            }
            // 换了法杖就等于换了充能对象：睡着的机器不会自己醒来补，只能在这里叫醒。
            if (inv == wandInv) {
                updateSleepiness();
            }
            saveChanges();
        }
    }

    private void refreshCosts(ExtendedAssemblerUnit unit) {
        if (unit.plan() == null) {
            unit.updateCosts(new int[ExtendedAssemblerVis.PRIMAL_COUNT]);
            return;
        }
        int gear = ExtendedAssemblerVis.gearDiscountPercent(gearInv);
        float factor = ExtendedAssemblerVis.factor(wandInv.getStackInSlot(0), gear);
        unit.updateCosts(ExtendedAssemblerVis.costs(unit.plan().pattern(), factor));
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    // -- 持久化 ----------------------------------------------------

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        super.saveAdditional(data, registries);
        for (int i = 0; i < UNITS; i++) {
            units[i].save(data, "unit" + i + "_", registries);
        }
        gearInv.writeToNBT(data, "gear", registries);
        wandInv.writeToNBT(data, "wand", registries);
        upgrades.writeToNBT(data, "upgrades", registries);
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        for (int i = 0; i < UNITS; i++) {
            units[i].load(data, "unit" + i + "_", registries);
        }
        gearInv.readFromNBT(data, "gear", registries);
        wandInv.readFromNBT(data, "wand", registries);
        upgrades.readFromNBT(data, "upgrades", registries);
        for (ExtendedAssemblerUnit unit : units) {
            unit.recalculatePlan(getLevel());
            refreshCosts(unit);
        }
    }

    @Override
    public void addAdditionalDrops(net.minecraft.world.level.Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        for (ExtendedAssemblerUnit unit : units) {
            unit.grid().forEach(drops::add);
            unit.primalDisplay().forEach(drops::add);
            unit.patternInv().forEach(drops::add);
            unit.crystalBuffer().forEach(drops::add);
            unit.output().forEach(drops::add);
        }
        gearInv.forEach(drops::add);
        wandInv.forEach(drops::add);
        upgrades.forEach(drops::add);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        for (ExtendedAssemblerUnit unit : units) {
            unit.grid().clear();
            unit.primalDisplay().clear();
            unit.patternInv().clear();
            unit.crystalBuffer().clear();
            unit.output().clear();
        }
        gearInv.clear();
        wandInv.clear();
        upgrades.clear();
    }

    // -- 供电状态 --------------------------------------------------

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.COVERED;
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        if (reason == IGridNodeListener.State.GRID_BOOT) {
            return;
        }
        boolean powered = false;
        var grid = getMainNode().getGrid();
        if (grid != null) {
            powered = getMainNode().isPowered()
                    && grid.getEnergyService().extractAEPower(1, Actionable.SIMULATE, PowerMultiplier.CONFIG) > 0.0001;
        }
        if (powered != isPowered) {
            isPowered = powered;
            markForUpdate();
        }
    }

    @Override
    public boolean isPowered() {
        return isPowered;
    }

    @Override
    public boolean isActive() {
        return isPowered;
    }
}
