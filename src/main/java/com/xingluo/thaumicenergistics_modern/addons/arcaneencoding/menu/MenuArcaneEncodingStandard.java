package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu;

import appeng.api.storage.ITerminalHost;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/**
 * 标准形态的奥术编码终端菜单。
 *
 * <p>形态是菜单类型自带的：这一份只有空白样板槽与编码产物槽，编码结果写成奥术样板物品，
 * 不认知识核心。打开时从网络补几个空白样板（见 {@code pullBlankPatterns}），
 * 切回核心形态时把这两格剩的东西还回网络/背包。</p>
 */
public class MenuArcaneEncodingStandard extends MenuArcaneEncodingTerminal {

    public MenuArcaneEncodingStandard(MenuType<?> menuType, int id, Inventory playerInventory, ITerminalHost host) {
        super(menuType, id, playerInventory, host, ArcaneEncodingMode.STANDARD);
    }
}
