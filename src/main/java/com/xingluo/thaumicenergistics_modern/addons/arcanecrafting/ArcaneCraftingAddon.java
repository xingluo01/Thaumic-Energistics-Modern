package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import appeng.core.AppEng;
import appeng.parts.PartModel;
import com.beiwu.thaumicenergistics_ce.part.PartArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.PartArcaneCraftingTerminalModelAccessor;
import net.neoforged.bus.api.IEventBus;

/** 奥术合成终端增强入口。行为通过附加 mixin 挂接 TECE 2.7.6+，本类只负责注册自有组件。 */
public final class ArcaneCraftingAddon {

    private ArcaneCraftingAddon() {}

    /** 在 @Mod 构造器中调用；注册持久化所需的数据组件与升级卡。 */
    public static void register(IEventBus bus) {
        ModernAddonComponents.register(bus);
        bus.addListener(ArcaneCraftingAddon::onCommonSetup);
    }

    /**
     * 把源质访问卡登记到合成终端（部件版与无线版）。
     *
     * <p>上游 2.7.6.1 的 {@code ThaumicEnergisticsCE} 里已经登记过部件版，这里再写一遍是幂等的
     * （AE2 的升级表按「机器 + 卡」覆盖）。无线版依赖 AE2WTLib 的通用终端，需要单独补。</p>
     */
    private static void onCommonSetup(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var card = com.beiwu.thaumicenergistics_ce.registry.TECEItems.ESSENTIA_ACCESS_CARD.get();
            // 第 4 个参数是「卡 tooltip 里怎么称呼这台机器」的分组键。上游给部件版登记时没传，
            // 于是卡片的 tooltip 里看不到部件版终端，玩家会以为没登记。这里补上名称键。
            appeng.api.upgrades.Upgrades.add(
                    card,
                    com.beiwu.thaumicenergistics_ce.registry.TECEItems.ARCANE_CRAFTING_TERMINAL.get(),
                    1,
                    "item.thaumicenergistics_ce.arcane_crafting_terminal");
            appeng.api.upgrades.Upgrades.add(
                    card,
                    com.beiwu.thaumicenergistics_ce.registry.TECEItems.WIRELESS_ARCANE_CRAFTING_TERMINAL.get(),
                    1,
                    "item.thaumicenergistics_ce.wireless_arcane_crafting_terminal");
        });
    }

    /**
     * 客户端入口。客户端行为（关窗清网格）随 mixin 配置加载，
     * 这里另外把联网状态的部件模型改绑到独立的 has_channel 模型。
     */
    public static void registerClient() {
        // 2.7.6 用 MODEL_ON 兼任 has_channel，导致覆盖进 jar 的
        // models/parts/arcane_crafting_terminal_has_channel.json 永远是死资源。
        // 只在客户端需要：服务端根本不渲染部件模型。
        PartArcaneCraftingTerminalModelAccessor.modern$setHasChannelModel(new PartModel(
                PartArcaneCraftingTerminal.MODEL_BASE,
                PartArcaneCraftingTerminal.MODEL_HAS_CHANNEL,
                // AE2 把该常量声明为 protected，只能在外部按同一路径重建。
                AppEng.makeId("part/display_status_has_channel")));
    }
}
