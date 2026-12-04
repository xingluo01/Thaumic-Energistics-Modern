package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu;

import appeng.api.inventories.InternalInventory;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;

/**
 * 奥术编码终端菜单要的那一小块状态：九格编码网格、装样板的那个知识核心、当前选中的样板，
 * 以及标准模式下的空白样板与编码产物。
 *
 * <p>两处实现：线缆上的 {@code PartArcaneEncodingTerminal} 存在部件里，
 * 无线版存在物品组件里。菜单只认这个接口，不关心宿主是方块部件还是手里的物品。
 */
public interface ArcaneEncodingStorage {

    /** 九格编码网格。 */
    InternalInventory encodingGrid();

    /** 知识核心槽（只有 0 号槽）。 */
    InternalInventory encodingCore();

    /**
     * 标准模式的空白样板槽（只有 0 号槽）。关界面时里面剩的样板不能凭空消失，
     * 所以它跟网格一样存在宿主上，而不是菜单里。
     */
    InternalInventory encodingBlankPatterns();

    /** 标准模式的编码产物槽（只有 0 号槽），位置与知识核心槽重合。 */
    InternalInventory encodingPatternOutput();

    /** 选中的样板下标，-1 为没选中。 */
    int selectedEncodingPattern();

    void setSelectedEncodingPattern(int index);

    /**
     * 编码模式。存在宿主上而不是菜单上：切完模式关掉界面再打开要还是那个模式。
     * 两个宿主各自持久化（部件写 NBT、无线版写物品组件）。
     */
    ArcaneEncodingMode encodingMode();

    void setEncodingMode(ArcaneEncodingMode mode);

    /** 「允许替代品」开关，和模式一样存在宿主上，关界面再开保持。 */
    boolean encodingSubstitution();

    void setEncodingSubstitution(boolean value);

    /** 「允许流体替代」开关。 */
    boolean encodingFluidSubstitution();

    void setEncodingFluidSubstitution(boolean value);

    /** 「允许源质替代」开关。 */
    boolean encodingEssentiaSubstitution();

    void setEncodingEssentiaSubstitution(boolean value);
}
