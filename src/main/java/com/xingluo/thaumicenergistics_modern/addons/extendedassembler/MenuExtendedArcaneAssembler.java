package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.crafting.IPatternDetails;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.implementations.UpgradeableMenu;
import appeng.menu.interfaces.IProgressProvider;
import appeng.menu.slot.AppEngSlot;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternDetails;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 拓展奥术装配室菜单：8 页并行单元共用一套坐标，只有当前页的槽位启用。
 *
 * <p>分页四件套照抄高效分子装配室：{@code @GuiSync page} + 客户端动作 + {@code showPage()} +
 * {@code onServerDataSync} 里提前应用页面。最后一个钩子不能省——服务端字段包先于槽位包到达，
 * 槽位包落地时若页面还没切换，{@code AppEngSlot#set} 会把内容丢掉。</p>
 */
public class MenuExtendedArcaneAssembler extends UpgradeableMenu<BlockEntityExtendedArcaneAssembler>
        implements IProgressProvider {

    public static final MenuType<MenuExtendedArcaneAssembler> TYPE = MenuTypeBuilder
            .create(MenuExtendedArcaneAssembler::new, BlockEntityExtendedArcaneAssembler.class)
            .buildUnregistered(ResourceLocation.fromNamespaceAndPath(
                    "thaumicenergistics_modern", "extended_arcane_assembler"));

    @GuiSync(10)
    public int page;

    @GuiSync(11)
    public int craftProgress;

    /** 当前页解码出的样板是否非空；元始槽的启用与图标都靠它。 */
    @GuiSync(12)
    public boolean pageHasPattern;

    /** 当前这页有没有正在执行的任务（含供应器推来、客户端解不出样板的那种）。 */
    @GuiSync(14)
    public boolean pageExecuting;

    /** 4 个装备槽累计的 Vis 减免百分点，画在产物槽下方。 */
    @GuiSync(15)
    public int gearDiscount;

    @GuiSync(20)
    public int cost0;
    @GuiSync(21)
    public int cost1;
    @GuiSync(22)
    public int cost2;
    @GuiSync(23)
    public int cost3;
    @GuiSync(24)
    public int cost4;
    @GuiSync(25)
    public int cost5;

    public MenuExtendedArcaneAssembler(int id, Inventory playerInventory,
            BlockEntityExtendedArcaneAssembler host) {
        super(TYPE, id, playerInventory, host);
        registerClientAction("next_page", () -> setPage(page + 1));
        registerClientAction("previous_page", () -> setPage(page - 1));
        showPage();
    }

    @Override
    protected void setupConfig() {
        var host = getHost();
        for (int page = 0; page < ExtendedAssemblerSlots.PAGES; page++) {
            var unit = host.unit(page);

            for (int i = 0; i < ExtendedAssemblerUnit.GRID_SIZE; i++) {
                addSlot(new ExtendedAssemblerSlots.GridSlot(this, unit.grid(), i, page),
                        ExtendedAssemblerSlots.GRID[page]);
            }

            for (int i = 0; i < 3; i++) {
                addSlot(new ExtendedAssemblerSlots.PrimalSlot(this, unit.primalDisplay(), i, page),
                        ExtendedAssemblerSlots.PRIMAL_LEFT[page]);
            }
            for (int i = 0; i < 3; i++) {
                addSlot(new ExtendedAssemblerSlots.PrimalSlot(this, unit.primalDisplay(), 3 + i, page),
                        ExtendedAssemblerSlots.PRIMAL_RIGHT[page]);
            }

            addSlot(new ExtendedAssemblerSlots.PatternSlot(this, unit.patternInv()),
                    ExtendedAssemblerSlots.PATTERN[page]);
            addSlot(new ExtendedAssemblerSlots.PageOutputSlot(unit.output(), page),
                    SlotSemantics.MACHINE_OUTPUT);
        }

        for (int i = 0; i < BlockEntityExtendedArcaneAssembler.GEAR_SLOTS; i++) {
            addSlot(new ExtendedAssemblerSlots.GearSlot(host.gearInv(), i), ExtendedAssemblerSlots.GEAR);
        }
        addSlot(new ExtendedAssemblerSlots.WandSlot(host.wandInv()), ExtendedAssemblerSlots.WAND);
    }

    @Override
    public void broadcastChanges() {
        page = ExtendedAssemblerSlots.clampUnit(page);
        craftProgress = getHost().unitProgress(page);
        gearDiscount = getHost().gearDiscountPercent();
        syncPageState(page);
        setCostFields(getHost().unitCosts(page));
        standardDetectAndSendChanges();
    }

    /**
     * 把「这一页现在长什么样」算成几个标量同步给客户端：有没有样板、哪些格子可用、是不是在跑。
     *
     * <p>判定口径照 AE2 {@code MolecularAssemblerPatternSlot#isSlotEnabled}：格里有东西就永远可用
     * （否则拿不出来），空槽才看样板有没有用到它。区别只在于这里由服务端算——服务端手上一定有
     * {@code plan}，客户端未必。</p>
     */
    private void syncPageState(int requestedPage) {
        ModernArcanePatternDetails details = getHost().currentPattern(requestedPage);
        pageExecuting = getHost().isUnitExecuting(requestedPage);
        pageHasPattern = details != null || pageExecuting;
    }

    @Override
    public void onServerDataSync(it.unimi.dsi.fastutil.shorts.ShortSet updatedFields) {
        super.onServerDataSync(updatedFields);
        showPage();
    }

    public void setPage(int requested) {
        page = ExtendedAssemblerSlots.clampUnit(requested);
        showPage();
        resyncSlots();
    }

    /**
     * 翻页后把槽位内容整份重发一遍。
     *
     * <p>非当前页的槽位是禁用状态：{@code AppEngSlot#getItem} 在禁用时返回空，客户端在这种
     * 状态下收到的槽位包会被 {@code set} 丢掉。禁用期间客户端手里一直是空的，只切页不重发，
     * 切过去看到的就是一页空格子——「只有第一页看得见」正是这个成因。</p>
     *
     * <p>先 {@code broadcastChanges()} 把 {@code page} 字段推给客户端，再发整份内容：
     * 客户端要先启用新页的槽位，内容才落得进去；两条包同连接有序，顺序不会反。</p>
     */
    private void resyncSlots() {
        if (isClientSide()) {
            return;
        }
        broadcastChanges();
        if (getPlayer() instanceof ServerPlayer player) {
            player.connection.send(new ClientboundContainerSetContentPacket(
                    containerId, incrementStateId(), getItems(), getCarried()));
        }
    }

    public void nextPage() {
        sendClientAction("next_page");
    }

    public void previousPage() {
        sendClientAction("previous_page");
    }

    public int getPage() {
        return page;
    }

    public int getMaxPage() {
        return ExtendedAssemblerSlots.PAGES;
    }

    public int getPrimalCost(int index) {
        return costAt(index);
    }

    /**
     * 六要素费用的唯一写入口。GuiSync 只同步标量字段，数组没法直接注解，
     * 所以字段仍是 6 个；新增/调整要素时只改这一个方法与 {@link #costAt}。
     */
    private void setCostFields(int[] costs) {
        cost0 = costs[0];
        cost1 = costs[1];
        cost2 = costs[2];
        cost3 = costs[3];
        cost4 = costs[4];
        cost5 = costs[5];
    }

    /** 与 {@link #setCostFields} 对称的读入口。 */
    private int costAt(int index) {
        return switch (index) {
            case 0 -> cost0;
            case 1 -> cost1;
            case 2 -> cost2;
            case 3 -> cost3;
            case 4 -> cost4;
            case 5 -> cost5;
            default -> 0;
        };
    }

    /** 指定页的解码样板；槽位遮盖与输入校验都靠它判断「这一页有没有在跑的东西」。 */
    public ModernArcanePatternDetails currentPattern(int requestedPage) {
        return getHost().currentPattern(requestedPage);
    }

    /** 当前页的 9 格合成区是否接受该物品。 */
    public boolean isValidItemForSlot(int requestedPage, int slotIndex, ItemStack stack) {
        ModernArcanePatternDetails details = getHost().currentPattern(requestedPage);
        if (details == null) {
            return false;
        }
        ThEArcanePattern pattern = details.pattern();
        if (slotIndex < 0 || slotIndex >= pattern.grid().size() || pattern.grid().get(slotIndex).isEmpty()) {
            return false;
        }
        TagKey<Item> tag = pattern.cellTag(slotIndex);
        if (tag != null && stack.is(tag)) {
            return true;
        }
        for (ItemStack option : pattern.cellChoices(slotIndex)) {
            if (ItemStack.isSameItemSameComponents(option, stack)) {
                return true;
            }
        }
        // 替换料在格里是包装栈（流体/源质），不是样板声明的那个物品。不认它，机器刚摆好的
        // 替换料会被槽位校验画成红色非法格——看着就像替换没生效。
        IPatternDetails.IInput input = details.inputForCell(slotIndex);
        return input != null && AssemblerSubstitution.isPlacedInput(input, stack, playerLevel());
    }

    public Level playerLevel() {
        return getPlayer().level();
    }

    /**
     * 只启用当前页；装备、法杖、升级与玩家背包不受影响。
     *
     * <p>槽位不在字段里缓存：{@code setupConfig()} 由 {@code UpgradeableMenu} 的构造器调用，
     * 那时子类字段初始化还没跑（Java 里 super 先于字段初始化），任何在字段初始化器里建的 List
     * 都还是 null，装配室一开界面就 NPE。这里直接从语义表里取，规避构造顺序。</p>
     */
    public void showPage() {
        page = ExtendedAssemblerSlots.clampUnit(page);
        for (int i = 0; i < ExtendedAssemblerSlots.PAGES; i++) {
            boolean enabled = i == page;
            setSlotsEnabled(ExtendedAssemblerSlots.GRID[i], enabled);
            setSlotsEnabled(ExtendedAssemblerSlots.PRIMAL_LEFT[i], enabled);
            setSlotsEnabled(ExtendedAssemblerSlots.PRIMAL_RIGHT[i], enabled);
            setSlotsEnabled(ExtendedAssemblerSlots.PATTERN[i], enabled);
        }
        // 8 个输出槽共用 MACHINE_OUTPUT 一条语义，只能按槽位自己记的页号挑。
        for (Slot slot : slotsOrEmpty(SlotSemantics.MACHINE_OUTPUT)) {
            if (slot instanceof ExtendedAssemblerSlots.PageOutputSlot output) {
                output.setSlotEnabled(output.page() == page);
            }
        }
    }

    private void setSlotsEnabled(appeng.menu.SlotSemantic semantic, boolean enabled) {
        for (Slot slot : slotsOrEmpty(semantic)) {
            if (slot instanceof AppEngSlot appEngSlot) {
                appEngSlot.setSlotEnabled(enabled);
            }
        }
    }

    private List<Slot> slotsOrEmpty(appeng.menu.SlotSemantic semantic) {
        List<Slot> found = getSlots(semantic);
        return found != null ? found : List.of();
    }

    @Override
    public void onSlotChange(Slot slot) {
        if (slot instanceof ExtendedAssemblerSlots.PatternSlot) {
            for (Slot other : slots) {
                if (other instanceof AppEngSlot appEngSlot) {
                    appEngSlot.resetCachedValidation();
                }
            }
        }
    }

    @Override
    public int getCurrentProgress() {
        return craftProgress;
    }

    @Override
    public int getMaxProgress() {
        return ExtendedAssemblerUnit.PROGRESS_MAX;
    }

    public Component title() {
        return Component.translatable("gui.thaumicenergistics_modern.extended_arcane_assembler");
    }
}
