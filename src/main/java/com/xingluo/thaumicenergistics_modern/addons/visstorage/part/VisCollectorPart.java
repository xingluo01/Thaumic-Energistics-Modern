package com.xingluo.thaumicenergistics_modern.addons.visstorage.part;

import appeng.api.parts.IPartItem;

/** 灵气汲取器：环境灵气高于目标百分比时，把多出的部分抽回网络。 */
public final class VisCollectorPart extends AbstractVisAuraPart {

    public VisCollectorPart(IPartItem<?> partItem) {
        super(partItem);
    }

    @Override
    protected boolean extractsFromAura() {
        return true;
    }

    @Override
    public String menuTitleKey() {
        return "gui.thaumicenergistics_modern.vis_collector";
    }
}
