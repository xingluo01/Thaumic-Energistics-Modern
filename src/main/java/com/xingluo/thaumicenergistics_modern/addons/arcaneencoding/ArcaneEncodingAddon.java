package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import appeng.api.features.GridLinkables;
import appeng.api.parts.PartModels;
import appeng.api.upgrades.Upgrades;
import appeng.items.parts.PartModelsHelper;
import appeng.items.tools.powered.WirelessTerminalItem;
import com.beiwu.thaumicenergistics_ce.item.QuantumTerminalSupport;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.integration.ae2wtlib.AE2WTIntegration;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.item.ItemArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingCore;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingStandard;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.network.ArcaneEncodingFillPayload;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.part.PartArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternDetails;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * ME 奥术编码终端附加模块的统一入口。
 *
 * <p>注册全部使用本模组自己的命名空间 {@code thaumicenergistics_modern}。
 * 知识核心、源质访问卡、量子桥支持等已由 TECE 2.7.6 提供的对象直接引用其公开类，
 * 不复制实现；编码终端本身在该发布版中不存在，故在本模块内给出完整实现。
 */
public final class ArcaneEncodingAddon {

    /** 由 {@link #register(IEventBus)} 保存，供无参的 {@link #registerClient()} 取用。 */
    private static IEventBus modBus;

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(ThaumicEnergisticsModern.MOD_ID);

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ThaumicEnergisticsModern.MOD_ID);

    /** 线缆上的编码终端物品；AE2 的部件物品就是这个 Item。 */
    public static final DeferredItem<ItemArcaneEncodingTerminal> ITEM =
            ITEMS.registerItem("arcane_encoding_terminal", ItemArcaneEncodingTerminal::new, new net.minecraft.world.item.Item.Properties());

    /** 与 {@link #ITEM} 是同一个注册项，名字强调它作为 AE2 部件物品的用途。 */
    public static final DeferredItem<ItemArcaneEncodingTerminal> PART_ITEM = ITEM;

    /**
     * 本模组的奥术合成样板。
     *
     * <p>不再复用 TECE 的奥术样板类型：编码数据里每一格都是一份稀疏 {@link appeng.api.stacks.GenericStack}
     * （物品/流体/源质一等公民），解码、tooltip、输入候选全部由
     * {@link ModernArcanePatternDetails} 自己给出，不再依赖 {@code getInputs()} 上的 mixin。
     * 走 AE2 的 {@code encodedPatternItemBuilder}：注册这个物品即等于注册了解码器，
     * {@code PatternDetailsHelper.decodePattern} 直接能认。</p>
     */
    public static final DeferredItem<Item> ARCANE_CRAFTING_PATTERN = ITEMS.register(
            "arcane_crafting_pattern",
            () -> appeng.api.crafting.PatternDetailsHelper
                    .<ModernArcanePatternDetails>encodedPatternItemBuilder(ModernArcanePatternDetails::decode)
                    .build());

    /**
     * 无线编码终端就是 AE2WTLib 的通用终端（{@code ItemWT}）子类，不再自带独立实现。
     * 声明成 {@code DeferredItem<Item>} 是为了不在本类的常量池里写死依赖类型。
     */
    public static final DeferredItem<Item> WIRELESS_ITEM = ITEMS.registerItem(
            "wireless_arcane_encoding_terminal",
            properties -> AE2WTIntegration.createEncodingTerminal(),
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    /**
     * 知识核心形态（面板版）的菜单类型。
     *
     * <p>两种形态是两个菜单类型而不是一个菜单的两个状态：样式文档因此可以各写各的槽位，
     * 切换形态就是换容器（同 AE2WTLib 通用终端换终端），客户端不需要热换文档、也不会闪帧。</p>
     */
    public static final DeferredHolder<MenuType<?>, MenuType<MenuArcaneEncodingCore>> MENU_TYPE =
            MENUS.register("arcane_encoding_terminal", () -> appeng.menu.implementations.MenuTypeBuilder
                    .<MenuArcaneEncodingCore, appeng.api.storage.ITerminalHost>create(
                            MenuArcaneEncodingCore::new, appeng.api.storage.ITerminalHost.class)
                    .withMenuTitle(host -> net.minecraft.network.chat.Component.translatable(
                            "gui.thaumicenergistics_modern.ArcaneEncodingTerminal"))
                    .buildUnregistered(ThaumicEnergisticsModern.id("arcane_encoding_terminal")));

    /** 标准形态（面板版）的菜单类型。 */
    public static final DeferredHolder<MenuType<?>, MenuType<MenuArcaneEncodingStandard>> STANDARD_MENU =
            MENUS.register("arcane_encoding_terminal_standard", () -> appeng.menu.implementations.MenuTypeBuilder
                    .<MenuArcaneEncodingStandard, appeng.api.storage.ITerminalHost>create(
                            MenuArcaneEncodingStandard::new, appeng.api.storage.ITerminalHost.class)
                    .withMenuTitle(host -> net.minecraft.network.chat.Component.translatable(
                            "gui.thaumicenergistics_modern.ArcaneEncodingTerminal"))
                    .buildUnregistered(ThaumicEnergisticsModern.id("arcane_encoding_terminal_standard")));

    /**
     * 无线终端的菜单类型先建成普通实例：AE2WTLib 在 ITEM 的注册事件里就要用到它，
     * 那一刻 MENU 注册表还没轮到，取 DeferredHolder 会拿到未绑定的值。
     */
    public static final MenuType<MenuArcaneEncodingCore> WIRELESS_MENU_TYPE =
            appeng.menu.implementations.MenuTypeBuilder
                    .<MenuArcaneEncodingCore, appeng.api.implementations.menuobjects.IPortableTerminal>create(
                            MenuArcaneEncodingCore::new,
                            appeng.api.implementations.menuobjects.IPortableTerminal.class)
                    .withMenuTitle(host -> net.minecraft.network.chat.Component.translatable(
                            "gui.thaumicenergistics_modern.wireless_arcane_encoding_terminal"))
                    .buildUnregistered(ThaumicEnergisticsModern.id("wireless_arcane_encoding_terminal"));

    /** 无线终端标准形态，同样要提前建成普通实例。 */
    public static final MenuType<MenuArcaneEncodingStandard> WIRELESS_STANDARD_MENU_TYPE =
            appeng.menu.implementations.MenuTypeBuilder
                    .<MenuArcaneEncodingStandard, appeng.api.implementations.menuobjects.IPortableTerminal>create(
                            MenuArcaneEncodingStandard::new,
                            appeng.api.implementations.menuobjects.IPortableTerminal.class)
                    .withMenuTitle(host -> net.minecraft.network.chat.Component.translatable(
                            "gui.thaumicenergistics_modern.wireless_arcane_encoding_terminal"))
                    .buildUnregistered(ThaumicEnergisticsModern.id("wireless_arcane_encoding_terminal_standard"));

    public static final DeferredHolder<MenuType<?>, MenuType<MenuArcaneEncodingCore>> WIRELESS_MENU =
            MENUS.register("wireless_arcane_encoding_terminal", () -> WIRELESS_MENU_TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<MenuArcaneEncodingStandard>> WIRELESS_STANDARD_MENU =
            MENUS.register("wireless_arcane_encoding_terminal_standard", () -> WIRELESS_STANDARD_MENU_TYPE);

    /**
     * 按「是不是无线 + 要哪种形态」取菜单类型。宿主（部件 / 物品）打开自己的界面时用它，
     * {@code switchForm()} 换形态重开时也用它——形态与类型的对应只写在这一处。
     */
    public static MenuType<?> menuTypeFor(boolean wireless, ArcaneEncodingMode mode) {
        boolean standard = mode == ArcaneEncodingMode.STANDARD;
        if (wireless) {
            return standard ? WIRELESS_STANDARD_MENU.get() : WIRELESS_MENU.get();
        }
        return standard ? STANDARD_MENU.get() : MENU_TYPE.get();
    }

    private static final String PAYLOAD_VERSION = "1";

    private ArcaneEncodingAddon() {}

    /**
     * 集中注册 DeferredRegister、网络协议、part 模型、升级与 tab 追加。
     * 调用方只需在 {@code @Mod} 构造器里传 mod 事件总线。
     */
    public static void register(IEventBus bus) {
        modBus = bus;
        ITEMS.register(bus);
        ArcaneEncodingDataComponents.REGISTRY.register(bus);
        MENUS.register(bus);
        bus.addListener(ArcaneEncodingAddon::onRegisterPayloads);
        bus.addListener(ArcaneEncodingAddon::onCommonSetup);
        bus.addListener(ArcaneEncodingAddon::onBuildTabContents);
        ArcaneEncodingData.register(bus);
        registerPartModels();
        // AddTerminalEvent 是一次性回调列表，必须在 ITEM 的注册事件之前挂上；
        // 门面自身不携带可选依赖类型，缺 ae2wtlib 时调用是安全的空操作。
        AE2WTIntegration.registerTerminals();
    }

    /**
     * 客户端装配入口。只做端判断并显式装载 client 源集的桥接类：
     * main 源集不能编译期引用任何 screen 或客户端事件类型。
     * 桥接类自带 {@code @EventBusSubscriber}，屏幕注册不依赖本方法的调用时机。
     */
    public static void registerClient() {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        try {
            Class.forName(
                    "com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.ArcaneEncodingScreens");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Failed to initialize arcane encoding screens", e);
        }
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PAYLOAD_VERSION);
        registrar.playToServer(ArcaneEncodingFillPayload.TYPE, ArcaneEncodingFillPayload.CODEC,
                (payload, context) -> payload.handle(context.player()));
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            GridLinkables.register(WIRELESS_ITEM.get(), WirelessTerminalItem.LINKABLE_HANDLER);
            // 源质交互恆开：终端不再把源质访问卡当作前置，升级槽里也就不登记这张卡。
            var quantumCard = QuantumTerminalSupport.card();
            if (quantumCard != null && quantumCard != net.minecraft.world.item.Items.AIR) {
                Upgrades.add(quantumCard, WIRELESS_ITEM.get(), 1);
            }
            AE2WTIntegration.registerUniversalTerminalUpgrades();
        });
    }

    /**
     * 把本模块的两个终端追加进 TECE 与 AE2 的创造模式标签页。
     * 本模块自己的标签页在 ModernCreativeTab 中声明，不在事件里重复 accept。
     */
    private static void onBuildTabContents(BuildCreativeModeTabContentsEvent event) {
        var key = event.getTabKey();
        if (key.equals(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                "thaumicenergistics_ce", "main"))
                || key.equals(appeng.core.AppEng.makeId("main"))) {
            event.accept(ITEM.get());
            event.accept(WIRELESS_ITEM.get());
        }
    }

    /**
     * AE2 的部件模型由 {@code PartModelsHelper} 递归收集：
     * 除自己的三层正面外还包括父类的 display_base / display_status_*。
     */
    private static void registerPartModels() {
        List<net.minecraft.resources.ResourceLocation> models =
                new ArrayList<>(PartModelsHelper.createModels(PartArcaneEncodingTerminal.class));
        PartModels.registerModels(models);
    }
}
