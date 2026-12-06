package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 特殊合成配方（没有配料表、只靠 {@code matches} 判定的那类，例如世界盐）的兜底解析。
 *
 * <p>这类配方在 JEI 里看得见、在九宫格里也摆得出来，但 {@link ThEArcanePattern#resolveGrid}
 * 只认 {@code IArcaneRecipe}，编码终端以前一律回「没有配方」。这里按工作台配方再查一次：
 * 命中特殊配方就把当前网格原样钉成一份样板——0 Vis、无研究门槛、无晶体。
 * 组装机读到 {@code ArcanePatternDetails} 时不会回头找奥术配方
 * （{@code AssemblerCraftJob#acceptFromMachine} 直接 {@code beginCraft}），所以能正常执行。</p>
 *
 * <p>只认 {@link net.minecraft.world.item.crafting.Recipe#isSpecial()}：普通工作台配方继续走
 * 「解析不出」的老路，免得把奥术装配机变成通用合成机。</p>
 */
public final class SpecialCraftingPattern {

    private SpecialCraftingPattern() {}

    /**
     * 按九宫格查特殊合成配方，命中就转成样板；不是特殊配方、或产出为空时返回 {@code null}。
     */
    public static @Nullable ThEArcanePattern resolve(Level level, List<ItemStack> cells) {
        if (level == null || cells.isEmpty()) {
            return null;
        }
        NonNullList<ItemStack> items = NonNullList.withSize(ThEArcanePattern.MAX_GRID, ItemStack.EMPTY);
        for (int cell = 0; cell < items.size() && cell < cells.size(); cell++) {
            ItemStack stack = cells.get(cell);
            items.set(cell, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        }
        CraftingInput input =
                CraftingInput.of(ThEArcanePattern.GRID_SIDE, ThEArcanePattern.GRID_SIDE, items);
        var holder = level.getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElse(null);
        if (holder == null || !holder.value().isSpecial()) {
            return null;
        }
        ItemStack result = holder.value().assemble(input, level.registryAccess());
        if (result.isEmpty()) {
            return null;
        }
        // 特殊配方没有配料表，格位标签也就没得写：样板只认它显示的那一格物品。
        List<TagKey<Item>> noTags = Collections.nCopies(ThEArcanePattern.MAX_GRID, null);
        return new ThEArcanePattern(
                result,
                items,
                holder.value().getIngredients(),
                ThEArcanePattern.GRID_SIDE,
                ThEArcanePattern.GRID_SIDE,
                AspectList.EMPTY,
                0,
                null,
                null,
                noTags,
                // 没有配料表就没有标签可替代，开关保持关闭。
                false);
    }
}
