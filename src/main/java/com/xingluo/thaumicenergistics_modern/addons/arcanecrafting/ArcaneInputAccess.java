package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;

/** 由 TerminalArcaneCraftingInput 的 mixin 实现：把网络晶体并进成本事件的可用清单。 */
public interface ArcaneInputAccess {

    void modern$setCrystals(AspectList crystals);
}
