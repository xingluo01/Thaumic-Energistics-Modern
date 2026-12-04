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

    private EssentiaDeliveryFx() {}

    /** 从 {@code from} 的方块中心射向 {@code side} 那一格的方块中心。 */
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
}
