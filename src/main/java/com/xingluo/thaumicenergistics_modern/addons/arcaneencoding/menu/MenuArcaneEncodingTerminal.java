package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.ITerminalHost;
import appeng.api.upgrades.Upgrades;
import appeng.api.storage.StorageHelper;
import appeng.core.definitions.AEItems;
import appeng.menu.MenuOpener;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.menu.locator.MenuHostLocator;
import appeng.menu.me.common.IncrementalUpdateHelper;
import appeng.menu.slot.AppEngSlot;
import appeng.menu.slot.FakeSlot;
import appeng.menu.slot.PatternTermSlot;
import appeng.menu.slot.RestrictedInputSlot;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import appeng.util.inv.filter.IAEItemFilter;
import java.util.ArrayList;
import java.util.Collections;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import com.beiwu.thaumicenergistics_ce.inventory.HandlerKnowledgeCore;
import com.beiwu.thaumicenergistics_ce.menu.MenuEssentiaTerminalBase;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.beiwu.thaumicenergistics_ce.registry.TECEItems;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneCrystalFill;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcanePatternFlags;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.part.PartArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.SpecialCraftingPattern;

/**
 * ME 奥术编码终端的菜单。
 * 没有编码模式：网格只按奥术合成解析，编码结果写进知识核心，不产出样板物品。
 * 知识核心里的样板以只读槽位常驻在右侧，点击选中；网格为空时按编码按钮删除选中项。
 * 成本模型与知识编码器一致：样板自带 vis 与晶体需求，编码本身不额外扣费。
 */
public class MenuArcaneEncodingTerminal extends MenuEssentiaTerminalBase implements InternalInventoryHost {

    public static final int GRID_SIZE = PartArcaneEncodingTerminal.GRID_SIZE;

    public static final int PATTERN_COLUMNS = 3;

    public static final int PATTERN_ROWS = 7;

    public static final int PATTERN_SLOTS = PATTERN_COLUMNS * PATTERN_ROWS;

    /** 知识核心的 21 个样板槽，只读展示，点击选中。 */
    public static final SlotSemantic CORE_PATTERNS =
            SlotSemantics.register("THAUMICENERGISTICS_MODERN_CORE_PATTERNS", true);

    /**
     * 知识核心槽自己的语义。不能借用 AE2 的 {@code STORAGE}：那个语义是终端物品列表用的，
     * 在样式文档里对它写 {@code hidden} 会连物品列表一起关掉。
     */
    public static final SlotSemantic CORE_SLOT =
            SlotSemantics.register("THAUMICENERGISTICS_MODERN_CORE_SLOT", false, 100);

    /** 客户端动作：编码网格，或在网格为空时删除选中样板。 */
    private static final String ACTION_ENCODE = "encode";

    /** 客户端动作：清空编码网格。 */
    private static final String ACTION_CLEAR = "clear";

    /** 客户端动作：选中核心里的某个样板，-1 取消选中。 */
    private static final String ACTION_SELECT = "selectPattern";

    /** 客户端动作：切换「允许替代品」。 */
    private static final String ACTION_SET_SUBSTITUTION = "setSubstitution";

    /** 客户端动作：切换「允许流体替代」。 */
    private static final String ACTION_SET_FLUID_SUBSTITUTION = "setFluidSubstitution";
    private static final String ACTION_SET_ESSENTIA_SUBSTITUTION = "setEssentiaSubstitution";

    /** 客户端动作：切换编码模式。 */
    private static final String ACTION_SET_MODE = "setMode";

    /** 客户端动作：界面重建后请服务端补一次全量物品列表。 */
    private static final String ACTION_REFRESH_REPO = "refreshRepo";

    /** 标准模式下空白样板槽维持的数量：少于这个数就从网络补，槽本身仍按原版上限 64 堆叠。 */
    private static final int BLANK_KEEP = 4;

    /** 网络里没货时的重试间隔（tick），免得每帧都去摸一次网络。 */
    private static final int BLANK_RETRY_TICKS = 20;

    public static final int STATUS_READY = 0;
    public static final int STATUS_ENCODED = 1;
    public static final int STATUS_NO_RECIPE = 2;
    public static final int STATUS_CORE_FULL = 3;
    public static final int STATUS_ALREADY_STORED = 4;
    public static final int STATUS_NO_CORE = 6;
    public static final int STATUS_GRID_EMPTY = 7;
    /** 标准模式：空白样板槽空了，编码不出来。 */
    public static final int STATUS_NO_BLANK = 8;
    /** 标准模式：上一张奥术样板还没取走，产物槽被占着。 */
    public static final int STATUS_OUTPUT_FULL = 9;

    /** 标准模式：空网格按编码把产物槽的奥术样板退回空白后回传。 */
    public static final int STATUS_RESET_BLANK = 10;

    /** 标准模式：产物槽里的奥术样板载回编码格，可改后重新编码。 */
    public static final int STATUS_LOADED = 11;
    /** 与知识编码器同值：状态码是对外协议，不要各写一套。 */
    public static final int STATUS_RESEARCH_LOCKED = 5;

    /** 网格、核心与选中项的宿主：线缆部件或无线终端物品。 */
    private final @Nullable ArcaneEncodingStorage storage;

    private final AppEngInternalInventory gridFallback = new AppEngInternalInventory(this, GRID_SIZE);

    private final AppEngInternalInventory coreFallback = new AppEngInternalInventory(this, 1);

    private final AppEngInternalInventory blanksFallback = new AppEngInternalInventory(this, 1);

    private final AppEngInternalInventory outputFallback = new AppEngInternalInventory(this, 1);

    private final InternalInventory grid;

    private final InternalInventory core;

    /** 标准模式的空白样板槽与编码产物槽；知识核心模式下两格都隐藏。 */
    private final InternalInventory blanks;

    private final InternalInventory patternOutput;

    /** 知识核心槽、空白样板槽、产物槽与 21 格镜像，按模式切换显隐。 */
    private AppEngSlot coreSlot;

    private AppEngSlot blankSlot;

    private AppEngSlot outputSlot;

    private final List<AppEngSlot> mirrorSlots = new ArrayList<>(PATTERN_SLOTS);

    /** 核心样板镜像：服务端每帧按核心内容刷新，客户端只负责画。 */
    private final AppEngInternalInventory patterns = new AppEngInternalInventory(this, PATTERN_SLOTS);

    private final List<FakeSlot> gridSlots = new ArrayList<>(GRID_SIZE);

    /** 配方产物预览。和 AE2 合成编码页一样是只读展示槽，内容由菜单自己算。 */
    private final PatternTermSlot resultSlot;

