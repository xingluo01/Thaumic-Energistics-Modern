package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternDetails;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 一个并行合成单元。8 个单元共用一套 UI 坐标，翻页只切换启用中的那一套。
 *
 * <p>网格里的 9 格是真实合成区；6 个元始槽只做「本次预估消耗」的映射，不存物品。
 * 元始晶体由网络 Vis 换出来先存进法杖，所以真正的支付物是法杖里的 centivis，
 * 不是这 6 个槽。</p>
 */
public final class ExtendedAssemblerUnit {

    public static final int GRID_SIZE = 9;
    public static final int PRIMAL_COUNT = ExtendedAssemblerVis.PRIMAL_COUNT;

    /** 一页进度的满值。到点结算，与菜单 {@code getMaxProgress()} 同一口径。 */
    public static final int PROGRESS_MAX = 100;

    /** 单格堆叠上限，按原版物品口径。 */
    private static final int STACK_LIMIT = 64;

    private final AppEngInternalInventory grid;
    private final AppEngInternalInventory primalDisplay;
    private final AppEngInternalInventory patternInv;
    private final AppEngInternalInventory crystalBuffer;
    private final AppEngInternalInventory output;
    private final List<ItemStack> sideOutputs = new ArrayList<>();

    private @Nullable ModernArcanePatternDetails plan;
    private ItemStack patternItem = ItemStack.EMPTY;
    /** 客户端解码缓存：槽位遮盖每帧要问十几次「这一页有没有样板」，不能每次都重解一遍。 */
    private ItemStack clientPlanSource = ItemStack.EMPTY;
    private @Nullable ModernArcanePatternDetails clientPlanCache;
    private boolean forcePlan;
    private @Nullable Direction pushDirection;
    private double progress;
    private boolean awake;
    private int[] costs = new int[PRIMAL_COUNT];

    ExtendedAssemblerUnit(InternalInventoryHost host) {
        this.grid = new AppEngInternalInventory(host, GRID_SIZE, 1);
        // 6 个元始槽是真实槽位，但只作为预估消耗的映射；机器不往里写物品，玩家也不能动。
        this.primalDisplay = new AppEngInternalInventory(host, PRIMAL_COUNT, STACK_LIMIT);
        this.patternInv = new AppEngInternalInventory(host, 1, 1);
        // 非元始晶体（复合晶体）不能折成 Vis，只能作为物品输入暂存；槽数跟编码网格一致。
        this.crystalBuffer = new AppEngInternalInventory(host, GRID_SIZE, STACK_LIMIT);
        this.output = new AppEngInternalInventory(host, 1, STACK_LIMIT);
    }

    public AppEngInternalInventory grid() {
        return grid;
    }

    public AppEngInternalInventory primalDisplay() {
        return primalDisplay;
    }

    public AppEngInternalInventory patternInv() {
        return patternInv;
    }

    public AppEngInternalInventory crystalBuffer() {
        return crystalBuffer;
    }

    public AppEngInternalInventory output() {
        return output;
    }

    public @Nullable ModernArcanePatternDetails plan() {
        return plan;
    }

    public int[] costs() {
        return costs;
    }

    public double progress() {
        return progress;
    }

    public void setProgress(double progress) {
        this.progress = progress;
    }

    public boolean isAwake() {
        return awake;
    }

    public void setAwake(boolean awake) {
        this.awake = awake;
    }

    public @Nullable Direction pushDirection() {
        return pushDirection;
    }

    public void setPushDirection(@Nullable Direction pushDirection) {
        this.pushDirection = pushDirection;
    }

    public boolean isIdle() {
        return plan == null && patternInv.isEmpty() && grid.isEmpty() && output.isEmpty();
    }

    public boolean canPush() {
        return !output.getStackInSlot(0).isEmpty() || !sideOutputs.isEmpty();
    }

