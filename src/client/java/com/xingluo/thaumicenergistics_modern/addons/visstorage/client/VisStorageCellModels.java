package com.xingluo.thaumicenergistics_modern.addons.visstorage.client;

import appeng.api.client.StorageCellModels;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisStorageAddon;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * 存储元件插进 ME 驱动器时显示的 3D 模型。
 *
 * <p>AE2 用 {@link StorageCellModels} 把物品映射到一个方块模型资源；模型本身不挂在任何 blockstate 上，
 * 必须先在 {@link ModelEvent.RegisterAdditional} 里登记，否则驱动器只能拿到缺失模型。
 * 这层只影响外观，漏注册不影响存储逻辑。</p>
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID, value = Dist.CLIENT)
public final class VisStorageCellModels {

    private VisStorageCellModels() {}

    /** 驱动器内模型资源路径，与 {@code assets/thaumicenergistics_modern/models/block/drive/cells/} 对应。 */
    public static ResourceLocation modelOf(String tier) {
        return ResourceLocation.fromNamespaceAndPath(
                ThaumicEnergisticsModern.MOD_ID, "block/drive/cells/vis_" + tier + "_cell");
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (VisStorageAddon.Tier tier : VisStorageAddon.TIERS) {
            event.register(ModelResourceLocation.standalone(modelOf(tier.id())));
        }
    }

    /** 物品注册已在 registry 阶段完成，这里只做物品到模型资源的绑定。 */
    @SubscribeEvent
    public static void bindCellModels(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (VisStorageAddon.Tier tier : VisStorageAddon.TIERS) {
                StorageCellModels.registerModel(
                        VisStorageAddon.CELLS.get(tier.id()).get(), modelOf(tier.id()));
            }
        });
    }
}
