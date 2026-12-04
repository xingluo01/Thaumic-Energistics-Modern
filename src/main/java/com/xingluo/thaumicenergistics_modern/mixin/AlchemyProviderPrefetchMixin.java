package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.blockentity.alchemyprovider.BlockEntityAlchemyProvider;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.xingluo.thaumicenergistics_modern.addons.alchemyprovider.EssentiaDeliveryFx;
import com.xingluo.thaumicenergistics_modern.addons.alchemyprovider.EssentiaNeed;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 炼金供应器的取料改成「按差额取」，交付时补一条源质流。
 *
 * <p>上游 {@code topUpFromNetwork} 固定按 {@code BUFFER_PER_ASPECT=16} 预取：机器只收还差的量，
 * 多出来的留在不落盘的缓冲里（区块一卸载就没），同时还被报成网络存量，合成规划因此不再补料。
 * 把取料量压到邻居的真实差额上，滞留从源头消失。</p>
 *
 * <p>目标类是 package-private，只能按名字找；{@code provider} 字段仅读，用于定位动画起点。</p>
 */
@Mixin(targets = "com.beiwu.thaumicenergistics_ce.blockentity.alchemyprovider.AlchemyProviderBuffer",
        remap = false)
public abstract class AlchemyProviderPrefetchMixin {

    @Shadow
    private BlockEntityAlchemyProvider provider;

    @Redirect(
            method = "topUpFromNetwork",
            at = @At(value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/blockentity/alchemyprovider/BlockEntityAlchemyProvider;takeForLink(Lnet/minecraft/core/Holder;IZ)I"),
            remap = false)
    private int modern$takeOnlyNeeded(BlockEntityAlchemyProvider self, Holder<IAspect> aspect,
            int amount, boolean simulate) {
        int need = EssentiaNeed.wantedAround(self, aspect);
        if (need <= 0) {
            return 0;
        }
        return self.takeForLink(aspect, Math.min(amount, need), simulate);
    }

    /** 交付成功就画一条流：供应器（供给端）→ 那一面的机器（输入端）。 */
    @Inject(method = "hand", at = @At("RETURN"), remap = false)
    private void modern$streamOnDelivery(Direction side, Holder<IAspect> aspect, int amount,
            CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValue() != null && cir.getReturnValue() > 0) {
            EssentiaDeliveryFx.spawn(this.provider, side, aspect);
        }
    }
}
