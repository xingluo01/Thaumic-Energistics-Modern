package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.ae2wtlib.AE2WTClientIntegration;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * 屏幕注册桥：只在客户端加载。
 *
 * <p>main 侧的 {@code registerClient()} 只做端判断并显式装载本类；
 * 真正的注册由 {@code @EventBusSubscriber} 完成，不依赖调用时机。</p>
 *
 * <p>两种形态是两个菜单类型，各注册一份屏幕——不再有「模式一变就重建界面」这条链路，
 * 因为形态在界面生命周期内不会再变。屏幕按 {@code MenuArcaneEncodingTerminal} 这一公共父类型
 * 取参数：形态只影响加哪组槽，界面类不必跟着分家。</p>
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID, value = Dist.CLIENT)
public final class ArcaneEncodingScreens {

    private ArcaneEncodingScreens() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        // 只给样式基名：后缀（_standard）由菜单自带的形态决定。
        event.register(
                ArcaneEncodingAddon.MENU_TYPE.get(),
                (MenuArcaneEncodingTerminal menu, Inventory inventory, Component title) ->
                        new ScreenArcaneEncodingTerminal(menu, inventory, title, "arcane_encoding_terminal"));
        event.register(
                ArcaneEncodingAddon.STANDARD_MENU.get(),
                (MenuArcaneEncodingTerminal menu, Inventory inventory, Component title) ->
                        new ScreenArcaneEncodingTerminal(menu, inventory, title, "arcane_encoding_terminal"));
        // 无线版走 AE2WTLib 通用终端，屏幕注册在那边。
        AE2WTClientIntegration.registerScreens(event);
    }
}
