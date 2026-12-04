package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsTooltip;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ArcanePatternDetails;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcanePatternFlags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 奥术样板的 tooltip 追加编码开关提示，样式与 AE2 的合成样板一致。
 *
 * <p>AE2 在 {@link PatternDetailsTooltip#addProperty(Component)} 里追加灰色属性行，
 * 由 {@code EncodedPatternItem} 统一渲染。这里给 {@link ArcanePatternDetails} 合并一个
 * {@code getTooltip} 覆写：先取接口默认实现（输入/输出列表），再按样板上的
 * {@link ArcanePatternFlags} 补物品替换、流体替换、源质替换三行。</p>
 */
@Mixin(value = ArcanePatternDetails.class, remap = false)
public abstract class ArcanePatternTooltipMixin implements IPatternDetails {

    @Override
    public PatternDetailsTooltip getTooltip(Level level, TooltipFlag flags) {
        PatternDetailsTooltip tooltip = IPatternDetails.super.getTooltip(level, flags);
        var details = (ArcanePatternDetails) (Object) this;
        var patternFlags = ArcanePatternFlags.read(details.getDefinition().toStack());
        if (patternFlags.substitution()) {
            tooltip.addProperty(Component.translatable(
                    "gui.thaumicenergistics_modern.pattern.substitution"));
        }
        if (patternFlags.fluidSubstitution()) {
            tooltip.addProperty(Component.translatable(
                    "gui.thaumicenergistics_modern.pattern.fluid_substitution"));
        }
        if (!patternFlags.essentiaAspects().isEmpty()) {
            tooltip.addProperty(Component.translatable(
                    "gui.thaumicenergistics_modern.pattern.essentia_substitution"));
        }
        return tooltip;
    }
}
