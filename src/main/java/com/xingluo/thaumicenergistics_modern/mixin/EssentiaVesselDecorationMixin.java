package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 倒空容器时保住罐子上的装饰组件（标签）。
 *
 * <p>TECE 的 {@code emptyIntoNetwork} 倒空成功后用 {@code new ItemStack(item, count)} 重建
 * 空容器——只保留物品与数量，挂在罐子上的 {@code ASPECT_FILTER}（标签）等组件全被丢掉，
 * 玩家看到的就是「贴了标签的罐子，把源质倒进网络后标签没了」。</p>
 *
 * <p>这里只在「确实重建过」时改返回值：失败路径返回的是原堆本身（同一个实例），
 * 内容不能动。重建时以原堆为底复制，再清掉两个内容组件，其余组件（标签、自定义名等）
 * 原样保留。挂在 TECE 的方法上而不是本模组的调用点，上游那几个终端也一起受益。</p>
 */
@Mixin(value = EssentiaFillHelper.class, remap = false)
public abstract class EssentiaVesselDecorationMixin {

    @Inject(method = "emptyIntoNetwork", at = @At("RETURN"), cancellable = true, remap = false)
    private static void modern$keepVesselDecorations(
            MEStorage storage,
            IEnergySource energy,
            IActionSource source,
            Player player,
            ItemStack stack,
            CallbackInfoReturnable<ItemStack> cir) {
        ItemStack emptied = cir.getReturnValue();
        if (emptied == null || emptied == stack || emptied.isEmpty() || stack.isEmpty()) {
            return;
        }
        if (emptied.getItem() != stack.getItem()) {
            return;
        }
        ItemStack kept = stack.copyWithCount(emptied.getCount());
        kept.remove(TTDataComponents.ESSENTIA_CONTENTS.get());
        kept.remove(TTDataComponents.ASPECTS.get());
        cir.setReturnValue(kept);
    }
}
