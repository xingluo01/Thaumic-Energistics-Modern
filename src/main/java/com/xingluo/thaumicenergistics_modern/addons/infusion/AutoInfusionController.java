package com.xingluo.thaumicenergistics_modern.addons.infusion;

import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionSource;
import com.beiwu.thaumicenergistics_ce.blockentity.occultmonitor.BlockEntityOccultMonitor;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcInfusion;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 注魔观测器的自动注魔。
 *
 * <p>观测器本身只报告「祭坛在哪、缺哪些源质」，不会推动注魔。这里补上两件事：</p>
 * <ol>
 *   <li>源质已经齐备且符文矩阵没有在跑时，以观测器记录的主玩家身份调用
 *       {@code BlockEntityInfusionMatrix.tryStartCraft}，让注魔开始；</li>
 *   <li>源质不齐、而网络中又能合成缺的那几种源质时，按缺口下单，等存量补齐后再启动。</li>
 * </ol>
 *
 * <p>注魔配方的研究门禁由 Thaumaturge 自己判定：{@code tryStartCraft} 内部用玩家检查研究，
 * 所以这里必须拿一个真实的在线玩家，不能拿假玩家糊弄——离线就直接不启动。</p>
 */
public final class AutoInfusionController {

    /** 祭坛扫描半径，与观测器自身的 12 格判定一致。 */
    private static final int ALTAR_RANGE = 12;

    /** 同一种源质的下单间隔，单位 tick；避免每个周期都往合成系统里丢同一条请求。 */
    private static final long ORDER_INTERVAL_TICKS = 100L;

    /** 启动尝试的冷却：门禁不通过时上游会往聊天栏发消息，不能每 tick 试一次。 */
    private static final long START_INTERVAL_TICKS = 200L;

    /** 祭坛位置的缓存有效期；扫描半径 12 格的立方体每次要 15625 次查询，不能每 tick 都扫。 */
    private static final long MATRIX_CACHE_TICKS = 20L;

    /** 计划轮询的过期时间：算不出来的计划不能永久占着队列。 */
    private static final long PENDING_TIMEOUT_TICKS = 1200L;

    /** 自动注魔当前停在哪种状态，供 Jade 读。 */
    public enum Status {
        DISABLED,
        NO_OWNER,
        OWNER_OFFLINE,
        NO_BOOK,
        NO_ALTAR,
        CRAFTING,
        WAITING_ESSENTIA,
        READY
    }

    /** 每台观测器最近一次 tick 算出的状态。 */
    private static final Map<BlockEntityOccultMonitor, Status> STATUS = new WeakHashMap<>();

    /** 每台观测器上一次对每种源质下单的游戏刻。 */
    private static final Map<BlockEntityOccultMonitor, Map<Object, Long>> LAST_ORDER = new WeakHashMap<>();

    /** 每台观测器上一次尝试启动注魔的游戏刻。 */
    private static final Map<BlockEntityOccultMonitor, Long> LAST_START = new WeakHashMap<>();

    /** 每台观测器缓存的符文矩阵位置与刷新时刻。 */
    private static final Map<BlockEntityOccultMonitor, MatrixRef> MATRIX_CACHE = new WeakHashMap<>();

    /** 每台观测器缓存的配方需求；{@code TcInfusion.recipeFor} 要遍历全部注魔配方，不能每 tick 跑。 */
    private static final Map<BlockEntityOccultMonitor, NeedsRef> NEEDS_CACHE = new WeakHashMap<>();

    /** 已经发出、还在算的计划。AE2 的 Future 不支持回调，只能在主线程轮询。 */
    private static final List<PendingOrder> PENDING = new ArrayList<>();

    private AutoInfusionController() {}

