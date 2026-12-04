package com.xingluo.thaumicenergistics_modern.addons.alchemyprovider;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.effect.EffectDispatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 交付时的源质流演示，形状照抄源质注入装置：{@code EffectDispatch.spawnEssentiaStream}
 * 在服务端调用一次，客户端就有那条带色的流。这里只补两个几何点，不引任何渲染代码。
 */
public final class EssentiaDeliveryFx {

    /** 与 {@code EssentiaSources} 同款：0 是源质流的类型标记。 */
    private static final int STREAM_TYPE_TAG = 0;

    /**
     * 一单位源质横跨多长。
     *
     * <p>无线链路最远 32 格，整段画出来就是一条穿墙的直线，和源质注入装置那种近距离短流也不像；
     * 超过这个距离只画靠近输入端的一段，方向仍指进输入端。</p>
     */
    private static final double MAX_SEGMENT = 4.0;

    private EssentiaDeliveryFx() {}

    /** 供给端交给紧挨着的那一格：从 {@code from} 的方块中心射向 {@code side} 那一格的方块中心。 */
    public static void spawn(BlockEntity from, @Nullable Direction side, Holder<IAspect> aspect) {
        if (from == null || side == null || aspect == null) {
            return;
        }
        if (!(from.getLevel() instanceof ServerLevel server)) {
            return;
        }
        BlockPos origin = from.getBlockPos();
        Vec3 start = Vec3.atCenterOf(origin);
        Vec3 end = Vec3.atCenterOf(origin.relative(side));
        EffectDispatch.spawnEssentiaStream(server, start, end, aspect.value().color(), STREAM_TYPE_TAG);
    }

    /**
     * 供给端交给输入端：从 {@code supply} 的方块中心射向 {@code input} 的方块中心。
     *
     * <p>两端分属不同区块也照画，但超过 {@link #MAX_SEGMENT} 时只保留靠近输入端的一段。</p>
     */
    public static void spawnSupplyToInput(BlockEntity supply, BlockEntity input, Holder<IAspect> aspect) {
        if (supply == null || input == null || aspect == null) {
            return;
        }
        if (!(input.getLevel() instanceof ServerLevel server) || supply.getLevel() != server) {
            return;
        }
        Vec3 start = Vec3.atCenterOf(supply.getBlockPos());
        Vec3 end = Vec3.atCenterOf(input.getBlockPos());
        Vec3 span = start.subtract(end);
        double length = span.length();
        if (length < 1.0E-4) {
            return;
        }
        if (length > MAX_SEGMENT) {
            start = end.add(span.scale(MAX_SEGMENT / length));
        }
        EffectDispatch.spawnEssentiaStream(server, start, end, aspect.value().color(), STREAM_TYPE_TAG);
    }
}
