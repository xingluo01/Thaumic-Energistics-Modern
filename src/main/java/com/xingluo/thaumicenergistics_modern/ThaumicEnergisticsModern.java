package com.xingluo.thaumicenergistics_modern;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ThaumicEnergisticsModern.MOD_ID)
public final class ThaumicEnergisticsModern {

    public static final String MOD_ID = "thaumicenergistics_modern";

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ThaumicEnergisticsModern(IEventBus modEventBus, ModContainer container) {
        LOGGER.info("{} initialized", MOD_ID);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
