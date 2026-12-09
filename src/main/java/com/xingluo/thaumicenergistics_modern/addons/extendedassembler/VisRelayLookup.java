package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.networking.IGrid;
import appeng.me.service.P2PService;
import com.beiwu.thaumicenergistics_ce.item.ItemVisConnectionCard;
import com.beiwu.thaumicenergistics_ce.part.PartVisInterface;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 从魔力访问卡上找回 Vis 中继接口。
 *
 * <p>卡记的是频率，不是方块坐标：找接口时按 AE2 的 P2P 口径，在该网络里查同频率的输出端。
 * 查的是 {@code P2PService} 这张按网络分开的登记表——{@code P2PTunnelPart#getOutputs()} 读的
 * 就是它，所以「输入与输出必须同网络」这条由 P2P 自己保证，另一张网络上的同频率中继不会被
 * 借过来。绑过的卡因此不认方块：中继拆掉重放、挪了位置都还接得上，改了频率则跟到新频率去。</p>
 *
 * <p>本次更新前绑定的卡没有频率键，退回上游按坐标解析，行为与改动前一致。</p>
 */
public final class VisRelayLookup {

    /** 绑定瞬间写入卡上的频率键；注入层（{@code ItemVisConnectionCardMixin}）与这里共用同一个名字。 */
    public static final String FREQUENCY_KEY = "VisRelayFrequency";

    /** 上游的绑定坐标键，只用来判断「卡绑过没有」，以及旧卡的回退解析。 */
    private static final String POSITION_KEY = "VisRelayPosition";

    private VisRelayLookup() {
    }

    /**
     * 找回可用的输出端接口。
     *
     * @param grid  读卡这一侧所在的网络；频率只在这张网里找，跨网的同频率中继不算
     * @param level 仅旧卡回退按坐标解析时用到
     * @return 同频率、在本网络、且在线的输出端；没有则 {@code null}
     */
    static @Nullable PartVisInterface resolve(IGrid grid, ServerLevel level, ItemStack card) {
        CompoundTag tag = tagOf(card);
        if (tag == null || !tag.contains(POSITION_KEY)) {
            return null;
        }
        if (!tag.contains(FREQUENCY_KEY)) {
            return ItemVisConnectionCard.resolve(level, card);
        }
        short frequency = tag.getShort(FREQUENCY_KEY);
        return P2PService.get(grid)
                .getOutputs(frequency, PartVisInterface.class)
                .filter(PartVisInterface::isActive)
                .findFirst()
                .orElse(null);
    }

    private static @Nullable CompoundTag tagOf(ItemStack card) {
        var data = card.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag();
    }
}
