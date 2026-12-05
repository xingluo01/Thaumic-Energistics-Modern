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
import appeng.api.stacks.GenericStack;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.PartModel;
import appeng.parts.automation.StorageLevelEmitterPart;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKeyType;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisStorageAddon;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * 灵气释放器/汲取器的共同部分。
 *
 * <p>两者都复用 AE2 标准发信器的菜单与界面：右侧配置槽锁定为 Vis，唯一的数字输入
 * 表示灵气百分比目标（1~100）。每 20 tick 比一次环境灵气百分比，释放器从网络补到目标，
 * 汲取器把高于目标的部分抽回网络。</p>
 */
public abstract class AbstractVisAuraPart extends StorageLevelEmitterPart implements IGridTickable {

    /** 外壳与状态灯模型都取自本模组资源，替换美术时无需覆盖 AE2 命名空间。 */
    public static final ResourceLocation MODEL_BASE = ThaumicEnergisticsModern.id("parts/vis_aura_base");
    public static final ResourceLocation MODEL_OFF = ThaumicEnergisticsModern.id("parts/vis_aura_off");
    public static final ResourceLocation MODEL_ON = ThaumicEnergisticsModern.id("parts/vis_aura_on");
    public static final ResourceLocation MODEL_HAS_CHANNEL =
            ThaumicEnergisticsModern.id("parts/vis_aura_has_channel");
    private static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE, MODEL_OFF);
    private static final IPartModel MODELS_ON = new PartModel(MODEL_BASE, MODEL_ON);
    private static final IPartModel MODELS_HAS_CHANNEL = new PartModel(MODEL_BASE, MODEL_HAS_CHANNEL);

    protected AbstractVisAuraPart(IPartItem<?> partItem) {
        super(partItem);
        getMainNode().addService(IGridTickable.class, this);
        getConfig().addFilter(VisKey.INSTANCE);
        getConfig().setStack(0, new GenericStack(VisKey.INSTANCE, 1));
    }

    /** true = 汲取环境灵气进网络；false = 从网络释放灵气到环境。 */
    protected abstract boolean extractsFromAura();

    /** 比对间隔，单位 tick。拓展版把它压到 5，普通版保持 20。 */
    protected int tickInterval() {
        return 20;
    }

    /**
     * 作用半径，单位为区块。0 = 只管自己所处的区块，1 = 以自身为中心的 3×3 共 9 个区块。
     */
    protected int chunkRadius() {
        return 0;
    }

    /** 界面标题的语言键。 */
    public abstract String menuTitleKey();

    /** 父类默认打开 AE2 自己的发信器菜单；这里换成绑定了精简界面的那份。 */
    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (!isClientSide()) {
            MenuOpener.open(VisStorageAddon.VIS_AURA_MENU.get(), player, MenuLocators.forPart(this));
        }
        return true;
    }

    @Override
    public IPartModel getStaticModels() {
        if (isActive() && isPowered()) {
            return MODELS_HAS_CHANNEL;
        }
        return isPowered() ? MODELS_ON : MODELS_OFF;
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        int interval = tickInterval();
        return new TickingRequest(interval, interval, false);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        if (!isClientSide() && getMainNode().isActive()) {
            modern$balanceAura();
        }
        return TickRateModulation.SAME;
    }

    private void modern$balanceAura() {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (getConfig().getKey(0) != VisKey.INSTANCE) {
            getConfig().setStack(0, new GenericStack(VisKey.INSTANCE, 1));
        }

        int percent = (int) Math.max(1L, Math.min(100L, getReportingValue()));

        IGrid grid = getMainNode().getGrid();
        if (grid == null) {
            return;
        }
        MEStorage storage = grid.getStorageService().getInventory();
        IEnergySource energy = grid.getEnergyService();
        IActionSource source = IActionSource.ofMachine(this);

        BlockPos center = getBlockEntity().getBlockPos();
        ChunkPos origin = new ChunkPos(center);
        int radius = chunkRadius();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = origin.x + dx;
                int cz = origin.z + dz;
                // 未加载的区块没有灵气数据可读，跳过而不是强行加载它。
                if ((dx != 0 || dz != 0) && !serverLevel.hasChunk(cx, cz)) {
                    continue;
                }
                // 中心区块用自身坐标，其余取该区块的中心点，命中同一个灵气区块数据。
                BlockPos pos = (dx == 0 && dz == 0)
                        ? center
                        : new ChunkPos(cx, cz).getMiddleBlockPosition(center.getY());
                modern$balanceChunk(serverLevel, pos, percent, storage, energy, source);
            }
        }
    }

    /** 平衡单个区块：每个区块各自比对自己的基准灵气量，互不影响。 */
    private void modern$balanceChunk(
            Level level,
            BlockPos pos,
            int percent,
            MEStorage storage,
            IEnergySource energy,
            IActionSource source) {
        int base = AuraHelper.getAuraBase(level, pos);
        if (base <= 0) {
            return;
        }
        float current = AuraHelper.getVis(level, pos);
        float target = base * percent / 100.0F;

        if (extractsFromAura()) {
            modern$extract(level, pos, current, target, storage, energy, source);
        } else {
            modern$release(level, pos, current, target, storage, energy, source);
        }
    }

    /** 环境高于目标：把多出的部分转成 Vis 存进网络。 */
    private void modern$extract(
            Level level,
            BlockPos pos,
            float current,
            float target,
            MEStorage storage,
            IEnergySource energy,
            IActionSource source) {
        if (current <= target) {
            return;
        }
        int wanted = Math.round((current - target) * VisKeyType.STORAGE_UNITS_PER_VIS);
        if (wanted <= 0) {
            return;
        }
        long accepted = StorageHelper.poweredInsert(
                energy, storage, VisKey.INSTANCE, wanted, source, Actionable.SIMULATE);
        if (accepted <= 0) {
            return;
        }
        float drained = AuraHelper.drainVis(level, pos, accepted / (float) VisKeyType.STORAGE_UNITS_PER_VIS, false);
        long actual = Math.round(drained * VisKeyType.STORAGE_UNITS_PER_VIS);
        if (actual <= 0) {
            return;
        }
        // 插入可能因能量不足或网络满而少收；没存进去的那部分必须回灌环境，否则凭空消失。
        long stored = StorageHelper.poweredInsert(energy, storage, VisKey.INSTANCE, actual, source);
        if (stored < actual) {
            AuraHelper.addVis(level, pos, (actual - stored) / (float) VisKeyType.STORAGE_UNITS_PER_VIS);
        }
    }

    /** 环境低于目标：从网络取 Vis 补进环境，取多少补多少，不超容量。 */
    private void modern$release(
            Level level,
            BlockPos pos,
            float current,
            float target,
            MEStorage storage,
            IEnergySource energy,
            IActionSource source) {
        if (current >= target) {
            return;
        }
        float room = Math.min(target - current, AuraHelper.capacityRemaining(level, pos));
        int wanted = Math.round(room * VisKeyType.STORAGE_UNITS_PER_VIS);
        if (wanted <= 0) {
            return;
        }
        long extracted = StorageHelper.poweredExtraction(
                energy, storage, VisKey.INSTANCE, wanted, source, Actionable.SIMULATE);
        if (extracted <= 0) {
            return;
        }
        long taken = StorageHelper.poweredExtraction(energy, storage, VisKey.INSTANCE, extracted, source);
        if (taken > 0) {
            AuraHelper.addVis(level, pos, taken / (float) VisKeyType.STORAGE_UNITS_PER_VIS);
        }
    }
}
