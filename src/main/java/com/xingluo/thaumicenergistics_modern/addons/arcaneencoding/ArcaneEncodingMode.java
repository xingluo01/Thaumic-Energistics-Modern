package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import java.util.Locale;

/**
 * 奥术编码终端的两种编码模式。
 *
 * <p>区别只在「编出来的东西存哪」：知识核心模式把样板写进核心，标准模式产出奥术样板物品，
 * 与 AE2 样板编码终端一致。两种模式的槽位集合与样式文档不同。</p>
 *
 * <p>对外状态统一用 {@link #value()}：<b>1 = 知识核心，2 = 标准</b>，{@code 0} 留给「还没确定」
 * （客户端尚未拿到宿主值时）。不用 {@code ordinal()}——0 会读成「关」，也经不起枚举调整顺序。</p>
 */
public enum ArcaneEncodingMode {

    /** 知识核心模式：配方写进知识核心，右侧常驻核心里的 21 个样板。默认模式。 */
    KNOWLEDGE_CORE(1),

    /** 标准模式：空白样板进、奥术样板出，不再显示核心与核心样板面板。 */
    STANDARD(2);

    /** 存档、组件、界面同步都用这个数。 */
    private final int value;

    ArcaneEncodingMode(int value) {
        this.value = value;
    }

    public int value() {
        return value;
    }

    public ArcaneEncodingMode toggle() {
        return this == KNOWLEDGE_CORE ? STANDARD : KNOWLEDGE_CORE;
    }

    /** 未知值（含 0）一律按知识核心处理：老存档没有这个键时也是这个结果。 */
    public static ArcaneEncodingMode byValue(int value) {
        for (ArcaneEncodingMode mode : values()) {
            if (mode.value == value) {
                return mode;
            }
        }
        return KNOWLEDGE_CORE;
    }

    /** 语言键后缀，与 {@code gui.thaumicenergistics_modern.arcane_encoding_terminal.mode.*} 对应。 */
    public String langKey() {
        return name().toLowerCase(Locale.ROOT);
    }
}
