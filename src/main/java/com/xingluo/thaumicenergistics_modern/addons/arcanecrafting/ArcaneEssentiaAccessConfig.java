package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import com.beiwu.thaumicenergistics_ce.config.ThEConfig;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * 奥术合成终端源质访问恒开。
 *
 * <p>契约：本模组的两个奥术合成终端恒可使用源质访问卡，{@code arcaneEssentiaAccess}
 * 不再生效。配置每次加载（含游戏内改动）后都置回 true。</p>
 *
 * <p>只能改配置值，不能从下游放行：TECE 的 {@code PatternProviderCardSlotMixin} 在
 * {@code AppEngSlot.mayPlace} 的 HEAD 直接 cancel 返回 false，早于
 * {@code MenuArcaneCraftingTerminal.isValidForSlot}，下游补 true 不会被执行；
 * 另外 {@code essentiaAccessEnabled} 同步字段与两处 tooltip 也直读该配置。</p>
 *
 * <p>必须挂在 {@link ModConfigEvent} 上：{@code FMLCommonSetupEvent} 早于配置读入，
 * 那时取配置值会抛 {@code Cannot get config value before config is loaded}。</p>
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID)
public final class ArcaneEssentiaAccessConfig {

    private ArcaneEssentiaAccessConfig() {}

    @SubscribeEvent
    public static void onConfigLoad(ModConfigEvent event) {
        if (event.getConfig().getSpec() != ThEConfig.SPEC) {
            return;
        }
        try {
            apply();
        } catch (IllegalStateException e) {
            // 极早期加载时值还没就绪，留给下一次事件。
            ThaumicEnergisticsModern.LOGGER.debug("arcaneEssentiaAccess not ready yet: {}", e.getMessage());
        }
    }

    public static void apply() {
        if (!ThEConfig.SPEC.isLoaded()) {
            return;
        }
        try {
            ThEConfig.ARCANE_ESSENTIA_ACCESS.set(Boolean.TRUE);
        } catch (NoSuchFieldError e) {
            // 字段不存在：1.21.1_dev 布局，源质访问本就恒开。
        }
    }
}
