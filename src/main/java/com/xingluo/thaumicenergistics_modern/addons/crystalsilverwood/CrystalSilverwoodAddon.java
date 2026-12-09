package com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 晶化银树内容线的注册入口：3 个方块、5 个物品、1 个方块实体类型、1 个树装饰器类型。
 *
 * <p>这条线不挂 AE2 网络：晶化银树只是把环境 Vis 固化成银树晶体的农田，接网络的是下游的
 * 蕴灵处理器与灵气存储组件。方块与物品全部走本模组命名空间，不依赖上游新增注册点。
 *
 * <p>生长与灵气口径分散在两处，改数值只动那里：
 * <ul>
 *   <li>{@link BlockEntityFatSilverwoodLog}：每阶随机刻次数、每阶 Vis 消耗；
 *   <li>{@link CrystalSilverwoodTree#SAPLING_VIS_COST}：树苗一次成树的 Vis 消耗。
 * </ul>
 */
public final class CrystalSilverwoodAddon {

    public static final String MOD_ID = ThaumicEnergisticsModern.MOD_ID;

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<TreeDecoratorType<?>> TREE_DECORATORS =
            DeferredRegister.create(Registries.TREE_DECORATOR_TYPE, MOD_ID);

    /**
     * 富脂银树原木：树上的树脂节结本体，没有独立节结方块。阶段 0–4 存在方块状态里，
     * 生长进度存在方块实体里；亮度随阶段抬高，便于在树冠里找节点。
     */
    public static final DeferredBlock<BlockFatSilverwoodLog> FAT_SILVERWOOD_LOG = BLOCKS.registerBlock(
            "fat_silverwood_log",
            BlockFatSilverwoodLog::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F, 5.0F)
                    .sound(SoundType.WOOD)
                    .lightLevel(state -> state.getValue(BlockFatSilverwoodLog.STAGE) * 2)
                    .randomTicks()
                    .ignitedByLava());

    /** 晶化银树树叶：按普通树叶衰减，掉落由战利品表决定（只掉碎片，不掉树苗）。 */
    public static final DeferredBlock<LeavesBlock> CRYSTAL_SILVERWOOD_LEAVES = BLOCKS.registerBlock(
            "crystal_silverwood_leaves",
            LeavesBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(0.2F)
                    .randomTicks()
                    .sound(SoundType.GRASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, entityType) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY));

    /** 晶化银树树苗：只能注魔获得，生长前先向区块借 Vis，借不到就原地等。 */
    public static final DeferredBlock<BlockCrystalSilverwoodSapling> CRYSTAL_SILVERWOOD_SAPLING =
            BLOCKS.registerBlock(
                    "crystal_silverwood_sapling",
                    BlockCrystalSilverwoodSapling::new,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.PLANT)
                            .noCollission()
                            .randomTicks()
                            .instabreak()
                            .sound(SoundType.GRASS)
                            .pushReaction(PushReaction.DESTROY));

    public static final DeferredItem<BlockItem> FAT_SILVERWOOD_LOG_ITEM =
            ITEMS.registerSimpleBlockItem(FAT_SILVERWOOD_LOG);
    public static final DeferredItem<BlockItem> CRYSTAL_SILVERWOOD_LEAVES_ITEM =
            ITEMS.registerSimpleBlockItem(CRYSTAL_SILVERWOOD_LEAVES);
    public static final DeferredItem<BlockItem> CRYSTAL_SILVERWOOD_SAPLING_ITEM =
            ITEMS.registerSimpleBlockItem(CRYSTAL_SILVERWOOD_SAPLING);

    /** 银树晶体碎片：9 个合成 1 个晶体，是节结早收与阶段 4 溢出的零钱。 */
    public static final DeferredItem<Item> SILVERWOOD_CRYSTAL_SHARD =
            ITEMS.registerSimpleItem("silverwood_crystal_shard");

    /** 银树晶体：固化下来的 Vis，也是灵气存储组件的主料。 */
    public static final DeferredItem<Item> SILVERWOOD_CRYSTAL = ITEMS.registerSimpleItem("silverwood_crystal");

    /** 蕴灵压印模板：压印机里把晶体压成电路板，模板本身不消耗。 */
    public static final DeferredItem<Item> VIS_IMPRINT_TEMPLATE =
            ITEMS.registerSimpleItem("vis_imprint_template");

    /** 蕴灵电路板：晶体 + 模板的压印产物。 */
    public static final DeferredItem<Item> VIS_CIRCUIT_BOARD = ITEMS.registerSimpleItem("vis_circuit_board");

    /** 蕴灵处理器：电路板 + 硅板 + 世界盐，10 档存储组件的统一中间件。 */
    public static final DeferredItem<Item> VIS_PROCESSOR = ITEMS.registerSimpleItem("vis_processor");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntityFatSilverwoodLog>>
            FAT_SILVERWOOD_LOG_ENTITY = BLOCK_ENTITIES.register(
                    "fat_silverwood_log",
                    () -> BlockEntityType.Builder.of(
                                    CrystalSilverwoodAddon::createFatLogEntity, FAT_SILVERWOOD_LOG.get())
                            .build(null));

    /** 树装饰器类型只为数据序列化存在；运行时构造直接 new，不查注册表。 */
    public static final DeferredHolder<TreeDecoratorType<?>, TreeDecoratorType<FattenedLogDecorator>>
            FATTENED_LOG_DECORATOR = TREE_DECORATORS.register(
                    "fattened_log",
                    () -> new TreeDecoratorType<>(FattenedLogDecorator.CODEC));

    private CrystalSilverwoodAddon() {}

    /** 方块实体的创建入口；类型自身还在初始化，所以只能从方法里取，不能写成字段自引用。 */
    private static BlockEntityFatSilverwoodLog createFatLogEntity(
            net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        return new BlockEntityFatSilverwoodLog(FAT_SILVERWOOD_LOG_ENTITY.get(), pos, state);
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TREE_DECORATORS.register(bus);
    }
}
