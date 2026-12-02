package com.xingluo.thaumicenergistics_modern.addons.visstorage.part;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.parts.AEBasePart;
import appeng.parts.storagebus.StorageBusPart;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.VisRelayHelper;
import com.leclowndu93150.thaumaturge.content.aura.relay.BlockEntityVisRelay;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * 灵气接收器：贴在魔力中继器的接触面上，把节点可抽取的 centivis 直接按
 * 100 centivis = 1 Vis 转成网络 Vis。没有 GUI，也不需要红石。
 */
public final class VisReceiverPart extends AEBasePart implements IGridTickable {

    private static final int CENTIVIS_PER_TICK = 100;

    public VisReceiverPart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode().addService(IGridTickable.class, this);
    }

    @Override
    public IPartModel getStaticModels() {
        if (isActive() && isPowered()) {
            return StorageBusPart.MODELS_HAS_CHANNEL;
        }
        return isPowered() ? StorageBusPart.MODELS_ON : StorageBusPart.MODELS_OFF;
    }

    @Override
    public void getBoxes(appeng.api.parts.IPartCollisionHelper helper) {
        helper.addBox(6, 6, 15, 10, 10, 16);
        helper.addBox(4, 4, 14, 12, 12, 15);
        helper.addBox(5, 5, 13, 11, 11, 14);
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(1, 1, false);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        if (!isClientSide() && getMainNode().isActive()) {
            modern$pullFromRelay();
        }
        return TickRateModulation.SAME;
    }

    private void modern$pullFromRelay() {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos relayPos = getBlockEntity().getBlockPos().relative(getSide());
        if (!(serverLevel.getBlockEntity(relayPos) instanceof BlockEntityVisRelay)) {
            return;
        }

        IGrid grid = getMainNode().getGrid();
        if (grid == null) {
            return;
        }
        MEStorage storage = grid.getStorageService().getInventory();
        IEnergySource energy = grid.getEnergyService();
        IActionSource source = IActionSource.ofMachine(this);

        long room = StorageHelper.poweredInsert(
                energy, storage, VisKey.INSTANCE, CENTIVIS_PER_TICK, source, Actionable.SIMULATE);
        if (room <= 0) {
            return;
        }
        int wanted = (int) Math.min(room, CENTIVIS_PER_TICK);
        int simulated = VisRelayHelper.drainCentivis(serverLevel, relayPos, TTAspects.AURAM, wanted, true);
        if (simulated <= 0) {
            return;
        }
        int drained = VisRelayHelper.drainCentivis(serverLevel, relayPos, TTAspects.AURAM, simulated, false);
        if (drained > 0) {
            StorageHelper.poweredInsert(energy, storage, VisKey.INSTANCE, drained, source);
        }
    }
}
