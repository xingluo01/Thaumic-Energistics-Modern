package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 拓展奥术装配室的注册入口。方块、方块物品、方块实体与菜单各自一个 DeferredRegister。
 */
public final class ExtendedAssemblerAddon {

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(ThaumicEnergisticsModern.MOD_ID);
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(ThaumicEnergisticsModern.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ThaumicEnergisticsModern.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, ThaumicEnergisticsModern.MOD_ID);

    public static final DeferredBlock<BlockExtendedArcaneAssembler> BLOCK =
            BLOCKS.registerBlock("extended_arcane_assembler", BlockExtendedArcaneAssembler::new,
                    // 与 AE2 分子装配室同一套属性：金属音、需正确工具、noOcclusion（模型是镂空的）。
                    appeng.block.AEBaseBlock.metalProps().noOcclusion());

    public static final DeferredItem<BlockItem> BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem(BLOCK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntityExtendedArcaneAssembler>>
            BLOCK_ENTITY = BLOCK_ENTITIES.register("extended_arcane_assembler", () -> {
                var type = BlockEntityType.Builder
                        .of(ExtendedAssemblerAddon::createBlockEntity, BLOCK.get())
                        .build(null);
                // AEBaseEntityBlock 自己并不持有类型：newBlockEntity / getBlockEntity / getTicker
                // 全靠这里注入。漏掉这行，放下方块就是 newBlockEntity 里的 NPE。
                BLOCK.get().setBlockEntity(BlockEntityExtendedArcaneAssembler.class, type, null, null);
                // AE2 用这张表给节点找代表物品（网络工具图标、默认名），不注册就会退化成空气。
                appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(type, BLOCK_ITEM.get());
                return type;
            });

    /**
     * 方块实体构造器要拿自己的类型，而 {@code BlockEntityType.Builder} 只给 (pos, state)，
     * 只能包一层静态工厂；写成方法体也顺带避开了对 {@link #BLOCK_ENTITY} 的前向引用。
     */
    private static BlockEntityExtendedArcaneAssembler createBlockEntity(
            net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        return new BlockEntityExtendedArcaneAssembler(BLOCK_ENTITY.get(), pos, state);
    }

    public static final DeferredHolder<MenuType<?>, MenuType<MenuExtendedArcaneAssembler>> MENU =
            MENUS.register("extended_arcane_assembler", () -> MenuExtendedArcaneAssembler.TYPE);

    private ExtendedAssemblerAddon() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(ExtendedAssemblerAddon::registerCapabilities);
        bus.addListener(ExtendedAssemblerAddon::onCommonSetup);
    }

    /**
     * 把加速卡与魔力访问卡登记到本机。
     *
     * <p>AE2 的升级表按「卡 × 机器」登记，没登记的卡放不进升级槽（服务端 {@code mayPlace} 就拒了），
     * 机器也永远按 0 卡运行——这正是之前「加速卡插不进去、效率却已经很快」的根因：
     * 卡进不来是没登记，而 0 卡档当时给到了 20/tick。现在 0 卡回到 AE2 原版的 10/tick，
     * 5 张卡才到 100/tick。</p>
     *
     * <p>必须在 {@code FMLCommonSetupEvent} 里做：AE2 的升级表在运行期改动行为未定义。</p>
     */
    private static void onCommonSetup(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var speedCard = appeng.core.definitions.AEItems.SPEED_CARD.get();
            appeng.api.upgrades.Upgrades.add(
                    speedCard, BLOCK_ITEM.get(), BlockEntityExtendedArcaneAssembler.UPGRADE_SLOTS);
            // 访问卡也登记到同一张表，上限 1：6 个升级槽都是普通槽，能不能放由这张表说了算，
            // 不需要另开一个专属槽位入口。AE2 的 UpgradeInvFilter 就是拿这里的上限做插入校验的。
            appeng.api.upgrades.Upgrades.add(
                    com.beiwu.thaumicenergistics_ce.registry.TECEItems.VIS_CONNECTION_CARD.get(),
                    BLOCK_ITEM.get(), 1);
        });
    }

    /**
     * 供应器认不认这台机器，全看这里。
     *
     * <p>{@code ICraftingMachine.of} 不是 {@code instanceof}，而是查 {@code AECapabilities.CRAFTING_MACHINE}
     * 方块能力；AE2 只在 {@code InitCapabilityProviders} 里对<b>自己的</b>方块实体类型逐个注册，
     * 我们这种第三方注册的 BE 不在它的遍历结果里，所以必须自己补。漏了这一步的表现是：把供应器贴在
     * 装配室上，供应器永远把它当成普通容器、把材料当物品塞进网格，而不是推一份样板过来。</p>
     *
     * <p>物品能力同理：AE2 对 {@code AEBaseInvBlockEntity} 的所有子类统一注册 {@code ItemHandler}，
     * 但那份名单同样只包含 AE2 自己的类型。</p>
     */
    private static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        // 网格连接本身就是个能力：AE2 用 GridHelper.getNodeHost 查 IN_WORLD_GRID_NODE_HOST 来找邻居节点，
        // 而它的批量注册只遍历自己的 BE 类型。漏了这条，方块看着正常、界面能开，却永远连不上网络。
        event.registerBlockEntity(
                appeng.api.AECapabilities.IN_WORLD_GRID_NODE_HOST,
                BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                appeng.api.AECapabilities.CRAFTING_MACHINE,
                BLOCK_ENTITY.get(),
                (blockEntity, side) -> blockEntity);
        event.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                BLOCK_ENTITY.get(),
                (blockEntity, side) -> blockEntity.exposedItemHandler());
    }
}
