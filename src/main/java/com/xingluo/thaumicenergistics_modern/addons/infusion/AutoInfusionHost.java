package com.xingluo.thaumicenergistics_modern.addons.infusion;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/**
 * 注魔观测器的自动注魔状态。
 *
 * <p>由 mixin 实现在 TECE 的 {@code BlockEntityOccultMonitor} 上：观测器本身没有玩家概念，
 * 但启动注魔要走 Thaumaturge 的研究门禁，必须有一个真实的 {@code ServerPlayer}。所以这里记住
 * 放置/使用这台观测器的玩家，在线时以他的身份发起，离线时不动。</p>
 */
public interface AutoInfusionHost {

    @Nullable
    UUID autoInfusionOwner();

    void autoInfusionOwner(@Nullable UUID owner);

    boolean autoInfusionEnabled();

    void autoInfusionEnabled(boolean enabled);
}
