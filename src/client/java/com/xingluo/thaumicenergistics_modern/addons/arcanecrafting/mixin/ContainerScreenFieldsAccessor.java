package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取容器面板原点与尺寸，用于把样式里的相对坐标换算成屏幕坐标。 */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenFieldsAccessor {

    @Accessor("leftPos")
    int modern$leftPos();

    @Accessor("topPos")
    int modern$topPos();

    @Accessor("imageWidth")
    int modern$imageWidth();

    @Accessor("imageHeight")
    int modern$imageHeight();
}
