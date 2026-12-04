package com.xingluo.thaumicenergistics_modern.addons.alchemicalfurnace;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** 荒古炼金炉代理接口方块本体；只负责把方块实体挂到世界上。 */
public final class BlockAlchemicalFurnaceInterface extends BaseEntityBlock {

    public static final MapCodec<BlockAlchemicalFurnaceInterface> CODEC =
            simpleCodec(BlockAlchemicalFurnaceInterface::new);

    public BlockAlchemicalFurnaceInterface(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /**
     * {@link BaseEntityBlock} 默认返回 {@link RenderShape#INVISIBLE}（只给纯 TESR 方块用），
     * 不覆盖会让方块整个不渲染、看起来像纯透明。本方块用普通 JSON 模型，必须声明 MODEL。
     */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlockEntityAlchemicalFurnaceInterface(pos, state);
    }
}
