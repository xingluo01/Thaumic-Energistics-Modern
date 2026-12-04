package com.xingluo.thaumicenergistics_modern.essentia.network;

import appeng.menu.me.common.MEStorageMenu;
import com.beiwu.thaumicenergistics_ce.network.EssentiaTerminalReceiver;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.essentia.ModernEssentiaOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 「空手点这一行，给我一瓶装满的」，任意 ME 终端通用。
 *
 * <p>和 AE2 流体终端的桶同一条路：光标空着时先从网络抽一个空瓶，再灌满一整瓶。
 * 够不够一瓶、有没有空瓶都由服务端重新判，客户端只报要素 id。</p>
 */
public record EssentiaTakePhialRequest(int containerId, ResourceLocation aspectId)
        implements CustomPacketPayload {

    public static final Type<EssentiaTakePhialRequest> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(
                    ThaumicEnergisticsModern.MOD_ID, "essentia_take_phial_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EssentiaTakePhialRequest> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    EssentiaTakePhialRequest::containerId,
                    ResourceLocation.STREAM_CODEC,
                    EssentiaTakePhialRequest::aspectId,
                    EssentiaTakePhialRequest::new);

    @Override
    public Type<EssentiaTakePhialRequest> type() {
        return TYPE;
    }

    public void handle(Player player) {
        if (player.containerMenu instanceof MEStorageMenu menu
                && menu.containerId == containerId
                && !(menu instanceof EssentiaTerminalReceiver)) {
            ModernEssentiaOps.takePhial(menu, player, aspectId);
        }
    }
}