    /** 服务端按样板槽或供应器推来的样板重算当前任务。 */
    public void recalculatePlan(Level level) {
        if (forcePlan) {
            if (plan == null && !patternItem.isEmpty() && level != null) {
                if (PatternDetailsHelper.decodePattern(patternItem, level) instanceof ModernArcanePatternDetails details) {
                    plan = details;
                }
                patternItem = ItemStack.EMPTY;
                if (plan == null) {
                    forcePlan = false;
                }
            }
            return;
        }

        ItemStack encoded = patternInv.getStackInSlot(0);
        if (encoded.isEmpty()) {
            resetPlan();
            return;
        }
        if (ItemStack.isSameItemSameComponents(encoded, patternItem)) {
            return;
        }
        if (PatternDetailsHelper.decodePattern(encoded, level) instanceof ModernArcanePatternDetails details) {
            plan = details;
            patternItem = encoded.copy();
            progress = 0;
        } else {
            resetPlan();
        }
    }

    /** 客户端按同步下来的样板槽解码，供槽位灰显与输入校验使用。 */
    public @Nullable ModernArcanePatternDetails clientPlan(Level level) {
        if (plan != null) {
            return plan;
        }
        ItemStack encoded = patternInv.getStackInSlot(0);
        if (encoded.isEmpty()) {
            clientPlanSource = ItemStack.EMPTY;
            clientPlanCache = null;
            return null;
        }
        if (clientPlanCache != null && ItemStack.isSameItemSameComponents(encoded, clientPlanSource)) {
            return clientPlanCache;
        }
        clientPlanSource = encoded.copy();
        clientPlanCache = PatternDetailsHelper.decodePattern(encoded, level) instanceof ModernArcanePatternDetails details
                ? details
                : null;
        return clientPlanCache;
    }

    /** 供应器推来一份任务：把输入铺进 9 格，其余非元始晶体进暂存。 */
    public boolean fillGrid(KeyCounter[] table, ModernArcanePatternDetails details, Level level) {
        clearGrid();
        // 以合成格为准：逐格问样板「这一格要什么」，再按 key 去交来的计数器里找。
        // 不能按下标把 table[i] 与第 i 个非空格配对——计数器是「每个输入一份」，同一样板里
        // 多个格位用同一种原料时，材料会分散在多份计数器里，顺序也不保证与格位一致，
        // 按下标配对就会把材料铺到别的格子上。
        for (int cell = 0; cell < GRID_SIZE; cell++) {
            IPatternDetails.IInput input = details.inputForCell(cell);
            if (input == null) {
                continue;
            }
            // 与 AE2 的 fillCraftingGrid 同序：样板里声明的主候选（可能是流体或源质）优先，
            // 凑得齐整份就摆它；否则回退到交来的原物品。格子里摆什么就画什么。
            ItemStack placed = takePrimary(table, details.slotInput(cell));
            if (placed == null) {
                placed = takeAnyOf(table, input, details.pattern().cellChoices(cell), level,
                        Math.max(1, input.getMultiplier()));
            }
            if (placed == null || placed.isEmpty()) {
                clearGrid();
                return false;
            }
            grid.setItemDirect(cell, placed);
        }
        // 剩下的（非元始晶体、同 key 的余量）全部进暂存：收单前必须安置好，留在计数器里等于丢材料。
        for (KeyCounter counter : table) {
            while (true) {
                ItemStack placed = take(counter, STACK_LIMIT);
                if (placed.isEmpty()) {
                    break;
                }
                if (!crystalBuffer.addItems(placed).isEmpty()) {
                    clearGrid();
                    return false;
                }
            }
        }
        this.plan = details;
        this.forcePlan = true;
        this.patternItem = ItemStack.EMPTY;
        this.progress = 0;
        return true;
    }

