package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.network;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;

/**
 * 把 JEI 里看到的九格候选表填进编码终端的网格。
 * 只填模板，不搬运物品：编码网格存的是"要编什么"，不是真实库存；
 * 服务端收到的内容只用于解析奥术配方，不参与扣费。
 *
 * <p>每格带的是<b>候选表</b>而不是单个栈，与其他转移路径同一口径（见
 * {@code JeiTransferCells}）：服务端取第一个非空候选落格，玩家在 JEI 里换过的变体因此能被采纳。</p>
 */
public record ArcaneEncodingFillPayload(int containerId, List<List<ItemStack>> cells) implements CustomPacketPayload {

    public static final Type<ArcaneEncodingFillPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "arcane_encoding_fill"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcaneEncodingFillPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ArcaneEncodingFillPayload::containerId,
                    ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()),
                    ArcaneEncodingFillPayload::cells,
                    ArcaneEncodingFillPayload::new);

    @Override
    public Type<ArcaneEncodingFillPayload> type() {
        return TYPE;
    }

    public void handle(Player player) {
        if (player.containerMenu instanceof MenuArcaneEncodingTerminal menu
                && menu.containerId == containerId) {
            menu.applyEncodedGrid(cells);
        }
    }
}
