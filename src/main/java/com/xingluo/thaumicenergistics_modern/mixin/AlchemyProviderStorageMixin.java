package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.stacks.KeyCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 供应器的缓冲不再报成网络存量。
 *
 * <p>{@code extract} 恒返回 0：缓冲里的源质正在往外走，网络拿不回来。既然如此，
 * {@code getAvailableStacks} 报出去就是对合成规划的虚报——规划以为料还在网里，于是不补料，
 * 合成停在差一点。这里让它报空，插入照旧（{@code insert} 不受影响）。</p>
 */
@Mixin(targets = "com.beiwu.thaumicenergistics_ce.blockentity.alchemyprovider.AlchemyProviderStorage",
        remap = false)
public abstract class AlchemyProviderStorageMixin {

    @Inject(method = "getAvailableStacks", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$hideInFlight(KeyCounter out, CallbackInfo ci) {
        ci.cancel();
    }
}
