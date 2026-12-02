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
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKeyType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * 灵气接收器：贴在魔力中继器的接触面上，每 600 tick 结算一次，单次最多汲取 2 Vis
 * （50 centivis）。每个要素抽完至少留 1 点，抽空会让节点熄灭。没有 GUI，也不需要红石。
 */
public final class VisReceiverPart extends AEBasePart implements IGridTickable {

    /** 取用周期：每 600 tick（30 秒）结算一次，与节点自身的补充间隔同量级。 */
    private static final int CYCLE_TICKS = 600;

    /** 单次最多实抽的节点存量：50 centivis，即半个节点点。 */
    private static final int CENTIVIS_PER_CYCLE = 50;

    /**
     * 入网量与实抽量相等：50 centivis 按 1 Vis = 25 centivis 就是 2 Vis，
     * 即每 600 tick 最多汲取 2 Vis。
     *
     * <p>已知后果：释放器往区块补 aura、节点补回一点、接收器取走，存在净增循环。
     * 这个循环是允许的，不写入玩家可见文案。</p>
     */
    private static final int CENTIVIS_PER_CYCLE_IN = CENTIVIS_PER_CYCLE;

    /** 距上一次取用累计的 tick 数，满 {@link #CYCLE_TICKS} 结算一次。 */
    private int cycleTicks;

    /** 每个要素从节点抽走后至少留 1 vis（100 centivis）：抽空会让节点熄灭，之后就再也取不到。 */
    private static final int MIN_RESERVE_CENTIVIS = 100;

    /** 相邻中继器是否已接入它的网络；只用于 Jade 读数。 */
    private boolean relayLinked;

    /** 最近一次入网的 centivis（50 centivis = 2 Vis）；0 表示没抽到。 */
    private int lastRateCentivis;

    /** 上一次插入没全收下的冷却 tick 数，避免连续白抽。 */
    private int retryCooldown;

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
            // 冷却按 tick 递减，不占周期：否则一次入库失败要再等整整一个周期才重试。
            if (retryCooldown > 0) {
                retryCooldown--;
                lastRateCentivis = 0;
                if (retryCooldown == 0) {
                    // 冷却刚结束的那 tick 直接进入取用，不再白等一个完整周期。
                    cycleTicks = CYCLE_TICKS - 1;
                }
            } else if (++cycleTicks >= CYCLE_TICKS) {
                cycleTicks = 0;
                modern$pullFromRelay();
            }
        }
        return TickRateModulation.SAME;
    }

    private void modern$pullFromRelay() {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos relayPos = getBlockEntity().getBlockPos().relative(getSide());
        if (!(serverLevel.getBlockEntity(relayPos) instanceof BlockEntityVisRelay relay)) {
            relayLinked = false;
            lastRateCentivis = 0;
            return;
        }
        relayLinked = relay.isLinked();

        IGrid grid = getMainNode().getGrid();
        if (grid == null) {
            lastRateCentivis = 0;
            return;
        }
        MEStorage storage = grid.getStorageService().getInventory();
        IEnergySource energy = grid.getEnergyService();
        IActionSource source = IActionSource.ofMachine(this);

        long room = StorageHelper.poweredInsert(
                energy, storage, VisKey.INSTANCE, CENTIVIS_PER_CYCLE_IN, source, Actionable.SIMULATE);
        if (room <= 0) {
            lastRateCentivis = 0;
            return;
        }
        // 入网量与实抽量相等，可抽量直接受 room 限制。
        int wanted = (int) Math.min(room, CENTIVIS_PER_CYCLE);
        // 中继节点按要素分别计量，没有「灵气」这个统一账户：
        // 只读 AURAM 会在节点存的是风/火/水时恒为 0，所以按元始逐个试。
        int drained = 0;
        for (var aspect : TTAspects.PRIMALS) {
            if (drained >= wanted) {
                break;
            }
            int want = wanted - drained;
            // 先模拟可用量（多探一份保留额），去掉保留量再真扣。
            int available = VisRelayHelper.drainCentivis(
                    serverLevel, relayPos, aspect, want + MIN_RESERVE_CENTIVIS, true);
            int take = Math.min(want, available - MIN_RESERVE_CENTIVIS);
            if (take <= 0) {
                continue;
            }
            int got = VisRelayHelper.drainCentivis(serverLevel, relayPos, aspect, take, false);
            if (got > 0) {
                drained += got;
            }
        }
        lastRateCentivis = drained;
        if (drained > 0) {
            // 模拟只能保证「有位置」；真实插入还会比拼电，差量拿不回来，
            // 只能按实际入库量记速率并停一拍，不连续从节点上白抽。
            long toInsert = CENTIVIS_PER_CYCLE_IN == CENTIVIS_PER_CYCLE
                    ? drained
                    : (long) Math.round((double) drained * CENTIVIS_PER_CYCLE_IN / CENTIVIS_PER_CYCLE);
            long stored = StorageHelper.poweredInsert(energy, storage, VisKey.INSTANCE, toInsert, source);
            if (stored < toInsert) {
                lastRateCentivis = (int) Math.max(0L, stored);
                retryCooldown = CYCLE_TICKS * 30;
            }
        }
    }

    /** 相邻中继器是否已链接到它自己的网络。 */
    public boolean relayLinked() {
        return relayLinked;
    }

    /** 最近一次入网的量，单位 centivis（1 Vis = 25 centivis），每 600 tick 一次。 */
    public int lastRateCentivis() {
        return lastRateCentivis;
    }
}
