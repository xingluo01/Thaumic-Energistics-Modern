package com.xingluo.thaumicenergistics_modern.addons.visstorage.part;

import appeng.api.parts.IPartItem;

/**
 * 拓展灵气释放器：与灵气释放器同一条路径（低于目标就从网络补进环境），
 * 但每五刻比对一次环境灵气，充能速度是普通版的四倍，覆盖面是以自身为中心的九个区块。
 *
 * <p>核心元件取自奥术工作台充能器——它本来就是替工作台补灵气的那一块，
 * 放进部件里之后，同样的补气逻辑就跟着线缆跑。</p>
 */
public final class ExtendedVisEmitterPart extends AbstractVisAuraPart {

    public ExtendedVisEmitterPart(IPartItem<?> partItem) {
        super(partItem);
    }

    @Override
    protected boolean extractsFromAura() {
        return false;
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
        return "gui.thaumicenergistics_modern.extended_vis_emitter";
    }
}
