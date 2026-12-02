package com.xingluo.thaumicenergistics_modern.addons.visstorage;

import appeng.api.integrations.igtooltip.PartTooltips;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.VisReceiverPart;
import net.minecraft.network.chat.Component;

/**
 * 灵气接收器的 Jade/TOP 读数。
 *
 * <p>接收器本身没有 GUI，抽取速率是它唯一的「工作证据」。这里把两件事报到 tooltip：
 * 相邻的魔力中继器有没有接进它自己的网络，以及最近一次实际抽进了多少 centivis。</p>
 *
 * <p>数据由服务端塞进 serverData，客户端只负责排版，不读方块实体——接收器状态本来就没同步
 * 到客户端。</p>
 */
public final class VisReceiverTooltips {

    private static final String TAG_LINKED = "modern_relay_linked";

    private static final String TAG_RATE = "modern_vis_rate";

    private VisReceiverTooltips() {}

    /** 在 mod 构造期调用：provider 只是数据与文本，不引用客户端类，两端都能注册。 */
    public static void register() {
        PartTooltips.addServerData(VisReceiverPart.class, (player, part, data) -> {
            data.putBoolean(TAG_LINKED, part.relayLinked());
            data.putInt(TAG_RATE, part.lastRateCentivis());
        });
        PartTooltips.addBody(VisReceiverPart.class, (part, context, tooltip) -> {
            var data = context.serverData();
            if (data.getBoolean(TAG_LINKED)) {
                tooltip.addLine(Component.translatable(
                        "gui.thaumicenergistics_modern.vis_receiver.linked"));
                tooltip.addLine(Component.translatable(
                        "gui.thaumicenergistics_modern.vis_receiver.rate",
                        visPerSecond(data.getInt(TAG_RATE))));
            } else {
                tooltip.addLine(Component.translatable(
                        "gui.thaumicenergistics_modern.vis_receiver.not_linked"));
            }
        });
    }

    /** centivis/tick 折算成 Vis/s：100 centivis = 1 Vis，20 tick = 1 秒。不足 1 Vis/s 时保留一位小数。 */
    private static Component visPerSecond(int centivisPerTick) {
        int centivis = Math.max(0, centivisPerTick);
        if (centivis % 100 == 0) {
            return Component.literal(Long.toString(centivis * 20L / 100L));
        }
        return Component.literal(String.format(java.util.Locale.ROOT, "%.1f", centivis * 20.0 / 100.0));
    }
}
