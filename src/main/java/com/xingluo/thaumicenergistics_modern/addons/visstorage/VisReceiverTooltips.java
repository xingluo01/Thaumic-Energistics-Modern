package com.xingluo.thaumicenergistics_modern.addons.visstorage;

import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKeyType;
import appeng.api.integrations.igtooltip.PartTooltips;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.VisReceiverPart;
import net.minecraft.network.chat.Component;

/**
 * 灵气接收器的 Jade/TOP 读数。
 *
 * <p>接收器本身没有 GUI，取用量是它唯一的「工作证据」。这里把两件事报到 tooltip：
 * 相邻的魔力中继器有没有接进它自己的网络，以及最近一个周期实际抽进了多少 centivis。
 * 周期是 600 tick，与节点自身的补充节奏一致。</p>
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
                        visPerCycle(data.getInt(TAG_RATE))));
            } else {
                tooltip.addLine(Component.translatable(
                        "gui.thaumicenergistics_modern.vis_receiver.not_linked"));
            }
        });
    }

    /** 周期是 600 tick（30 秒），所以直接把 centivis 折成这一周期入网的 Vis。 */

    private static Component visPerCycle(int centivisPerCycle) {
        int centivis = Math.max(0, centivisPerCycle);
        if (centivis % VisKeyType.STORAGE_UNITS_PER_VIS == 0) {
            return Component.literal(Integer.toString(centivis / VisKeyType.STORAGE_UNITS_PER_VIS));
        }
        return Component.literal(String.format(java.util.Locale.ROOT, "%.2f", centivis / (double) VisKeyType.STORAGE_UNITS_PER_VIS));
    }
}
