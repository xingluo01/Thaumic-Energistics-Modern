package com.xingluo.thaumicenergistics_modern.addons.visstorage.client;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.NumberEntryType;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AE2Button;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.client.gui.widgets.ValidationIcon;
import java.util.function.Consumer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;

/**
 * 灵气百分比输入：沿用 AE2 数字控件的外形，只把 ±档位换成 1 / 25 / 50 / 100。
 *
 * <p>AE2 的 {@code NumberEntryWidget} 把档位写死在私有静态数组 {@code STEPS = {1, 10, 100, 1000}} 里，
 * 既没有 setter 也没有可覆写的钩子，改全局常量又会波及所有 AE2 界面。这里改走另一条路：
 * 父类在 {@code populateScreen} 里把按钮一个个交给 {@code addWidget} 消费者，我们把消费者包一层，
 * 认出那 8 个 ±按钮后换成档位正确的同尺寸按钮，其余控件原样透传。</p>
 *
 * <p>按钮的样式、位置、标签格式（{@code +1}/{@code -100} 这类纯文本）都与父类保持一致，
 * 所以底图上画好的按钮边框仍然对得上。</p>
 */
public class VisAuraLevelEntry extends NumberEntryWidget {

    /** 四档百分比：1 便于微调，25/50/100 覆盖常见目标。 */
    private static final long[] STEPS = { 1, 25, 50, 100 };

    public VisAuraLevelEntry(ScreenStyle style) {
        super(style, NumberEntryType.UNITLESS);
    }

    @Override
    public void populateScreen(Consumer<AbstractWidget> addWidget, Rect2i bounds, AEBaseScreen<?> screen) {
        super.populateScreen(widget -> addWidget.accept(modern$respace(widget)), bounds, screen);
    }

    /** 父类的 ±按钮换成对应新档位的按钮；认不出来的控件原样返回。 */
    private AbstractWidget modern$respace(AbstractWidget widget) {
        if (!(widget instanceof AE2Button button) || widget instanceof ValidationIcon) {
            return widget;
        }

        var label = button.getMessage().getString();
        if (label.length() < 2 || (label.charAt(0) != '+' && label.charAt(0) != '-')) {
            return widget;
        }

        boolean plus = label.charAt(0) == '+';
        long originalStep = modern$parseStep(label.substring(1));
        if (originalStep < 0) {
            return widget;
        }

        long step = modern$mapStep(originalStep);
        long delta = plus ? step : -step;
        return new AE2Button(button.getX(), button.getY(), button.getWidth(), button.getHeight(),
                Component.literal((plus ? "+" : "-") + step), b -> modern$bump(delta));
    }

    /** 改了数字要自己回调：父类的 onChange 挂在文本框的 responder 上，{@code setLongValue} 会触发它。 */
    private void modern$bump(long delta) {
        long current = getLongValue().orElse(1L);
        setLongValue(current + delta);
    }

    private static long modern$parseStep(String text) {
        try {
            return Math.abs(Long.parseLong(text.replace(",", "").trim()));
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    private static long modern$mapStep(long original) {
        return switch ((int) original) {
            case 1 -> STEPS[0];
            case 10 -> STEPS[1];
            case 100 -> STEPS[2];
            case 1000 -> STEPS[3];
            default -> original;
        };
    }
}
