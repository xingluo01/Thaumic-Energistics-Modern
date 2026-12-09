package com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood;

import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

/**
 * 把树上"露在空气里的原木"按概率改写成富脂银树原木，每棵树有上限。
 *
 * <p>为什么用装饰器而不是自己写地物：装饰器跑在树干与树叶都放好之后，拿得到完整的原木坐标表，
 * 判断"哪一面接触空气"最准，也不用重复实现一遍银树的枝干算法。判定条件只看六邻是否空气，
 * 所以树干内部的原木不会变成节结；上限由构造参数给出（当前 3）。
 *
 * <p>改写时保留原木的朝向，节结横躺竖躺都跟原木一致；阶段一律从 0 开始。
 */
public class FattenedLogDecorator extends TreeDecorator {

    public static final MapCodec<FattenedLogDecorator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    ExtraCodecs.POSITIVE_INT.fieldOf("max").forGetter(decorator -> decorator.max))
            .apply(instance, FattenedLogDecorator::new));

    private final int max;

    public FattenedLogDecorator(int max) {
        this.max = max;
    }

    @Override
    protected TreeDecoratorType<?> type() {
        return CrystalSilverwoodAddon.FATTENED_LOG_DECORATOR.get();
    }

    @Override
    public void place(TreeDecorator.Context context) {
        // level() 的静态类型只有 LevelSimulatedReader，读方块状态要先落回 LevelAccessor。
        LevelAccessor accessor = (LevelAccessor) context.level();
        List<BlockPos> candidates = new ArrayList<>();
        for (BlockPos pos : context.logs()) {
            BlockState state = accessor.getBlockState(pos);
            if (state.is(TTBlocks.LOG_SILVERWOOD.get()) && hasAirFace(context, pos)) {
                candidates.add(pos);
            }
        }
        if (candidates.isEmpty()) {
            return;
        }
        Collections.shuffle(candidates, new Random(context.random().nextLong()));
        int placed = 0;
        for (BlockPos pos : candidates) {
            if (placed >= max) {
                break;
            }
            BlockState old = accessor.getBlockState(pos);
            context.setBlock(
                    pos,
                    CrystalSilverwoodAddon.FAT_SILVERWOOD_LOG
                            .get()
                            .defaultBlockState()
                            .setValue(RotatedPillarBlock.AXIS, old.getValue(RotatedPillarBlock.AXIS))
                            .setValue(BlockFatSilverwoodLog.STAGE, 0));
            placed++;
        }
    }

    private static boolean hasAirFace(TreeDecorator.Context context, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (context.isAir(pos.relative(direction))) {
                return true;
            }
        }
        return false;
    }
}
