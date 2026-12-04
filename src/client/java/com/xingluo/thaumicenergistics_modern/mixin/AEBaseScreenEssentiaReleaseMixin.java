package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.client.gui.AEBaseScreen;
import com.xingluo.thaumicenergistics_modern.client.essentia.EssentiaGestureState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 源质手势认领的点击，在鼠标释放时不再补一次物品动作。
 *
 * <p>原版 {@code AbstractContainerScreen.mouseReleased} 在「光标非空、不是双击、不在快速合成」
 * 时会再发一次 {@code slotClicked(..., PICKUP)}——这是光标拿着物品点格子时的正常路径，
 * 动作本来就发生在释放而不是按下。手势在按下时已经把这次点击吃掉并发了包，
 * 若释放再走一遍，AE2 就会把光标上的罐子/安瓿当成普通物品塞进网络，
 * 正是「物品手势与源质手势同时生效」的来源。</p>
 *
 * <p>{@code mouseReleased} 声明在 {@link AEBaseScreen} 上（{@code MEStorageScreen} 不覆写），
 * 而标记由 {@code MEStorageScreen} 的 mixin 提供，所以这里按接口取用，
 * 未实现该接口的界面（非 ME 终端）原样放行。</p>
 */
@Mixin(value = AEBaseScreen.class, remap = false)
public abstract class AEBaseScreenEssentiaReleaseMixin {

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$swallowRelease(
            double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof EssentiaGestureState state && state.modern$takeClickHandled()) {
            cir.setReturnValue(true);
        }
    }
}
