package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.client.gui.ScreenEssentiaTerminalBase;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.xingluo.thaumicenergistics_modern.essentia.EssentiaGesturePolicy;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 上游源质终端的空容器判据：空罐子与空安瓿按普通物品存取。
 *
 * <p>上游的 {@code isHoldingContainer} 只看物品类型：空容器左键点非源质行、shift+滚轮
 * 会被拦下提示「右键存放」，shift+右键玩家槽位则吃掉普通物品移动。这里统一收紧为
 * 「装了源质才拦」，空容器按普通物品走 AE2。</p>
 */
@Mixin(value = ScreenEssentiaTerminalBase.class, remap = false)
public abstract class EssentiaTerminalContainerClickMixin {

    @Redirect(
            method = {"handleLeftClick", "mouseScrolled"},
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/client/gui/ScreenEssentiaTerminalBase;"
                            + "isHoldingContainer()Z",
                    remap = false),
            remap = false)
    private boolean modern$blockOnlyFilledInHand(ScreenEssentiaTerminalBase<?> screen) {
        ItemStack carried = screen.getMenu().getCarried();
        return EssentiaGesturePolicy.interceptsPlainItemClick(
                EssentiaFillHelper.isSupportedContainer(carried),
                !EssentiaFillHelper.isContainerEmpty(carried));
    }

    @Redirect(
            method = "handleRightClick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/integration/ae2/essentia/EssentiaFillHelper;"
                            + "isSupportedContainer(Lnet/minecraft/world/item/ItemStack;)Z",
                    remap = false),
            remap = false)
    private boolean modern$blockOnlyFilledInSlot(ItemStack stack) {
        return EssentiaGesturePolicy.interceptsPlainItemClick(
                EssentiaFillHelper.isSupportedContainer(stack),
                !EssentiaFillHelper.isContainerEmpty(stack));
    }
}
