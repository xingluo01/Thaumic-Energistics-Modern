package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.integration.jade.JadeGridState;
import net.minecraft.ChatFormatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把神秘能源 Jade 兼容层的网格状态行统一改成灰色，对齐 AE2 自己的写法。
 *
 * <p>AE2 19.2.17 的 {@code GridNodeStateDataProvider#buildTooltip} 与部件版的
 * {@code GridNodeStateProvider} 都是给整行无条件 {@code withStyle(ChatFormatting.GRAY)}：
 * 在线、离线、启动中、缺频道同色，状态差别只靠文字表达，不靠红黄绿。TECE 的
 * {@code JadeGridState#colour()} 自己发明了绿/红/黄三色，与 AE2 的口径不一致。</p>
 *
 * <p>改的是枚举上的 {@code colour()}，所以 TECE 自己那五处 tooltip（奥术装配室、注魔供应器、
 * 蕴魔观测器、源质振动室）与本模组 {@code GridStateJadePlugin} 一起生效。</p>
 */
@Mixin(value = JadeGridState.class, remap = false)
public abstract class JadeGridStateMixin {

    @Inject(method = "colour", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$grayLikeAe2(CallbackInfoReturnable<ChatFormatting> cir) {
        cir.setReturnValue(ChatFormatting.GRAY);
    }
}
