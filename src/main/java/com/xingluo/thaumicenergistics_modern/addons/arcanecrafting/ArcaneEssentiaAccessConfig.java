package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import com.beiwu.thaumicenergistics_ce.config.ThEConfig;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * 打开奥术合成终端的源质访问能力。
 *
 * <p>TECE 2.7.6.1 用配置项 {@code arcaneEssentiaAccess}（默认 <b>false</b>）控制这件事，
 * 关着的时候会同时发生四件事：升级槽的 {@code isValidForSlot} 拒收访问卡、
 * 「可用升级」列表把这张卡删掉、关掉一个升级槽、以及即使插了卡也不给源质功能。
 * 表现就是「卡放不进去 / 列表里没有 / 放进去了也没用」。</p>
 *
 * <p>TECE 的 {@code 1.21.1_dev} 分支已经把这套开关删掉，源质访问恒开。
 * 本仓只依赖发布版，因此在配置<b>装载完成</b>后把该项置为 true，与 dev 行为对齐。</p>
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
        if (!ThEConfig.ARCANE_ESSENTIA_ACCESS.get()) {
            ThEConfig.ARCANE_ESSENTIA_ACCESS.set(true);
            ThaumicEnergisticsModern.LOGGER.info(
                    "arcaneEssentiaAccess was disabled; enabled it to match TECE 1.21.1_dev behaviour");
        }
    }
}
