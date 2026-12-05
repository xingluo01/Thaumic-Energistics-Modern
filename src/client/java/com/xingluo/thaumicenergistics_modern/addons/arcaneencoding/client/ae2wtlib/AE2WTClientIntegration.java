package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.ae2wtlib;

import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * AE2WTLib 客户端屏幕注册的门面：只有装了 ae2wtlib 才触碰带 WT 屏幕类的内部类。
 *
 * <p>样式单独成文件：它 include 的 {@code wtlib/universal_terminal.json} 来自 AE2WTLib，
 * 缺依赖时读取会直接失败，所以必须留在 {@link Impl} 里。
 */
public final class AE2WTClientIntegration {

    private AE2WTClientIntegration() {}

    public static void registerScreens(RegisterMenuScreensEvent event) {
        Impl.registerScreens(event);
    }

    private static final class Impl {
        private Impl() {}

        static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(
                    ArcaneEncodingAddon.WIRELESS_MENU.get(),
                    (MenuArcaneEncodingTerminal menu, Inventory inventory, Component title) ->
                            new AE2WTArcaneEncodingTerminalScreen(
                                    menu, inventory, title, "wireless_arcane_encoding_terminal_wt"));
            event.register(
                    ArcaneEncodingAddon.WIRELESS_STANDARD_MENU.get(),
                    (MenuArcaneEncodingTerminal menu, Inventory inventory, Component title) ->
                            new AE2WTArcaneEncodingTerminalScreen(
                                    menu, inventory, title, "wireless_arcane_encoding_terminal_wt"));
        }
    }
}
