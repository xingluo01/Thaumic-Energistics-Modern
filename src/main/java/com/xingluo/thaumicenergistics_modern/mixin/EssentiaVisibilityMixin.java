package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.menu.me.common.MEStorageMenu;
import com.beiwu.thaumicenergistics_ce.menu.EssentiaVisibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 源质行对所有 ME 终端可见。
 *
 * <p>上游的 {@code EssentiaVisibility} 有两条门槛：普通 ME 终端看
 * {@code restrictEssentiaVisibility}（发布版默认 true，即默认隐藏），
 * 奥术合成终端直接看有没有插源质访问卡。本模组的约定是源质访问卡不再参与任何门槛，
 * 于是这两条都该消失——可见性与交互性一起恒开，玩家在哪个终端都能看到并操作网络源质。</p>
 *
 * <p>拦整个方法而不是去改配置：配置只覆盖第一条，奥术终端那条是硬编码的
 * {@code hasEssentiaAccessCard()}，只有在这里一并放行才不会漏。</p>
 */
@Mixin(value = EssentiaVisibility.class, remap = false)
public abstract class EssentiaVisibilityMixin {

    @Inject(method = "allowed", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modern$alwaysVisible(MEStorageMenu menu, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
