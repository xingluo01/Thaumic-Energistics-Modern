package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import com.beiwu.thaumicenergistics_ce.recipe.arcane.TerminalArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneInputAccess;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneNetworkBridge;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 把本地与网络晶体按 long 汇总后再构造 AspectList，规避上游 int 相加溢出。 */
@Mixin(value = TerminalArcaneCraftingInput.class, remap = false)
public abstract class TerminalArcaneCraftingInputMixin implements ArcaneInputAccess {

    /**
     * {@code crystals} 自 2.7.6.3 起为 {@code private final}，且没有 setter。
     * {@code @Accessor} 生成的 setter 在 {@code <init>} 之外写 final 字段会抛
     * {@code IllegalAccessError}；{@code @Mutable} 由 Mixin 在运行期摘掉 final，赋值才合法。
     */
    @Shadow
    @Final
    @Mutable
    private AspectList crystals;

    @Override
    public void modern$setCrystals(AspectList crystals) {
        this.crystals = crystals;
    }

    @Inject(method = "crystalsIn", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modern$crystalsIn(
            List<ItemStack> crystalSlots, CallbackInfoReturnable<AspectList> cir) {
        cir.setReturnValue(ArcaneNetworkBridge.merge(crystalSlots, List.of()));
    }
}
