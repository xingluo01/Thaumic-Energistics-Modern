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
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisStorageAddon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
        return new TickingRequest(20, 20, false);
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
        if (!(level instanceof ServerLevel)) {
            return;
        }
        if (getConfig().getKey(0) != VisKey.INSTANCE) {
            getConfig().setStack(0, new GenericStack(VisKey.INSTANCE, 1));
        }

        int percent = (int) Math.max(1L, Math.min(100L, getReportingValue()));
        int base = AuraHelper.getAuraBase(level, getBlockEntity().getBlockPos());
        if (base <= 0) {
            return;
        }
        float current = AuraHelper.getVis(level, getBlockEntity().getBlockPos());
        float target = base * percent / 100.0F;

        IGrid grid = getMainNode().getGrid();
        if (grid == null) {
            return;
        }
        MEStorage storage = grid.getStorageService().getInventory();
        IEnergySource energy = grid.getEnergyService();
        IActionSource source = IActionSource.ofMachine(this);

        if (extractsFromAura()) {
            modern$extract(level, current, target, storage, energy, source);
        } else {
            modern$release(level, current, target, storage, energy, source);
        }
    }

    /** 环境高于目标：把多出的部分转成 Vis 存进网络。 */
    private void modern$extract(
            Level level,
            float current,
            float target,
            MEStorage storage,
            IEnergySource energy,
            IActionSource source) {
        if (current <= target) {
            return;
        }
        int wanted = Math.round((current - target) * 100.0F);
        if (wanted <= 0) {
            return;
        }
        long accepted = StorageHelper.poweredInsert(
                energy, storage, VisKey.INSTANCE, wanted, source, Actionable.SIMULATE);
        if (accepted <= 0) {
            return;
        }
        float drained = AuraHelper.drainVis(level, getBlockEntity().getBlockPos(), accepted / 100.0F, false);
        long actual = Math.round(drained * 100.0F);
        if (actual > 0) {
            StorageHelper.poweredInsert(energy, storage, VisKey.INSTANCE, actual, source);
        }
    }

    /** 环境低于目标：从网络取 Vis 补进环境，取多少补多少，不超容量。 */
    private void modern$release(
            Level level,
            float current,
            float target,
            MEStorage storage,
            IEnergySource energy,
            IActionSource source) {
        if (current >= target) {
            return;
        }
        float room = Math.min(target - current, AuraHelper.capacityRemaining(level, getBlockEntity().getBlockPos()));
        int wanted = Math.round(room * 100.0F);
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
            AuraHelper.addVis(level, getBlockEntity().getBlockPos(), taken / 100.0F);
        }
    }
}
