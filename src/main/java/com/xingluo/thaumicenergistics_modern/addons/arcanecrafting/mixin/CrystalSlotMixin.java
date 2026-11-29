package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import com.beiwu.thaumicenergistics_ce.menu.slot.CrystalSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 水晶槽只接受 JEI 配方转移写入。
 *
 * <p>玩家点击、Shift-click、漏斗与 AE2 网络导入都在 {@code mayPlace} 处被拒；取出不受限。
 * JEI 转移走 {@code fillRecipeCrystals} 内的 {@code setItemDirect}，不经过这里，
 * 该路径上的放置判定由 {@code MenuArcaneCraftingTerminalMixin} 的 Redirect 接管。</p>
 */
@Mixin(value = CrystalSlot.class, remap = false)
public abstract class CrystalSlotMixin {

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$blockManualInsert(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
