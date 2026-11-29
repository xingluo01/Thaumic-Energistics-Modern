package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import com.beiwu.thaumicenergistics_ce.menu.slot.CrystalSlot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 水晶槽只画物品本身，不画装饰。
 *
 * <p>原版 {@code renderSlot} 会调 {@code renderItemDecorations} 把堆叠数画在右下角，
 * 与槽位上的 vis 消耗读数重叠。这里对 {@code CrystalSlot} 接管绘制：只画图标，
 * 取消原方法。其它槽位原样走原版逻辑。</p>
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @Inject(method = "renderSlot", at = @At("HEAD"), cancellable = true)
    private void modern$renderCrystalSlot(GuiGraphics graphics, Slot slot, CallbackInfo ci) {
        if (!(slot instanceof CrystalSlot)) {
            return;
        }
        ItemStack stack = slot.getItem();
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, slot.x, slot.y);
        }
        ci.cancel();
    }
}
