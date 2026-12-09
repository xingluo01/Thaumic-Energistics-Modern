package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.jei;

import appeng.menu.SlotSemantics;
import appeng.menu.me.common.IClientRepo;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.integration.jei.JeiTransferCells;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * 奥术合成终端的「缺料」提示，照 AE2 JEI 整合的写法做，而不是只用一层纯色高亮。
 *
 * <p>上游 TECE 的 {@code CraftableIngredients} 只给 {@code getButtonHighlightColor}，JEI 于是把转移按钮
 * 涂成一块纯色；AE2 自家的终端会逐格给输入槽着色（真缺的红、可下单的蓝）、在按钮角上标缺几味、
 * 悬停列出缺什么。这里对齐后者：颜色与 AE2 同一组数值，缺料格也能定位到具体槽位。</p>
 *
 * <p>只在客户端使用：{@code showError} 要 {@link GuiGraphics}，所以放在 client 源集。</p>
 */
final class ArcaneTransferHint implements IRecipeTransferError {

    /** 真缺（网络既没存量也不能下单），与 AE2 的 0x66FF0000 一致。 */
    private static final int MISSING_COLOR = 0x66FF0000;

    /** 缺但网络能下单，与 AE2 的 0x400000FF 一致。 */
    private static final int CRAFTABLE_COLOR = 0x400000FF;

    /** 按钮高亮色沿用上游那个蓝，AE2 也是这个色系。 */
    private static final int HIGHLIGHT_COLOR = 0xFF5555FF;

    private final List<Integer> missing;

    private final List<Integer> craftable;

    private final boolean craftMissing;

    private ArcaneTransferHint(List<Integer> missing, List<Integer> craftable, boolean craftMissing) {
        this.missing = missing;
        this.craftable = craftable;
        this.craftMissing = craftMissing;
    }

    /**
     * 按「这一格现在填没填、候选里有没有能下单的」分类。
     *
     * @param craftMissing 当前是否按着 Ctrl；只影响提示文案，不影响分类
     */
    static ArcaneTransferHint of(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            IRecipeSlotsView display,
            boolean craftMissing) {
        List<List<ItemStack>> cells =
                JeiTransferCells.candidates(recipe, display, MenuArcaneCraftingTerminal.GRID_SIZE);
        List<Slot> grid = menu.getSlots(SlotSemantics.CRAFTING_GRID);
        IClientRepo repo = menu.getClientRepo();
        List<Integer> missing = new ArrayList<>();
        List<Integer> craftable = new ArrayList<>();
        for (int cell = 0; cell < cells.size(); cell++) {
            List<ItemStack> candidates = cells.get(cell);
            if (candidates.isEmpty() || modern$alreadyFilled(grid, cell, candidates)) {
                continue;
            }
            if (modern$craftable(repo, candidates)) {
                craftable.add(cell);
            } else {
                missing.add(cell);
            }
        }
        return new ArcaneTransferHint(missing, craftable, craftMissing);
    }

    private static boolean modern$alreadyFilled(List<Slot> grid, int cell, List<ItemStack> candidates) {
        if (cell >= grid.size() || !grid.get(cell).hasItem()) {
            return false;
        }
        ItemStack current = grid.get(cell).getItem();
        for (ItemStack candidate : candidates) {
            if (ItemStack.isSameItemSameComponents(candidate, current)) {
                return true;
            }
        }
        return false;
    }

    private static boolean modern$craftable(IClientRepo repo, List<ItemStack> candidates) {
        if (repo == null) {
            return false;
        }
        for (ItemStack candidate : candidates) {
            var entries = repo.getByIngredient(Ingredient.of(candidate));
            if (entries == null) {
                continue;
            }
            for (var entry : entries) {
                if (entry.isCraftable()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public Type getType() {
        return Type.COSMETIC;
    }

    @Override
    public int getButtonHighlightColor() {
        return HIGHLIGHT_COLOR;
    }

    /** 逐格着色：与 AE2 一样按配方输入槽的位置画，坐标系是配方局部坐标。 */
    @Override
    public void showError(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            IRecipeSlotsView slots,
            int recipeX,
            int recipeY) {
        List<IRecipeSlotView> views = slots.getSlotViews(RecipeIngredientRole.INPUT);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(recipeX, recipeY, 0);
        for (int cell : missing) {
            modern$highlight(views, cell, graphics, MISSING_COLOR);
        }
        for (int cell : craftable) {
            modern$highlight(views, cell, graphics, CRAFTABLE_COLOR);
        }
        pose.popPose();
    }

    private static void modern$highlight(
            List<IRecipeSlotView> views, int cell, GuiGraphics graphics, int color) {
        if (cell < views.size()) {
            views.get(cell).drawHighlight(graphics, color);
        }
    }

    /** 按钮角上的数字：还没填上的格子数。 */
    @Override
    public int getMissingCountHint() {
        return missing.size() + craftable.size();
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip) {
        if (getMissingCountHint() == 0) {
            return;
        }
        // 文案复用 TECE 已有的两条：可下单的那部分告诉玩家按 Ctrl，真缺的那部分直说凑不齐
        if (!craftable.isEmpty() && !craftMissing) {
            tooltip.add(Component.translatable("thaumicenergistics_ce.jei.transfer.ctrl_click"));
        }
        if (!missing.isEmpty()) {
            tooltip.add(Component.translatable("thaumicenergistics_ce.jei.transfer.missing_ingredients"));
        }
    }
}
