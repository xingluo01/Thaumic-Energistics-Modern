package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import com.beiwu.thaumicenergistics_ce.config.ThEConfig;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * 奥术合成终端源质访问开关的兼容入口。
 *
 * <p>TECE 2.7.6.1 时 {@code arcaneEssentiaAccess} 默认 <b>false</b>，关着会拒收访问卡、
 * 从「可用升级」列表里删掉它、关掉一个升级槽、并且插了卡也不给源质功能。本仓当时在
 * 配置装载后强制置 true，与 {@code 1.21.1_dev} 对齐。</p>
 *
 * <p>TECE 2.7.6.3 起该默认值已改为开启，关闭时上游自己会给出提示；{@code 1.21.1_dev}
 * 则直接删掉了开关。两种情况都不需要本仓再覆写，这里只保留一次读取来兼容两种字段布局，
 * 不再改值——玩家主动关闭的设置应当生效。</p>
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
        // TECE 2.7.6.3 起 arcaneEssentiaAccess 默认开启，关闭时上游自己会在提示里说明原因。
        // 本仓不再强制覆写：否则玩家主动关掉的设置会在每次配置加载时被重新打开。
        // 1.21.1_dev 已删除该开关（源质访问恒开），这里同样不需要动作。
        try {
            ThEConfig.ARCANE_ESSENTIA_ACCESS.get();
        } catch (NoSuchFieldError e) {
            // 1.21.1_dev：字段已删除，源质访问恒开。
        }
    }
}
