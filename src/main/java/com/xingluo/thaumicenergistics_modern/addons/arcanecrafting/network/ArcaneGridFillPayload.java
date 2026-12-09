package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.network;

import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneGridFiller;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 把 JEI 里看到的九宫格逐格交给服务端写进奥术合成终端。
 *
 * <p>为什么不复用 AE2 的 {@code FillCraftingGridFromRecipePacket}：那个包在服务端把模板重新包成
 * {@code Ingredient.of(模板)}，而 {@code Ingredient.ItemValue} 的匹配只看物品、丢组件
 * （{@code Ingredient.test} 走的是 {@code itemstack.is(item)}）。于是元始魔力这种「六格同物品、
 * 靠 {@code thaumaturge:crystal_aspect} 区分」的配方，六格全被解析成网络里存量最多的那一种水晶。
 * 这里改成直接写客户端看到的栈，组件原样保留。</p>
 *
 * <p>每格带的是<b>候选表</b>而不是单个栈：配方用标签（如 {@code #vis_crystals}）时，标签里哪种
 * 水晶都合规，由服务端按实际存量挑一种能拿到的；标签外的固定格候选只有一个，组件因此被钉死。</p>
 *
 * <p>{@code craftMissing} 是 Ctrl 的语义：填完仍空着的格子照 AE2 同名包的做法向合成服务下单，
 * 而不是只标红让玩家自己再点一次。</p>
 */
public record ArcaneGridFillPayload(int containerId, List<List<ItemStack>> cells, boolean craftMissing)
        implements CustomPacketPayload {

    public static final Type<ArcaneGridFillPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "arcane_grid_fill"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcaneGridFillPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ArcaneGridFillPayload::containerId,
                    ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()),
                    ArcaneGridFillPayload::cells,
                    ByteBufCodecs.BOOL, ArcaneGridFillPayload::craftMissing,
                    ArcaneGridFillPayload::new);

    @Override
    public Type<ArcaneGridFillPayload> type() {
        return TYPE;
    }

    public void handle(Player player) {
        if (player.containerMenu instanceof MenuArcaneCraftingTerminal menu && menu.containerId == containerId) {
            ArcaneGridFiller.fill(menu, player, cells, craftMissing);
        }
    }
}
