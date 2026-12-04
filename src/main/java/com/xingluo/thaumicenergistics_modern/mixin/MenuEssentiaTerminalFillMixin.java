package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.beiwu.thaumicenergistics_ce.menu.MenuEssentiaTerminalBase;
import com.xingluo.thaumicenergistics_modern.essentia.EssentiaContainerCapacity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * TECE 源质终端的填充也按容器容量走。
 *
 * <p>上游菜单的整堆循环与 {@link EssentiaFillHelper#fillFromNetwork} 都按「空容器」判据与
 * 固定罐容量工作，半满的其他模组容器既进不了循环，也会被按 250 覆盖。这里把两个调用
 * 指向公共容量实现：判据换成「还能装这一味」，填充按容器能力报告的上限。</p>
 */
@Mixin(value = MenuEssentiaTerminalBase.class, remap = false)
public abstract class MenuEssentiaTerminalFillMixin {

    @Unique private ResourceLocation modern$aspectId;
    @Unique private Player modern$fillPlayer;

    @Inject(method = "fillFromNetwork", at = @At("HEAD"), remap = false)
    private void modern$rememberFill(
            Player player, int where, ResourceLocation aspectId, boolean wholeStack,
            CallbackInfoReturnable<Boolean> cir) {
        modern$aspectId = aspectId;
        modern$fillPlayer = player;
    }

    @Redirect(
            method = "fillFromNetwork",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/integration/ae2/essentia/EssentiaFillHelper;"
                            + "isContainerEmpty(Lnet/minecraft/world/item/ItemStack;)Z",
                    remap = false),
            remap = false)
    private boolean modern$canFillByCapacity(ItemStack stack) {
        return EssentiaContainerCapacity.canFill(stack, modern$aspectId, modern$fillPlayer.level());
    }

    @Redirect(
            method = "fillFromNetwork",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/integration/ae2/essentia/EssentiaFillHelper;"
                            + "fillFromNetwork(Lnet/minecraft/world/level/Level;Lappeng/api/storage/MEStorage;"
                            + "Lappeng/api/networking/energy/IEnergySource;"
                            + "Lappeng/api/networking/security/IActionSource;"
                            + "Lnet/minecraft/world/entity/player/Player;"
                            + "Lnet/minecraft/world/item/ItemStack;"
                            + "Lnet/minecraft/resources/ResourceLocation;)Z",
                    remap = false),
            remap = false)
    private boolean modern$fillByCapacity(
            Level level,
            MEStorage storage,
            IEnergySource energy,
            IActionSource source,
            Player player,
            ItemStack carried,
            ResourceLocation aspectId) {
        return EssentiaContainerCapacity.fillFromNetwork(
                level, storage, energy, source, player, carried, aspectId);
    }
}
