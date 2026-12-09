package com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.content.world.tree.silverwood.DetachedLeafPruner;
import com.leclowndu93150.thaumaturge.content.world.tree.silverwood.LeafCellFoliagePlacer;
import com.leclowndu93150.thaumaturge.content.world.tree.silverwood.SilverwoodTrunkPlacer;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.featuresize.TwoLayersFeatureSize;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * 晶化银树的成树过程：套银树形态，换晶化树叶，再补富脂原木。
 *
 * <p>形态直接用上游的两个生成器（树干、叶胞），保证"长得就是银树"；差异只有三处：
 * 树干不结灵气节点（{@code growNodes = false}），树叶换成晶化树叶，装饰器把靠空气面的原木
 * 按上限替换成富脂银树原木。
 *
 * <p>Vis 是先查后扣：不足时树苗原地不动、不掉落、不损耗；扣的是成功成树那一次。
 * 成树前把树苗位置清空，失败再放回去——这与原版 {@code TreeGrower#growTree} 的顺序一致，
 * 否则树干生成器会把树苗当成障碍物。
 */
public final class CrystalSilverwoodTree {

    /** 一次成树从区块抽走的 Vis。 */
    public static final float SAPLING_VIS_COST = 60.0F;

    /** 与上游成树版本同高：7 基础高度 + 0–3 随机。 */
    private static final int TRUNK_BASE_HEIGHT = 7;
    private static final int TRUNK_HEIGHT_SPREAD = 3;

    /** 单棵树最多长出的富脂原木数量。 */
    private static final int FAT_LOG_CAP = 3;

    private CrystalSilverwoodTree() {}

    public static boolean grow(ServerLevel level, BlockPos pos, BlockState saplingState, RandomSource random) {
        if (AuraHelper.getVis(level, pos) < SAPLING_VIS_COST) {
            return false;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 4);
        boolean placed = Feature.TREE.place(new FeaturePlaceContext<>(
                Optional.empty(), level, level.getChunkSource().getGenerator(), random, pos, configuration()));
        if (!placed) {
            level.setBlock(pos, saplingState, 4);
            return false;
        }
        AuraHelper.drainVis(level, pos, SAPLING_VIS_COST, false);
        return true;
    }

    private static TreeConfiguration configuration() {
        return new TreeConfiguration.TreeConfigurationBuilder(
                        BlockStateProvider.simple(TTBlocks.LOG_SILVERWOOD.get()),
                        new SilverwoodTrunkPlacer(TRUNK_BASE_HEIGHT, TRUNK_HEIGHT_SPREAD, 0, false, false),
                        BlockStateProvider.simple(CrystalSilverwoodAddon.CRYSTAL_SILVERWOOD_LEAVES.get()),
                        new LeafCellFoliagePlacer(ConstantInt.ZERO, ConstantInt.ZERO),
                        new TwoLayersFeatureSize(1, 0, 0))
                .ignoreVines()
                .decorators(List.of(DetachedLeafPruner.INSTANCE, new FattenedLogDecorator(FAT_LOG_CAP)))
                .build();
    }
}
