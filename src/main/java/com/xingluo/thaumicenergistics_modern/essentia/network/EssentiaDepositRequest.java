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
 * 「把这个源质容器倒进网络」，任意 ME 终端通用。
 *
 * <p>只指名槽位，由接收方菜单重新读取容器，载荷不带物品堆——服务端说的才算。
 * {@code where}：{@code -1} 光标、{@code -2} 主手、{@code >= 0} 菜单槽位下标。</p>
 */
public record EssentiaDepositRequest(int containerId, int where) implements CustomPacketPayload {

    public static final Type<EssentiaDepositRequest> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "essentia_deposit_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EssentiaDepositRequest> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    EssentiaDepositRequest::containerId,
                    ByteBufCodecs.VAR_INT,
                    EssentiaDepositRequest::where,
                    EssentiaDepositRequest::new);

    @Override
    public Type<EssentiaDepositRequest> type() {
        return TYPE;
    }

    public void handle(Player player) {
        if (player.containerMenu instanceof MEStorageMenu menu
                && menu.containerId == containerId
                && !(menu instanceof EssentiaTerminalReceiver)) {
            ModernEssentiaOps.deposit(menu, player, where);
        }
    }
}
