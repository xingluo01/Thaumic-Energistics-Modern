package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.client.gui.ScreenEssentiaTerminalBase;
import com.xingluo.thaumicenergistics_modern.client.essentia.EssentiaGestureState;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 源质终端家族（含本模组的编码终端）里被手势吃掉的点击，同样在释放时不再补物品动作。
 *
 * <p>原版在光标非空时把 {@code slotClicked} 放到 {@code mouseReleased}，所以标记必须精确对应
 * 手势。TECE 没命中手势时会 {@code return super.mouseClicked(...)}，那个调用对普通点击同样
 * 返回 true；因此标记只打在私有的 {@code handleLeftClick} / {@code handleRightClick}
 * 返回 true 处，交回 AE2 的点击原样释放。</p>
 */
@Mixin(value = ScreenEssentiaTerminalBase.class, remap = false)
public abstract class EssentiaTerminalScreenConsumeMixin {

    @Inject(method = "mouseClicked", at = @At("HEAD"), remap = false)
    private void modern$resetHandled(
            double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        ((EssentiaGestureState) (Object) this).modern$resetClickHandled();
    }

    @Inject(method = "handleLeftClick", at = @At("RETURN"), remap = false)
    private void modern$markLeftHandled(Slot hit, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            ((EssentiaGestureState) (Object) this).modern$markClickHandled();
        }
    }

    @Inject(method = "handleRightClick", at = @At("RETURN"), remap = false)
    private void modern$markRightHandled(Slot hit, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            ((EssentiaGestureState) (Object) this).modern$markClickHandled();
        }
    }
}
