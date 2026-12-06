package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.client.gui.me.common.MEStorageScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 读 AE2 的「只显示可合成」视图模式。
 *
 * <p>该模式下点任何一行都是下单而不是取物（{@code MEStorageScreen.shouldCraftOnClick} 的第一条），
 * 而它是 {@code protected final}，非子类的公共手势层取不到，因此生成一个调用器。</p>
 */
@Mixin(value = MEStorageScreen.class, remap = false)
public interface MEStorageScreenCraftViewAccessor {

    @Invoker("isViewOnlyCraftable")
    boolean modern$isViewOnlyCraftable();
}
