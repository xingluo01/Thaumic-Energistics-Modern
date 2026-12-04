package com.xingluo.thaumicenergistics_modern.integration.thaumaturge;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import com.leclowndu93150.thaumaturge.content.essentia.advancedfurnace.BlockEntityAdvancedAlchemicalFurnace;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jspecify.annotations.Nullable;

/**
 * 给荒古炼金炉喷嘴补一个稳定的源质存储视图。
 *
 * <p>上游喷嘴只以 {@code IEssentiaConduit} 暴露：{@code heldAspect()} 每次随机取一种要素，
 * {@code heldAmount()} 却返回全部要素总量。TECE 输入总线把两者读成「某一种要素持有全部数量」，
 * 随后再次随机校验，炉内多于一种要素时抽取会概率性返回 0。这里补的 STORAGE 视图直接读控制器的
 * {@link AspectList} 快照，让总线按要素逐个读取，消除随机。</p>
 */
public final class FurnaceEssentiaAccess {

    private FurnaceEssentiaAccess() {}

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(FurnaceEssentiaAccess::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(
                EssentiaCapabilities.STORAGE,
                FurnaceEssentiaAccess::storageAt,
                TTBlocks.ADVANCED_ALCHEMICAL_FURNACE_NOZZLE.get());
    }

    private static @Nullable IEssentiaStorage storageAt(
            Level level, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, @Nullable Direction side) {
        if (side == null || !side.getAxis().isHorizontal() || !(level instanceof ServerLevel server)) {
            return null;
        }
        // 喷嘴的 mouth 是从控制器指向喷嘴的方向，控制器因此位于 side 的反方向。
        BlockPos controllerPos = pos.relative(side.getOpposite());
        if (!(server.getBlockEntity(controllerPos) instanceof BlockEntityAdvancedAlchemicalFurnace furnace)
                || !furnace.isAssembled()
                || !furnace.nozzle(side).connectsOn(side)) {
            return null;
        }
        return new FurnaceStorage(furnace);
    }

    private record FurnaceStorage(BlockEntityAdvancedAlchemicalFurnace furnace) implements IEssentiaStorage {

        @Override
        public AspectList contents() {
            return furnace.aspects();
        }

        @Override
        public int insert(Holder<IAspect> aspect, int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int extract(Holder<IAspect> aspect, int amount, boolean simulate) {
            if (amount <= 0) {
                return 0;
            }
            return simulate ? Math.min(amount, furnace.aspects().amountOf(aspect))
                    : furnace.takeEssentia(aspect, amount);
        }

        @Override
        public long contentRevision() {
            // 输入总线每轮重读 contents()，不缓存；与 TECE 旧 TRANSPORT 适配器返回值一致。
            return 0L;
        }
    }
}
