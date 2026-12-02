package com.xingluo.thaumicenergistics_modern.addons.visstorage.part;

import appeng.api.parts.IPartItem;

/**
 * 拓展灵气汲取器：与灵气汲取器同一条路径（超过目标就抽回网络），
 * 但每五刻比对一次环境灵气，抽取速度是普通版的四倍，覆盖面是以自身为中心的九个区块。
 */
public final class ExtendedVisCollectorPart extends AbstractVisAuraPart {

    public ExtendedVisCollectorPart(IPartItem<?> partItem) {
        super(partItem);
    }

    @Override
    protected boolean extractsFromAura() {
        return true;
    }

    @Override
    protected int tickInterval() {
        return 5;
    }

    @Override
    protected int chunkRadius() {
        return 1;
    }

    @Override
    public String menuTitleKey() {
        return "gui.thaumicenergistics_modern.extended_vis_collector";
    }
}
