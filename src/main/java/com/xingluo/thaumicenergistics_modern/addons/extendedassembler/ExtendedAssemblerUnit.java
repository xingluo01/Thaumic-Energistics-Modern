package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ArcanePatternDetails;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcanePatternFlags;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.EssentiaSubstitution;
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

    private final AppEngInternalInventory grid;
    private final AppEngInternalInventory primalDisplay;
    private final AppEngInternalInventory patternInv;
    private final AppEngInternalInventory crystalBuffer;
    private final AppEngInternalInventory output;
    private final List<ItemStack> sideOutputs = new ArrayList<>();

    private @Nullable ArcanePatternDetails plan;
    private ItemStack patternItem = ItemStack.EMPTY;
    /** 客户端解码缓存：槽位遮盖每帧要问十几次「这一页有没有样板」，不能每次都重解一遍。 */
    private ItemStack clientPlanSource = ItemStack.EMPTY;
    private @Nullable ArcanePatternDetails clientPlanCache;
    private boolean forcePlan;
    private @Nullable Direction pushDirection;
    private double progress;
    private boolean awake;
    private int[] costs = new int[PRIMAL_COUNT];

    ExtendedAssemblerUnit(InternalInventoryHost host) {
        this.grid = new AppEngInternalInventory(host, GRID_SIZE, 1);
        // 6 个元始槽是真实槽位，但只作为预估消耗的映射；机器不往里写物品，玩家也不能动。
        this.primalDisplay = new AppEngInternalInventory(host, PRIMAL_COUNT, 64);
        this.patternInv = new AppEngInternalInventory(host, 1, 1);
        // 非元始晶体（复合晶体）不能折成 Vis，只能作为物品输入暂存。
        this.crystalBuffer = new AppEngInternalInventory(host, 9, 64);
        this.output = new AppEngInternalInventory(host, 1, 64);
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

    public @Nullable ArcanePatternDetails plan() {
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
                if (PatternDetailsHelper.decodePattern(patternItem, level) instanceof ArcanePatternDetails details) {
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
        if (PatternDetailsHelper.decodePattern(encoded, level) instanceof ArcanePatternDetails details) {
            plan = details;
            patternItem = encoded.copy();
            progress = 0;
        } else {
            resetPlan();
        }
    }

    /** 客户端按同步下来的样板槽解码，供槽位灰显与输入校验使用。 */
    public @Nullable ArcanePatternDetails clientPlan(Level level) {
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
        clientPlanCache = PatternDetailsHelper.decodePattern(encoded, level) instanceof ArcanePatternDetails details
                ? details
                : null;
        return clientPlanCache;
    }

    /** 供应器推来一份任务：把输入铺进 9 格，其余非元始晶体进暂存。 */
    public boolean fillGrid(KeyCounter[] table, ArcanePatternDetails details, Level level) {
        clearGrid();
        ThEArcanePattern pattern = details.pattern();
        var essentiaCells =
                ArcanePatternFlags.read(details.getDefinition().toStack()).essentiaAspects().keySet();
        int inputIndex = 0;
        for (int cell = 0; cell < GRID_SIZE; cell++) {
            // 判定口径必须与 ArcanePatternDetails 构建输入时一致：只有「能给出候选」的格位才占一个
            // 输入序号。按 grid() 非空来数会在标签格位无成员时错位，把材料铺到错误的格子里。
            if (pattern.cellChoices(cell).isEmpty()) {
                continue;
            }
            if (inputIndex >= table.length) {
                clearGrid();
                return false;
            }
            long multiplier = Math.max(1, details.getInputs()[inputIndex].getMultiplier());
            boolean substituteEssentia = essentiaCells.contains(cell);
            Integer scalar = EssentiaSubstitution.scalar(pattern.grid().get(cell));
            ItemStack placed = substituteEssentia && scalar != null
                    ? takeEssentiaFirst(table[inputIndex], scalar, level)
                    : take(table[inputIndex], (int) Math.min(multiplier, 64), level);
            if (placed.isEmpty()) {
                clearGrid();
                return false;
            }
            grid.setItemDirect(cell, placed);
            inputIndex++;
        }
        for (; inputIndex < table.length; inputIndex++) {
            ItemStack placed = take(table[inputIndex], 64, level);
            if (placed.isEmpty()) {
                clearGrid();
                return false;
            }
            if (!crystalBuffer.addItems(placed).isEmpty()) {
                clearGrid();
                return false;
            }
        }
        this.plan = details;
        this.forcePlan = true;
        this.patternItem = ItemStack.EMPTY;
        this.progress = 0;
        return true;
    }

    /**
     * 源质替换的格位先找源质 key，找不到再退回原来的取料顺序。
     * 不这么做的话，计数器里的原物品排在前面，替换永远轮不到。
     */
    private static ItemStack takeEssentiaFirst(KeyCounter counter, int scalar, Level level) {
        for (var entry : counter) {
            if (!(entry.getKey() instanceof AEssentiaKey essence)) {
                continue;
            }
            ItemStack wrapped = AssemblerSubstitution.wrapEssentiaForScalar(essence, scalar, level);
            if (wrapped == null) {
                continue;
            }
            counter.remove(essence, AssemblerSubstitution.cost(essence, wrapped));
            return wrapped;
        }
        return ItemStack.EMPTY;
    }

    /**
     * 从推来的计数器取一件网格材料。物品直接转堆；流体与源质先包装成容器，
     * 消耗的 key 数量按容器容量算，包装不出来就换下一个候选。
     */
    private static ItemStack take(KeyCounter counter, int wanted, Level level) {
        for (var entry : counter) {
            AEKey key = entry.getKey();
            long available = entry.getLongValue();
            if (available <= 0) {
                continue;
            }
            if (key instanceof AEItemKey itemKey) {
                ItemStack stack = itemKey.toStack((int) Math.min(available, wanted));
                counter.remove(key, stack.getCount());
                return stack;
            }
            ItemStack wrapped = AssemblerSubstitution.wrap(key, Math.min(available, wanted), level);
            if (wrapped == null || wrapped.isEmpty()) {
                continue;
            }
            long cost = AssemblerSubstitution.cost(key, wrapped);
            if (cost > available) {
                continue;
            }
            counter.remove(key, cost);
            return wrapped;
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
