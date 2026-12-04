package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 无线奥术编码终端随身数据的组件。
 *
 * <p>TECE 2.7.6 的组件注册表只有量子桥与无线物品两组，没有编码终端这三组，
 * 因此在本模块自己的命名空间里注册；物品是自己的，不存在与 TECE 抢 id 的问题。
 */
public final class ArcaneEncodingDataComponents {

    public static final DeferredRegister<DataComponentType<?>> REGISTRY =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern.MOD_ID);

    /** 九格编码网格。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> GRID =
            REGISTRY.register("wireless_arcane_encoding_grid", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** 装着样板的那个知识核心。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> CORE =
            REGISTRY.register("wireless_arcane_encoding_core", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** 选中的样板下标，缺省 -1。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SELECTED =
            REGISTRY.register("wireless_arcane_encoding_selected", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** 标准模式的空白样板槽。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> BLANKS =
            REGISTRY.register("wireless_arcane_encoding_blanks", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** 标准模式的编码产物槽。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> OUTPUT =
            REGISTRY.register("wireless_arcane_encoding_output", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** 编码模式：1 = 知识核心，2 = 标准（见 {@code ArcaneEncodingMode.value()}）。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MODE =
            REGISTRY.register("wireless_arcane_encoding_mode", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** 「允许替代品」开关，缺省开。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> SUBSTITUTION =
            REGISTRY.register("wireless_arcane_encoding_substitution", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    /** 「允许流体替代」开关，缺省开。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FLUID_SUBSTITUTION =
            REGISTRY.register("wireless_arcane_encoding_fluid_substitution", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    /** 「允许源质替代」开关，缺省关。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ESSENTIA_SUBSTITUTION =
            REGISTRY.register("wireless_arcane_encoding_essentia_substitution", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    private ArcaneEncodingDataComponents() {}
}
