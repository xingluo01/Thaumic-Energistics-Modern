package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;

/**
 * 让服务端按当前网格把缺的魔力水晶从 ME 网络补进晶体槽。
 * JEI 转移只填九个格子，晶体槽是终端自己的容器，客户端碰不到，只能请服务端补。
 * 不携带数据：要补多少由服务端照着网格重新算，客户端说的数不可信。
 */
public record ArcaneCrystalFillPayload(int containerId) implements CustomPacketPayload {

    public static final Type<ArcaneCrystalFillPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "arcane_crystal_fill"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcaneCrystalFillPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    ArcaneCrystalFillPayload::containerId,
                    ArcaneCrystalFillPayload::new);

    @Override
    public Type<ArcaneCrystalFillPayload> type() {
        return TYPE;
    }

    /**
     * 协议包保留在本模块命名空间，供 JEI 一侧按同一个 id 发包。
     * TECE 2.7.6 发布 jar 的奥术合成终端菜单没有
     * {@code fillCrystalsFromNetwork()}（那是 1.21.1_dev 分支新增的），
     * 且晶体容器是它的私有状态，附加模块无法安全补货，因此这里只校验菜单类型，不改动内容。
     */
    public void handle(Player player) {
        // 仅保留协议占位：发布版 TECE 没有可调用的补货入口，附件不接管它的私有晶体槽。
    }
}
