package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 源质条目名改引用神秘使自己的要素名。
 *
 * <p>TECE 的 {@code AEssentiaKey} 把显示名做成自己的一套 {@code thaumicenergistics_ce.aspect.*}，
 * 只有寥寥几条有翻译，其余会落回原始 id（{@code aer}、{@code ignis} 这种）。图标既然早就对齐
 * 神秘使，名字也跟过去：{@code thaumaturge} 命名空间的源质直接用 {@code aspect.thaumaturge.*}，
 * 查不到再退回原 id，不会出现整行 key。</p>
 */
@Mixin(value = AEssentiaKey.class, remap = false)
public abstract class EssentiaKeyDisplayNameMixin {

    @Shadow
    @Final
    private ResourceLocation id;

    @Inject(method = "computeDisplayName", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$thaumaturgeDisplayName(CallbackInfoReturnable<Component> cir) {
        if (!"thaumaturge".equals(id.getNamespace())) {
            return;
        }
        cir.setReturnValue(Component.translatableWithFallback(
                "aspect.thaumaturge." + id.getPath(), id.getPath()));
    }
}
