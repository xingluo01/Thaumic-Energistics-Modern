package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.blockentity.alchemyprovider.BlockEntityAlchemyProvider;
import com.beiwu.thaumicenergistics_ce.blockentity.alchemyprovider.BlockEntityAlchemyProviderConnection;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.xingluo.thaumicenergistics_modern.addons.alchemyprovider.EssentiaDeliveryFx;
import com.xingluo.thaumicenergistics_modern.addons.alchemyprovider.EssentiaLinkLedger;
import com.xingluo.thaumicenergistics_modern.addons.alchemyprovider.EssentiaNeed;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ME 炼金无线连接器（输入端）：按差额取料，并把重复收过的那份 AE 退掉。
 *
 * <p>它自己不产源质，只从供给端的 ME 炼金供应器那儿经无线链路取料，再喂给贴着的机器，
 * 所以一条交付流的方向是「供应器 → 连接器」（{@code EssentiaDeliveryFx.spawnSupplyToInput}）。</p>
 *
 * <p>上游拿 {@code TRANSFER_LIMIT=16} 减已存当取料量，机器只收所需，余量落进接收端缓冲——
 * 那份缓冲会入档，不会消失，但也不在合成规划里，表现为「料备了、合成还在等」。
 * 取料前先问邻居差额，余量基本不会产生。</p>
 *
 * <p>余量仍可能出现（配方在交付途中结束、机器只收一部分）。它们在 {@code takeForLink}
 * 已经付过一次 AE，推回供应器时 {@code insertFromLink} 又付一次；这里按缓冲的增量把第一笔退回来，
 * 保证一单位只收一次。</p>
 */
@Mixin(value = BlockEntityAlchemyProviderConnection.class, remap = false)
public abstract class AlchemyReceiverPrefetchMixin {

    @Shadow
    private Map<Holder<IAspect>, Integer> buffer;

    @Unique
    private int modern$bufferedBefore;

    @Redirect(
            method = "feedSuctionMachines",
            at = @At(value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/blockentity/alchemyprovider/BlockEntityAlchemyProvider;takeForLink(Lnet/minecraft/core/Holder;IZ)I"),
            remap = false)
    private int modern$takeOnlyNeeded(BlockEntityAlchemyProvider self, Holder<IAspect> aspect,
            int amount, boolean simulate) {
        BlockEntity host = (BlockEntity) (Object) this;
        int need = EssentiaNeed.wantedAround(host, aspect);
        if (need <= 0) {
            return 0;
        }
        int taken = self.takeForLink(aspect, Math.min(amount, need), simulate);
        if (!simulate && taken > 0) {
            // 供给端是供应器，输入端是这台连接器：流从供应器射进来，不往旁边的机器画。
            EssentiaDeliveryFx.spawnSupplyToInput(self, host, aspect);
        }
        return taken;
    }

    @Inject(method = "feedSuctionMachines", at = @At("HEAD"), remap = false)
    private void modern$snapshotBuffer(CallbackInfo ci) {
        modern$bufferedBefore = modern$bufferedTotal();
    }

    @Inject(method = "feedSuctionMachines", at = @At("RETURN"), remap = false)
    private void modern$refundChargedLeftovers(CallbackInfo ci) {
        int grew = modern$bufferedTotal() - modern$bufferedBefore;
        if (grew <= 0) {
            return;
        }
        BlockEntityAlchemyProvider provider =
                ((BlockEntityAlchemyProviderConnection) (Object) this).resolveProvider();
        if (provider != null) {
            ((EssentiaLinkLedger) (Object) provider).modern$refundLink(grew);
        }
    }

    @Unique
    private int modern$bufferedTotal() {
        int total = 0;
        for (int amount : buffer.values()) {
            if (amount > 0) {
                total += amount;
            }
        }
        return total;
    }
}
