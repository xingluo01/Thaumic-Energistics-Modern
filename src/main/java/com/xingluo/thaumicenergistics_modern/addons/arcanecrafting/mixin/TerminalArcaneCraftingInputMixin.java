package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import com.beiwu.thaumicenergistics_ce.recipe.arcane.TerminalArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneInputAccess;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneNetworkBridge;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 把本地与网络晶体按 long 汇总后再构造 AspectList，规避上游 int 相加溢出。 */
@Mixin(value = TerminalArcaneCraftingInput.class, remap = false)
public abstract class TerminalArcaneCraftingInputMixin implements ArcaneInputAccess {

    @Accessor("crystals")
    @Override
    public abstract void modern$setCrystals(AspectList crystals);

    @Inject(method = "crystalsIn", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modern$crystalsIn(
            List<ItemStack> crystalSlots, CallbackInfoReturnable<AspectList> cir) {
        cir.setReturnValue(ArcaneNetworkBridge.merge(crystalSlots, List.of()));
    }
}
