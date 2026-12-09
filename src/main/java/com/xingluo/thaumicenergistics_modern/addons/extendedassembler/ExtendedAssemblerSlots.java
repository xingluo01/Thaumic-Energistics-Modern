package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.client.Point;
import appeng.client.gui.Icon;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;
import appeng.menu.slot.IOptionalSlot;
import appeng.menu.slot.OutputSlot;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternDetails;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;

/**
 * 拓展装配室的槽位语义与槽位行为。
 *
 * <p>8 页共用同一组 JSON 坐标：每页各注册一套语义，只有当前页启用。非当前页的槽位在
 * 渲染层关掉背景，避免 7 层半透明底纹叠在当前页上。</p>
 */
public final class ExtendedAssemblerSlots {

    public static final int PAGES = BlockEntityExtendedArcaneAssembler.UNITS;

    public static final SlotSemantic[] GRID = new SlotSemantic[PAGES];
    public static final SlotSemantic[] PRIMAL_LEFT = new SlotSemantic[PAGES];
    public static final SlotSemantic[] PRIMAL_RIGHT = new SlotSemantic[PAGES];
    public static final SlotSemantic[] PATTERN = new SlotSemantic[PAGES];

    public static final SlotSemantic GEAR =
            SlotSemantics.register("thaumicenergistics_modern:extended_assembler_gear", false);
    public static final SlotSemantic WAND =
            SlotSemantics.register("thaumicenergistics_modern:extended_assembler_wand", false);

    static {
        for (int page = 0; page < PAGES; page++) {
            GRID[page] = SlotSemantics.register(
                    "thaumicenergistics_modern:extended_assembler_grid_" + page, false);
            PRIMAL_LEFT[page] = SlotSemantics.register(
                    "thaumicenergistics_modern:extended_assembler_primal_left_" + page, false);
            PRIMAL_RIGHT[page] = SlotSemantics.register(
                    "thaumicenergistics_modern:extended_assembler_primal_right_" + page, false);
            PATTERN[page] = SlotSemantics.register(
                    "thaumicenergistics_modern:extended_assembler_pattern_" + page, false);
        }
    }

    private ExtendedAssemblerSlots() {}

    /**
     * 把页号夹进合法区间。页码即单元下标：每页各注册一套语义，只有当前页启用，
     * 所以越界值必须在这里收口，别让 {@code getSlots} 拿到 null。
     */
    static int clampUnit(int index) {
        return Math.max(0, Math.min(PAGES - 1, index));
    }

    static boolean isArcanePattern(ItemStack stack, net.minecraft.world.level.Level level) {
        if (stack.isEmpty() || level == null) {
            return false;
        }
        return PatternDetailsHelper.decodePattern(stack, level) instanceof ModernArcanePatternDetails;
    }

    /**
     * 四个装备槽各自的部位，索引与界面上头盔/胸甲/护腿/靴子的图标一致。
     */
    static EquipmentSlot gearSlot(int index) {
        return switch (index) {
            case 0 -> EquipmentSlot.HEAD;
            case 1 -> EquipmentSlot.CHEST;
            case 2 -> EquipmentSlot.LEGS;
            case 3 -> EquipmentSlot.FEET;
            default -> null;
        };
    }

    /**
     * 只按「是不是这件装备」判定，不要求它带 Vis 减免。
     *
     * <p>早先这里额外要求 {@code instanceof IVisDiscountGear}，于是普通护甲、虚空装备、
     * 堡垒护甲全被挡在门外——玩家看到的就是「装备槽放不进装备」。减免只是这台机器的加成，
     * 不该反过来当准入条件：没有减免的装备照样能放，只是结算时记 0%。</p>
     *
     * <p>1.21.1 没有 {@code EQUIPPABLE} 组件，部位只能问 {@link Equipable}（{@code ArmorItem}
     * 实现了它）；{@link Equipable#get} 还会替方块类物品兜一层。</p>
     */
    static boolean isValidGear(int index, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        EquipmentSlot wanted = gearSlot(index);
        if (wanted == null) {
            return false;
        }
        Equipable equipable = Equipable.get(stack);
        return equipable != null && equipable.getEquipmentSlot() == wanted;
    }

    /** 9 格真实合成区。 */
    static final class GridSlot extends AppEngSlot implements IOptionalSlot {
        private final MenuExtendedArcaneAssembler menu;
        private final int page;

        GridSlot(MenuExtendedArcaneAssembler menu, InternalInventory inventory, int slot, int page) {
            super(inventory, slot);
            this.menu = menu;
            this.page = page;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (!isSlotEnabled()) {
                return false;
            }
            // 客户端偶尔解不出样板（样板包比交互晚到）。这时不在这里拦——真正的裁决在服务端，
            // 服务端手上的 plan 一定是全的，拒收会随槽位包同步回来。
            return menu.currentPattern(page) == null || menu.isValidItemForSlot(page, getSlotIndex(), stack);
        }

