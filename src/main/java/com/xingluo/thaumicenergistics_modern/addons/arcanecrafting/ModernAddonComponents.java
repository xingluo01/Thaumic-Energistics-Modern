package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 附加组件注册。键名与 TECE 自身组件不冲突，缺键一律按 false（法杖优先）。 */
public final class ModernAddonComponents {

    private static final DeferredRegister<DataComponentType<?>> REGISTRY =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, "thaumicenergistics_modern");

    /** 无线奥术合成终端：付费源模式，true = 水晶优先。 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> WIRELESS_ARCANE_CRYSTAL_FIRST =
            REGISTRY.register("wireless_arcane_crystal_first", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    private ModernAddonComponents() {}

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }
}
