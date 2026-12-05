package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu;

import appeng.api.storage.ITerminalHost;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/**
 * 知识核心形态的奥术编码终端菜单。
 *
 * <p>形态是菜单类型自带的：这一份只有知识核心槽与 21 格只读镜像，编码结果写进核心。
 * 与 {@link MenuArcaneEncodingStandard} 是两个独立注册的 {@code MenuType}，
 * 切换形态由 {@link MenuArcaneEncodingTerminal#switchForm()} 换容器完成。</p>
 */
public class MenuArcaneEncodingCore extends MenuArcaneEncodingTerminal {

    public MenuArcaneEncodingCore(MenuType<?> menuType, int id, Inventory playerInventory, ITerminalHost host) {
        super(menuType, id, playerInventory, host, ArcaneEncodingMode.KNOWLEDGE_CORE);
    }
}
