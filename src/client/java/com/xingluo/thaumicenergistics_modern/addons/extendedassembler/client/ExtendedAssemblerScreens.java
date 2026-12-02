package com.xingluo.thaumicenergistics_modern.addons.extendedassembler.client;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.ExtendedAssemblerAddon;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** 只在客户端注册拓展装配室的界面与外观渲染器。 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID, value = Dist.CLIENT)
public final class ExtendedAssemblerScreens {

    private ExtendedAssemblerScreens() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ExtendedAssemblerAddon.MENU.get(), ScreenExtendedArcaneAssembler::new);
    }

    /** 呼吸灯与合成预览都靠这个渲染器，漏注册的话方块上就只剩一个静态模型。 */
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(
                ExtendedAssemblerAddon.BLOCK_ENTITY.get(), ExtendedAssemblerRenderer::new);
    }

    /**
     * 灯模型不挂在任何 blockstate 上，Minecraft 不会主动烘焙它；不在这里登记，
     * {@code ModelManager#getModel} 拿到的就是缺失模型，灯条会变成紫黑格子。
     */
    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ExtendedAssemblerRenderer.LIGHTS_MODEL);
    }
}
