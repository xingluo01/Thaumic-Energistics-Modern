package com.xingluo.thaumicenergistics_modern.addons.visstorage;

import appeng.api.parts.PartModels;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.items.parts.PartItem;
import appeng.items.storage.BasicStorageCell;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.implementations.StorageLevelEmitterMenu;
import appeng.parts.automation.StorageLevelEmitterPart;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.AbstractVisAuraPart;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.ExtendedVisCollectorPart;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.ExtendedVisEmitterPart;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.VisCollectorPart;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.VisEmitterPart;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.VisReceiverPart;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * 灵气存储的第一阶段内容：AE Key 类型、1k~256M 存储元件与组件。
 *
 * <p>元件用 AE2 的 {@link BasicStorageCell}：每字节 25 centivis，每种类型占 8 字节，
 * 只开放 1 种类型。组件暂时只是占位物品，配方与后续功能再补。</p>
 */
public final class VisStorageAddon {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThaumicEnergisticsModern.MOD_ID);

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ThaumicEnergisticsModern.MOD_ID);

    /** 10 个容量档位；bytes 是元件总字节数。 */
    public record Tier(String id, int bytes, double idleDrain, String textureTier) {}

    public static final List<Tier> TIERS = List.of(
            new Tier("1k", 1 * 1024, 0.5D, "1k"),
            new Tier("4k", 4 * 1024, 1.0D, "4k"),
            new Tier("16k", 16 * 1024, 1.5D, "16k"),
            new Tier("64k", 64 * 1024, 2.0D, "64k"),
            new Tier("256k", 256 * 1024, 2.5D, "256k"),
            new Tier("1m", 1 * 1024 * 1024, 3.0D, "256k"),
            new Tier("4m", 4 * 1024 * 1024, 3.5D, "256k"),
            new Tier("16m", 16 * 1024 * 1024, 4.0D, "256k"),
            new Tier("64m", 64 * 1024 * 1024, 4.5D, "256k"),
            new Tier("256m", 256 * 1024 * 1024, 5.0D, "256k"));

    public static final Map<String, DeferredItem<Item>> CELLS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<Item>> COMPONENTS = new LinkedHashMap<>();

    public static final DeferredItem<PartItem<VisEmitterPart>> VIS_EMITTER = ITEMS.registerItem(
            "vis_emitter",
            properties -> new PartItem<>(properties, VisEmitterPart.class, VisEmitterPart::new),
            new Item.Properties());
    public static final DeferredItem<PartItem<VisCollectorPart>> VIS_COLLECTOR = ITEMS.registerItem(
            "vis_collector",
            properties -> new PartItem<>(properties, VisCollectorPart.class, VisCollectorPart::new),
            new Item.Properties());
    public static final DeferredItem<PartItem<VisReceiverPart>> VIS_RECEIVER = ITEMS.registerItem(
            "vis_receiver",
            properties -> new PartItem<>(properties, VisReceiverPart.class, VisReceiverPart::new),
            new Item.Properties());

    /** 拓展版：阈值逻辑与普通版一致，只是每 5 tick 比对一次，充能/抽取速度为四倍。 */
    public static final DeferredItem<PartItem<ExtendedVisEmitterPart>> EXTENDED_VIS_EMITTER = ITEMS.registerItem(
            "extended_vis_emitter",
            properties -> new PartItem<>(properties, ExtendedVisEmitterPart.class, ExtendedVisEmitterPart::new),
            new Item.Properties());
    public static final DeferredItem<PartItem<ExtendedVisCollectorPart>> EXTENDED_VIS_COLLECTOR = ITEMS.registerItem(
            "extended_vis_collector",
            properties -> new PartItem<>(
                    properties, ExtendedVisCollectorPart.class, ExtendedVisCollectorPart::new),
            new Item.Properties());

    /**
     * 释放器与汲取器共用 AE2 标准发信器菜单；单独立一个菜单类型只为把它们绑到自己的界面文档上，
     * 从而不必改写 AE2 那份带红石/合成/模糊开关的界面实现。{@link VisAuraMenu} 另外把升级卡槽去掉。
     */
    public static final DeferredHolder<MenuType<?>, MenuType<StorageLevelEmitterMenu>> VIS_AURA_MENU =
            MENUS.register("vis_aura_part", () -> MenuTypeBuilder
                    .<StorageLevelEmitterMenu, StorageLevelEmitterPart>create(
                            (type, id, inventory, host) -> new VisAuraMenu(type, id, inventory, host),
                            StorageLevelEmitterPart.class)
                    .withMenuTitle(host -> Component.translatable(host instanceof AbstractVisAuraPart aura
                            ? aura.menuTitleKey()
                            : "gui.thaumicenergistics_modern.vis_emitter"))
                    // 阈值存在部件的 reportingValue 里，但客户端部件流不带这个字段；
                    // 没有初始数据同步，界面每次都会从 0 开始显示。
                    .withInitialData(
                            (host, buf) -> buf.writeVarLong(host.getReportingValue()),
                            (host, menu, buf) -> menu.setValue(buf.readVarLong()))
                    .buildUnregistered(ThaumicEnergisticsModern.id("vis_aura_part")));

    static {
        for (Tier tier : TIERS) {
            CELLS.put(tier.id(), ITEMS.registerItem(
                    "vis_storage_cell_" + tier.id(),
                    properties -> new BasicStorageCell(
                            properties,
                            tier.idleDrain(),
                            // BasicStorageCell 的第 3 个参数是“千字节”，构造器内部再乘 1024。
                            tier.bytes() / 1024,
                            8,
                            1,
                            VisKeyType.INSTANCE),
                    new Item.Properties().stacksTo(1)));
            COMPONENTS.put(tier.id(), ITEMS.registerItem(
                    "vis_storage_component_" + tier.id(),
                    Item::new,
                    new Item.Properties()));
        }
    }

    private VisStorageAddon() {}

    public static void register(IEventBus bus) {
        // 部件模型必须在 AE2 的 ModelEvent.RegisterAdditional 冻结注册表之前登记，
        // 否则 CableBusBakedModel 找不到烘焙模型，进入世界渲染线缆时会抛异常。
        PartModels.registerModels(
                AbstractVisAuraPart.MODEL_BASE,
                AbstractVisAuraPart.MODEL_OFF,
                AbstractVisAuraPart.MODEL_ON,
                AbstractVisAuraPart.MODEL_HAS_CHANNEL);
        ITEMS.register(bus);
        MENUS.register(bus);
        bus.addListener(VisStorageAddon::onRegisterKeyTypes);
        VisReceiverTooltips.register();
    }

    /** AE2 的 Key 类型注册表在 RegisterEvent 阶段开放。 */
    private static void onRegisterKeyTypes(RegisterEvent event) {
        if (event.getRegistryKey().equals(AEKeyType.REGISTRY_KEY)) {
            AEKeyTypes.register(VisKeyType.INSTANCE);
            ThaumicEnergisticsModern.LOGGER.info("Registered the vis key type with AE2");
        }
    }

    /**
     * 客户端只注册图标渲染；不注册也不影响存储逻辑。
     * main 源集不能编译期引用 client 类，这里按桥接类名装载。
     */
    public static void registerClient() {
        try {
            Class.forName("com.xingluo.thaumicenergistics_modern.addons.visstorage.client.VisStorageClient")
                    .getMethod("register")
                    .invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to initialize vis key rendering", e);
        }
    }
}
