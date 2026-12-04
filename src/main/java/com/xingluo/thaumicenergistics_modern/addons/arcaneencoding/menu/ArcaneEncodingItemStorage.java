package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu;

import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingDataComponents;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import net.minecraft.world.item.ItemStack;

/**
 * 存在物品组件上的编码设置。
 *
 * <p>独立无线终端与 AE2WTLib 通用终端只是同一个物品堆的两种包装，设置的读写完全一致，
 * 所以统一放在默认方法里——宿主只要给出物品堆，不必各自再抄一遍六个存取器。
 * 部件版存在方块 NBT 上，走 {@link ArcaneEncodingStorage} 自己实现。</p>
 */
public interface ArcaneEncodingItemStorage extends ArcaneEncodingStorage {

    /** 承载设置的物品堆。 */
    ItemStack getItemStack();

    @Override
    default ArcaneEncodingMode encodingMode() {
        return ArcaneEncodingMode.byValue(getItemStack()
                .getOrDefault(ArcaneEncodingDataComponents.MODE.get(), ArcaneEncodingMode.KNOWLEDGE_CORE.value()));
    }

    @Override
    default void setEncodingMode(ArcaneEncodingMode mode) {
        getItemStack().set(ArcaneEncodingDataComponents.MODE.get(), mode.value());
    }

    @Override
    default boolean encodingSubstitution() {
        return getItemStack().getOrDefault(ArcaneEncodingDataComponents.SUBSTITUTION.get(), true);
    }

    @Override
    default void setEncodingSubstitution(boolean value) {
        getItemStack().set(ArcaneEncodingDataComponents.SUBSTITUTION.get(), value);
    }

    @Override
    default boolean encodingFluidSubstitution() {
        return getItemStack().getOrDefault(ArcaneEncodingDataComponents.FLUID_SUBSTITUTION.get(), true);
    }

    @Override
    default void setEncodingFluidSubstitution(boolean value) {
        getItemStack().set(ArcaneEncodingDataComponents.FLUID_SUBSTITUTION.get(), value);
    }

    @Override
    default boolean encodingEssentiaSubstitution() {
        return getItemStack().getOrDefault(ArcaneEncodingDataComponents.ESSENTIA_SUBSTITUTION.get(), false);
    }

    @Override
    default void setEncodingEssentiaSubstitution(boolean value) {
        getItemStack().set(ArcaneEncodingDataComponents.ESSENTIA_SUBSTITUTION.get(), value);
    }
}
