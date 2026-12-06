package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.client.gui.me.common.MEStorageScreen;
import com.beiwu.thaumicenergistics_ce.client.gui.ScreenEssentiaTerminalBase;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.ContainerScreenFieldsAccessor;
import com.xingluo.thaumicenergistics_modern.client.essentia.EssentiaGestureState;
import com.xingluo.thaumicenergistics_modern.client.essentia.EssentiaGestures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把源质手势挂到 AE2 所有 ME 终端界面上，全模组的鼠标语义只有 {@code EssentiaGestures} 一份。
 *
 * <p>上游把那套键位写在 {@code ScreenEssentiaTerminalBase} 里，普通 ME 终端、合成终端、
 * 样板终端继承不到，于是同样的点击落到 AE2 原生路径：安瓿按 {@code getAmountPerUnit()=1}
 * 只请求 1 单位，容器策略要整瓶才肯换，结果是「点了没反应」。这里在 {@link MEStorageScreen}
 * 的鼠标入口前先过一遍公共手势，命中就吃掉这次点击。</p>
 *
 * <p>源质终端家族（含本模组的编码终端）由 {@code ScreenEssentiaTerminalGestureMixin}
 * 在更早的覆写里跑同一份判据；它们的 {@code mouseClicked} 未命中时会回到 {@code super}
 * 也就是这里，所以这个判断是必需的，否则同一次点击会被判两遍。</p>
 *
 * <p>命中的点击还要打上 {@link EssentiaGestureState} 标记：光标非空时原版的
 * {@code slotClicked} 发生在鼠标释放而不是按下（见 {@code AEBaseScreenEssentiaReleaseMixin}），
 * 不打标记就会在抬手时被 AE2 再存一次物品。</p>
 */
@Mixin(value = MEStorageScreen.class, remap = false)
public abstract class MEStorageScreenEssentiaGestureMixin implements EssentiaGestureState {

    @Unique private boolean modern$handledClick;

    @Override
    public void modern$markClickHandled() {
        modern$handledClick = true;
    }

    @Override
    public void modern$resetClickHandled() {
        modern$handledClick = false;
    }

    @Override
    public boolean modern$takeClickHandled() {
        boolean handled = modern$handledClick;
        modern$handledClick = false;
        return handled;
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$essentiaClick(
            double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        // 每次按下先复位：上一次的标记只能活到那一次释放。
        modern$handledClick = false;
        MEStorageScreen<?> screen = (MEStorageScreen<?>) (Object) this;
        if (screen instanceof ScreenEssentiaTerminalBase) {
            return;
        }
        var geometry = (ContainerScreenFieldsAccessor) screen;
        if (EssentiaGestures.mouseClicked(
                screen, geometry.modern$leftPos(), geometry.modern$topPos(), mouseX, mouseY, button)) {
            modern$handledClick = true;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$essentiaScroll(
            double mouseX,
            double mouseY,
            double scrollX,
            double scrollY,
            CallbackInfoReturnable<Boolean> cir) {
        MEStorageScreen<?> screen = (MEStorageScreen<?>) (Object) this;
        if (screen instanceof ScreenEssentiaTerminalBase) {
            return;
        }
        var geometry = (ContainerScreenFieldsAccessor) screen;
        if (EssentiaGestures.mouseScrolled(
                screen, geometry.modern$leftPos(), geometry.modern$topPos(), mouseX, mouseY)) {
            cir.setReturnValue(true);
        }
    }
}
