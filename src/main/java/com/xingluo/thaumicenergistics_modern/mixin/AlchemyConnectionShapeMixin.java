package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.block.BlockAlchemyProviderConnection;
import com.xingluo.thaumicenergistics_modern.addons.alchemyprovider.AlchemyConnectionShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;

/**
 * ME 炼金无线接收器的选区与碰撞盒按插头模型收窄。
 *
 * <p>上游方块没有覆写 {@code getShape}，默认整格 1×1×1：玩家会撞到模型外的空气，
 * 选中框也把整格框亮。目标类里没有这两个方法，Mixin 会把它们并进目标类，
 * 覆盖从 {@code BlockBehaviour} 继承来的整格形状；盒子本体见
 * {@link AlchemyConnectionShapes}。</p>
 *
 * <p>临时桥：同样的改动已在 TECE 侧写好，等上游发版后本 mixin 删除。</p>
 */
@Mixin(value = BlockAlchemyProviderConnection.class, remap = false)
public abstract class AlchemyConnectionShapeMixin {

    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AlchemyConnectionShapes.shapeFor(state.getValue(BlockAlchemyProviderConnection.FACING));
    }

    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AlchemyConnectionShapes.shapeFor(state.getValue(BlockAlchemyProviderConnection.FACING));
    }
}
