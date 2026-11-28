package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 装配器归还机器损坏时持有的投入物：网络塞不回的部分要落地，
 * long 直接转 int 在创造元件（2.1G）时会变负，这里在转换前钳制。
 */
@Mixin(targets = "com.beiwu.thaumicenergistics_ce.blockentity.assembler.AssemblerCraftRunner", remap = false)
public abstract class AssemblerCraftRunnerMixin {

    @ModifyVariable(
            method = "returnHeldInputs",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;copyWithCount(I)Lnet/minecraft/world/item/ItemStack;",
                    remap = true),
            index = 6,
            remap = false)
    private long modern$clampDropCount(long left) {
        return Math.min(left, Integer.MAX_VALUE);
    }
}
