package com.xingluo.thaumicenergistics_modern.addons.visstorage;

import appeng.menu.implementations.StorageLevelEmitterMenu;
import appeng.parts.automation.StorageLevelEmitterPart;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/**
 * 灵气汲取器/释放器的菜单：与 AE2 标准发信器菜单唯一的差别是不挂升级卡槽。
 *
 * <p>这两个 Vis 部件不吃任何升级卡（没有模糊、红石、合成三种卡的语义），而
 * {@code UpgradeableMenu} 的构造器会无条件调 {@link #setupUpgrades()} 往右侧塞满升级槽；
 * 这里覆写成空实现，界面里那排「注册卡槽」连同右侧升级面板一起消失。</p>
 */
public class VisAuraMenu extends StorageLevelEmitterMenu {

    public VisAuraMenu(MenuType<StorageLevelEmitterMenu> menuType, int id, Inventory inventory,
            StorageLevelEmitterPart host) {
        super(menuType, id, inventory, host);
    }

    @Override
    protected void setupUpgrades() {
        // 故意留空：不注册任何升级卡槽。
    }
}
