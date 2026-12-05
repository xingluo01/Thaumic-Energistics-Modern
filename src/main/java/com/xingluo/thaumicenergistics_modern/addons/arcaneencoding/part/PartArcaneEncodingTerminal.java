package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.part;

import appeng.api.inventories.InternalInventory;
import appeng.api.parts.IPartItem;
import appeng.api.parts.IPartModel;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.items.parts.PartModels;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.parts.PartModel;
import appeng.parts.reporting.AbstractTerminalPart;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.beiwu.thaumicenergistics_ce.registry.TECEItems;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.ArcaneEncodingStorage;

/**
 * ME 奥术编码终端：AE2 样板编码终端的外壳，里面装的是知识编码器。
 * 没有编码模式，只有奥术合成一种；编码结果直接写进知识核心，不产出样板物品。
 * 网格归部件自己，与合成终端同理：玩家摆什么网络不能替它决定。
 */
public class PartArcaneEncodingTerminal extends AbstractTerminalPart implements ArcaneEncodingStorage {

    public static final ResourceLocation INV_GRID = ThaumicEnergisticsModern.id("arcane_encoding_terminal_grid");

    public static final ResourceLocation INV_CORE = ThaumicEnergisticsModern.id("arcane_encoding_terminal_core");

    public static final ResourceLocation INV_BLANKS =
            ThaumicEnergisticsModern.id("arcane_encoding_terminal_blanks");

    public static final ResourceLocation INV_PATTERN_OUTPUT =
            ThaumicEnergisticsModern.id("arcane_encoding_terminal_pattern_output");

    @PartModels
    public static final ResourceLocation MODEL_OFF = ThaumicEnergisticsModern.id("parts/arcane_encoding_terminal_off");

    @PartModels
    public static final ResourceLocation MODEL_ON = ThaumicEnergisticsModern.id("parts/arcane_encoding_terminal_on");

    /** 连上网络时那套 1.5 倍亮度的正面覆盖层。 */
    @PartModels
    public static final ResourceLocation MODEL_HAS_CHANNEL =
            ThaumicEnergisticsModern.id("parts/arcane_encoding_terminal_has_channel");

    public static final List<ResourceLocation> MODEL_LOCATIONS =
            List.of(MODEL_OFF, MODEL_ON, MODEL_HAS_CHANNEL);

    /**
     * 正面那三层只是发光层，壳体另外由 {@code ae2:part/display_base} 提供：
     * 它带 monitor_sides / monitor_back / monitor_front 六个面，末端显示器、终端、
     * 样板编码终端全都是这么拼的。少了这一层就只剩一张悬空的贴图，
     * 侧面和背面直接透到线缆上。
     */
    private static final IPartModel MODELS_OFF = new PartModel(MODEL_BASE, MODEL_OFF, MODEL_STATUS_OFF);
    private static final IPartModel MODELS_ON = new PartModel(MODEL_BASE, MODEL_ON, MODEL_STATUS_ON);
    private static final IPartModel MODELS_HAS_CHANNEL =
            new PartModel(MODEL_BASE, MODEL_HAS_CHANNEL, MODEL_STATUS_HAS_CHANNEL);

    public static final int GRID_SIZE = 9;

    public static final int CORE_SLOT = 0;

    private final AppEngInternalInventory grid = new AppEngInternalInventory(this, GRID_SIZE);

    private final AppEngInternalInventory core = new AppEngInternalInventory(this, 1);

    /** 标准模式的空白样板与编码产物。和网格同理存在部件里，关界面不会丢货。 */
    private final AppEngInternalInventory blanks = new AppEngInternalInventory(this, 1);

    private final AppEngInternalInventory patternOutput = new AppEngInternalInventory(this, 1);

    /**
     * 不设升级槽：源质访问卡退场后，编码终端没有任何可用卡
     * （vis 连接卡只对合成终端有意义，编码不付 vis）。留一个空槽只会让人以为漏装了什么。
     */
    private final IUpgradeInventory upgrades =
            UpgradeInventories.forMachine(getPartItem(), UPGRADE_SLOTS, this::onUpgradesChanged);

    /** 固定 0：槽位一旦要恢复，改这里；AE2 的升级库存支持 0 槽。 */
    public static final int UPGRADE_SLOTS = 0;

    /** 被选中的知识核心样板下标；-1 表示没有选中。 */
    private int selectedPattern = -1;

    /** 编码模式，默认知识核心模式；存档里只存 {@link ArcaneEncodingMode#id()}。 */
    private ArcaneEncodingMode mode = ArcaneEncodingMode.KNOWLEDGE_CORE;

    /** 两个编码开关，默认都开；存在部件上，关界面再开保持。 */
    private boolean substitution = true;

    private boolean fluidSubstitution = true;

    /** 源质替代默认关；只替换声明过标量的容器。 */
    private boolean essentiaSubstitution;

