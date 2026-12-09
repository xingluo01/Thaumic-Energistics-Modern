package com.xingluo.thaumicenergistics_modern.addons.networkscanner;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanTarget;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * 网络扫描器：拿绑定者的身份，对 ME 网络里的物品反复「举魔导透镜」。
 *
 * <p>透镜不是随机器的：槽里放一枚魔导透镜才会工作，取走就停。每 {@value #CYCLE_TICKS} tick
 * 从网格存量缓存里随机抽 {@value #SAMPLE_SIZE} 种物品，逐个判断：还能教给绑定者新东西，就静默扫描一次
 * （{@code ScanningManager.scanSilently}，与玩家手持透镜扫同一套 {@code IScannable}/{@code ScanEntry} 实现，
 * 含复合要素后于组件的重试）；已经没有任何可学的，就只记进「已扫描名单」，不产生知识。
 * 名单同时用来跳过重复抽样，所以网络越大、跑得越久，每轮实际做的事越少。</p>
 *
 * <p>绑定者必须在线：{@code ScanningManager} 的入口都要一个 {@link Player} 实例，知识也存在玩家身上。
 * 人不在就停手并保持 tick，回来即接着跑。</p>
 */
public class BlockEntityNetworkScanner extends AENetworkedBlockEntity implements IGridTickable {

    /** 抽样周期与最小时距；两者相同，意思是每 20 tick 必然跑一轮。 */
    public static final int CYCLE_TICKS = 20;

    /** 每轮抽样种类数。 */
    public static final int SAMPLE_SIZE = 64;

    /** 待机耗电与蕴魔观测器同一档。 */
    private static final double IDLE_POWER = 64.0;

    /** 玩家「扫过某件物品」在研究表里的键前缀，见 Thaumaturge 的 {@code ScanKeys.item}。 */
    private static final String ITEM_SCAN_PREFIX = "thaumaturge:scanned/item/";

    private static final String TAG_OWNER = "Owner";    private static final String TAG_OWNER_NAME = "OwnerName";
    private static final String TAG_LEARNED = "Learned";
    private static final String TAG_LENS = "Lens";
    private static final String TAG_ACTIVE = "Active";
    private static final String TAG_HAS_LENS = "HasLens";

    private final ScannerLedger ledger = new ScannerLedger();

    /**
     * 唯一的槽：只放得进魔导透镜。
     * 用 {@link SimpleContainer} 而不是 AE2 的库存实现，是因为这里不需要对外暴露物品能力，
     * 也不需要给自动化抓取；一个槽 + 两条 NBT 读写就够了。
     */
    private final SimpleContainer lensSlot = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return stack.is(TTItems.THAUMOMETER.get());
        }

        @Override
        public void setChanged() {
            super.setChanged();
            BlockEntityNetworkScanner.this.setChanged();
            BlockEntityNetworkScanner.this.syncClientState();
        }
    };

    private @Nullable UUID owner;
    private String ownerName = "";

    /** 累计「确实教了新东西」的次数，用于 Jade 读数。 */
    private long learned;

    /** 是否正在扫描（有透镜、供电、联网、绑定者在线四者同时成立），同步给客户端渲染器。 */
    private boolean active;

    /** 客户端侧的透镜存在性：更新包里只带一个布尔，槽内容不同步也不该同步。 */
    private boolean clientHasLens;

    public BlockEntityNetworkScanner(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        getMainNode()
                .setIdlePowerUsage(IDLE_POWER)
                .addService(IGridTickable.class, this)
                .setFlags(GridFlags.REQUIRE_CHANNEL);
    }

    // ---- 绑定 ----

    /** 落块时由方块调用；只认这一次，之后不改。 */
    public void bindOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public @Nullable UUID ownerId() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    // ---- 透镜槽 ----

    public boolean hasLens() {
        return lensSlot.getItem(0).is(TTItems.THAUMOMETER.get());
    }

    public ItemStack lensStack() {
        return lensSlot.getItem(0);
    }

    /** 放入一枚透镜；槽里已有东西时把手上那枚原样退回。 */
    public ItemStack insertLens(ItemStack held) {
        if (hasLens() || held.isEmpty() || !held.is(TTItems.THAUMOMETER.get())) {
            return held;
        }
        ItemStack one = held.copyWithCount(1);
        lensSlot.setItem(0, one);
        ItemStack rest = held.copy();
        rest.shrink(1);
        return rest;
    }

    /** 取走透镜，槽清空。 */
    public ItemStack takeLens() {
        ItemStack stack = lensSlot.getItem(0);
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        lensSlot.setItem(0, ItemStack.EMPTY);
        return stack;
    }

    /** 方块被拆掉时把手里的透镜掉出来，别跟着方块一起消失。 */
    public void dropContents() {
        if (level == null || level.isClientSide()) {
            return;
        }
        ItemStack stack = lensSlot.getItem(0);
        if (!stack.isEmpty()) {
            net.minecraft.world.Containers.dropItemStack(
                    level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack);
            lensSlot.setItem(0, ItemStack.EMPTY);
        }
    }

    // ---- 读数 ----

    public boolean isScannerActive() {
        return active;
    }

    /** 渲染器用：服务端看槽，客户端看更新包带来的布尔。 */
    public boolean hasLensOnClient() {
        return clientHasLens;
    }

    public long learnedCount() {
        return learned;
    }

    public long settledCount() {
        return ledger.size();
    }

    /**
     * 「这台机器一共认识多少种物品」：本机名单与绑定玩家自己扫过的记录取并集，按物品 id 去重。
     *
     * <p>只数本机 {@code learned} 不行——玩家拿着魔导透镜手扫过的物品，记录在他自己的研究表里，
     * 从来不会经过这台机器；而网络里那些「他早就认识」的物品，本机只往名单里记一笔、不涨计数。
     * 两种来源都算进来，读数才对得上玩家看到的世界。玩家扫过的记录形如
     * {@code thaumaturge:scanned/item/<命名空间>/<路径>}，一个物品一条，与签名同粒度。</p>
     */
    public long knownItemCount(@Nullable ServerPlayer player) {
        Set<String> ids = new HashSet<>(ledger.itemIds());
        if (player != null) {
            for (var research : KnowledgeAccess.of(player).researchList()) {
                String text = research.toString();
                if (!text.startsWith(ITEM_SCAN_PREFIX)) {
                    continue;
                }
                String rest = text.substring(ITEM_SCAN_PREFIX.length());
                int slash = rest.indexOf('/');
                if (slash <= 0 || slash == rest.length() - 1) {
                    continue;
                }
                ids.add(rest.substring(0, slash) + ":" + rest.substring(slash + 1));
            }
        }
        return ids.size();
    }

    // ---- 网格 tick ----

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(CYCLE_TICKS, CYCLE_TICKS, false);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLast) {
        if (level == null || level.isClientSide()) {
            return TickRateModulation.IDLE;
        }
        ServerPlayer player = getMainNode().isActive() && hasLens() ? resolveOwner() : null;
        setActive(player != null);
        if (player == null) {
            // 缺透镜、断网或绑定者离线：继续按同一频率 tick，条件恢复时当轮就能发现。
            return TickRateModulation.SAME;
        }
        runCycle(player);
        return TickRateModulation.SAME;
    }

    /** 一轮：抽样 → 判定 → 扫描 → 记名。 */
    private void runCycle(ServerPlayer player) {
        IGrid grid = getMainNode().getGrid();
        if (grid == null) {
            return;
        }
        // 用网格的存量缓存：每秒一次抽样不值得为整个网络重建一份 KeyCounter，
        // 缓存由存储服务在写入时失效、下次读取时重建，抽样只关心「有哪些种类」，晚一拍无妨。
        KeyCounter available = grid.getStorageService().getCachedInventory();
        for (AEItemKey key : sample(available)) {
            ItemStack stack = key.getReadOnlyStack();
            if (stack.isEmpty()) {
                continue;
            }
            String signature = ScannerLedger.signature(stack);
            if (ledger.contains(signature)) {
                continue;
            }
            ScanTarget target = ScanTarget.stack(stack);
            if (!ScanningManager.isStillScannable(player, target)) {
                // 绑定者早就认识这件东西（或它本来就没有要素）：直接进名单，不产生知识。
                ledger.add(signature);
                continue;
            }
            if (ScanningManager.scanSilently(player, List.of(target))) {
                learned++;
                ledger.add(signature);
            }
            // 扫描被拒（复合要素的组件还没认识）：不进名单，下一轮再试。
        }
        setChanged();
    }

    /**
     * 从网格现有物品里按蓄水池抽样抽 {@value #SAMPLE_SIZE} 个种类。
     *
     * <p>先收集再洗牌会为一个大网络分配整份列表，这里只保留 64 个候选、边遍历边替换，
     * 内存与网络规模无关。</p>
     */
    private List<AEItemKey> sample(KeyCounter available) {
        List<AEItemKey> picked = new ArrayList<>(SAMPLE_SIZE);
        RandomSource random = level == null ? RandomSource.create() : level.getRandom();
        int seen = 0;
        for (AEKey key : available.keySet()) {
            if (!(key instanceof AEItemKey item) || item.getReadOnlyStack().isEmpty()) {
                continue;
            }
            seen++;
            if (picked.size() < SAMPLE_SIZE) {
                picked.add(item);
            } else {
                int slot = random.nextInt(seen);
                if (slot < SAMPLE_SIZE) {
                    picked.set(slot, item);
                }
            }
        }
        return picked;
    }

    private @Nullable ServerPlayer resolveOwner() {
        if (owner == null || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getServer().getPlayerList().getPlayer(owner);
    }

    private void setActive(boolean value) {
        if (active == value) {
            return;
        }
        active = value;
        syncClientState();
    }

    // ---- 存档与同步 ----

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        super.saveAdditional(data, registries);
        if (owner != null) {
            data.putUUID(TAG_OWNER, owner);
        }
        data.putString(TAG_OWNER_NAME, ownerName);
        data.putLong(TAG_LEARNED, learned);
        ItemStack lens = lensSlot.getItem(0);
        if (!lens.isEmpty()) {
            data.put(TAG_LENS, lens.save(registries));
        }
        ledger.write(data);
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        owner = data.hasUUID(TAG_OWNER) ? data.getUUID(TAG_OWNER) : null;
        ownerName = data.getString(TAG_OWNER_NAME);
        learned = data.getLong(TAG_LEARNED);
        Tag lens = data.get(TAG_LENS);
        lensSlot.setItem(0, lens instanceof CompoundTag lensTag
                ? ItemStack.parseOptional(registries, lensTag)
                : ItemStack.EMPTY);
        ledger.read(data);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        writeClientState(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        readClientState(tag);
    }

    @Override
    public void onDataPacket(
            Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(net, packet, registries);
        if (packet.getTag() != null) {
            readClientState(packet.getTag());
        }
    }

    /** 客户端只需要「在不在扫」与「有没有透镜」，名单与计数是存档内容，不进更新包。 */
    private void writeClientState(CompoundTag tag) {
        tag.putBoolean(TAG_ACTIVE, active);
        tag.putBoolean(TAG_HAS_LENS, hasLens());
    }

    private void readClientState(CompoundTag tag) {
        active = tag.getBoolean(TAG_ACTIVE);
        // 透镜本身不随包同步，用一个布尔告诉渲染器要不要画。
        clientHasLens = tag.getBoolean(TAG_HAS_LENS);
    }

    private void syncClientState() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
