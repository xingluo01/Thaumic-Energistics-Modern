package com.xingluo.thaumicenergistics_modern.addons.networkscanner;

import appeng.block.AEBaseEntityBlock;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * 网络扫描器方块。
 *
 * <p>外壳沿用蕴魔观测器「没插魔导手册」那套基座模型（{@code thaumicenergistics_ce:block/occult_monitor_off}），
 * 基座上方悬浮的魔导透镜由客户端渲染器画，是否画取决于槽里有没有透镜。
 * 朝向只决定基座四条斜撑对着谁，与扫描无关。</p>
 *
 * <p>放置者就是绑定者：只在落块那一刻写一次，之后不会被路过的玩家改掉；
 * 想换人只能拆了重放，这样「谁的知识在涨」这件事不会因为随手右键而漂移。</p>
 */
public class BlockNetworkScanner extends AEBaseEntityBlock<BlockEntityNetworkScanner> {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /**
     * 碰撞与选取盒只到基座顶面（8/16 格）。
     * 模型本身下半截是 16×16 的底盘、上半截只有四条斜撑，用整格碰撞会让玩家撞在空气上，
     * 站在旁边也走不过去；取「底盘高度」这一层已经覆盖实际能碰到的体积。
     */
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);

    public BlockNetworkScanner(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public void setPlacedBy(
            Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide() || !(placer instanceof Player player)) {
            return;
        }
        BlockEntityNetworkScanner scanner = getBlockEntity(level, pos);
        if (scanner != null) {
            scanner.bindOwner(player);
        }
    }

    /** 手持魔导透镜右键放入；空手潜行右键取回；其余交互一律不接。 */
    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        BlockEntityNetworkScanner scanner = getBlockEntity(level, pos);
        if (scanner == null || stack.isEmpty() || !stack.is(TTItems.THAUMOMETER.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            player.setItemInHand(hand, scanner.insertLens(stack));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockEntityNetworkScanner scanner = getBlockEntity(level, pos);
        if (scanner == null || !player.isShiftKeyDown() || !scanner.hasLens()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack lens = scanner.takeLens();
            if (!lens.isEmpty() && !player.getInventory().add(lens)) {
                player.drop(lens, false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** 拆方块时把透镜掉出来，别跟方块一起消失。 */
    @Override
    public void onRemove(
            BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof BlockEntityNetworkScanner scanner) {
            scanner.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