    public PartArcaneEncodingTerminal(IPartItem<?> partItem) {
        super(partItem);
        getMainNode().setIdlePowerUsage(0.5);
        core.setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(
                    InternalInventory inventory, int slot, ItemStack stack) {
                return stack.is(TECEItems.KNOWLEDGE_CORE.get());
            }
        });
    }

    @Override
    public IPartModel getStaticModels() {
        return selectModel(MODELS_OFF, MODELS_ON, MODELS_HAS_CHANNEL);
    }

    @Override
    public MenuType<?> getMenuType(Player player) {
        // 形态决定菜单类型：知识核心与标准是两套容器，切换形态由菜单自己换类型重开。
        return ArcaneEncodingAddon.menuTypeFor(false, mode);
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (!super.onUseWithoutItem(player, pos) && !player.level().isClientSide) {
            MenuOpener.open(getMenuType(player), player, MenuLocators.forPart(this));
        }
        return true;
    }

    public AppEngInternalInventory grid() {
        return grid;
    }

    public AppEngInternalInventory coreInventory() {
        return core;
    }

    public ItemStack coreStack() {
        return core.getStackInSlot(CORE_SLOT);
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return upgrades;
    }

    /** 卡片进出时 [AE2] 会调这里；部件的内容物留在世界里。 */
    private void onUpgradesChanged() {
        if (getHost() != null) {
            saveChanges();
        }
    }

    @Override
    public int selectedEncodingPattern() {
        return selectedPattern;
    }

    @Override
    public void setSelectedEncodingPattern(int index) {
        this.selectedPattern = index;
        saveChanges();
    }

    @Override
    public ArcaneEncodingMode encodingMode() {
        return mode;
    }

    @Override
    public void setEncodingMode(ArcaneEncodingMode mode) {
        if (this.mode == mode) {
            return;
        }
        this.mode = mode;
        saveChanges();
    }



    @Override
    public boolean encodingSubstitution() {
        return substitution;
    }

    @Override
    public void setEncodingSubstitution(boolean value) {
        if (this.substitution == value) {
            return;
        }
        this.substitution = value;
        saveChanges();
    }

    @Override
    public boolean encodingFluidSubstitution() {
        return fluidSubstitution;
    }

    @Override
    public void setEncodingFluidSubstitution(boolean value) {
        if (this.fluidSubstitution == value) {
            return;
        }
        this.fluidSubstitution = value;
        saveChanges();
    }

    @Override
    public boolean encodingEssentiaSubstitution() {
        return essentiaSubstitution;
    }

    @Override
    public void setEncodingEssentiaSubstitution(boolean value) {
        if (this.essentiaSubstitution == value) {
            return;
        }
        this.essentiaSubstitution = value;
        saveChanges();
    }

    @Override
    public InternalInventory encodingGrid() {
        return grid;
    }

    @Override
    public InternalInventory encodingBlankPatterns() {
        return blanks;
    }

    @Override
    public InternalInventory encodingPatternOutput() {
        return patternOutput;
    }

    @Override
    public InternalInventory encodingCore() {
        return core;
    }

    @Override
    public InternalInventory getSubInventory(ResourceLocation id) {
        if (id.equals(INV_GRID)) {
            return grid;
        }
        if (id.equals(INV_CORE)) {
            return core;
        }
        if (id.equals(INV_BLANKS)) {
            return blanks;
        }
        if (id.equals(INV_PATTERN_OUTPUT)) {
            return patternOutput;
        }
        return super.getSubInventory(id);
    }

    @Override
    public void addAdditionalDrops(List<ItemStack> drops, boolean wrenched) {
        super.addAdditionalDrops(drops, wrenched);
        for (ItemStack stack : grid) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        for (ItemStack stack : core) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        // 标准模式的两格也要掉：空白样板与还没取走的奥术样板都是真物品。
        for (ItemStack stack : blanks) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        for (ItemStack stack : patternOutput) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        // 升级槽里的卡也得掉：部件被捧下来时，里面的访问卡无处可存。
        for (ItemStack stack : upgrades) {
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        grid.clear();
        core.clear();
        blanks.clear();
        patternOutput.clear();
        upgrades.clear();
        selectedPattern = -1;
        mode = ArcaneEncodingMode.KNOWLEDGE_CORE;
        substitution = true;
        fluidSubstitution = true;
        essentiaSubstitution = false;
    }

    @Override
    public void readFromNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.readFromNBT(data, registries);
        grid.readFromNBT(data, "grid", registries);
        core.readFromNBT(data, "core", registries);
        blanks.readFromNBT(data, "blanks", registries);
        patternOutput.readFromNBT(data, "patternOutput", registries);
        upgrades.readFromNBT(data, "upgrades", registries);
        selectedPattern = data.getInt("selectedPattern");
        mode = ArcaneEncodingMode.byValue(data.getInt("encodingMode"));
        substitution = !data.contains("substitution") || data.getBoolean("substitution");
        fluidSubstitution = !data.contains("fluidSubstitution") || data.getBoolean("fluidSubstitution");
        essentiaSubstitution = data.getBoolean("essentiaSubstitution");
    }

    @Override
    public void writeToNBT(CompoundTag data, HolderLookup.Provider registries) {
        super.writeToNBT(data, registries);
        grid.writeToNBT(data, "grid", registries);
        core.writeToNBT(data, "core", registries);
        blanks.writeToNBT(data, "blanks", registries);
        patternOutput.writeToNBT(data, "patternOutput", registries);
        upgrades.writeToNBT(data, "upgrades", registries);
        data.putInt("selectedPattern", selectedPattern);
        data.putInt("encodingMode", mode.value());
        data.putBoolean("substitution", substitution);
        data.putBoolean("fluidSubstitution", fluidSubstitution);
        data.putBoolean("essentiaSubstitution", essentiaSubstitution);
    }
}