    /**
     * 取一份主候选：物品直接转堆，流体与源质按样板里写的数量整份包装。
     *
     * <p>按 key 在整张表里找，不认下标：同一个 key 可能被 CPU 记在任何一份计数器里。</p>
     *
     * @return 摆进格子的那一件；表里凑不齐整份时返回 {@code null}（由调用方回退到原物品）
     */
    private static @Nullable ItemStack takePrimary(KeyCounter[] table, @Nullable GenericStack primary) {
        if (primary == null) {
            return null;
        }
        AEKey key = primary.what();
        long need = Math.max(1, primary.amount());
        if (key instanceof AEItemKey itemKey) {
            for (KeyCounter counter : table) {
                if (counter.get(key) < need) {
                    continue;
                }
                ItemStack stack = itemKey.toStack((int) Math.min(need, STACK_LIMIT));
                counter.remove(key, stack.getCount());
                return stack;
            }
            return null;
        }
        ItemStack wrapped = AssemblerSubstitution.wrap(key, need);
        if (wrapped == null || wrapped.isEmpty()) {
            return null;
        }
        for (KeyCounter counter : table) {
            if (counter.get(key) < need) {
                continue;
            }
            counter.remove(key, need);
            return wrapped;
        }
        return null;
    }

    /**
     * 从交来的计数器里取一件「这一格认」的物品。
     *
     * <p>判的是 key 而不是下标：样板同一格可能给多个候选（标签格），CPU 会把命中的那个
     * 放在任意一份计数器里，只有按 {@link IPatternDetails.IInput#isValid} 判才认得全。</p>
     *
     * <p>先按这一格自己声明的候选挑（{@code preferred}），命中不了才放开到「任意合法候选」：
     * 标签格与具体物品格相邻时，先挑声明物才不会把具体物品抢走、逼后一格去用别的成员。</p>
     */
    private static ItemStack takeAnyOf(KeyCounter[] table, IPatternDetails.IInput input,
            List<ItemStack> preferred, Level level, long wanted) {
        for (ItemStack option : preferred) {
            AEItemKey key = AEItemKey.of(option);
            if (key == null) {
                continue;
            }
            for (KeyCounter counter : table) {
                long available = counter.get(key);
                if (available < 1) {
                    continue;
                }
                ItemStack stack = key.toStack((int) Math.min(available, wanted));
                counter.remove(key, stack.getCount());
                return stack;
            }
        }
        for (KeyCounter counter : table) {
            for (var entry : counter) {
                AEKey key = entry.getKey();
                if (entry.getLongValue() <= 0 || !(key instanceof AEItemKey itemKey)) {
                    continue;
                }
                if (!input.isValid(key, level)) {
                    continue;
                }
                ItemStack stack = itemKey.toStack((int) Math.min(entry.getLongValue(), wanted));
                counter.remove(key, stack.getCount());
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }


    /**
     * 从推来的计数器取一件物品候选。
     *
     * <p>只认物品，与 AE2 {@code fillCraftingGrid} 的回退分支同口径：非物品 key 一律由
     * {@link #takePrimary} 按整份包装，这里若也去包，就会顺手把剩下的零头包成一个
     * 数量对不上的包装栈。</p>
     */
    private static ItemStack take(KeyCounter counter, int wanted) {
        for (var entry : counter) {
            if (entry.getKey() instanceof AEItemKey itemKey && entry.getLongValue() > 0) {
                ItemStack stack = itemKey.toStack((int) Math.min(entry.getLongValue(), wanted));
                counter.remove(itemKey, stack.getCount());
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** 样板声明的格子是否都还有东西。网格长度随样板的行列变化，不能按 9 格硬取。 */
    public boolean hasMats() {
        if (plan == null) {
            return false;
        }
        List<ItemStack> patternGrid = plan.pattern().grid();
        int cells = Math.min(GRID_SIZE, patternGrid.size());
        for (int cell = 0; cell < cells; cell++) {
            if (!patternGrid.get(cell).isEmpty() && grid.getStackInSlot(cell).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** 消耗网格并产出成品；余料与容器物品一起返回给调用方。 */
    public ItemStack assemble() {
        if (plan == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = plan.pattern().result().copy();
        for (int cell = 0; cell < GRID_SIZE; cell++) {
            ItemStack stack = grid.getStackInSlot(cell);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack remainder = stack.getItem().getCraftingRemainingItem(stack);
            stack.shrink(1);
            if (!remainder.isEmpty()) {
                sideOutputs.add(remainder);
            }
            if (stack.isEmpty()) {
                grid.setItemDirect(cell, ItemStack.EMPTY);
            }
        }
        crystalBuffer.clear();
        return result;
    }

    public List<ItemStack> takeSideOutputs() {
        List<ItemStack> copy = List.copyOf(sideOutputs);
        sideOutputs.clear();
        return copy;
    }

    public void clearGrid() {
        grid.clear();
        primalDisplay.clear();
        crystalBuffer.clear();
    }

    public void resetPlan() {
        plan = null;
        patternItem = ItemStack.EMPTY;
        forcePlan = false;
        pushDirection = null;
        progress = 0;
        costs = new int[PRIMAL_COUNT];
        primalDisplay.clear();
    }

    public void updateCosts(int[] costs) {
        this.costs = costs;
    }

    public void save(CompoundTag tag, String prefix, net.minecraft.core.HolderLookup.Provider registries) {
        grid.writeToNBT(tag, prefix + "grid", registries);
        primalDisplay.writeToNBT(tag, prefix + "primal", registries);
        patternInv.writeToNBT(tag, prefix + "pattern", registries);
        crystalBuffer.writeToNBT(tag, prefix + "crystals", registries);
        output.writeToNBT(tag, prefix + "output", registries);
        tag.putDouble(prefix + "progress", progress);
        tag.putBoolean(prefix + "forcePlan", forcePlan);
        tag.putIntArray(prefix + "costs", costs);
        if (pushDirection != null) {
            tag.putInt(prefix + "push", pushDirection.ordinal());
        }
        if (forcePlan) {
            // 供应器推来的任务没有「样板槽里的物品」可存，但 plan 的 definition 就是那张样板：
            // 不存它，重进世界后 forcePlan 还在、plan 却是空的，这一页就既不能收新任务也永远不跑。
            ItemStack toSave = plan != null ? plan.getDefinition().toStack() : patternItem;
            if (!toSave.isEmpty()) {
                tag.put(prefix + "planItem", toSave.save(registries));
            }
        }
    }

    public void load(CompoundTag tag, String prefix, net.minecraft.core.HolderLookup.Provider registries) {
        grid.readFromNBT(tag, prefix + "grid", registries);
        primalDisplay.readFromNBT(tag, prefix + "primal", registries);
        patternInv.readFromNBT(tag, prefix + "pattern", registries);
        crystalBuffer.readFromNBT(tag, prefix + "crystals", registries);
        output.readFromNBT(tag, prefix + "output", registries);
        progress = tag.getDouble(prefix + "progress");
        forcePlan = tag.getBoolean(prefix + "forcePlan");
        int[] saved = tag.getIntArray(prefix + "costs");
        costs = new int[PRIMAL_COUNT];
        System.arraycopy(saved, 0, costs, 0, Math.min(saved.length, PRIMAL_COUNT));
        pushDirection = tag.contains(prefix + "push") ? Direction.values()[tag.getInt(prefix + "push")] : null;
        patternItem = tag.contains(prefix + "planItem")
                ? ItemStack.parseOptional(registries, tag.getCompound(prefix + "planItem"))
                : ItemStack.EMPTY;
        // 存档里没有可解码的样板却留着 forcePlan，整页会卡死在「既收不了新单也不开工」的状态。
        if (forcePlan && patternItem.isEmpty()) {
            forcePlan = false;
        }
        plan = null;
    }
}
