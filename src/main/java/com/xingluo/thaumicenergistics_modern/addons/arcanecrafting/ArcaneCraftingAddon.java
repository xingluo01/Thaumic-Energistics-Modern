package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import appeng.core.AppEng;
import appeng.parts.PartModel;
import com.beiwu.thaumicenergistics_ce.part.PartArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.PartArcaneCraftingTerminalModelAccessor;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.network.ArcaneGridFillPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** 奥术合成终端增强入口。行为通过附加 mixin 挂接 TECE 2.7.6+，本类只负责注册自有组件。 */
public final class ArcaneCraftingAddon {

    /** 与本模组其它网络包共用一条通道，版本号取同一个值。 */
    private static final String PAYLOAD_VERSION = "1";

    private ArcaneCraftingAddon() {}

    /** 在 @Mod 构造器中调用；注册持久化所需的数据组件与网络包。 */
    public static void register(IEventBus bus) {
        ModernAddonComponents.register(bus);
        bus.addListener(ArcaneCraftingAddon::onRegisterPayloads);
    }

    /**
     * 九宫格填充走自有包，绕开 AE2 的二次解析（那一步按物品、不按组件解析模板，
     * 会把六种水晶抹平成同一种）。包只由 JEI 转移与 Ctrl 放行两处发出。
     */
    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(PAYLOAD_VERSION)
                .playToServer(ArcaneGridFillPayload.TYPE, ArcaneGridFillPayload.CODEC,
                        (payload, context) -> payload.handle(context.player()));
    }

    /**
     * 客户端入口。客户端行为（关窗清网格）随 mixin 配置加载，
     * 这里另外把联网状态的部件模型改绑到独立的 has_channel 模型。
     */
    public static void registerClient() {
        // 上游用 MODEL_ON 兼任 has_channel，覆盖进 jar 的
        // models/parts/arcane_crafting_terminal_has_channel.json 不会生效，这里改绑。
        // 只在客户端需要：服务端不渲染部件模型。
        PartArcaneCraftingTerminalModelAccessor.modern$setHasChannelModel(new PartModel(
                PartArcaneCraftingTerminal.MODEL_BASE,
                PartArcaneCraftingTerminal.MODEL_HAS_CHANNEL,
                // AE2 把该常量声明为 protected，只能在外部按同一路径重建。
                AppEng.makeId("part/display_status_has_channel")));
    }
}
