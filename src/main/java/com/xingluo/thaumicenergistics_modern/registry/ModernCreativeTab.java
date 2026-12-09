package com.xingluo.thaumicenergistics_modern.registry;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.alchemicalfurnace.AlchemicalFurnaceInterfaceAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood.CrystalSilverwoodAddon;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.ExtendedAssemblerAddon;
import com.xingluo.thaumicenergistics_modern.addons.networkscanner.NetworkScannerAddon;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisStorageAddon;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 本模组的创造模式标签页；同名条目的语言键已在两份语言文件中声明。 */
public final class ModernCreativeTab {

    public static final DeferredRegister<CreativeModeTab> REGISTRY =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ThaumicEnergisticsModern.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = REGISTRY.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.thaumicenergistics_modern"))
                    .icon(() -> new ItemStack(ArcaneEncodingAddon.ITEM.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ArcaneEncodingAddon.ITEM.get());
                        output.accept(ArcaneEncodingAddon.WIRELESS_ITEM.get());
                        VisStorageAddon.CELLS.values().forEach(cell -> output.accept(cell.get()));
                        VisStorageAddon.COMPONENTS.values().forEach(component -> output.accept(component.get()));
                        output.accept(VisStorageAddon.VIS_STORAGE_HOUSING.get());
                        output.accept(VisStorageAddon.VIS_EMITTER.get());
                        output.accept(VisStorageAddon.VIS_COLLECTOR.get());
                        output.accept(VisStorageAddon.VIS_RECEIVER.get());
                        output.accept(VisStorageAddon.EXTENDED_VIS_EMITTER.get());
                        output.accept(VisStorageAddon.EXTENDED_VIS_COLLECTOR.get());
                        output.accept(ExtendedAssemblerAddon.BLOCK_ITEM.get());
                        output.accept(AlchemicalFurnaceInterfaceAddon.BLOCK_ITEM.get());
                        output.accept(NetworkScannerAddon.BLOCK_ITEM.get());
                        output.accept(CrystalSilverwoodAddon.FAT_SILVERWOOD_LOG_ITEM.get());
                        output.accept(CrystalSilverwoodAddon.CRYSTAL_SILVERWOOD_LEAVES_ITEM.get());
                        output.accept(CrystalSilverwoodAddon.CRYSTAL_SILVERWOOD_SAPLING_ITEM.get());
                        output.accept(CrystalSilverwoodAddon.SILVERWOOD_CRYSTAL_SHARD.get());
                        output.accept(CrystalSilverwoodAddon.SILVERWOOD_CRYSTAL.get());
                        output.accept(CrystalSilverwoodAddon.VIS_IMPRINT_TEMPLATE.get());
                        output.accept(CrystalSilverwoodAddon.VIS_CIRCUIT_BOARD.get());
                        output.accept(CrystalSilverwoodAddon.VIS_PROCESSOR.get());
                    })
                    .build());

    private ModernCreativeTab() {}

    public static void register(IEventBus bus) {
        REGISTRY.register(bus);
    }
}