    /** 上一次算预览时的网格签名，网格没动就不重翻配方表。 */
    private int lastPreviewSignature = Integer.MIN_VALUE;

    @appeng.menu.guisync.GuiSync(300)
    public int selectedPattern = -1;

    @appeng.menu.guisync.GuiSync(301)
    public int status = STATUS_READY;

    @appeng.menu.guisync.GuiSync(302)
    public boolean hasCore;

    @appeng.menu.guisync.GuiSync(303)
    public int storedPatterns;

    /**
     * 编码时是否把配方材料里的「任意成员」录进样板。关掉的话样板只认它显示的那一个物品。
     * 和 AE2 编码终端一样是本次打开界面的状态，不写进零件。
     */
    @appeng.menu.guisync.GuiSync(304)
    public boolean substitution = true;

    /**
     * 允许流体替代的界面开关。TECE 2.7.6 的样板记录没有对应字段，
     * 因此它只参与界面显示，不改变写进知识核心的内容。
     */
    @appeng.menu.guisync.GuiSync(305)
    public boolean fluidSubstitution = true;

    /**
     * 当前编码模式，取 {@link ArcaneEncodingMode#value()}（1 知识核心 / 2 标准，0 = 还没确定）。客户端只读这个字段决定画什么，
     * 真正的切换走 {@link #setMode(int)} 到服务端落地。
     */
    @appeng.menu.guisync.GuiSync(306)
    public int mode = ArcaneEncodingMode.KNOWLEDGE_CORE.value();

    /** 编码时是否把已声明容器的源质写进样板候选输入。 */
    @appeng.menu.guisync.GuiSync(307)
    public boolean essentiaSubstitution;

    /**
     * 产物预览：服务端算好再同步，客户端只负责画。{@code null} 表示网格里没有能解析的配方。
     * 用 {@code GenericStack} 而不是 {@code ItemStack} 是因为 AE2 的同步字段只认前者。
     */
    @appeng.menu.guisync.GuiSync(308)
    public GenericStack previewOutput;

    /** 预览的 Vis 消耗。 */
    @appeng.menu.guisync.GuiSync(309)
    public int previewVis;

    /**
     * 预览的要素消耗，{@code 注册名=数量} 用分号连起来。数组没有现成的同步字段类型，
     * 用字符串过一遍反而最简单，客户端按注册表还原成图标。
     */
    @appeng.menu.guisync.GuiSync(310)
    public String previewAspects = "";

    private int lastMirroredCore = -1;

    /**
     * 上一次看到的产物槽内容，用来发现「刚放进去一张样板」。
     *
     * <p>存实体而不是哈希：{@code ItemStack} 没有覆写 {@code hashCode}（拿到的是身份哈希），
     * 用它比对会每 tick 都判成「内容变了」，网格就被样板反复覆盖，玩家改不动也清不掉。</p>
     */
    private ItemStack lastOutputStack = ItemStack.EMPTY;

    /** 空白样板补货的重试倒计时，网络没货时用它退避。 */
    private int blankRetryCooldown;

    public MenuArcaneEncodingTerminal(
            MenuType<?> menuType, int id, Inventory playerInventory, ITerminalHost host) {
        super(menuType, id, playerInventory, host);
        this.storage = host instanceof ArcaneEncodingStorage found ? found : null;
        this.grid = storage == null ? gridFallback : storage.encodingGrid();
        this.core = storage == null ? coreFallback : storage.encodingCore();
        this.blanks = storage == null ? blanksFallback : storage.encodingBlankPatterns();
        this.patternOutput = storage == null ? outputFallback : storage.encodingPatternOutput();
        this.lastOutputStack = patternOutput.getStackInSlot(0).copy();

        Player owner = playerInventory.player;
        IAEItemFilter placeholdersTakeNothing = new IAEItemFilter() {
            @Override
            public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
                refusePlaceholderInsert(owner);
                return false;
            }
        };
        gridFallback.setFilter(placeholdersTakeNothing);
        coreFallback.setFilter(placeholdersTakeNothing);
        blanksFallback.setFilter(placeholdersTakeNothing);
        outputFallback.setFilter(placeholdersTakeNothing);

        for (int i = 0; i < GRID_SIZE; i++) {
            FakeSlot slot = new FakeSlot(grid, i);
            slot.setHideAmount(true);
            gridSlots.add((FakeSlot) addSlot(slot, SlotSemantics.CRAFTING_GRID));
        }

        // 产物预览：AE2 的合成编码页把结果画在箭头右边那个框里，位置来自 json 的
        // CRAFTING_RESULT（left 106 / bottom 140），正好在 Vis 读数下面。
        this.resultSlot = new PatternTermSlot();
        addSlot(resultSlot, SlotSemantics.CRAFTING_RESULT);

