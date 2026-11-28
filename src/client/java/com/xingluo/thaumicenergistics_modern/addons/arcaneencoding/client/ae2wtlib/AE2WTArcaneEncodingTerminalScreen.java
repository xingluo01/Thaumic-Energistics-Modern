package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.ae2wtlib;

import de.mari_023.ae2wtlib.api.gui.ScrollingUpgradesPanel;
import de.mari_023.ae2wtlib.api.terminal.ItemWUT;
import de.mari_023.ae2wtlib.api.terminal.IUniversalTerminalCapable;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.ScreenArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;

/**
 * 装了 AE2WTLib 时的无线奥术编码终端界面：
 * 编码底板、知识核心样板面板、三个开关按钮全部继承面板版，
 * 外加 AE2WTLib 的升级卡面板、终端切换按钮与热键。
 */
public class AE2WTArcaneEncodingTerminalScreen extends ScreenArcaneEncodingTerminal
        implements IUniversalTerminalCapable {

    private ScrollingUpgradesPanel upgradesPanel;

    public AE2WTArcaneEncodingTerminalScreen(
            MenuArcaneEncodingTerminal menu, Inventory inventory, Component title, String styleBase) {
        this(menu, inventory, title, styleBase, menu.currentMode());
    }

    /** 重建用：直接指定文档对应的模式，不再从菜单猜。 */
    protected AE2WTArcaneEncodingTerminalScreen(
            MenuArcaneEncodingTerminal menu,
            Inventory inventory,
            Component title,
            String styleBase,
            ArcaneEncodingMode mode) {
        super(menu, inventory, title, styleBase, mode);
        if (menu.getHost() instanceof WTMenuHost host && host.getItemStack().getItem() instanceof ItemWUT) {
            addToLeftToolbar(cycleTerminalButton());
        }
    }

    /** 切编码模式会重建界面，这里要重建成带通用终端按钮的那一版。 */
    @Override
    protected ScreenArcaneEncodingTerminal create(ArcaneEncodingMode mode) {
        return new AE2WTArcaneEncodingTerminalScreen(menu, playerInventory, terminalTitle, styleBase, mode);
    }

    @Override
    public void init() {
        // 同合成终端：滚动面板要在 super.init() 前就位（populateScreen 在 init 里跑），
        // AE2 那份 UpgradesPanel（构造器里就加了）则在 super.init() 后摘掉，remove 幂等。
        if (this.upgradesPanel == null) {
            this.upgradesPanel = addUpgradePanel(widgets, getMenu());
        }
        super.init();
        ((com.beiwu.thaumicenergistics_ce.mixin.WidgetContainerAccessor) widgets)
                .tce$compositeWidgets()
                .remove("upgrades");
        this.upgradesPanel.setMaxRows(Math.max(2, getVisibleRows()));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return checkForTerminalKeys(keyCode, scanCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public WTMenuHost getHost() {
        return getMenu().getHost() instanceof WTMenuHost host ? host : null;
    }
}
