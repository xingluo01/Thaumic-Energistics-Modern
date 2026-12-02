package com.xingluo.thaumicenergistics_modern.addons.visstorage.part;

import appeng.api.parts.IPartItem;

/** 灵气释放器：环境灵气低于目标百分比时，从网络取 Vis 补进环境。 */
public final class VisEmitterPart extends AbstractVisAuraPart {

    public VisEmitterPart(IPartItem<?> partItem) {
        super(partItem);
    }

    @Override
    protected boolean extractsFromAura() {
        return false;
    }

    @Override
    public String menuTitleKey() {
        return "gui.thaumicenergistics_modern.vis_emitter";
    }
}
