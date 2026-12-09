package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.blockentity.alchemyprovider.BlockEntityAlchemyProvider;
import com.beiwu.thaumicenergistics_ce.client.jade.AlchemyProviderTooltip;
import com.beiwu.thaumicenergistics_ce.integration.jade.AlchemyProviderProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

/**
 * ME 炼金供应器 Jade 的无线连接器连接数按「满没满」上色。
 *
 * <p>上游这一行无论几台接收器都是白字，满配和一连接器长得一样。这里只在有读数时接管整行：
 * 未满（含 0）绿、满 8 台红。0 台走的是「未连接」文案，仍保持白色——它不是「正常但有富余」，
 * 用户的要求也只覆盖未满与已满两态。</p>
 *
 * <p>接管方式是 HEAD 取消后重画同一行：文案、翻译键与数量口径都沿用上游，只有颜色变了，
 * 上游以后改文案时这里要跟着改（{@link AlchemyProviderProvider#TAG_RECEIVERS} 与
 * {@link BlockEntityAlchemyProvider#MAX_LINKED_RECEIVERS} 是两边共用的常量，不受影响）。</p>
 */
@Mixin(value = AlchemyProviderTooltip.class, remap = false)
public abstract class AlchemyProviderTooltipMixin {

    @Inject(method = "appendTooltip", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$colourReceivers(
            ITooltip tooltip, BlockAccessor accessor, IPluginConfig config, CallbackInfo ci) {
        CompoundTag tag = accessor.getServerData();
        if (!tag.contains(AlchemyProviderProvider.TAG_RECEIVERS)) {
            // 没有这一行读数时交回上游，让它自己早退，行为与没装本模组时一致。
            return;
        }
        ci.cancel();

        int receivers = tag.getInt(AlchemyProviderProvider.TAG_RECEIVERS);
        int max = BlockEntityAlchemyProvider.MAX_LINKED_RECEIVERS;
        IElementHelper helper = IElementHelper.get();
        if (receivers <= 0) {
            tooltip.add(helper.text(Component
                    .translatable("thaumicenergistics_ce.jade.alchemy_provider.no_receivers")
                    .withStyle(ChatFormatting.WHITE)));
            return;
        }
        ChatFormatting colour = receivers >= max ? ChatFormatting.RED : ChatFormatting.GREEN;
        tooltip.add(helper.text(Component
                .translatable("thaumicenergistics_ce.jade.alchemy_provider.receivers", receivers, max)
                .withStyle(colour)));
    }
}
