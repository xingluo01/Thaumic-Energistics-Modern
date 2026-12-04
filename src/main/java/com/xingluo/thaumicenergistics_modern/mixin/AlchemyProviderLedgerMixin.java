package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.blockentity.alchemyprovider.BlockEntityAlchemyProvider;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.xingluo.thaumicenergistics_modern.addons.alchemyprovider.EssentiaLinkLedger;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 供应器的两笔账：链路费用只收一次，缓冲跟着存档走。
 *
 * <p>上游把缓冲当中转点、不入档（{@code loadTag} 里直接 {@code buffer.clear()}）。差额取料之后
 * 缓冲正常是空的，但配方在交付途中结束、或者机器只收一部分时，剩下的单位已经扣过网格和 AE，
 * 卸载即丢。这里按接收端自己的写法把它存进 NBT，重进时原样放回缓冲。</p>
 */
@Mixin(value = BlockEntityAlchemyProvider.class, remap = false)
public abstract class AlchemyProviderLedgerMixin implements EssentiaLinkLedger {

    @Unique
    private static final String MODERN$BUFFER_KEY = "ModernBuffer";

    @Shadow
    private double cacheAE;

    @Override
    public void modern$refundLink(int units) {
        if (units <= 0) {
            return;
        }
        double owed = units * BlockEntityAlchemyProvider.AE_PER_ESSENTIA;
        cacheAE = Math.min(BlockEntityAlchemyProvider.AE_CACHE, cacheAE + owed);
        ((BlockEntityAlchemyProvider) (Object) this).setChanged();
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"), remap = false)
    private void modern$saveBuffer(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        ListTag saved = new ListTag();
        for (AspectInstance entry : ((BlockEntityAlchemyProvider) (Object) this).contents().entries()) {
            ResourceKey<IAspect> key = entry.aspect().unwrapKey().orElse(null);
            if (key == null || entry.amount() <= 0) {
                continue;
            }
            CompoundTag line = new CompoundTag();
            line.putString("Aspect", key.location().toString());
            line.putInt("Amount", entry.amount());
            saved.add(line);
        }
        tag.put(MODERN$BUFFER_KEY, saved);
    }

    /**
     * 在 {@code loadTag} 之后放回缓冲。走公开的 {@code insert}：它要求旁边有接收方，
     * 箱子与机器都还没加载时这一格源质保不住，和上游原本的行为一致。
     */
    @Inject(method = "loadTag", at = @At("TAIL"), remap = false)
    private void modern$loadBuffer(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (!tag.contains(MODERN$BUFFER_KEY, Tag.TAG_LIST)) {
            return;
        }
        for (Tag element : tag.getList(MODERN$BUFFER_KEY, Tag.TAG_COMPOUND)) {
            if (!(element instanceof CompoundTag line)) {
                continue;
            }
            int amount = line.getInt("Amount");
            ResourceLocation id = ResourceLocation.tryParse(line.getString("Aspect"));
            if (id == null || amount <= 0) {
                continue;
            }
            try {
                Holder<IAspect> aspect =
                        Aspects.resolve(registries, ResourceKey.create(IAspect.REGISTRY_KEY, id));
                if (aspect != null) {
                    ((BlockEntityAlchemyProvider) (Object) this).insert(aspect, amount, false);
                }
            } catch (RuntimeException missing) {
                // 存档里的要素已被数据包删掉：丢这一条，别让整个方块实体加载失败。
            }
        }
    }
}
