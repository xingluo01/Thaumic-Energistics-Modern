package com.xingluo.thaumicenergistics_modern.addons.visstorage.client;

import appeng.client.gui.NumberEntryType;
import appeng.client.gui.implementations.UpgradeableScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.menu.implementations.StorageLevelEmitterMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * 灵气释放器/汲取器的界面。
 *
 * <p>版式文档是从 AE2 发信器样式复制出的本地分支，只改标题；底图与工具箱贴图沿用 AE2 资源，
 * 控件位置沿用发信器布局，界面本身不再创建红石、合成、模糊三个开关，
 * 只保留右侧 Vis 配置槽与一个百分比输入。
 * 版式文档见 {@code screens/vis_emitter.json} 与 {@code screens/vis_collector.json}。</p>
 */
public class ScreenVisAura extends UpgradeableScreen<StorageLevelEmitterMenu> {

    /** 目标百分比下限：低于 1% 等于关掉调控。 */
    private static final int MIN_PERCENT = 1;

    /** 目标百分比上限：灵气容量本身封顶，100% 即补满。 */
    private static final int MAX_PERCENT = 100;

    private final NumberEntryWidget level;

    public ScreenVisAura(StorageLevelEmitterMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        // 百分比是无单位数字：输入值即内部值，不按 VisKey 的 100 centivis 折算。
        this.level = widgets.addNumberEntryWidget("level", NumberEntryType.UNITLESS);
        this.level.setTextFieldStyle(style.getWidget("levelInput"));
        this.level.setMinValue(MIN_PERCENT);
        this.level.setMaxValue(MAX_PERCENT);
        this.level.setLongValue(menu.getCurrentValue());
        this.level.setOnChange(this::saveReportingValue);
        this.level.setOnConfirm(this::saveReportingValue);
    }

    private void saveReportingValue() {
        this.level.getLongValue().ifPresent(menu::setValue);
    }
}
