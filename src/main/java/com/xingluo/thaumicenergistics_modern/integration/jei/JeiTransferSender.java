package com.xingluo.thaumicenergistics_modern.integration.jei;

import appeng.menu.me.common.MEStorageMenu;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.network.ArcaneEncodingFillPayload;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.network.ArcaneGridFillPayload;
import java.util.List;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 「候选表交给哪个终端」的唯一出口。
 *
 * <p>终端类型与载荷的对应只写在这里：编码终端是模板格，写格不扣料；其余 ME 菜单（奥术合成终端、
 * 源质终端家族）走实料网格。此前这条判断散在世界盐的转移处理器里（{@code menu instanceof}），
 * 新增终端时容易漏改。
 */
public final class JeiTransferSender {

    private JeiTransferSender() {}

    /**
     * 把逐格候选表发给对应的终端。
     *
     * @param menu  当前打开的菜单
     * @param cells 逐格候选表，顺序即网格顺序
     */
    public static void send(AbstractContainerMenu menu, List<List<ItemStack>> cells) {
        send(menu, cells, false);
    }

    /**
     * @param craftMissing 只在实料网格上有效：Ctrl 语义，填完仍空着的格子向合成服务下单
     */
    public static void send(AbstractContainerMenu menu, List<List<ItemStack>> cells, boolean craftMissing) {
        if (menu instanceof MenuArcaneEncodingTerminal encoding) {
            PacketDistributor.sendToServer(new ArcaneEncodingFillPayload(encoding.containerId, cells));
            return;
        }
        if (menu instanceof MEStorageMenu storage) {
            PacketDistributor.sendToServer(new ArcaneGridFillPayload(storage.containerId, cells, craftMissing));
        }
    }
}
