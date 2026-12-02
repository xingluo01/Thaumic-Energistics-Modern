package com.xingluo.thaumicenergistics_modern.addons.infusion;

import com.leclowndu93150.thaumaturge.registry.TTBlockEntities;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * 注魔自动化的桥接层。
 *
 * <p>神秘使的注魔基座只有一个 {@code ItemStack} 字段，不实现 {@code Container}，也不注册任何
 * 物品能力，AE2 的存储总线、导出总线、接口都看不见它。这里补一个单槽物品视图，让 ME 网络
 * 能读写基座那一格；基座本体、注魔祭坛的扫描逻辑（按 {@code BlockEntityPedestal} 实例判定）、
 * 既有存档与渲染都不需要改动。</p>
 */
public final class InfusionAddon {

    private InfusionAddon() {}

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(InfusionAddon::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        try {
            event.registerBlockEntity(
                    Capabilities.ItemHandler.BLOCK,
                    TTBlockEntities.PEDESTAL.get(),
                    (pedestal, side) -> new PedestalItemHandler(pedestal));
        } catch (RuntimeException e) {
            // 上游将来若自己给基座注册了物品能力，重复注册会抛异常；让路，不阻断加载。
            ThaumicEnergisticsModern.LOGGER.warn("注魔基座已有物品能力注册，跳过本模组的补充：{}", e.getMessage());
        }
    }
}
