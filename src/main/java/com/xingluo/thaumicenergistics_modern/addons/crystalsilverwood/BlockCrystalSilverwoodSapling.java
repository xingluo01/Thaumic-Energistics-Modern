package com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 晶化银树树苗：只能注魔获得，长成的前提是区块里还有可借的 Vis。
 *
 * <p>树形不交给 {@link TreeGrower}：成树逻辑在 {@link CrystalSilverwoodTree} 里自己拼
 * {@code TreeConfiguration}，因为要把银子树形态、晶化树叶和富脂原木装饰器一次配齐，
 * 走数据包反而多一层 key 绑定。
 *
 * <p>骨粉明确无效：{@link #isBonemealSuccess} 恒假、{@link #performBonemeal} 空实现，
 * 催熟道具（含类骨粉）都推不动它。
 */
public class BlockCrystalSilverwoodSapling extends SaplingBlock {

    /** 只为满足父类构造器存在；成树路径完全走 {@link CrystalSilverwoodTree}。 */
    private static final TreeGrower UNUSED_GROWER =
            new TreeGrower("crystal_silverwood", Optional.empty(), Optional.empty(), Optional.empty());

    /** 与父类一致的光照与随机门槛，服务端独立判断，不走父类实现。 */
    private static final int MIN_GROWTH_LIGHT = 9;
    private static final int GROWTH_ROLL = 7;

    public BlockCrystalSilverwoodSapling(Properties properties) {
        super(UNUSED_GROWER, properties);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getMaxLocalRawBrightness(pos.above()) < MIN_GROWTH_LIGHT || random.nextInt(GROWTH_ROLL) != 0) {
            return;
        }
        CrystalSilverwoodTree.grow(level, pos, state, random);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return false;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        // 设计上不接受任何催熟，包括类骨粉道具。
    }
}
