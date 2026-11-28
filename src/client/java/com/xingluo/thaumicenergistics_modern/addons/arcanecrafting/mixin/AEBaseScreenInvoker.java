package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.client.gui.AEBaseScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 {@link AEBaseScreen#setTextContent(String, Component)}。
 *
 * <p>该方法在 AE2 里是 {@code protected final}，只有屏幕子类能调。本仓要在 mixin 里改写
 * 上游屏幕的样式文本，而 mixin 类不是它的子类，只能通过 {@code @Invoker} 转发。</p>
 */
@Mixin(AEBaseScreen.class)
public interface AEBaseScreenInvoker {

    @Invoker("setTextContent")
    void modern$setTextContent(String id, Component content);
}
