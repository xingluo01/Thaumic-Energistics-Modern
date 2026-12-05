package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.integration.ae2wtlib;

import appeng.menu.locator.ItemMenuHostLocator;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingDataComponents;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * 装了 AE2WTLib 时的无线奥术编码终端物品。
 * 继承 {@link ItemWT} 纳入通用终端体系，界面、按钮与编码逻辑仍由面板版菜单提供。
 */
public class AE2WTArcaneEncodingTerminalItem extends ItemWT {

    /** 通用终端的切换按钮用物品自己的名称键，交给语言文件解析。 */
    private static final String DESCRIPTION_ID =
            "item.thaumicenergistics_modern.wireless_arcane_encoding_terminal";

    /**
     * 2 格：源质访问卡、能量卡与量子桥卡。
     * 槽数必须与 WTDefinition.upgradeCount 一致，否则会出现「槽有空位但卡报满」。
     */
    private static final int UPGRADE_SLOTS = 2;

    @Override
    public String getDescriptionId() {
        return DESCRIPTION_ID;
    }

    @Override
    public appeng.api.upgrades.IUpgradeInventory getUpgrades(ItemStack stack) {
        return appeng.api.upgrades.UpgradeInventories.forItem(stack, UPGRADE_SLOTS, (changed, upgrades) ->
                setAEMaxPowerMultiplier(
                        changed, 1 + appeng.api.upgrades.Upgrades.getEnergyCardMultiplier(upgrades)));
    }

    @Override
    public MenuType<?> getMenuType(ItemMenuHostLocator locator, Player player) {
        // 形态存在物品组件上：打开哪一套容器由它决定，切换形态也是换这个类型重开。
        ItemStack stack = locator.locateItem(player);
        ArcaneEncodingMode mode = ArcaneEncodingMode.byValue(stack.getOrDefault(
                ArcaneEncodingDataComponents.MODE.get(), ArcaneEncodingMode.KNOWLEDGE_CORE.value()));
        return ArcaneEncodingAddon.menuTypeFor(true, mode);
    }
}
