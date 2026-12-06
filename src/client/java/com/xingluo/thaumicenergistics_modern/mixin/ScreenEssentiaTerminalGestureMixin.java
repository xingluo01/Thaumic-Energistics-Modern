package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.client.gui.me.common.MEStorageScreen;
import com.beiwu.thaumicenergistics_ce.client.gui.ScreenEssentiaTerminalBase;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.ContainerScreenFieldsAccessor;
import com.xingluo.thaumicenergistics_modern.client.essentia.EssentiaGestureState;
import com.xingluo.thaumicenergistics_modern.client.essentia.EssentiaGestures;
import com.xingluo.thaumicenergistics_modern.essentia.EssentiaGesturePolicy;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 源质终端家族的鼠标入口也改成公共手势，全模组只剩一套实现。
 *
 * <p>上游把键位写在 {@code ScreenEssentiaTerminalBase} 的私有 {@code handleLeftClick} /
 * {@code handleRightClick} 里，与本模组的 {@link EssentiaGestures} 是两套判据：上游只认安瓿
 * 与固定罐容量、把空容器也算「拿着容器」，因此同一个手势在源质终端与普通 ME 终端上表现不同。
 * 这里在入口先跑 {@link EssentiaGestures}，命中就吃掉；没命中就把上游那两个私有分支整体短路，
 * 让点击落回 {@code super.mouseClicked}（AE2 原生路径）。</p>
 *
 * <p>两处门禁一并拆掉：{@code essentiaGesturesAtAll()} 恒视为可用（本模组策略是所有终端恒可
 * 交互源质，不靠源质访问卡），{@code isHoldingContainer()} 收紧为「装了源质才算」（空罐子与
 * 空安瓿按普通物品走 AE2）。上游的「需要访问卡」提示分支因此不可达。</p>
 *
 * <p>被吃掉的点击要打 {@link EssentiaGestureState} 标记：光标非空时原版的 {@code slotClicked}
 * 发生在鼠标释放，见 {@code AEBaseScreenEssentiaReleaseMixin}。</p>
 */
@Mixin(value = ScreenEssentiaTerminalBase.class, remap = false)
public abstract class ScreenEssentiaTerminalGestureMixin {

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$essentiaClick(
            double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        var state = (EssentiaGestureState) (Object) this;
        // 每次按下先复位：上一次的标记只能活到那一次释放。
        state.modern$resetClickHandled();
        MEStorageScreen<?> screen = (MEStorageScreen<?>) (Object) this;
        var geometry = (ContainerScreenFieldsAccessor) screen;
        if (EssentiaGestures.mouseClicked(
                screen, geometry.modern$leftPos(), geometry.modern$topPos(), mouseX, mouseY, button)) {
            state.modern$markClickHandled();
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
        var geometry = (ContainerScreenFieldsAccessor) screen;
        if (EssentiaGestures.mouseScrolled(
                screen, geometry.modern$leftPos(), geometry.modern$topPos(), mouseX, mouseY)) {
            cir.setReturnValue(true);
        }
    }

    /** 判定已全部由 {@link EssentiaGestures} 完成，上游这两个私有分支不再参与。 */
    @Inject(method = "handleLeftClick", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$skipUpstreamLeftClick(Slot hit, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Inject(method = "handleRightClick", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$skipUpstreamRightClick(Slot hit, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    /** 策略：所有终端恒可用源质交互，不读访问卡。 */
    @Redirect(
            method = {"mouseClicked", "mouseScrolled"},
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/client/gui/ScreenEssentiaTerminalBase;"
                            + "essentiaGesturesAtAll()Z",
                    remap = false),
            remap = false)
    private boolean modern$alwaysGestures(ScreenEssentiaTerminalBase<?> screen) {
        return true;
    }

    /** shift+滚轮的拦截只对装了源质的容器成立；空容器按普通物品滚动。 */
    @Redirect(
            method = "mouseScrolled",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/client/gui/ScreenEssentiaTerminalBase;"
                            + "isHoldingContainer()Z",
                    remap = false),
            remap = false)
    private boolean modern$blockOnlyFilledInScroll(ScreenEssentiaTerminalBase<?> screen) {
        ItemStack carried = screen.getMenu().getCarried();
        return EssentiaGesturePolicy.interceptsPlainItemClick(
                EssentiaFillHelper.isSupportedContainer(carried),
                !EssentiaFillHelper.isContainerEmpty(carried));
    }
}
