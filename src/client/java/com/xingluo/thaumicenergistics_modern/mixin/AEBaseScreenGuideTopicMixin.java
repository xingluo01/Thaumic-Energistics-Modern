package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.client.gui.AEBaseScreen;
import com.xingluo.thaumicenergistics_modern.client.ModernGuide;
import guideme.PageAnchor;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让界面样式文档里的 {@code helpTopic} 能指向 AE2 之外的指南。
 *
 * <p>AE2 自己的 {@code getHelpTopic()} 会把 {@code helpTopic} 当成 {@code ae2:} 命名空间下的路径，
 * 于是 {@code thaumicenergistics_ce:arcane-encoding.md} 这种跨命名空间的页 id 会被拒绝并落到
 * 「按方块/物品在 AE2 指南里查条目」，本模组的方块查不到条目，左侧指南按钮随之隐藏；
 * {@code openHelp()} 也只会打开 AE2 那本。这里在两处入口前拦一道：只要样式文档声明的是带命名空间、
 * 且不属于 {@code ae2} 的页 id，就按 {@code <ns>:guide} 打开对应指南。</p>
 *
 * <p>没有声明 {@code helpTopic}、或声明的是 AE2 原生的裸路径时一律放行，AE2 行为不变。</p>
 */
@Mixin(value = AEBaseScreen.class, remap = false)
public abstract class AEBaseScreenGuideTopicMixin {

    @Inject(method = "getHelpTopic", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$styleGuideTopic(CallbackInfoReturnable<PageAnchor> cir) {
        ModernGuide.Topic topic = ModernGuide.fromStyle(((AEBaseScreen<?>) (Object) this).getStyle());
        if (topic != null) {
            cir.setReturnValue(topic.anchor());
        }
    }

    @Inject(method = "openHelp", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$openStyleGuide(CallbackInfo ci) {
        ModernGuide.Topic topic = ModernGuide.fromStyle(((AEBaseScreen<?>) (Object) this).getStyle());
        if (topic != null) {
            ModernGuide.open(Minecraft.getInstance().player, topic);
            ci.cancel();
        }
    }
}
