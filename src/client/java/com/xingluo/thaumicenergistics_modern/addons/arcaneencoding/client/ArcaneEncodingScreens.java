package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.ae2wtlib.AE2WTClientIntegration;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import appeng.menu.me.common.GridInventoryEntry;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.jspecify.annotations.Nullable;

/**
 * 屏幕注册桥：只在客户端加载。
 *
 * <p>main 侧的 {@code registerClient()} 只做端判断并显式装载本类；
 * 真正的注册由 {@code @EventBusSubscriber} 完成，不依赖调用时机。
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID, value = Dist.CLIENT)
public final class ArcaneEncodingScreens {

    /**
     * 等着重建的界面。编码模式一变就要换样式文档，而 AE2 的界面不能热换文档，
     * 只能整块重开；渲染期换界面会打断当前帧，所以登记在这里、下一个客户端 tick 再换。
     */
    @Nullable
    private static ScreenArcaneEncodingTerminal pendingRebuild;

    /**
     * 重建界面时从旧列表搬过来的条目。新界面构造完才会 {@code init()}，
     * 而 {@code init()} 里会把列表视图清空重建，所以在 init 末尾再灌进去才留得住。
     */
    private static List<GridInventoryEntry> pendingRepoEntries;

    private ArcaneEncodingScreens() {}

    /** 交接待灌入新列表的条目；下一个界面 init 时取走。 */
    static void handOffRepoEntries(List<GridInventoryEntry> entries) {
        pendingRepoEntries = entries;
    }

    static List<GridInventoryEntry> takeRepoEntries() {
        var entries = pendingRepoEntries;
        pendingRepoEntries = null;
        return entries;
    }

    /** 由界面在渲染期登记；同一个界面重复登记没有副作用。 */
    static void scheduleRebuild(ScreenArcaneEncodingTerminal screen) {
        pendingRebuild = screen;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ScreenArcaneEncodingTerminal pending = pendingRebuild;
        if (pending == null) {
            return;
        }
        pendingRebuild = null;
        // 期间玩家可能已经关掉或换了界面，那就别再动。
        if (Minecraft.getInstance().screen == pending) {
            pending.rebuildNow();
        }
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        // 只给样式基名：屏幕自己按存档里的编码模式挑核心版或标准版文档。
        event.register(
                ArcaneEncodingAddon.MENU_TYPE.get(),
                (MenuArcaneEncodingTerminal menu, Inventory inventory, Component title) ->
                        new ScreenArcaneEncodingTerminal(menu, inventory, title, "arcane_encoding_terminal"));
        // 无线版走 AE2WTLib 通用终端，屏幕注册在那边。
        AE2WTClientIntegration.registerScreens(event);
    }
}
