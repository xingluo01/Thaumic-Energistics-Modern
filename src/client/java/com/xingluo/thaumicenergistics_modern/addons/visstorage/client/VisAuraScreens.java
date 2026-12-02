package com.xingluo.thaumicenergistics_modern.addons.visstorage.client;

import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.style.StyleManager;
import appeng.menu.implementations.StorageLevelEmitterMenu;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.StyleLoader;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisStorageAddon;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.VisCollectorPart;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * 释放器/汲取器界面注册。
 *
 * <p>两者共用 AE2 的发信器菜单，只是版式文档不同，所以界面类型按菜单宿主分派。
 * 两份文档是从 AE2 发信器样式文档复制出的本地分支，只改标题；公共样式与底图仍来自 AE2。</p>
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID, value = Dist.CLIENT)
public final class VisAuraScreens {

    private VisAuraScreens() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(VisStorageAddon.VIS_AURA_MENU.get(),
                (StorageLevelEmitterMenu menu, Inventory inventory, Component title) ->
                        new ScreenVisAura(menu, inventory, title, styleFor(menu)));
    }

    private static ScreenStyle styleFor(StorageLevelEmitterMenu menu) {
        String base = menu.getHost() instanceof VisCollectorPart ? "vis_collector" : "vis_emitter";
        try {
            return StyleLoader.load("/screens/" + base + ".json");
        } catch (RuntimeException e) {
            // 界面文档出错时 NeoForge 会直接断开连接。这里回落到 AE2 自己的发信器文档：
            // 控件位置与本文档一致，最差只是露出 AE2 的底图，不至于把人踢下线。
            ThaumicEnergisticsModern.LOGGER.error("Failed to load {} screen style, using AE2 level emitter style", base, e);
            return StyleManager.loadStyleDoc("/screens/level_emitter.json");
        }
    }
}
