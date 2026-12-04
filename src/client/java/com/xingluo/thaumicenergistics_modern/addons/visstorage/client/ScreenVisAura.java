package com.xingluo.thaumicenergistics_modern.addons.visstorage.client;

import appeng.client.gui.AEBaseScreen;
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
 *
 * <p>刻意继承 {@link AEBaseScreen} 而不是 {@code UpgradeableScreen}：这两个部件不接受升级卡，
 * 菜单侧也已不建升级槽，再继承可升级基类就会凭空多出一个空的右侧升级面板。</p>
 *
 * <p>左侧指南按钮由 AE2 的 {@code AEBaseScreen} 提供，指向哪一页只写在样式文档的
 * {@code helpTopic} 里（{@code thaumicenergistics_ce:vis-aura.md}），界面代码不持有页名。</p>
 */
public class ScreenVisAura extends AEBaseScreen<StorageLevelEmitterMenu> {

    /** 目标百分比下限：低于 1% 等于关掉调控。 */
    private static final int MIN_PERCENT = 1;

    /** 目标百分比上限：灵气容量本身封顶，100% 即补满。 */
    private static final int MAX_PERCENT = 100;

    private final NumberEntryWidget level;

    public ScreenVisAura(StorageLevelEmitterMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        // 百分比是无单位数字：输入值即内部值，不按 VisKey 的 100 centivis 折算。
        // 用本地子类替换 AE2 控件，只为把 ± 档位从 1/10/100/1000 改成 1/25/50/100。
        this.level = new VisAuraLevelEntry(style);
        this.widgets.add("level", this.level);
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
