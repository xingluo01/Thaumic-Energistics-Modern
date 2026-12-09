package com.xingluo.thaumicenergistics_modern;

import com.xingluo.thaumicenergistics_modern.addons.alchemicalfurnace.AlchemicalFurnaceInterfaceAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneCraftingAddon;
import com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood.CrystalSilverwoodAddon;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.ExtendedAssemblerAddon;
import com.xingluo.thaumicenergistics_modern.addons.infusion.InfusionAddon;
import com.xingluo.thaumicenergistics_modern.addons.networkscanner.NetworkScannerAddon;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisStorageAddon;
import com.xingluo.thaumicenergistics_modern.essentia.EssentiaGestureAddon;
import com.xingluo.thaumicenergistics_modern.integration.jei.ModernJeiPlugin;
import com.xingluo.thaumicenergistics_modern.integration.thaumaturge.FurnaceEssentiaAccess;
import com.xingluo.thaumicenergistics_modern.registry.ModernCreativeTab;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ThaumicEnergisticsModern.MOD_ID)
public final class ThaumicEnergisticsModern {

    public static final String MOD_ID = "thaumicenergistics_modern";

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ThaumicEnergisticsModern(IEventBus modEventBus, ModContainer container) {
        ArcaneEncodingAddon.register(modEventBus);
        ArcaneCraftingAddon.register(modEventBus);
        EssentiaGestureAddon.register(modEventBus);
        VisStorageAddon.register(modEventBus);
        ExtendedAssemblerAddon.register(modEventBus);
        InfusionAddon.register(modEventBus);
        NetworkScannerAddon.register(modEventBus);
        CrystalSilverwoodAddon.register(modEventBus);
        AlchemicalFurnaceInterfaceAddon.register(modEventBus);
        FurnaceEssentiaAccess.register(modEventBus);
        ModernCreativeTab.register(modEventBus);
        ModernJeiPlugin.init();
        modEventBus.addListener(ThaumicEnergisticsModern::onClientSetup);
        LOGGER.info("{} initialized", MOD_ID);
    }

    /** 客户端屏幕注册走各 addon 的安全桥接，服务端不会触碰 client 源集的类。 */
    private static void onClientSetup(FMLClientSetupEvent event) {
        ArcaneEncodingAddon.registerClient();
        ArcaneCraftingAddon.registerClient();
        VisStorageAddon.registerClient();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
