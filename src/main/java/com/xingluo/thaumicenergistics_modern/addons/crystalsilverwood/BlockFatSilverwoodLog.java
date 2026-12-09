package com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 富脂银树原木：晶化银树上的树脂节结本体。
 *
 * <p>阶段 0–4 与投放对齐的是「早收不亏只多跑腿」：0 阶段右键无效，1/2 阶段按碎片结算，
 * 3 阶段整颗晶体，4 阶段自动溢出 3 个碎片（等于惩罚拖延）。只有主手持镐右键才算收割，
 * 时运与精准采集都不改数量——产量是设计值，不交给附魔。
 *
 * <p>方块的随机刻只做一件事：把节拍交给方块实体推进生长。用镐以外的工具右键一律
 * 放行给下一位处理器，避免挡住放置方块与开箱。
 */
public class BlockFatSilverwoodLog extends RotatedPillarBlock implements EntityBlock {

    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 4);

    public static final MapCodec<BlockFatSilverwoodLog> CODEC = simpleCodec(BlockFatSilverwoodLog::new);

    public BlockFatSilverwoodLog(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(AXIS, Direction.Axis.Y)
                .setValue(STAGE, 0));
    }

    @Override
    public MapCodec<? extends RotatedPillarBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STAGE);
    }

    /** 玩家手动放置时从阶段 0 开始；生成器放置不走这里，由装饰器显式写阶段。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(STAGE, 0);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityFatSilverwoodLog(
                CrystalSilverwoodAddon.FAT_SILVERWOOD_LOG_ENTITY.get(), pos, state);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof BlockEntityFatSilverwoodLog log) {
            log.grow(level, pos, state);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !stack.is(ItemTags.PICKAXES)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (state.getValue(STAGE) == 0) {
            // 0 阶段没东西可采，放行，避免镐右键变成"点了没反应"的死交互。
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            harvest(level, pos, state);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /** 按阶段结算掉落并把节结打回阶段 0；阶段 4 自动溢出也走这里同一套掉落表。 */
    public static void harvest(Level level, BlockPos pos, BlockState state) {
        int stage = state.getValue(STAGE);
        switch (stage) {
            case 1 -> popShards(level, pos, 3);
            case 2 -> popShards(level, pos, 6);
            case 3 -> Block.popResource(
                    level, pos.above(), new ItemStack(CrystalSilverwoodAddon.SILVERWOOD_CRYSTAL.get()));
            default -> popShards(level, pos, 3);
        }
        level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.8F, 1.0F);
        level.setBlock(pos, state.setValue(STAGE, 0), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof BlockEntityFatSilverwoodLog log) {
            log.resetGrowth();
        }
    }

    /** 碎片按设计值是固定数量，不走战利品表，掉落表只负责挖掉本体掉银树原木。 */
    static void popShards(Level level, BlockPos pos, int count) {
        Block.popResource(
                level, pos.above(), new ItemStack(CrystalSilverwoodAddon.SILVERWOOD_CRYSTAL_SHARD.get(), count));
    }

    /** 给未来的随机刻加速装置留的唯一入口：等价于推进一次随机刻。 */
    public static void accelerate(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BlockFatSilverwoodLog
                && level.getBlockEntity(pos) instanceof BlockEntityFatSilverwoodLog log) {
            log.grow(level, pos, state);
        }
    }
}
