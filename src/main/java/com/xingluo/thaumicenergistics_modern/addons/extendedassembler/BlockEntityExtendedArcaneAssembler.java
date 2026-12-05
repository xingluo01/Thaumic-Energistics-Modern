package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.ISegmentedInventory;
import appeng.api.inventories.InternalInventory;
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
import com.beiwu.thaumicenergistics_ce.item.ItemVisConnectionCard;
import com.beiwu.thaumicenergistics_ce.part.PartVisInterface;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.TerminalAuraPayment;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternDetails;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKeyType;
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
        implements IUpgradeableObject, IGridTickable, ICraftingMachine, IPowerChannelState {

    public static final ResourceLocation INV_MAIN = ThaumicEnergisticsModern.id("extended_arcane_assembler");

    public static final int UNITS = 8;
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

    /** 一次周期充能给每个要素的额度：1 Vis，与奥术合成终端每 tick 的涓流同量级。 */
    private static final int TRICKLE_CENTIVIS = ExtendedAssemblerVis.CENTIVIS_PER_VIS;
    private int chargeTick;

    private final int[] payCooldown = new int[UNITS];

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

        InternalInventory[] all = new InternalInventory[UNITS * 5 + 2];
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
        return units[Math.max(0, Math.min(UNITS - 1, index))];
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
            // 收单时只确认「最后一笔法杖付得出」。整单 Vis 不预占：成品到点时补差额并结算一次，
            // 八页共用一个法杖也不会一进门就被某一页锁住。
            // 但三种来源都取不到时这单永远付不出来，直接拒收，免得占着页不放：
            // 杖里的存量、卡绑的 Vis 接口、网络里的灵气存储，各自独立。
            boolean needsVis = ExtendedAssemblerVis.total(unit.costs()) > 0;
            boolean payable = wandCanHold(unit)
                    && (hasVisCard()
                            || wandCovers(wandInv.getStackInSlot(0), unit.costs())
                            || networkHasVis(ExtendedAssemblerVis.total(unit.costs())));
            if (needsVis && !payable) {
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

    private @Nullable MEStorage networkStorage() {
        IGridNode node = getMainNode().getNode();
        if (node == null) {
            return null;
        }
        IStorageService storage = node.getGrid().getStorageService();
        return storage == null ? null : storage.getInventory();
    }

    /**
     * 法杖是否装得下本次六项费用：只看容量，不看网络里有没有 Vis、也不看魔力访问卡。
     *
     * <p>容量不够时这单永远付不出来，收单时就该拒绝；至于 Vis 够不够，留给运行中按需补。
     */
    private boolean wandCanHold(ExtendedAssemblerUnit unit) {
        ItemStack wand = wandInv.getStackInSlot(0);
        if (wand.isEmpty() || !(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        int max = WandVisHelper.getMaxVis(wand);
        for (int cost : unit.costs()) {
            if (cost > max) {
                return false;
            }
        }
        return true;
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

    /**
     * 周期充能：与合成状态无关，只要法杖没满且有来源就补。
     *
     * <p>两条来源各自判定：卡在且绑到输出端接口时走 Vis 接口，网络灵气存储任何时候都走。
     * 合成中的页仍会在 {@code complete} 里做一次同样的检查（幂等）。</p>
     */
    private void chargeWandPeriodically() {
        ItemStack wand = wandInv.getStackInSlot(0);
        if (!(wand.getItem() instanceof ItemWand)) {
            return;
        }
        int[] trickle = new int[ExtendedAssemblerVis.PRIMAL_COUNT];
        // 与奥术合成终端同一量级：每个要素每秒 1 Vis，而不是一次把整根杖灌满。
        java.util.Arrays.fill(trickle, TRICKLE_CENTIVIS);
        boolean touched = false;
        if (hasVisCard() && getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            ItemStack card = TerminalAuraPayment.visCard(this);
            PartVisInterface source = card.isEmpty()
                    ? null
                    : ItemVisConnectionCard.resolve(serverLevel, card);
            if (source != null && source.isOutput()) {
                ItemStack charged = drainFromVisInterface(source, wand, trickle);
                if (charged != null) {
                    wand = charged;
                    touched = true;
                }
            }
        }
        touched |= fillFromNetworkStorage(wand, trickle);
        if (touched) {
            wandInv.setItemDirect(0, wand);
            saveChanges();
        }
    }

    /**
     * 把本页缺的那部分 Vis 充进法杖，两条来源依次尝试。
     *
     * <p><b>第一路，也是奥术合成终端那条链：</b>魔力访问卡不是一张「插上就自动从网络扣 Vis」的
     * 通行证，它是一把<b>钥匙</b>——玩家得先潜行右键一个 Vis 接口部件（接口那一端要设成输出、
     * 且已连上网络），把卡绑定到那个接口（{@link ItemVisConnectionCard#bind}）。之后
     * {@code resolve} 才能顺着卡上的维度/坐标/朝向找回接口，再按 centivis 精确抵扣。接口那头用
     * ME 电能换灵气，这才是终端里「插卡就能充杖」的真实机制。只把卡放进槽里、不绑定接口，
     * 终端同样充不出任何 Vis。</p>
     *
     * <p><b>第二路</b>是本模组自己的灵气存储（{@link VisKey}）：网络里放了灵气存储单元就能用，
     * <b>与魔力访问卡无关</b>，没插卡也照补。两路是并列来源，不是主辅关系。</p>
     *
     * <p>只在「成品到点、准备结算」这一个时机调用（见 {@link #complete}），且只补差额——法杖里
     * 已经有的不重复抽。两条路都取不到时返回 false，让调用方停在原地等，绝不先开工后欠账。</p>
     */
    private boolean ensureWandBuffer(ExtendedAssemblerUnit unit) {
        // 卡只管 Vis 接口那一路；杖里已有的存量与网络灵气存储都不看卡。
        if (!wandCanHold(unit)) {
            return false;
        }
        ItemStack wand = wandInv.getStackInSlot(0);
        if (!(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        int[] costs = unit.costs();
        boolean touched = false;

        if (hasVisCard() && getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            ItemStack card = TerminalAuraPayment.visCard(this);
            PartVisInterface source = card.isEmpty()
                    ? null
                    : ItemVisConnectionCard.resolve(serverLevel, card);
            // 接口只在输出端才向网络供 vis（输出端才是从另一端拉料的那一头）。
            // 绑到输入端时取不到任何 centivis，直接当作没绑定。
            if (source != null && source.isOutput()) {
                ItemStack charged = drainFromVisInterface(source, wand, costs);
                if (charged != null) {
                    wand = charged;
                    touched = true;
                }
            }
        }
        // 接口没补够的部分再由网络灵气兜底；两段都只补到本页账单，不再灌满法杖。
        touched |= fillFromNetworkStorage(wand, costs);

        // 法杖是普通物品，改完数据组件后要显式写回并落盘。
        if (touched) {
            wandInv.setItemDirect(0, wand);
            saveChanges();
        }
        return wandCovers(wand, costs);
    }

    /**
     * 照奥术合成终端 {@code TerminalAuraPayment#chargeWand} 的做法向绑定的 Vis 接口取料：
     * 每个要素只补到 {@code caps} 与本杖剩余容量里更小的那个，全程包在一个 {@link Transaction} 里。
     *
     * <p>改的是法杖的<b>副本</b>：事务提交成功才把它交回去。接口那头的灵气扣减在未提交时会随
     * 事务回滚，若这边直接改原杖，一旦提交失败就会白白多出一份 Vis。</p>
     *
     * <p>额度由调用方给：结算时给整单账单，空闲涓流时给每要素 1 Vis。以前这里直接补到法杖
     * 容量上限，插卡那一刻就会一口气抽满六个要素——那才是「元始魔力远超预期」的来源。</p>
     *
     * @return 充过气的法杖副本；一个要素都没取到时返回 {@code null}，原杖保持不变
     */
    private static @Nullable ItemStack drainFromVisInterface(
            PartVisInterface source, ItemStack wand, int[] caps) {
        ItemStack copy = wand.copy();
        boolean any = false;
        try (Transaction tx = Transaction.openRoot()) {
            for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
                var aspect = TTAspects.PRIMALS.get(i);
                int deficit = Math.min(caps[i], WandVisHelper.getMaxVis(copy) - WandVisHelper.getVis(copy, aspect));
                if (deficit <= 0) {
                    continue;
                }
                int drained = source.drainCentivis(aspect, deficit, tx);
                if (drained <= 0) {
                    continue;
                }
                WandVisHelper.addRealVis(copy, aspect, drained, true);
                any = true;
            }
            if (any) {
                tx.commit();
            }
        }
        return any ? copy : null;
    }

    /**
     * 从 ME 网络里的灵气存储补差额，同样只补到 {@code caps} 与容量余量里更小的那个。
     *
     * <p><b>两个刻度不同</b>：网络条目 1 Vis = 25 个存储单位（{@link VisKeyType#STORAGE_UNITS_PER_VIS}，
     * 与每字节密度一致）；法杖与 Vis 接口 1 Vis = 100 centivis（神秘使口径）。必须先在法杖口径算出
     * 要多少，再折成网络单位去抽，回填时按法杖口径加、装不下的再折回网络单位退回。少了这一层换算
     * 就是四倍充能，账面上看不出，只是网络里的灵气掉得比预期快得多。</p>
     */
    private boolean fillFromNetworkStorage(ItemStack wand, int[] caps) {
        MEStorage storage = networkStorage();
        if (storage == null) {
            return false;
        }
        boolean any = false;
        int max = WandVisHelper.getMaxVis(wand);
        for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
            var aspect = TTAspects.PRIMALS.get(i);
            int deficit = Math.min(caps[i], max - WandVisHelper.getVis(wand, aspect));
            if (deficit <= 0) {
                continue;
            }
            long want = networkUnitsFor(deficit);
            long extracted = storage.extract(VisKey.INSTANCE, want, Actionable.MODULATE, actionSource);
            if (extracted <= 0) {
                continue;
            }
            int leftover = WandVisHelper.addRealVis(wand, aspect, wandCentivisFor(extracted), true);
            long back = networkUnitsFloor(leftover);
            if (back > 0) {
                storage.insert(VisKey.INSTANCE, back, Actionable.MODULATE, actionSource);
            }
            any = true;
        }
        return any;
    }

    /**
     * 法杖口径的 centivis 折成网络灵气单位，向上取整：宁可从网络多抽一个单位，
     * 也不要在小额账单上永远差几个 centivis 补不齐。
     */
    private static long networkUnitsFor(int wandCentivis) {
        if (wandCentivis <= 0) {
            return 0;
        }
        return ((long) wandCentivis * VisKeyType.STORAGE_UNITS_PER_VIS
                + ExtendedAssemblerVis.CENTIVIS_PER_VIS - 1) / ExtendedAssemblerVis.CENTIVIS_PER_VIS;
    }

    /** 网络灵气单位折回法杖口径的 centivis。 */
    private static int wandCentivisFor(long networkUnits) {
        return (int) (networkUnits * ExtendedAssemblerVis.CENTIVIS_PER_VIS / VisKeyType.STORAGE_UNITS_PER_VIS);
    }

    /** 回填时向下取整：多出来的零头留在网络里，绝不凭空造出灵气。 */
    private static long networkUnitsFloor(int wandCentivis) {
        if (wandCentivis <= 0) {
            return 0;
        }
        return (long) wandCentivis * VisKeyType.STORAGE_UNITS_PER_VIS / ExtendedAssemblerVis.CENTIVIS_PER_VIS;
    }

    /**
     * 法杖是否够付这次账单：<b>逐要素足额</b>。
     *
     * <p>法杖的 Vis 分要素存储，Thaumaturge 的 {@code payExact} 也是这个口径。若按合计判定、
     * 允许欠项从别的要素拆借，等于给本机开了一比一元始互换：同一种原料在终端里要多付晶体，
     * 在这里却能拿水的存量顶火的账，收费模型会和模组其它地方对不上。</p>
     */
    private static boolean wandCovers(ItemStack wand, int[] costs) {
        if (wand.isEmpty() || !(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
            if (WandVisHelper.getVis(wand, TTAspects.PRIMALS.get(i)) < costs[i]) {
                return false;
            }
        }
        return true;
    }

    /** 从法杖逐要素扣掉这一页的账单；调用前必须已通过 {@link #wandCovers}。 */
    private static void drainWand(ItemStack wand, int[] costs) {
        for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
            if (costs[i] <= 0) {
                continue;
            }
            var aspect = TTAspects.PRIMALS.get(i);
            WandVisHelper.storeVis(wand, aspect,
                    Math.max(0, WandVisHelper.getVis(wand, aspect) - costs[i]));
        }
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
     * 法杖还没满、且确实有地方补 → 需要持续 tick 才能周期充能。
     *
     * <p>来源两路各自独立：卡绑的 Vis 接口（要卡、要绑在输出端）；网络灵气存储（与卡无关）。
     * 两路都取不到时不空转，让设备照常睡。</p>
     */
    private boolean wantsCharging() {
        if (!wandHasDeficit()) {
            return false;
        }
        return visInterfaceAvailable() || networkHasVis(1);
    }

    /** 法杖六个要素里有任何一项没到容量上限。 */
    private boolean wandHasDeficit() {
        ItemStack wand = wandInv.getStackInSlot(0);
        if (!(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        int max = WandVisHelper.getMaxVis(wand);
        for (var aspect : TTAspects.PRIMALS) {
            if (WandVisHelper.getVis(wand, aspect) < max) {
                return true;
            }
        }
        return false;
    }

    /** 卡在、且顺着卡能找回一个设成输出端的 Vis 接口。 */
    private boolean visInterfaceAvailable() {
        if (!hasVisCard() || !(getLevel() instanceof net.minecraft.server.level.ServerLevel server)) {
            return false;
        }
        ItemStack card = TerminalAuraPayment.visCard(this);
        if (card.isEmpty()) {
            return false;
        }
        PartVisInterface source = ItemVisConnectionCard.resolve(server, card);
        return source != null && source.isOutput();
    }

    /** 网络里的灵气存储够不够付 {@code vis}（法杖口径的 centivis）。 */
    private boolean networkHasVis(int wandCentivis) {
        MEStorage storage = networkStorage();
        if (storage == null) {
            return false;
        }
        long want = networkUnitsFor(wandCentivis);
        return want > 0 && storage.extract(VisKey.INSTANCE, want, Actionable.SIMULATE, actionSource) >= want;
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
            // 已经停在 100% 等 Vis 的页不再推进、也不再扣电：否则每 tick 都白发一份 AE。
            if (unit.progress() < 100) {
                unit.setProgress(Math.min(100, unit.progress()
                        + userPower(ticksSinceLastCall, SPEED_STEPS[cards], SPEED_TAXES[cards])));
            }

            if (unit.progress() >= 100) {
                complete(unit, node);
            }
            running = true;
        }
        // 每 tick 比一次「要展示的产物」：变了才发方块更新包，8 页满速时也不会刷包。
        refreshVisualState();
        // 魔力访问卡不跟合成状态绑定：没在跑单时也照样本 Tick 周期把法杖补满。
        if (++chargeTick >= CHARGE_INTERVAL) {
            chargeTick = 0;
            chargeWandPeriodically();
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
        if (needsVis && !wandCovers(wand, costs)) {
            if (payCooldown[unitIndex(unit)] > 0) {
                return;
            }
            if (!ensureWandBuffer(unit) || !wandCovers(wandInv.getStackInSlot(0), costs)) {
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
            drainWand(wand, costs);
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
