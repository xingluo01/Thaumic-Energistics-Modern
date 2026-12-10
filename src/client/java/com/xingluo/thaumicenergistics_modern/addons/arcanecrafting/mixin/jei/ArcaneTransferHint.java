package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.jei;

import appeng.integration.modules.itemlists.TransferHelper;
import appeng.menu.SlotSemantics;
import appeng.menu.me.common.IClientRepo;
import appeng.menu.me.items.CraftingTermMenu;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.integration.jei.JeiTransferCells;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * 奥术合成终端的「缺料」提示，照 AE2 JEI 整合的写法做，而不是只用一层纯色高亮。
 *
 * <p>上游 TECE 的 {@code CraftableIngredients} 只给 {@code getButtonHighlightColor}，JEI 于是把转移按钮
 * 涂成一块纯色；AE2 自家的终端会逐格给输入槽着色（真缺的红、可下单的蓝）、在按钮角上标缺几味、
 * 悬停列出缺什么。这里对齐后者：配色与文案都直接取 AE2 的 {@code TransferHelper} 常量与
 * {@code createCraftingTooltip}，不再维护一套平行措辞。</p>
 *
 * <p>只在客户端使用：{@code showError} 要 {@link GuiGraphics}，所以放在 client 源集。</p>
 */
final class ArcaneTransferHint implements IRecipeTransferError {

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

    /**
     * 未按 Ctrl 是橙色（还来得及改主意），按下后转蓝（这次会向网络下单）。
     * 取值来自 AE2 的按钮色常量：JEI 对 {@code COSMETIC} 按钮是在画完按钮之后整块 {@code fill}，
     * AE2 的常量带 {@code 0x80} 透明度，不会把底图和箭头盖成色块。
     */
    @Override
    public int getButtonHighlightColor() {
        return craftMissing
                ? TransferHelper.BLUE_PLUS_BUTTON_COLOR
                : TransferHelper.ORANGE_PLUS_BUTTON_COLOR;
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
            modern$highlight(views, cell, graphics, TransferHelper.RED_SLOT_HIGHLIGHT_COLOR);
        }
        for (int cell : craftable) {
            modern$highlight(views, cell, graphics, TransferHelper.BLUE_SLOT_HIGHLIGHT_COLOR);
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
        // 文案直接取 AE2 的 JEI 集成：两个终端看到的说法一致，本仓不再维护一套平行措辞。
        tooltip.addAll(TransferHelper.createCraftingTooltip(
                new CraftingTermMenu.MissingIngredientSlots(
                        new HashSet<>(missing), new HashSet<>(craftable)),
                craftMissing, true));
    }
}
