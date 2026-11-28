package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import org.jspecify.annotations.Nullable;

/**
 * 一次合成点击期间的网络上下文。TECE 2.7.6 的仓库构造函数没有网络参数，
 * 结果槽在 doClick 入口压栈、每个返回点出栈，仓库构造时读取当前值。
 * 只在服务端主线程使用，不跨 tick 保留。
 */
public final class ArcaneNetworkContext {

    private static final ThreadLocal<Refs> CURRENT = new ThreadLocal<>();

    private ArcaneNetworkContext() {}

    public static void push(@Nullable MEStorage storage, @Nullable IEnergySource energy, @Nullable IActionSource action) {
        CURRENT.set(new Refs(storage, energy, action));
    }

    public static void pop() {
        CURRENT.remove();
    }

    public static @Nullable Refs current() {
        return CURRENT.get();
    }

    public record Refs(
            @Nullable MEStorage storage, @Nullable IEnergySource energy, @Nullable IActionSource action) {}
}
