package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import com.beiwu.thaumicenergistics_ce.config.ThEConfig;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * 把上游的 {@code terminals.arcaneEssentiaAccess} 固定在开启状态。
 *
 * <p>本包的口径：所有终端恒可用源质交互，既不需要玩家改配置，也不需要在升级槽里插源质访问卡。
 * 交互本身由各菜单的 {@code essentiaAccessGranted} 决定——源质终端基类本就恒 {@code true}，
 * 奥术合成终端那一处由 {@code MenuArcaneCraftingTerminalMixin} 恒 {@code true}，
 * 所以真正跑逻辑时并不读这个配置。</p>
 *
 * <p>仍要把配置置回 {@code true}，是因为上游还有几处只读这个值做界面判定：升级槽校验与
 * 隐藏（{@code isValidForSlot} / {@code updateUpgradeSlotVisibility}）、源质访问卡的灰字
 * 提示（{@code AccessCardTooltip} 与 {@code UpgradesPanel} 的注记），以及样板供应器是否收卡。
 * 这些点的实现分散在别的模组的 mixin 里，从下游逐个放行既容易漏又会被上游改签名带崩，
 * 统一在配置值上收口最稳。上游配置是 {@code SERVER} 类型，服务端改完会同步给客户端。</p>
 *
 * <p>触发点有两处：世界启动前一次（配置此刻已读入，客户端随后收到同步值），
 * 以及每个奥术终端菜单构造时再兜一次（应对游戏内改配置后重载）。不用
 * {@code FMLCommonSetupEvent}：它早于配置读入，取值会抛
 * {@code Cannot get config value before config is loaded}；也不用 {@code ModConfigEvent}：
 * 它发在 TECE 自己的模组总线上，本包收不到。</p>
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID)
public final class ArcaneEssentiaAccessConfig {

    private ArcaneEssentiaAccessConfig() {}

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        apply();
    }

    /**
     * 幂等：配置未加载或字段不存在时直接返回。
     * 字段不存在意味着上游线已经删掉这个开关，源质访问本就恒开，无需处理。
     */
    public static void apply() {
        if (!ThEConfig.SPEC.isLoaded()) {
            return;
        }
        try {
            ThEConfig.ARCANE_ESSENTIA_ACCESS.set(Boolean.TRUE);
        } catch (NoSuchFieldError e) {
            // 上游删掉了开关：本就是恒开布局。
        }
    }
}
