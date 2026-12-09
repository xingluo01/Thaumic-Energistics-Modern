package com.xingluo.thaumicenergistics_modern.addons.networkscanner.client;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.networkscanner.NetworkScannerAddon;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** 只在客户端注册扫描器的悬浮透镜渲染器。 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID, value = Dist.CLIENT)
public final class NetworkScannerClient {

    private NetworkScannerClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                NetworkScannerAddon.BLOCK_ENTITY.get(), NetworkScannerRenderer::new);
    }
}
