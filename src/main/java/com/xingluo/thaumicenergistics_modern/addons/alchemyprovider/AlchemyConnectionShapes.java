package com.xingluo.thaumicenergistics_modern.addons.alchemyprovider;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * ME 炼金无线接收器的选区和碰撞盒，按插头模型的真实体积分两段给出。
 *
 * <p>模型贴住安装面的一段是法兰加机身：横截面 x、y 都是 5~11 像素，沿插头轴向纵深 4.5 像素
 * （模型 z 11.5~16）；再往外只剩细插头，横截面 6.4375~9.5625 像素（45° 斜置方块的 45° 外接），
 * 纵深 2.5 像素（模型 z 9~11.5）。数值由模型元素换算，外接盒只覆盖实体部分。</p>
 *
 * <p>{@code facing} 是放置时点中的那一面，也就是背离安装面的方向，插头因此长在它的反侧。</p>
 */
public final class AlchemyConnectionShapes {

    /** 法兰与机身的横截面。 */
    private static final double PLATE_MIN = 5.0 / 16.0;
    private static final double PLATE_MAX = 11.0 / 16.0;
    /** 细插头的横截面。 */
    private static final double STUB_MIN = 6.4375 / 16.0;
    private static final double STUB_MAX = 9.5625 / 16.0;
    /** 法兰加机身的纵深，以及连细插头一起的总纵深。 */
    private static final double BODY_DEPTH = 4.5 / 16.0;
    private static final double TOTAL_DEPTH = 7.0 / 16.0;

    private static final VoxelShape NORTH = Shapes.or(
            Shapes.box(PLATE_MIN, PLATE_MIN, 1.0 - BODY_DEPTH, PLATE_MAX, PLATE_MAX, 1.0),
            Shapes.box(STUB_MIN, STUB_MIN, 1.0 - TOTAL_DEPTH, STUB_MAX, STUB_MAX, 1.0 - BODY_DEPTH));

    private static final VoxelShape SOUTH = Shapes.or(
            Shapes.box(PLATE_MIN, PLATE_MIN, 0.0, PLATE_MAX, PLATE_MAX, BODY_DEPTH),
            Shapes.box(STUB_MIN, STUB_MIN, BODY_DEPTH, STUB_MAX, STUB_MAX, TOTAL_DEPTH));

    private static final VoxelShape EAST = Shapes.or(
            Shapes.box(0.0, PLATE_MIN, PLATE_MIN, BODY_DEPTH, PLATE_MAX, PLATE_MAX),
            Shapes.box(BODY_DEPTH, STUB_MIN, STUB_MIN, TOTAL_DEPTH, STUB_MAX, STUB_MAX));

    private static final VoxelShape WEST = Shapes.or(
            Shapes.box(1.0 - BODY_DEPTH, PLATE_MIN, PLATE_MIN, 1.0, PLATE_MAX, PLATE_MAX),
            Shapes.box(1.0 - TOTAL_DEPTH, STUB_MIN, STUB_MIN, 1.0 - BODY_DEPTH, STUB_MAX, STUB_MAX));

    private static final VoxelShape UP = Shapes.or(
            Shapes.box(PLATE_MIN, 0.0, PLATE_MIN, PLATE_MAX, BODY_DEPTH, PLATE_MAX),
            Shapes.box(STUB_MIN, BODY_DEPTH, STUB_MIN, STUB_MAX, TOTAL_DEPTH, STUB_MAX));

    private static final VoxelShape DOWN = Shapes.or(
            Shapes.box(PLATE_MIN, 1.0 - BODY_DEPTH, PLATE_MIN, PLATE_MAX, 1.0, PLATE_MAX),
            Shapes.box(STUB_MIN, 1.0 - TOTAL_DEPTH, STUB_MIN, STUB_MAX, 1.0 - BODY_DEPTH, STUB_MAX));

    private AlchemyConnectionShapes() {}

    /** 插头贴在 {@code facing.getOpposite()} 那一侧。 */
    public static VoxelShape shapeFor(Direction facing) {
        return switch (facing) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }
}
