package com.xingluo.thaumicenergistics_modern.addons.networkscanner;

import appeng.api.AECapabilities;
import appeng.block.AEBaseBlock;
import appeng.blockentity.AEBaseBlockEntity;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 网络扫描器的注册入口：方块、方块物品、方块实体各一个 DeferredRegister。
 *
 * <p>方块直接继承 AE2 的 {@code AEBaseEntityBlock}，方块实体继承
 * {@code AENetworkedBlockEntity}——后者自带网格节点的建、存、拆，和蕴魔观测器同一条底座。
 * 与观测器不同的是这里没有物品栏，只读网络，所以不需要库存能力，也不注册菜单。
 */
public final class NetworkScannerAddon {

    public static final String ID = "network_scanner";

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(ThaumicEnergisticsModern.MOD_ID);
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(ThaumicEnergisticsModern.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ThaumicEnergisticsModern.MOD_ID);

    /**
     * 方块属性与上游蕴魔观测器一致：金属音、需正确工具、模型镂空（基座四周有斜撑）。
     */
    public static final DeferredBlock<BlockNetworkScanner> BLOCK = BLOCKS.registerBlock(
            ID, BlockNetworkScanner::new, AEBaseBlock.metalProps().noOcclusion());

    public static final DeferredItem<BlockItem> BLOCK_ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntityNetworkScanner>>
            BLOCK_ENTITY = BLOCK_ENTITIES.register(ID, () -> {
                var type = BlockEntityType.Builder
                        .of(NetworkScannerAddon::createBlockEntity, BLOCK.get())
                        .build(null);
                // AEBaseEntityBlock 自己不带类型：newBlockEntity 与 getTicker 都从这张表取。
                BLOCK.get().setBlockEntity(BlockEntityNetworkScanner.class, type, null, null);
                // AE2 用这张表给节点找代表物品（网络工具图标、默认名）。
                AEBaseBlockEntity.registerBlockEntityItem(type, BLOCK_ITEM.get());
                return type;
            });

    private static BlockEntityNetworkScanner createBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityNetworkScanner(BLOCK_ENTITY.get(), pos, state);
    }

    private NetworkScannerAddon() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener(NetworkScannerAddon::registerCapabilities);
    }

    /**
     * 网格连接本身是个能力：AE2 只用这张表找邻居节点，而它的批量注册只遍历自己的方块实体类型。
     * 漏了这一条，方块看着正常却永远连不上网络。
     */
    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                BLOCK_ENTITY.get(),
                (blockEntity, context) -> blockEntity);
    }
}
