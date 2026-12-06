package com.xingluo.thaumicenergistics_modern.integration.jei;

import com.beiwu.thaumicenergistics_ce.integration.jei.ArcaneRecipeTypes;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;

/**
 * JEI 转移时「每格有哪些候选」的唯一口径。
 *
 * <p>此前三条转移路径各写一套：编码终端取 {@code ArcaneRecipeTypes.cellsFor} 的第一个成员、
 * 世界盐读 JEI 显示、合成终端的 Ctrl 路径读显示并在缺失时退回 {@code cellsFor}。
 * 同一个配方因此可能在不同终端、Ctrl 与非 Ctrl 之间摆出不同变体。这里统一成一条规则：
 * <b>候选表先放玩家在 JEI 里看到的（按显示顺序），再补 {@code cellsFor} 声明的其余变体，去重后组成一格。</b>
 *
 * <p>选料策略由层决定，与候选表无关：模板层（编码终端）取 {@link #firstOf} 的第一个，
 * 不看库存；实物层（合成终端、装配室）由服务端按 {@code AEItemKey}（含组件）从网络与背包取。
 *
 * <p>{@code ArcaneRecipeTypes.cellsFor} 只认奥术配方，原版合成配方（如世界盐）返回 {@code null}，
 * 此时候选表就只有 JEI 显示这一份。
 */
public final class JeiTransferCells {

    private JeiTransferCells() {}

    /**
     * 逐格收集候选。
     *
     * @param recipe  配方，用于取 {@code cellsFor} 的声明变体；可以是没有声明变体的原版配方
     * @param display JEI 的输入槽显示，{@code null} 时只按声明变体走
     * @param size    网格大小
     * @return 每格一个候选表，数量归一为 1，按显示顺序在前、声明顺序在后
     */
    public static List<List<ItemStack>> candidates(
            RecipeHolder<?> recipe, @Nullable IRecipeSlotsView display, int size) {
        List<IRecipeSlotView> views = display == null
                ? List.of()
                : display.getSlotViews(RecipeIngredientRole.INPUT);
        List<List<ItemStack>> declared = ArcaneRecipeTypes.cellsFor(recipe);
        List<List<ItemStack>> cells = new ArrayList<>(size);
        for (int cell = 0; cell < size; cell++) {
            List<ItemStack> merged = new ArrayList<>();
            if (cell < views.size()) {
                merge(merged, shown(views.get(cell)));
            }
            if (declared != null && cell < declared.size()) {
                merge(merged, declared.get(cell));
            }
            cells.add(merged);
        }
        return cells;
    }

    /** 一格里 JEI 显示的全部成员，数量归一为 1。 */
    public static List<ItemStack> shown(IRecipeSlotView view) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : view.getItemStacks().toList()) {
            if (!stack.isEmpty()) {
                items.add(stack.copyWithCount(1));
            }
        }
        return items;
    }

    /** 模板层取首个候选：候选表已按「JEI 显示 → 配方声明」排好，第一个非空就是玩家看到的那一个。 */
    public static ItemStack firstOf(List<ItemStack> cell) {
        for (ItemStack candidate : cell) {
            if (!candidate.isEmpty()) {
                return candidate;
            }
        }
        return ItemStack.EMPTY;
    }

    /** 逐格取首个候选，用于只认单栈的写入端。 */
    public static List<ItemStack> firstOfEach(List<List<ItemStack>> cells) {
        List<ItemStack> flat = new ArrayList<>(cells.size());
        for (List<ItemStack> cell : cells) {
            flat.add(firstOf(cell));
        }
        return flat;
    }

    private static void merge(List<ItemStack> target, List<ItemStack> candidates) {
        for (ItemStack candidate : candidates) {
            if (candidate.isEmpty()) {
                continue;
            }
            boolean known = false;
            for (ItemStack seen : target) {
                if (ItemStack.isSameItemSameComponents(seen, candidate)) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                target.add(candidate.copyWithCount(1));
            }
        }
    }
}
