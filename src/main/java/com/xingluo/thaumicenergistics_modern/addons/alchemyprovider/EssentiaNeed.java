package com.xingluo.thaumicenergistics_modern.addons.alchemyprovider;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaPull;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaConduit;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaTransport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * 炼金供应器那套「按需取料」的判据：邻居此刻还要多少。
 *
 * <p>TECE 原来的取料只问「要什么要素」，一次固定取 16；交付端按剩余需求收货
 * （炼金塔 {@code insert} 只收还差的那部分）。差额滞留在不落盘的缓冲里，区块一卸载就消失，
 * 同时还被 {@code AlchemyProviderStorage} 报成网络存量——合成于是反复缺料，看起来像多耗了一份。
 * 这里把取料量压到真实差额上，滞留从源头就不存在。</p>
 *
 * <p>差额走 {@code IEssentiaConduit.roomFor}：炼金塔把它实现成「需求 − 已收」。
 * 只认旧的抽吸接口、拿不到差额的机器退回一次一个单位：宁可按 tick 慢慢送，也不预取一批等着挥发。</p>
 */
public final class EssentiaNeed {

    private EssentiaNeed() {}

    /** 六个面里对 {@code aspect} 的最大剩余需求；没有机器在要时为 0。 */
    public static int wantedAround(BlockEntity host, Holder<IAspect> aspect) {
        int need = 0;
        for (Direction side : Direction.values()) {
            need = Math.max(need, wantedAt(host, side, aspect));
        }
        return need;
    }

    /** 同一件事，但只问一个方向：给交付动画定位用。 */
    public static @Nullable Direction wantedSide(BlockEntity host, Holder<IAspect> aspect) {
        Direction best = null;
        int bestNeed = 0;
        for (Direction side : Direction.values()) {
            int need = wantedAt(host, side, aspect);
            if (need > bestNeed) {
                best = side;
                bestNeed = need;
            }
        }
        return best;
    }

    private static int wantedAt(BlockEntity host, Direction side, Holder<IAspect> aspect) {
        if (aspect == null || !(host.getLevel() instanceof ServerLevel server)) {
            return 0;
        }
        Direction face = side.getOpposite();
        BlockPos target = host.getBlockPos().relative(side);
        if (!server.hasChunkAt(target)) {
            return 0;
        }
        IEssentiaConduit conduit = server.getCapability(EssentiaCapabilities.CONDUIT, target, face);
        if (conduit != null) {
            EssentiaPull pull = conduit.pull(face);
            if (pull == null || !pull.isActive() || !pull.accepts(aspect)) {
                return 0;
            }
            int room = conduit.roomFor(aspect, face);
            // 没实现容量上限的设备报 MAX_VALUE，那种答复当不了差额，退回一次一个。
            return room >= Integer.MAX_VALUE ? 1 : Math.max(room, 0);
        }
        IEssentiaTransport transport = server.getCapability(EssentiaCapabilities.TRANSPORT, target, face);
        if (transport == null || !transport.isConnectable(face)) {
            return 0;
        }
        Holder<IAspect> wanted = transport.getSuctionType(face);
        return wanted != null && wanted.equals(aspect) && transport.getSuctionAmount(face) > 0 ? 1 : 0;
    }
}