        /**
         * 照 AE2-Pattern-Disk 的分页口径：格里有东西时永远可用（否则取不出来）；空槽看当前页的
         * 样板用不用它。样板在客户端也能解（样板槽随槽位包同步），解不出时退回
         * {@code pageExecuting}——供应器推来的任务客户端手上没有样板，这时整页保持不灰。
         */
        @Override
        public boolean isSlotEnabled() {
            if (!super.isSlotEnabled()) {
                return false;
            }
            // 格里有东西就永远可用，否则取不出来。
            if (!getInventory().getStackInSlot(getSlotIndex()).isEmpty()) {
                return true;
            }
            // 客户端能解码当前页的样板就按样板的格位判定；供应器推来的任务客户端手上没有样板，
            // 这时靠服务端同步的 pageExecuting 让整页保持不灰，而不是把九格全判成不可用。
            ModernArcanePatternDetails details = menu.currentPattern(page);
            if (details == null) {
                return menu.pageExecuting;
            }
            return details.inputForCell(getSlotIndex()) != null;
        }

        /** 与 AE2 同款：不要因为「当前解不出样板」就把格子标成红色的非法状态。 */
        @Override
        protected boolean getCurrentValidationState() {
            ItemStack stack = getItem();
            return stack.isEmpty() || mayPlace(stack);
        }

        @Override
        public boolean isRenderDisabled() {
            // AE2 的语义是「返回 true 就别补画这个槽的背景」。8 页共用同一坐标，
            // 只让当前页补画；非当前页返回 true 跳过，否则 7 层 20% 透明底纹会叠在当前页上。
            return menu.page != page;
        }

        @Override
        public Point getBackgroundPos() {
            return new Point(x - 1, y - 1);
        }
    }

    /** 6 个元始显示槽：机器只写预估消耗，玩家不能放入或取出。 */
    static final class PrimalSlot extends AppEngSlot implements IOptionalSlot {
        private final MenuExtendedArcaneAssembler menu;
        private final int page;

        PrimalSlot(MenuExtendedArcaneAssembler menu, InternalInventory inventory, int slot, int page) {
            super(inventory, slot);
            this.menu = menu;
            this.page = page;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        /** 没有样板时这一页不消耗元始，六格跟着合成区一起淡下去，观感与分子装配室一致。 */
        @Override
        public boolean isSlotEnabled() {
            return super.isSlotEnabled() && menu.pageHasPattern;
        }

        @Override
        public boolean isRenderDisabled() {
            // 同 GridSlot：只有当前页补画背景，其余 7 页跳过。
            return menu.page != page;
        }

        @Override
        public Point getBackgroundPos() {
            return new Point(x - 1, y - 1);
        }
    }

    /**
     * 每个并行单元自己的奥术样板槽。
     *
     * <p>底框画在 {@code molecular_assembler.png} 上，所以不实现 {@link IOptionalSlot}——再补一层
     * 反而会重影。非当前页的隐藏只靠 {@code setSlotEnabled}，{@code AppEngSlot#getItem()} 在禁用时
     * 返回空，物品自然不渲染。</p>
     *
     * <p>空槽剪影用 {@code Icon.BACKGROUND_BLANK_PATTERN}（AE2 图集 240,128），与 AE2 分子装配室
     * 同款：它的 {@code MOLECULAR_ASSEMBLER_PATTERN} 槽就是这个底纹。编码终端那类「已编码样板」
     * 用的是另一张 {@code BACKGROUND_ENCODED_PATTERN}（240,112），不要混用。</p>
     */
    static final class PatternSlot extends AppEngSlot {
        private final MenuExtendedArcaneAssembler menu;

        PatternSlot(MenuExtendedArcaneAssembler menu, InternalInventory inventory) {
            super(inventory, 0);
            this.menu = menu;
            setIcon(Icon.BACKGROUND_BLANK_PATTERN);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isSlotEnabled() && isArcanePattern(stack, menu.playerLevel());
        }
    }

    /** 每页一个输出槽，坐标相同，只启用当前页。 */
    static final class PageOutputSlot extends OutputSlot {
        private final int page;

        PageOutputSlot(InternalInventory inventory, int page) {
            super(inventory, 0, null);
            this.page = page;
        }

        int page() {
            return page;
        }
    }

    static final class GearSlot extends AppEngSlot {
        GearSlot(InternalInventory inventory, int slot) {
            super(inventory, slot);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isValidGear(getSlotIndex(), stack);
        }
    }

    static final class WandSlot extends AppEngSlot {
        WandSlot(InternalInventory inventory) {
            super(inventory, 0);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof ItemWand;
        }
    }
}