        this.coreSlot = new AppEngSlot(core, PartArcaneEncodingTerminal.CORE_SLOT) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(TECEItems.KNOWLEDGE_CORE.get());
            }
        };
        addSlot(coreSlot, CORE_SLOT);

        // 标准模式的两格，直接照 AE2 样板编码终端那两格的实现：
        // BLANK_PATTERN 用 RestrictedInputSlot 的 BLANK_PATTERN 类型（只收空白样板，空槽画样板幽灵图标），
        // ENCODED_PATTERN 用 ENCODED_PATTERN 类型并限 1 个。位置由样式文档给，与 AE2 同为 147/165、147/118。
        this.blankSlot = new RestrictedInputSlot(
                RestrictedInputSlot.PlacableItemType.BLANK_PATTERN, blanks, 0);
        addSlot(blankSlot, SlotSemantics.BLANK_PATTERN);

        RestrictedInputSlot encodedSlot =
                new RestrictedInputSlot(RestrictedInputSlot.PlacableItemType.ENCODED_PATTERN, patternOutput, 0) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        // 保留槽位启用与菜单自身的校验：槽被禁用时仍然收下会让人 Shift 塞进来的样板
                        // 被 AppEngSlot.set 静默丢弃（它只在槽启用时写入），样板就凭空少了。
                        if (!isSlotEnabled() || !getMenu().isValidForSlot(this, stack) || stack.isEmpty()) {
                            return false;
                        }
                        // 奥术样板把内容写在 TECE 自己的键里，AE2 的「已编码样板」判定不认它，
                        // 默认规则会连放都放不进来。空白样板与可解析的奥术样板一并放行。
                        if (AEItems.BLANK_PATTERN.is(stack)) {
                            return true;
                        }
                        Level level = filledLevel();
                        return level != null && ThEArcanePattern.ofItem(stack, level.registryAccess()) != null;
                    }
                };
        encodedSlot.setStackLimit(1);
        this.outputSlot = encodedSlot;
        addSlot(encodedSlot, SlotSemantics.ENCODED_PATTERN);

        for (int i = 0; i < PATTERN_SLOTS; i++) {
            AppEngSlot slot = new AppEngSlot(patterns, i) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            };
            // 空槽画 AE2 的空样板水印；以前是屏幕自己遍历槽位补画，槽位图标本身就带这个能力。
            slot.setIcon(appeng.client.gui.Icon.BACKGROUND_BLANK_PATTERN);
            mirrorSlots.add(slot);
            addSlot(slot, CORE_PATTERNS);
        }

        registerClientAction(ACTION_ENCODE, this::encode);
        registerClientAction(ACTION_CLEAR, this::clearGrid);
        registerClientAction(ACTION_SELECT, Integer.class, this::selectPattern);
        registerClientAction(ACTION_SET_SUBSTITUTION, Boolean.class, this::setSubstitution);
        registerClientAction(ACTION_SET_FLUID_SUBSTITUTION, Boolean.class, this::setFluidSubstitution);
        registerClientAction(ACTION_SET_ESSENTIA_SUBSTITUTION, Boolean.class, this::setEssentiaSubstitution);
        registerClientAction(ACTION_SET_MODE, Integer.class, this::setMode);
        registerClientAction(ACTION_REFRESH_REPO, this::refreshRepo);


        // 打开界面时先把模式定下来：客户端也要立刻知道，界面才能一次选中对的样式文档。
        ArcaneEncodingMode initial = storage == null ? ArcaneEncodingMode.KNOWLEDGE_CORE : storage.encodingMode();
        this.mode = initial.value();
        // 两个开关跟模式一样存在宿主上，关界面再开还是上次的选择。
        if (storage != null) {
            this.substitution = storage.encodingSubstitution();
            this.fluidSubstitution = storage.encodingFluidSubstitution();
            this.essentiaSubstitution = storage.encodingEssentiaSubstitution();
        }
        if (!isClientSide()) {
            applyModeSlots(initial);
        }
    }

    /** 当前模式。客户端读同步字段，服务端读宿主，避免两边各算一套。 */
    public ArcaneEncodingMode currentMode() {
        return ArcaneEncodingMode.byValue(mode);
    }

    /**
     * 切模式：先落地到宿主（持久化），再按模式摆槽位。
     * 服务端还要顺带处理空白样板：进标准模式从网络拉 4 个，退回核心模式时把剩的还回去。
     */
    public void setMode(int value) {
        if (isClientSide()) {
            sendClientAction(ACTION_SET_MODE, value);
            return;
        }
        ArcaneEncodingMode target = ArcaneEncodingMode.byValue(value);
        if (storage == null || target == storage.encodingMode()) {
            return;
        }
        if (target == ArcaneEncodingMode.STANDARD) {
            // 先补货再写模式：模式写入会顺手把整份 NBT 推给客户端，
            // 反过来的话客户端会先收到「新模式 + 空样板槽」，看起来就是样板槽空着。
            pullBlankPatterns(BLANK_KEEP);
            storage.setEncodingMode(target);
        } else {
            returnStandardModeItems();
            storage.setEncodingMode(target);
        }
        applyModeSlots(target);
        // 整份容器内容重发一次：切模式会改槽位显隐，而 AppEngSlot.getItem() 对禁用槽返回空栈，
        // 增量同步的「上次发送值」会被污染，导致个别格（如空白样板槽）在客户端一直显示为空。
        resyncSlots();
        status = STATUS_READY;
        broadcastChanges();
        reopenMenu();
    }

    /**
     * 切完模式后由服务端重开菜单，做法同 AE2WTLib 通用终端的换终端。
     *
     * <p>新的 Menu 没有旧的「已发送」基线，首个广播就是全量，可合成但网络里没有存在量的项
     * 自然跟着一起发；不重开的话服务端会拿着新旧一模一样的 craftable 基线算 diff，一个都标不上。</p>
     *
     * <p>拿不到定位器（菜单不是从位置打开的）时直接返回，让原有的就地切换链路生效。</p>
     */
    private void reopenMenu() {
        Player player = getPlayer();
        MenuHostLocator locator = getLocator();
        if (!(player instanceof ServerPlayer serverPlayer) || locator == null) {
            return;
        }
        serverPlayer.closeContainer();
        MenuOpener.open(getType(), serverPlayer, locator);
    }

    /**
     * 按模式开关槽位。服务端是权威：客户端那边由样式文档的 {@code hidden} 驱动，
     * 但文档只会隐藏、不会恢复，所以切回来时还得靠这里把 {@code isSlotEnabled} 打开。
     */
    private void applyModeSlots(ArcaneEncodingMode mode) {
        this.mode = mode.value();
        boolean core = mode == ArcaneEncodingMode.KNOWLEDGE_CORE;
        coreSlot.setSlotEnabled(core);
        blankSlot.setSlotEnabled(!core);
        outputSlot.setSlotEnabled(!core);
        for (AppEngSlot slot : mirrorSlots) {
            slot.setSlotEnabled(core);
        }
    }

    /**
     * 服务端的槽位显隐只由编码模式决定，客户端的隐藏请求一律忽略（只影响它自己那边的渲染）。
     *
     * <p>放行会出事：切模式那一瞬间客户端可能还拿着旧文档，把新模式下要用的槽发成 {@code HIDE_SLOT}，
     * 服务端禁用后没人恢复；而 {@link AppEngSlot#getItem()} 对禁用槽返回空栈，容器同步就会一直
     * 给客户端推「空」，表现正是「标准模式下样板与物品不绘制」。</p>
     */
    /**
     * 知识核心优先插入核心槽。
     *
     * <p>AE2 的默认快速移动会先把玩家侧的物品塞进网络库存：终端插了存储元件时，shift 点击知识核心
     * 会被网络直接收走，核心槽反而空着。这里先试核心槽，插不进去再走默认逻辑。</p>
     */
    @Override
    public ItemStack quickMoveStack(Player player, int idx) {
        if (!isClientSide() && idx >= 0 && idx < slots.size()) {
            Slot slot = slots.get(idx);
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty() && slot != coreSlot && stack.is(TECEItems.KNOWLEDGE_CORE.get())) {
                ItemStack remaining = coreSlot.safeInsert(stack.copy());
                int moved = stack.getCount() - remaining.getCount();
                if (moved > 0) {
                    slot.remove(moved);
                    slot.setChanged();
                    broadcastChanges();
                    // 部分移动时把余量交回，与原版快捷移动的返回约定一致。
                    return slot.getItem();
                }
            }
        }
        return super.quickMoveStack(player, idx);
    }

    @Override
    public void hideSlot(String semantic) {
        if (!isClientSide() && isModeOwnedSemantic(SlotSemantics.get(semantic))) {
            applyModeSlots(currentMode());
            return;
        }
        super.hideSlot(semantic);
    }

    private static boolean isModeOwnedSemantic(@Nullable SlotSemantic semantic) {
        return semantic == CORE_SLOT
                || semantic == SlotSemantics.BLANK_PATTERN
                || semantic == SlotSemantics.ENCODED_PATTERN
                || semantic == CORE_PATTERNS;
    }

    /**
     * 界面靠样式文档的 {@code hidden} 决定这一模式要藏哪些槽，而 AE2 默认不允许客户端隐藏槽位，
     * 必须在这里显式放行这四组。只放行编码终端自己的槽组。
     */
    @Override
    protected boolean canSlotsBeHidden(SlotSemantic semantic) {
        return isModeOwnedSemantic(semantic);
    }

    /**
     * 把整份槽位内容重发一次。
     *
     * <p>槽位被禁用时 {@code AppEngSlot.getItem()} 返回空栈，增量同步据此记下「已发送空」；
     * 之后再启用时如果值恰好一致，就不会补发，客户端那格就永久显示为空。整份重发可以一次性抹平。</p>
     */
    private void resyncSlots() {
        if (!(getPlayer() instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return;
        }
        var items = net.minecraft.core.NonNullList.withSize(slots.size(), ItemStack.EMPTY);
        for (int i = 0; i < slots.size(); i++) {
            items.set(i, slots.get(i).getItem());
        }
        serverPlayer.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket(
                containerId, incrementStateId(), items, getCarried()));
    }

    /** 客户端是否已经拿到过一次物品列表的全量数据。 */
    private boolean clientRepoLoaded;

    /**
     * 界面重建后要补一次全量物品列表。
     *
     * <p>切编码模式会重建界面，而 {@code MEStorageScreen} 在构造器里新建一个 {@code Repo}；
     * 服务端只发增量，新列表永远收不到内容，表现就是「切到标准模式后物品全没了」。
     * 这里把服务端的增量更新器重置成「全量」并把当前所有键塞进去，再立刻广播一次。</p>
     *
     * <p>首次打开界面不需要：那时服务端本来就会发全量。</p>
     */
    public void refreshRepo() {
        if (isClientSide()) {
            if (clientRepoLoaded) {
                sendClientAction(ACTION_REFRESH_REPO);
            }
            clientRepoLoaded = true;
            return;
        }
        IncrementalUpdateHelper helper =
                ((com.xingluo.thaumicenergistics_modern.mixin.MEStorageMenuAccessor) this).modern$updateHelper();
        // 必须 reset 而不是 clear：clear 只置 fullUpdate，serial 映射还留着，
        // 于是这些键会被当成「引用已有 serial」发出去；而客户端的新列表从没见过这些 serial，
        // 会按「首次见到但信息不全」直接跳过，列表依旧是空的。
        helper.reset();
        // 注意：本类的 storage 是宿主接口，网络存储要显式取父类的同名字段。
        for (AEKey key : super.storage.getAvailableStacks().keySet()) {
            helper.addChange(key);
        }
        // 只存在于样板、网络里没有存量的可合成项不在 availableStacks 里，而服务端的
        // craftable 基线此刻和上一 tick 完全一样（diff 为空），不会把它们标进变更集。
        // 新列表于是只剩有存量的物品——「可合成但未存储」的那一批全部消失。这里显式补上。
        IGridNode node = getGridNode();
        if (node != null && node.isActive()) {
            for (AEKey key : node.getGrid().getCraftingService().getCraftables(this::isKeyVisible)) {
                helper.addChange(key);
            }
        }
        broadcastChanges();
    }

    /**
     * 界面每次 {@code init()} 前调一次：把四个槽组全部打开，之后由样式文档的
     * {@code hidden} 决定这一模式要藏哪些。菜单在重建界面时不会重建，槽位状态是留着的。
     */
    public void resetSlotVisibility() {
        coreSlot.setSlotEnabled(true);
        blankSlot.setSlotEnabled(true);
        outputSlot.setSlotEnabled(true);
        for (AppEngSlot slot : mirrorSlots) {
            slot.setSlotEnabled(true);
        }
    }

    /**
     * 兜底：把当前模式该显示的槽组重新打开。样式文档仍是显隐的声明处，
     * 这里只负责「该显示的一定显示」——菜单在重建界面时不会重建，槽位状态是留着的，
     * 一旦哪一步漏了恢复，槽和里面的物品就整块不画了。
     */
    public void ensureModeSlotsVisible(ArcaneEncodingMode mode) {
        boolean core = mode == ArcaneEncodingMode.KNOWLEDGE_CORE;
        if (core) {
            coreSlot.setSlotEnabled(true);
            for (AppEngSlot slot : mirrorSlots) {
                slot.setSlotEnabled(true);
            }
        } else {
            blankSlot.setSlotEnabled(true);
            outputSlot.setSlotEnabled(true);
        }
    }

    /**
     * 进标准模式时先垫 4 个空白样板：编码一次消耗一个，省得每次都得手动塞。
     * 网络里不够 4 个就有多少拉多少，拉不到也不拦着切模式——手塞同样能编。
     */
    private void pullBlankPatterns(int wanted) {
        if (blanks.getStackInSlot(0).getCount() >= wanted) {
            return;
        }
        AEItemKey key = AEItemKey.of(AEItems.BLANK_PATTERN.stack(1));
        if (key == null) {
            return;
        }
        int missing = wanted - blanks.getStackInSlot(0).getCount();
        // 注意：本类的 storage 是宿主接口，网络存储要显式取父类的同名字段。
        long pulled = super.storage == null
                ? 0
                : StorageHelper.poweredExtraction(
                        energySource, super.storage, key, missing, getActionSource(), Actionable.MODULATE);
        if (pulled <= 0) {
            return;
        }
        ItemStack stack = blanks.getStackInSlot(0);
        if (stack.isEmpty()) {
            blanks.setItemDirect(0, AEItems.BLANK_PATTERN.stack((int) pulled));
        } else {
            stack.grow((int) pulled);
            blanks.setItemDirect(0, stack);
        }
    }

    /**
     * 退回知识核心模式：空白样板与没取走的奥术样板都要离开这两格。
     * 先塞网络，网络装不下进背包，背包也满了就丢在脚边——和合成终端清网格的顺序一致。
     */
    private void returnStandardModeItems() {
        returnStack(blanks.getStackInSlot(0));
        blanks.setItemDirect(0, ItemStack.EMPTY);
        returnStack(patternOutput.getStackInSlot(0));
        setPatternOutput(ItemStack.EMPTY);
    }

    private void returnStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack remaining = stack.copy();
        AEItemKey key = AEItemKey.of(remaining);
        if (key != null && super.storage != null) {
            long inserted = StorageHelper.poweredInsert(
                    energySource, super.storage, key, remaining.getCount(), getActionSource(), Actionable.MODULATE);
            if (inserted > 0) {
                remaining.shrink((int) Math.min(inserted, remaining.getCount()));
            }
        }
        if (remaining.isEmpty()) {
            return;
        }
        if (!getPlayer().getInventory().add(remaining)) {
            getPlayer().drop(remaining, false);
        }
    }

    public InternalInventory gridInventory() {
        return grid;
    }

    public InternalInventory coreInventory() {
        return core;
    }

    public List<Slot> gridSlots() {
        return new ArrayList<>(getSlots(SlotSemantics.CRAFTING_GRID));
    }

    public List<Slot> patternSlots() {
        return getSlots(CORE_PATTERNS);
    }


    /**
     * 编码按钮。网格有内容时解析成奥术配方：核心模式写进知识核心，标准模式产出奥术样板。
     * 核心模式下网格为空且选中了核心里的样板时，把那条样板删掉；删除只在网格为空时发生，
     * 避免一次点击同时做两件事。
     */
    public void encode() {
        if (isClientSide()) {
            sendClientAction(ACTION_ENCODE);
            return;
        }
        Level level = filledLevel();
        if (level == null || storage == null) {
            status = STATUS_READY;
            return;
        }
        // 每 tick 的广播才比对产物槽，同一 tick 内「刚放进去就点编码」会看到空网格，
        // 直接走成退回空白、把样板内容销毁。这里先补一次，让这种输入变成「载入后覆写」。
        syncPatternOutput();
        boolean standard = currentMode() == ArcaneEncodingMode.STANDARD;
        List<ItemStack> cells = gridCells();
        if (ThEArcanePattern.isGridEmpty(cells)) {
            if (standard) {
                // 空网格下按编码 = 撤销：把产物槽里那张奥术样板还原成空白样板，方便重编。
                // 内容已经在放进产物槽那一刻载进网格了，这里不再重复载入。
                if (canResetPattern()) {
                    returnOutputAsBlank();
                    status = STATUS_RESET_BLANK;
                    broadcastChanges();
                    return;
                }
                status = STATUS_GRID_EMPTY;
                return;
            }
            HandlerKnowledgeCore handler = coreHandler(level);
            if (handler == null) {
                status = STATUS_NO_CORE;
                return;
            }
            int selected = storage.selectedEncodingPattern();
            var stored = handler.patterns();
            if (selected < 0 || selected >= stored.size()) {
                status = STATUS_GRID_EMPTY;
                return;
            }
            if (!handler.removeByResult(stored.get(selected).result())) {
                status = STATUS_GRID_EMPTY;
                return;
            }
            storage.setSelectedEncodingPattern(-1);
            status = STATUS_ENCODED;
            broadcastChanges();
            return;
        }
        boolean reuseOutput = false;
        if (standard) {
            ItemStack outputStack = patternOutput.getStackInSlot(0);
            reuseOutput = !outputStack.isEmpty();
            // 产物槽里已经是样板（已编码的，或一张空白）时直接覆写、不再另扣空白，
            // 与 AE2 的样板编码终端一致；摆的就是别的东西才拦。
            if (reuseOutput && !isReusableOutput(level, outputStack)) {
                status = STATUS_OUTPUT_FULL;
                return;
            }
            if (!reuseOutput && blanks.getStackInSlot(0).isEmpty()) {
                status = STATUS_NO_BLANK;
                return;
            }
        } else if (coreHandler(level) == null) {
            status = STATUS_NO_CORE;
            return;
        }
        // 配方里的「未知魔力水晶碎片」是「任意水晶」的占位物：先按玩家手放的水晶、再按网络里
        // 第一块具体水晶换掉，否则这一格既解析不出配方，编进样板后组装机也永远要不到料。
        cells = ArcaneCrystalFill.resolveCells(cells, super.storage);
        ThEArcanePattern resolved = ThEArcanePattern.resolveGrid(level, cells);
        if (resolved == null) {
            // 世界盐这类特殊合成配方没有配料表，奥术配方解析必然落空，按工作台配方兜一层。
            resolved = SpecialCraftingPattern.resolve(level, cells);
        }
        if (resolved == null) {
            status = STATUS_NO_RECIPE;
            return;
        }
        // 替代品开关只影响这一次编码的结果：关掉就抹掉格位标签，样板此后只认显示的物品。
        // TECE 2.7.6 的 ThEArcanePattern 还没有流体替代字段，该开关目前只改变界面提示，
        // 不会写进样板；见 ArcaneEncodingAddon 的报告。
        ThEArcanePattern pattern =
                applySubstitution(ArcaneCrystalFill.resolve(resolved, cells, super.storage), substitution);
        // 研究门槛与知识编码器同一套：样板能存，前提是玩家解锁了产出它的研究。
        if (getPlayer() instanceof net.minecraft.server.level.ServerPlayer server
                && !pattern.gate()
                        .map(gate -> com.leclowndu93150.thaumaturge.api.recipe.ResearchGate.passes(server, gate))
                        .orElse(true)) {
            status = STATUS_RESEARCH_LOCKED;
            return;
        }
        if (standard) {
            ItemStack encoded = pattern.toItem(level.registryAccess());
            if (encoded.isEmpty()) {
                status = STATUS_NO_RECIPE;
                return;
            }
            ArcanePatternFlags.write(encoded, new ArcanePatternFlags.Flags(
                    substitution,
                    fluidSubstitution,
                    essentiaSubstitution ? essentiaAspects(cells) : java.util.Map.of()));
            setPatternOutput(encoded);
            // 一张样板一个空白：扣在真正产出之后，产物写不进去时不会白吃样板。
            // 覆写路线用的是产物槽里原有的那张，不扣空白。
            if (!reuseOutput) {
                blanks.extractItem(0, 1, false);
            }
            clearGridInternal();
                status = STATUS_ENCODED;
            broadcastChanges();
            return;
        }
        HandlerKnowledgeCore handler = coreHandler(level);
        if (handler == null) {
            status = STATUS_NO_CORE;
            return;
        }
        if (handler.patternFor(pattern.result()) != null) {
            status = STATUS_ALREADY_STORED;
            return;
        }
        if (!handler.store(pattern)) {
            status = STATUS_CORE_FULL;
            return;
        }
        clearGridInternal();
        status = STATUS_ENCODED;
        broadcastChanges();
    }

    /**
     * 产物槽刚放进一张奥术样板时，把它的九宫格、三个替换开关一起反解回编码格。
     *
     * <p>与 AE2 的样板编码终端一致：不看网格现有什么，直接覆盖。玩家编到一半的东西会让位，
     * 样板本身留在产物槽不动，改完直接点编码就是覆写。</p>
     */
    private void loadPlacedPattern() {
        Level level = filledLevel();
        if (level == null) {
            return;
        }
        ItemStack encoded = patternOutput.getStackInSlot(0);
        if (encoded.isEmpty()) {
            return;
        }
        ThEArcanePattern pattern = ThEArcanePattern.ofItem(encoded, level.registryAccess());
        if (pattern == null) {
            return;
        }
        loadPatternIntoGrid(pattern);
        // 三个开关是编码时写进样板自己的 CustomData 的：跟着样板一起恢复，
        // 不然载进来的候选输入与 Vis 读数和编码时不是一回事。老样板没有这一段，保持界面现状。
        if (ArcanePatternFlags.present(encoded)) {
            ArcanePatternFlags.Flags flags = ArcanePatternFlags.read(encoded);
            setSubstitution(flags.substitution());
            setFluidSubstitution(flags.fluidSubstitution());
            setEssentiaSubstitution(!flags.essentiaAspects().isEmpty());
        }
        status = STATUS_LOADED;
    }

    /**
     * 物品的内容哈希。{@code ItemStack} 没有覆写 {@code hashCode}，直接拿它算签名
     * 等于拿身份哈希，每次都变；组件表的 {@code hashCode} 才是按内容算的。
     */
    private static int stackHash(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        int hash = stack.getItem().hashCode();
        hash = hash * 31 + stack.getCount();
        return hash * 31 + stack.getComponents().hashCode();
    }

    /**
     * 发现产物槽内容变了才把样板载回编码格。比对用内容相等，不是每 tick 重载：
     * 覆盖只发生在「刚放进去 / 换成另一张」这一刻，之后玩家改网格、按清除都不会被顶回来。
     *
     * <p>挂在勾子上的做法（{@code Slot#set}）漏掉自动化与槽同步两条路；AE2 也是靠库存变更
     * 回调触发，这里用内容比对达到同样效果，且不依赖产物槽的库存宿主是谁。</p>
     *
     * <p>链路固定为「比对 → 记基线 → 载入」，三条约束都不能动：<br>
     * 1. 比对必须用内容相等，且基线必须是 {@code copy()}。{@code ItemStack} 没覆写
     * {@code hashCode}，拿它算签名等于每 tick 一个新值；基线存原引用时，槽内对象被就地修改会
     * 让基线跟着变，漏判。<br>
     * 2. 基线在载入之前推进：解析失败（空白样板、别的模组的样板）也要记下来，否则每 tick 重试。<br>
     * 3. 本方法调 {@code broadcastChanges()} 时必须排在 {@code refreshPreview()} 之前——
     * 载入会改九宫格，预览要按最终网格算。</p>
     */
    private void syncPatternOutput() {
        ItemStack stack = patternOutput.getStackInSlot(0);
        if (ItemStack.matches(stack, lastOutputStack)) {
            return;
        }
        lastOutputStack = stack.copy();
        loadPlacedPattern();
    }

    /** 写产物槽后同步基准，避免自己写进去的样板又触发一次载入。 */
    private void setPatternOutput(ItemStack stack) {
        patternOutput.setItemDirect(0, stack);
        lastOutputStack = stack.copy();
    }

    /** 产物槽里那张样板对应的奥术样板；不是奥术样板或为空时返回 null。 */
    private @Nullable ThEArcanePattern patternOutputPattern(Level level) {
        ItemStack encoded = patternOutput.getStackInSlot(0);
        return encoded.isEmpty() ? null : ThEArcanePattern.ofItem(encoded, level.registryAccess());
    }

    /** 产物槽放的是「可以拿来覆写」的样板：已编码的奥术样板，或一张空白样板。 */
    private boolean isReusableOutput(Level level, ItemStack stack) {
        return AEItems.BLANK_PATTERN.is(stack)
                || ThEArcanePattern.ofItem(stack, level.registryAccess()) != null;
    }

    /**
     * 把样板的九宫格内容写回编码格，用于改已写好的样板。
     * 标了「任意成员」的格样板只存了标签，这里取该格第一个候选，重新编码时仍按候选集解析。
     */
    private void loadPatternIntoGrid(ThEArcanePattern pattern) {
        List<ItemStack> cells = pattern.grid();
        List<ItemStack> wanted = new ArrayList<>(GRID_SIZE);
        for (int i = 0; i < GRID_SIZE; i++) {
            ItemStack cell = i < cells.size() ? cells.get(i) : ItemStack.EMPTY;
            if (cell.isEmpty() && i < pattern.cellCount()) {
                List<ItemStack> choices = pattern.cellChoices(i);
                if (!choices.isEmpty()) {
                    cell = choices.get(0);
                }
            }
            wanted.add(cell.isEmpty() ? ItemStack.EMPTY : cell.copyWithCount(1));
        }
        // 老样板里可能存着「未知魔力水晶碎片」：载回来时就换成具体水晶，玩家看到的就是要花的那种。
        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(wanted, super.storage);
        for (int i = 0; i < GRID_SIZE; i++) {
            grid.setItemDirect(i, resolved.get(i));
        }
    }

    /** 产物槽里的样板退回空白样板：优先塞回空白样板槽，塞不下就留在产物槽。 */
    private void returnOutputAsBlank() {
        ItemStack encoded = patternOutput.getStackInSlot(0);
        if (encoded.isEmpty()) {
            return;
        }
        setPatternOutput(ItemStack.EMPTY);
        ItemStack leftover = blanks.insertItem(0, AEItems.BLANK_PATTERN.stack(Math.min(1, encoded.getCount())), false);
        if (!leftover.isEmpty()) {
            setPatternOutput(leftover);
        }
    }

    private void clearGridInternal() {
        for (int i = 0; i < GRID_SIZE; i++) {
            grid.setItemDirect(i, ItemStack.EMPTY);
        }
    }

    /**
     * 按「允许替代品」重建样板：关掉时把九个格位标签清空。
     * 发布版 TECE 的记录没有 {@code withEncodingFlags}，只能在这里按公开构造器的契约重写。
     */
    /** 编码格里的可替换容器 → 它装的要素；只收已声明标量且只装一味的容器。 */
    private static java.util.Map<Integer, net.minecraft.resources.ResourceLocation> essentiaAspects(
            List<ItemStack> cells) {
        java.util.Map<Integer, net.minecraft.resources.ResourceLocation> aspects = new java.util.LinkedHashMap<>();
        for (int cell = 0; cell < cells.size(); cell++) {
            ItemStack stack = cells.get(cell);
            if (!com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.EssentiaSubstitution
                    .isSupported(stack)) {
                continue;
            }
            var key = com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.EssentiaSubstitution
                    .containedEssentia(stack);
            if (key != null) {
                aspects.put(cell, key.getId());
            }
        }
        return aspects;
    }

    private static ThEArcanePattern applySubstitution(ThEArcanePattern pattern, boolean substitutes) {
        if (substitutes) {
            return pattern;
        }
        List<TagKey<Item>> noTags = Collections.nCopies(ThEArcanePattern.MAX_GRID, null);
        return new ThEArcanePattern(
                pattern.result(),
                pattern.grid(),
                pattern.ingredients(),
                pattern.gridWidth(),
                pattern.gridHeight(),
                pattern.crystals(),
                pattern.baseVis(),
                pattern.research(),
                pattern.researchStage(),
                noTags);
    }

    /**
     * 清空编码网格，对应 AE2 合成编码页上的那个小叉按钮。
     * 网格是模板格：FakeSlot 不会真的把物品从玩家身上扣走，所以这里只抹掉"要编什么"，
     * 不往背包里塞东西——照抄合成终端的退回逻辑会凭空复制物品。
     */
    public void clearGrid() {
        if (isClientSide()) {
            sendClientAction(ACTION_CLEAR);
            return;
        }
        boolean changed = false;
        for (int i = 0; i < GRID_SIZE; i++) {
            if (!grid.getStackInSlot(i).isEmpty()) {
                grid.setItemDirect(i, ItemStack.EMPTY);
                changed = true;
            }
        }
        status = STATUS_READY;
        if (changed) {
            broadcastChanges();
        }
    }

    /**
     * JEI 转移过来的九格模板。只写网格，不搬运真实物品：
     * 编码网格记录的是"要编什么"，网络与背包里的库存不在这里扣。
     */
    public void applyEncodedGrid(List<ItemStack> cells) {
        if (isClientSide()) {
            return;
        }
        // JEI 转移给的是配方里那份占位水晶，落格前先换成网络里的第一块具体水晶。
        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(cells, super.storage);
        for (int i = 0; i < GRID_SIZE && i < resolved.size(); i++) {
            grid.setItemDirect(i, resolved.get(i));
        }
        status = STATUS_READY;
        broadcastChanges();
    }

    /** 界面上的「允许替代品」开关；客户端只发动作，值以服务端为准。 */
    public void setSubstitution(boolean value) {
        if (isClientSide()) {
            sendClientAction(ACTION_SET_SUBSTITUTION, value);
            return;
        }
        substitution = value;
        if (storage != null) {
            storage.setEncodingSubstitution(value);
        }
    }

    /** 界面上的「允许流体替代」开关。 */
    public void setFluidSubstitution(boolean value) {
        if (isClientSide()) {
            sendClientAction(ACTION_SET_FLUID_SUBSTITUTION, value);
            return;
        }
        fluidSubstitution = value;
        if (storage != null) {
            storage.setEncodingFluidSubstitution(value);
        }
    }

    /** 界面上的「允许源质替代」开关。 */
    public void setEssentiaSubstitution(boolean value) {
        if (isClientSide()) {
            sendClientAction(ACTION_SET_ESSENTIA_SUBSTITUTION, value);
            return;
        }
        essentiaSubstitution = value;
        if (storage != null) {
            storage.setEncodingEssentiaSubstitution(value);
        }
    }

    public void selectPattern(int index) {
        if (isClientSide()) {
            sendClientAction(ACTION_SELECT, index);
            return;
        }
        if (storage == null) {
            return;
        }
        var stored = coreHandler(filledLevel());
        int size = stored == null ? 0 : stored.size();
        storage.setSelectedEncodingPattern(index >= 0 && index < size ? index : -1);
        broadcastChanges();
    }

    @Override
    public void broadcastChanges() {
        if (!isClientSide()) {
            syncPatternOutput();
            refreshState();
            refreshMirrors();
            maybeTopUpBlanks();
            // 放在最后：载入样板会改网格，预览要按最终网格算。
            refreshPreview();
        }
        super.broadcastChanges();
    }


    /**
     * 标准模式下把空白样板补到 {@link #BLANK_KEEP} 个：编一张少一张，下一 tick 就补回来，
     * 不用玩家自己再去网络里翻。槽本身仍是原版 64 上限，玩家手动塞多了不会被动。
     * <p>网络里没货时按 {@link #BLANK_RETRY_TICKS} 退避，避免每 tick 都发一次抽取。</p>
     */
    private void maybeTopUpBlanks() {
        if (currentMode() != ArcaneEncodingMode.STANDARD) {
            return;
        }
        if (blanks.getStackInSlot(0).getCount() >= BLANK_KEEP) {
            blankRetryCooldown = 0;
            return;
        }
        if (blankRetryCooldown > 0) {
            blankRetryCooldown--;
            return;
        }
        blankRetryCooldown = BLANK_RETRY_TICKS;
        pullBlankPatterns(BLANK_KEEP);
    }

    /**
     * 产物预览跟着网格走：格子里摆出能解析的奥术配方就显示产物、Vis 与要素消耗，否则清空。
     *
     * <p>从 AE2 的样板编码页搬来的是「菜单自己算」而不是「面板算」：配方表只在服务端翻，
     * 结果经 {@link #previewOutput} 三个同步字段下发，客户端一帧只读值。
     * 网格没动就不重翻配方表（签名比对）。</p>
     */
    private void refreshPreview() {
        if (isClientSide()) {
            return;
        }
        int signature = gridSignature();
        if (signature == lastPreviewSignature) {
            return;
        }
        lastPreviewSignature = signature;
        ThEArcanePattern pattern = currentPattern();
        ItemStack result = pattern == null ? ItemStack.EMPTY : pattern.result().copy();
        resultSlot.setResultItem(result);
        previewOutput = GenericStack.fromItemStack(result);
        previewVis = pattern == null ? 0 : pattern.chargedVis();
        previewAspects = encodeAspects(pattern);
    }

    /** 预览的要素消耗写成 {@code 注册名=数量;...}；顺序沿用样板自己的要素表。 */
    private static String encodeAspects(@Nullable ThEArcanePattern pattern) {
        if (pattern == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (AspectInstance entry : pattern.crystals().entries()) {
            String id = entry.aspect().unwrapKey().map(key -> key.location().toString()).orElse(null);
            if (id == null) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(';');
            }
            out.append(id).append('=').append(entry.amount());
        }
        return out.toString();
    }

    /** 客户端把同步下来的预览填进展示槽：{@code PatternTermSlot} 只活在客户端，原版不会同步它。 */
    public void applyPreview() {
        if (!isClientSide()) {
            return;
        }
        ItemStack stack = previewOutput != null && previewOutput.what() instanceof AEItemKey key
                ? key.getReadOnlyStack()
                : ItemStack.EMPTY;
        resultSlot.setResultItem(stack);
    }

    /** 客户端按同步下来的 id 串还原要素消耗；顺序与 {@link #previewAspects} 一致。 */
    public List<AspectInstance> previewAspectInstances() {
        if (previewAspects.isEmpty()) {
            return List.of();
        }
        Level level = filledLevel();
        if (level == null) {
            return List.of();
        }
        var lookup = level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY);
        List<AspectInstance> out = new ArrayList<>();
        for (String part : previewAspects.split(";")) {
            int split = part.indexOf('=');
            if (split <= 0) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(part.substring(0, split));
            if (id == null) {
                continue;
            }
            int amount;
            try {
                amount = Integer.parseInt(part.substring(split + 1));
            } catch (NumberFormatException ignored) {
                continue;
            }
            lookup.get(ResourceKey.create(IAspect.REGISTRY_KEY, id))
                    .ifPresent(holder -> out.add(new AspectInstance(holder, Math.max(1, amount))));
        }
        return out;
    }

    /** 九格内容的一把哈希：格位、物品与数量都算进去。 */
    private int gridSignature() {
        int hash = 1;
        for (int i = 0; i < GRID_SIZE; i++) {
            hash = hash * 31 + stackHash(grid.getStackInSlot(i));
        }
        return hash;
    }

    @Override
    public void slotsChanged(net.minecraft.world.Container container) {
        super.slotsChanged(container);
        if (!isClientSide()) {
            // 网格一改，上一次的结果就过期了。不复位的话 NO_RECIPE 会把按钮锁死：
            // 按钮禁用后点不动，状态也就永远回不到 READY。
            status = STATUS_READY;
            refreshState();
        }
    }

    /** 把核心里的样板抄进只读槽位；只在核心内容变化时写。 */
    private void refreshMirrors() {
        ItemStack coreStack = core.getStackInSlot(PartArcaneEncodingTerminal.CORE_SLOT);
        int signature = stackHash(coreStack);
        if (signature == lastMirroredCore) {
            return;
        }
        lastMirroredCore = signature;
        HandlerKnowledgeCore handler = coreHandler(filledLevel());
        List<ItemStack> outputs = handler == null ? List.of() : handler.storedOutputs();
        for (int i = 0; i < PATTERN_SLOTS; i++) {
            ItemStack wanted = i < outputs.size() ? outputs.get(i) : ItemStack.EMPTY;
            if (!ItemStack.matches(patterns.getStackInSlot(i), wanted)) {
                patterns.setItemDirect(i, wanted.copy());
            }
        }
    }

    private void refreshState() {
        HandlerKnowledgeCore handler = coreHandler(filledLevel());
        hasCore = handler != null;
        storedPatterns = handler == null ? 0 : handler.size();
        if (storage != null && storage.selectedEncodingPattern() >= storedPatterns) {
            storage.setSelectedEncodingPattern(-1);
        }
        selectedPattern = storage == null ? -1 : storage.selectedEncodingPattern();
        if (storage != null) {
            mode = storage.encodingMode().value();
        }
    }

    private @Nullable HandlerKnowledgeCore coreHandler(@Nullable Level level) {
        if (level == null) {
            return null;
        }
        return HandlerKnowledgeCore.of(core.getStackInSlot(PartArcaneEncodingTerminal.CORE_SLOT), level.registryAccess());
    }

    private @Nullable Level filledLevel() {
        return getPlayer().level();
    }

    private List<ItemStack> gridCells() {
        List<ItemStack> cells = new ArrayList<>(GRID_SIZE);
        for (int i = 0; i < GRID_SIZE; i++) {
            cells.add(grid.getStackInSlot(i));
        }
        return cells;
    }

    /** 当前网格解析出的成本；没有配方时为 null。 */
    public @Nullable ThEArcanePattern currentPattern() {
        Level level = filledLevel();
        if (level == null) {
            return null;
        }
        List<ItemStack> cells = gridCells();
        if (ThEArcanePattern.isGridEmpty(cells)) {
            return null;
        }
        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(cells, null);
        ThEArcanePattern pattern = ThEArcanePattern.resolveGrid(level, resolved);
        // 奥术配方之外再认一类：没有配料表的特殊合成配方（世界盐就属于这类）。
        return pattern != null ? pattern : SpecialCraftingPattern.resolve(level, resolved);
    }

    /** 编码网格是否为空；空网格下按钮改为删除选中样板。 */
    public boolean gridEmpty() {
        return ThEArcanePattern.isGridEmpty(gridCells());
    }

    /** 标准模式下还有没有空白样板可编。 */
    public boolean hasBlankPattern() {
        return !blanks.getStackInSlot(0).isEmpty();
    }

    /** 标准模式下产物槽里是不是一张可还原成空白样板的奥术样板。 */
    public boolean canResetPattern() {
        Level level = filledLevel();
        return level != null && patternOutputPattern(level) != null;
    }

    /** 标准模式下产物槽是否空着；不空就编不了，得先把上一张取走。 */
    public boolean patternOutputEmpty() {
        return patternOutput.getStackInSlot(0).isEmpty();
    }

    private void refusePlaceholderInsert(Player player) {
        if (player.level().isClientSide) {
            return;
        }
        player.displayClientMessage(
                Component.translatable("gui.thaumicenergistics_modern.arcane_terminal.not_linked"), true);
    }

    @Override
    public boolean stillValid(Player player) {
        return storage != null && super.stillValid(player);
    }

    /** 这些容器只服务菜单自身，网格与核心的存档由部件负责。 */
    @Override
    public void saveChangedInventory(AppEngInternalInventory inventory) {
    }
}
