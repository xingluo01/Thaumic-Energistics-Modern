package com.xingluo.thaumicenergistics_modern.essentia.network;

import appeng.menu.me.common.MEStorageMenu;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.essentia.ModernEssentiaOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 「把这个要素从网络抽进我的容器」，任意 ME 终端通用，含 TECE 的源质终端家族。
 *
 * <p>与 TECE 的 {@code EssentiaFillPayload} 同一语义，只换接收方：那个包只认
 * {@code EssentiaTerminalReceiver}（源质终端家族）。家族界面已由本模组的手势层接管，
 * 上游私有分支被短路，所以家族菜单也走这里——落到 {@link ModernEssentiaOps}，
 * 任何 {@link MEStorageMenu} 都能执行。</p>
 *
 * <p>{@code where}：{@code -1} 光标、{@code -2} 主手。{@code aspectId} 以 id 上路，
 * 客户端拼错的键匹配不上服务端存储。</p>
 */
public record EssentiaFillRequest(int containerId, ResourceLocation aspectId, int where, boolean wholeStack)
        implements CustomPacketPayload {

    public static final Type<EssentiaFillRequest> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "essentia_fill_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EssentiaFillRequest> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    EssentiaFillRequest::containerId,
                    ResourceLocation.STREAM_CODEC,
                    EssentiaFillRequest::aspectId,
                    ByteBufCodecs.VAR_INT,
                    EssentiaFillRequest::where,
                    ByteBufCodecs.BOOL,
                    EssentiaFillRequest::wholeStack,
                    EssentiaFillRequest::new);

    @Override
    public Type<EssentiaFillRequest> type() {
        return TYPE;
    }

    public void handle(Player player) {
        if (player.containerMenu instanceof MEStorageMenu menu
                && menu.containerId == containerId) {
            ModernEssentiaOps.fill(menu, player, where, aspectId, wholeStack);
        }
    }
}