    /** 由 mixin 在观测器的 tick 开头调用。 */
    public static void tick(BlockEntityOccultMonitor monitor) {
        if (!(monitor.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        pollPending(now);
        if (!(monitor instanceof AutoInfusionHost host) || !host.autoInfusionEnabled()) {
            STATUS.put(monitor, Status.DISABLED);
            return;
        }
        UUID owner = host.autoInfusionOwner();
        if (owner == null) {
            STATUS.put(monitor, Status.NO_OWNER);
            return;
        }
        MinecraftServer server = level.getServer();
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player == null) {
            // 主玩家不在线：不拿别的玩家顶替，保持「谁的研究谁负责」的口径。
            STATUS.put(monitor, Status.OWNER_OFFLINE);
            return;
        }
        // 与 TECE 的上报门禁一致：没手册的观测器不读数，也不代玩家启动。
        if (!monitor.hasBook()) {
            STATUS.put(monitor, Status.NO_BOOK);
            return;
        }
        if (!monitor.canReport()) {
            STATUS.put(monitor, Status.NO_ALTAR);
            return;
        }
        BlockEntityInfusionMatrix matrix = lookupMatrix(level, monitor, now);
        if (matrix == null) {
            STATUS.put(monitor, Status.NO_ALTAR);
            return;
        }
        if (matrix.isCrafting()) {
            STATUS.put(monitor, Status.CRAFTING);
            // 注魔进行中：直接读矩阵的待注入量，比观测器那条 40t 一刷的 report 快。
            AspectList inProgress = matrix.remainingEssentia();
            if (inProgress != null && !inProgress.isEmpty()) {
                requestMissing(monitor, level, inProgress, now);
            }
            return;
        }
        // 开坛前预检：拿祭坛上催化剂的配方需求，对照 ME 网络里的源质存量。
        // 观测器自己的 report().remaining() 只在注魔进行中非空，空闲时拿不到缺口。
        AspectList gaps = startGaps(monitor, level, matrix.getBlockPos(), now);
        if (gaps != null && !gaps.isEmpty()) {
            STATUS.put(monitor, Status.WAITING_ESSENTIA);
            requestMissing(monitor, level, gaps, now);
            return;
        }
        STATUS.put(monitor, Status.READY);
        Long lastStart = LAST_START.get(monitor);
        if (lastStart != null && now - lastStart < START_INTERVAL_TICKS) {
            return;
        }
        LAST_START.put(monitor, now);
        // 门禁不过时上游会发消息，返回值只用于判断是否真开始了，冷却已经在上面记过。
        matrix.tryStartCraft(level, player);
    }

    /** 自动注魔当前状态；没有记录时按未开启算。 */
    public static Status statusOf(BlockEntityOccultMonitor monitor) {
        return STATUS.getOrDefault(monitor, Status.DISABLED);
    }

    /** 按祭坛上方的催化剂找配方需求；找不到返回 {@code null}。 */
    private static @Nullable AspectList findRecipeNeeds(ServerLevel level, BlockPos matrixPos) {
        for (int dy = 1; dy <= 3; dy++) {
            if (level.getBlockEntity(matrixPos.above(dy)) instanceof BlockEntityPedestal pedestal) {
                var catalyst = pedestal.getItem();
                if (catalyst.isEmpty()) {
                    continue;
                }
                var recipe = TcInfusion.recipeFor(level, catalyst);
                return recipe == null ? null : recipe.aspects();
            }
        }
        return null;
    }

    /**
     * 开坛前的源质缺口。
     *
     * <p>需求取催化剂配方的 {@code aspects()}，存量取 ME 网络；催化剂本身由上游的注魔配方匹配器
     * 读取，这里只扫符文矩阵上方几格找它。拿不到配方（没摆催化剂、或配方不匹配）时返回 {@code null}，
     * 交给 {@code tryStartCraft} 自己判定。</p>
     */
    private static @Nullable AspectList startGaps(BlockEntityOccultMonitor monitor, ServerLevel level,
            BlockPos matrixPos, long now) {
        AspectList needs;
        NeedsRef cached = NEEDS_CACHE.get(monitor);
        if (cached != null && now - cached.scannedAt() < MATRIX_CACHE_TICKS) {
            needs = cached.needs();
        } else {
            needs = findRecipeNeeds(level, matrixPos);
            NEEDS_CACHE.put(monitor, new NeedsRef(needs, now));
        }
        if (needs == null || needs.isEmpty()) {
            return null;
        }
        var grid = monitor.getMainNode().getGrid();
        if (grid == null) {
            return needs;
        }
        var available = grid.getStorageService().getInventory().getAvailableStacks();
        List<AspectInstance> gaps = new ArrayList<>();
        for (AspectInstance instance : needs.entries()) {
            if (instance.amount() <= 0) {
                continue;
            }
            long have = available.get(AEssentiaKey.of(instance.aspect()));
            long missing = instance.amount() - have;
            if (missing > 0) {
                gaps.add(new AspectInstance(instance.aspect(), (int) Math.min(missing, Integer.MAX_VALUE)));
            }
        }
        return gaps.isEmpty() ? AspectList.EMPTY : AspectList.ofEntries(gaps);
    }

    /**
     * 取观测器附近的符文矩阵，结果按 {@link #MATRIX_CACHE_TICKS} 缓存。
     *
     * <p>缓存里存的实例失效（区块卸载、结构被拆）时重新扫；这样正常稳态下每 20 tick 才扫一次。</p>
     */
    private static @Nullable BlockEntityInfusionMatrix lookupMatrix(ServerLevel level,
            BlockEntityOccultMonitor monitor, long now) {
        MatrixRef cached = MATRIX_CACHE.get(monitor);
        if (cached != null && now - cached.scannedAt() < MATRIX_CACHE_TICKS) {
            if (cached.matrix() == null || !cached.matrix().isRemoved()) {
                return cached.matrix();
            }
        }
        BlockEntityInfusionMatrix found = findMatrix(level, monitor.getBlockPos());
        MATRIX_CACHE.put(monitor, new MatrixRef(found, now));
        return found;
    }

    /** 在观测器周围找符文矩阵；结构是否有效由 {@code tryStartCraft} 自己判定。 */
    private static @Nullable BlockEntityInfusionMatrix findMatrix(ServerLevel level, BlockPos origin) {
        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-ALTAR_RANGE, -ALTAR_RANGE, -ALTAR_RANGE),
                origin.offset(ALTAR_RANGE, ALTAR_RANGE, ALTAR_RANGE))) {
            if (level.getBlockEntity(pos) instanceof BlockEntityInfusionMatrix matrix) {
                return matrix;
            }
        }
        return null;
    }

    private record MatrixRef(@Nullable BlockEntityInfusionMatrix matrix, long scannedAt) {}

    private record NeedsRef(@Nullable AspectList needs, long scannedAt) {}

    /**
     * 对每种缺口源质尝试下单。
     *
     * <p>只处理「网络里有合成样板」的源质：没有样板时下单必然失败，交给玩家自己补货。
     * 已经有同类请求在 CPU 上时不重复提交，避免把合成队列刷满。</p>
     */
    private static void requestMissing(BlockEntityOccultMonitor monitor, ServerLevel level, AspectList missing,
            long now) {
        var grid = monitor.getMainNode().getGrid();
        if (grid == null) {
            return;
        }
        ICraftingService crafting = grid.getCraftingService();
        IActionSource source = IActionSource.ofMachine(monitor);
        Map<Object, Long> lastOrder = LAST_ORDER.computeIfAbsent(monitor, ignored -> new HashMap<>());
        for (AspectInstance instance : missing.entries()) {
            if (instance.amount() <= 0) {
                continue;
            }
            AEssentiaKey key = AEssentiaKey.of(instance.aspect());
            if (!crafting.isCraftable(key) || crafting.isRequesting(key)) {
                continue;
            }
            Long previous = lastOrder.get(key);
            if (previous != null && now - previous < ORDER_INTERVAL_TICKS) {
                continue;
            }
            lastOrder.put(key, now);
            submit(level, crafting, source, key, instance.amount(), now);
        }
    }

    private static void submit(ServerLevel level, ICraftingService crafting, IActionSource source,
            AEssentiaKey key, long amount, long now) {
        Future<ICraftingPlan> future = crafting.beginCraftingCalculation(
                level,
                new FixedRequester(source),
                key,
                amount,
                CalculationStrategy.CRAFT_LESS);
        PENDING.add(new PendingOrder(crafting, source, future, now));
    }

    /**
     * 把算完的计划提交给合成 CPU；模拟结果（凑不齐料）直接丢弃，不占着 CPU 空转。
     *
     * <p>超过 {@link #PENDING_TIMEOUT_TICKS} 仍未出结果的条目直接丢，否则 static 队列会长期
     * 钉住合成服务与观测器（区块卸载也不释放）。</p>
     */
    private static void pollPending(long now) {
        if (PENDING.isEmpty()) {
            return;
        }
        for (Iterator<PendingOrder> it = PENDING.iterator(); it.hasNext(); ) {
            PendingOrder order = it.next();
            if (now - order.submittedAt() > PENDING_TIMEOUT_TICKS) {
                it.remove();
                continue;
            }
            ICraftingPlan plan;
            try {
                plan = order.future().get(0, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                continue;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                it.remove();
                continue;
            } catch (ExecutionException e) {
                it.remove();
                continue;
            }
            it.remove();
            if (plan != null && !plan.simulation()) {
                order.crafting().submitJob(plan, null, null, false, order.source());
            }
        }
    }

    private record PendingOrder(ICraftingService crafting, IActionSource source, Future<ICraftingPlan> future,
            long submittedAt) {}

    /** 固定动作来源的模拟请求者；观测器自身就是动作主机。 */
    private record FixedRequester(IActionSource source) implements ICraftingSimulationRequester {

        @Override
        public IActionSource getActionSource() {
            return source;
        }
    }
}
