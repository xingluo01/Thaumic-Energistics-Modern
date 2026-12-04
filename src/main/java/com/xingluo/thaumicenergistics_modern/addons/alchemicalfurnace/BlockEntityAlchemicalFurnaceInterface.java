package com.xingluo.thaumicenergistics_modern.addons.alchemicalfurnace;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 荒古炼金炉代理接口的方块实体本体：不存物品、不存源质，只做炉体能力的宿主。 */
public final class BlockEntityAlchemicalFurnaceInterface extends BlockEntity {

    public BlockEntityAlchemicalFurnaceInterface(BlockPos pos, BlockState state) {
        super(AlchemicalFurnaceInterfaceAddon.BLOCK_ENTITY.get(), pos, state);
    }
}
