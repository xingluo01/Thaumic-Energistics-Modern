package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.StorageHelper;
import appeng.core.definitions.AEItems;
import appeng.menu.MenuOpener;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.menu.locator.MenuHostLocator;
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
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.EssentiaSubstitution;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.part.PartArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.SpecialCraftingPattern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternData;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.AssemblerSubstitution;
import com.xingluo.thaumicenergistics_modern.integration.jei.JeiTransferCells;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;

/**
 * ME 奥术编码终端菜单的公共骨架。
 *
 * <p>终端的两种形态（{@link ArcaneEncodingMode#KNOWLEDGE_CORE 知识核心} /
 * {@link ArcaneEncodingMode#STANDARD 标准}）是<b>两个菜单类型</b>，各由
 * {@code MenuArcaneEncodingCore} / {@code MenuArcaneEncodingStandard} 注册；本类只按构造器给定的
 * {@link #form} 决定加哪一组槽，不再持有可变的模式字段，也就不存在「同一份菜单中途换形态」这种状态。
 * 这与 AE2WTLib 通用终端的做法一致：切换形态 = 服务端关掉当前容器、按另一个菜单类型重开。</p>
 *
 * <p>共同部分：九格编码网格、配方产物预览、三个替代开关。网格只按奥术合成解析；
 * 核心形态把编码结果写进知识核心（右侧 21 格只读镜像，点击选中，网格为空时按编码删除选中项），
 * 标准形态把结果写成奥术样板物品。成本模型与知识编码器一致：样板自带 vis 与晶体需求，编码本身不额外扣费。</p>
 */
public abstract class MenuArcaneEncodingTerminal extends MenuEssentiaTerminalBase
        implements InternalInventoryHost {

    public static final int GRID_SIZE = PartArcaneEncodingTerminal.GRID_SIZE;

    /**
     * 两个具体菜单形态（知识核心 / 标准）。JEI 按菜单<b>实际类</b>查配方转移处理器，
     * 注册时写抽象基类不会命中子类，所以凡是要按容器类注册到 JEI 的东西都得遍历这张表。
     */
    public static final List<Class<? extends MenuArcaneEncodingTerminal>> CONCRETE_TYPES =
            List.of(MenuArcaneEncodingCore.class, MenuArcaneEncodingStandard.class);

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

    /** 客户端动作：切到另一种形态（换菜单类型重开）。 */
    private static final String ACTION_SWITCH_FORM = "switchForm";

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

    /**
     * 本菜单实例对应的形态，由子类在构造时给定，此后不变。
     * 形态变了不是改这个字段，而是换一个菜单类型重开（见 {@link #switchForm()}）。
     */
    private final ArcaneEncodingMode form;

    /** 知识核心槽；只有核心形态存在，标准形态为 {@code null}。快捷移动要拿它做目标槽。 */
    private @Nullable AppEngSlot coreSlot;

    /** 核心样板镜像：服务端每帧按核心内容刷新，客户端只负责画。 */
    private final AppEngInternalInventory patterns = new AppEngInternalInventory(this, PATTERN_SLOTS);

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

    /**
     * @param form 本菜单实例的形态。子类把它写死，菜单类型与形态因此一一对应；
     *             槽位只按这个形态搭，另一种形态的槽在这里根本不存在，
     *             样式文档也就不需要 {@code hidden}——两份文档各自只声明自己那组槽。
     */
    protected MenuArcaneEncodingTerminal(
            MenuType<?> menuType, int id, Inventory playerInventory, ITerminalHost host, ArcaneEncodingMode form) {
        super(menuType, id, playerInventory, host);
        this.form = form;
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
            addSlot(slot, SlotSemantics.CRAFTING_GRID);
        }

        // 产物预览：AE2 的合成编码页把结果画在箭头右边那个框里，位置来自 json 的
        // CRAFTING_RESULT（left 106 / bottom 140），正好在 Vis 读数下面。
        this.resultSlot = new PatternTermSlot();
        addSlot(resultSlot, SlotSemantics.CRAFTING_RESULT);

        // 形态专属槽位：核心形态只有知识核心与 21 格镜像，标准形态只有空白样板与产物两格。
        // 另一形态的槽位在这里根本不存在，因此不需要开关、也不需要样式文档用 hidden 遮。
        if (form == ArcaneEncodingMode.KNOWLEDGE_CORE) {
            this.coreSlot = new AppEngSlot(core, PartArcaneEncodingTerminal.CORE_SLOT) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.is(TECEItems.KNOWLEDGE_CORE.get());
                }
            };
            addSlot(coreSlot, CORE_SLOT);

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
                addSlot(slot, CORE_PATTERNS);
            }
        } else {
            // 标准形态的两格，直接照 AE2 样板编码终端那两格的实现：
            // BLANK_PATTERN 用 RestrictedInputSlot 的 BLANK_PATTERN 类型（只收空白样板，空槽画样板幽灵图标），
            // ENCODED_PATTERN 用 ENCODED_PATTERN 类型并限 1 个。位置由样式文档给，与 AE2 同为 147/165、147/118。
            addSlot(new RestrictedInputSlot(
                    RestrictedInputSlot.PlacableItemType.BLANK_PATTERN, blanks, 0), SlotSemantics.BLANK_PATTERN);
            RestrictedInputSlot encodedSlot =
                    new RestrictedInputSlot(RestrictedInputSlot.PlacableItemType.ENCODED_PATTERN, patternOutput, 0) {
                        @Override
                        public boolean mayPlace(ItemStack stack) {
                            // 保留槽位启用与菜单自身的校验：槽被禁用时仍然收下会让人 Shift 塞进来的样板
                            // 被 AppEngSlot.set 静默丢弃（它只在槽启用时写入），样板就凭空少了。
                            if (!isSlotEnabled() || !getMenu().isValidForSlot(this, stack) || stack.isEmpty()) {
                                return false;
                            }
                            // 本模组的奥术合成样板把内容写在自己的 NBT 里，AE2 的「已编码样板」判定不认它，
                            // 默认规则会连放都放不进来。空白样板与本模组样板一并放行。
                            if (AEItems.BLANK_PATTERN.is(stack)) {
                                return true;
                            }
                            Level level = filledLevel();
                            return level != null && ModernArcanePatternData.of(stack, level.registryAccess()) != null;
                        }
                    };
            encodedSlot.setStackLimit(1);
            addSlot(encodedSlot, SlotSemantics.ENCODED_PATTERN);
        }

        registerClientAction(ACTION_ENCODE, this::encode);
        registerClientAction(ACTION_CLEAR, this::clearGrid);
        registerClientAction(ACTION_SELECT, Integer.class, this::selectPattern);
        registerClientAction(ACTION_SET_SUBSTITUTION, Boolean.class, this::setSubstitution);
        registerClientAction(ACTION_SET_FLUID_SUBSTITUTION, Boolean.class, this::setFluidSubstitution);
        registerClientAction(ACTION_SET_ESSENTIA_SUBSTITUTION, Boolean.class, this::setEssentiaSubstitution);
        registerClientAction(ACTION_SWITCH_FORM, this::switchForm);

        // 三个开关存在宿主上，关界面再开还是上次的选择。模式不用同步：它是菜单类型自带的。
        if (storage != null) {
            this.substitution = storage.encodingSubstitution();
            this.fluidSubstitution = storage.encodingFluidSubstitution();
            this.essentiaSubstitution = storage.encodingEssentiaSubstitution();
        }
        if (!isClientSide() && form == ArcaneEncodingMode.STANDARD) {
            // 进标准形态就垫 4 个空白样板：和以前「切模式时补货」同一个时机，只是现在摊到了打开菜单上。
            pullBlankPatterns(BLANK_KEEP);
        }
    }

    /** 本菜单实例的形态。对同一个界面实例恒定；换形态是换菜单类型。 */
    public ArcaneEncodingMode currentMode() {
        return form;
    }

    /**
     * 切到另一种形态：写宿主里的模式，再让服务端按另一个菜单类型重开这扇窗。
     *
     * <p>这里不重建界面、也不改槽位显隐——形态就是菜单类型，换形态只有一条路：按另一个类型重开容器。
     * 客户端跟着 {@code ClientboundOpenScreenPacket} 被动换屏，AE 的菜单 provider 在换 AE 菜单时
     * 不发关闭包，所以中间不会渲染出「没有界面」的那一帧。与 AE2WTLib 通用终端的换终端是同一套时序。</p>
     *
     * <p>两个形态的内容物都留在宿主上（九宫格、知识核心、空白样板、产物槽各存各的），
     * 换形态只换看哪一组，不搬动任何物品；切一轮回来，原来摆的东西原样还在。
     * 关界面的效果与通用终端一致：容器只是被收起，内容物不退回网络、不落进背包。</p>
     */
    public void switchForm() {
        if (isClientSide()) {
            sendClientAction(ACTION_SWITCH_FORM);
            return;
        }
        if (storage == null) {
            return;
        }
        ArcaneEncodingMode target = form.toggle();
        storage.setEncodingMode(target);
        openForm(target);
    }

    /**
     * 按目标形态重开容器。定位器拿不到（菜单不是从位置打开的）时什么都不做。
     *
     * <p><b>不能先 {@code closeContainer()}。</b>AE2 的菜单 provider 在
     * {@code shouldTriggerClientSideContainerClosingOnOpen()} 里对「当前容器也是 AE 菜单」的情况返回
     * false，即换 AE 菜单时故意不发关闭包；客户端于是直接收到开屏包、原地换屏，中间没有「界面已关」的那一帧。
     * 先关再开反而会先发一个关闭包，那一帧就是玩家看到的闪。旧实现既先关又让客户端自己重建一次，
     * 一帧内换了两次屏——这才是「闪一帧」的完整成因。</p>
     *
     * <p>新菜单没有旧的「已发送」基线，首个广播就是全量，可合成但网络里没有存在量的项
     * 自然跟着一起发；旧菜单由服务端 {@code initMenu} 收起并调 {@code removed()}。</p>
     */
    private void openForm(ArcaneEncodingMode target) {
        Player player = getPlayer();
        MenuHostLocator locator = getLocator();
        if (!(player instanceof ServerPlayer serverPlayer) || locator == null) {
            return;
        }
        boolean wireless = getHost() instanceof appeng.api.implementations.menuobjects.IPortableTerminal;
        // 带上原来的「从子菜单打开」标记：通用终端里的搜索框要靠它保留上一次的搜索词。
        MenuOpener.open(
                ArcaneEncodingAddon.menuTypeFor(wireless, target), serverPlayer, locator, isReturnedFromSubScreen());
    }

    /**
     * 知识核心优先插入核心槽。
     *
     * <p>AE2 的默认快速移动会先把玩家侧的物品塞进网络库存：终端插了存储元件时，shift 点击知识核心
     * 会被网络直接收走，核心槽反而空着。这里先试核心槽，插不进去再走默认逻辑。</p>
     */
    @Override
    public ItemStack quickMoveStack(Player player, int idx) {
        AppEngSlot coreSlot = this.coreSlot;
        if (coreSlot != null && !isClientSide() && idx >= 0 && idx < slots.size()) {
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

    /**
     * 进标准形态时先垫 4 个空白样板：编码一次消耗一个，省得每次都得手动塞。
     * 网络里不够 4 个就有多少拉多少，拉不到也不拦着开界面——手塞同样能编。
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
            ItemStack encoded = encodePattern(level, pattern, cells, fluidSubstitution, essentiaSubstitution);
            if (encoded.isEmpty()) {
                status = STATUS_NO_RECIPE;
                return;
            }
            setPatternOutput(encoded);
            // 一张样板一个空白：扣在真正产出之后，产物写不进去时不会白吃样板。
            // 覆写路线用的是产物槽里原有的那张，不扣空白。
            if (!reuseOutput) {
                blanks.extractItem(0, 1, false);
            }
            // 网格不动。AE2 的样板编码终端编码完也保留 3x3：玩家接着改一格再点编码就是覆写，
            // 不用从头摆；清空是玩家自己的动作（清空按钮）。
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
        // 同标准模式：网格保留，方便玩家换个产物再存一次。
        status = STATUS_ENCODED;
        broadcastChanges();
    }

    /**
     * 把一次编码写成本模组的奥术合成样板。
     *
     * <p>格位输入按「替换料优先、原物品回退」存成稀疏 {@link GenericStack}：开了源质替换且这格是
     * 受支持的容器，主候选就是该要素（数量取容器标量）；开了流体替换且这格是桶，主候选就是桶里
     * 那格流体。两样都不成立时主候选为空，由配方网格自己的物品当唯一候选。</p>
     *
     * <p>数量写进样板是这套体系与原 TECE 样板的根本差别：规划与发配读的是同一份数量，
     * 不再靠机器按容器标量硬凑。</p>
     */
    private static ItemStack encodePattern(Level level, ThEArcanePattern pattern, List<ItemStack> cells,
            boolean fluidSub, boolean essentiaSub) {
        java.util.Map<Integer, ResourceLocation> aspects = essentiaSub ? essentiaAspects(cells) : java.util.Map.of();
        List<GenericStack> slotInputs = new ArrayList<>(Collections.nCopies(ModernArcanePatternData.CELLS, null));
        for (int cell = 0; cell < cells.size() && cell < ModernArcanePatternData.CELLS; cell++) {
            ItemStack stack = cells.get(cell);
            if (stack.isEmpty()) {
                continue;
            }
            if (essentiaSub) {
                ResourceLocation aspect = aspects.get(cell);
                Integer scalar = EssentiaSubstitution.scalar(stack);
                if (aspect != null && scalar != null) {
                    slotInputs.set(cell, new GenericStack(AEssentiaKey.of(aspect), scalar));
                    continue;
                }
            }
            if (fluidSub) {
                GenericStack fluid = AssemblerSubstitution.containedFluid(stack);
                if (fluid != null) {
                    slotInputs.set(cell, fluid);
                }
            }
        }
        ModernArcanePatternData data =
                new ModernArcanePatternData(pattern, slotInputs, fluidSub, aspects);
        ItemStack encoded = new ItemStack(ArcaneEncodingAddon.ARCANE_CRAFTING_PATTERN.get());
        data.writeTo(encoded, level.registryAccess());
        return encoded;
    }
    /**
     * 产物槽刚放进一张奥术合成样板时，把它的九宫格与三个替换开关一起反解回编码格。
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
        ModernArcanePatternData data = ModernArcanePatternData.of(encoded, level.registryAccess());
        if (data == null) {
            return;
        }
        ThEArcanePattern pattern = data.recipe();
        loadPatternIntoGrid(pattern);
        // 三个开关就是编码时写进样板数据的字段：跟着样板一起恢复，不然载进来的候选输入与 Vis
        // 读数和编码时不是一回事。「允许替代品」没有单独字段，看配方网格上还留着没有格位标签。
        setSubstitution(hasCellTag(pattern));
        setFluidSubstitution(data.fluidSubstitution());
        setEssentiaSubstitution(!data.essentiaAspects().isEmpty());
        status = STATUS_LOADED;
    }

    /** 配方网格上是否还留着「任意成员」格位标签，即编码时「允许替代品」是开着的。 */
    private static boolean hasCellTag(ThEArcanePattern pattern) {
        for (int cell = 0; cell < ThEArcanePattern.MAX_GRID; cell++) {
            if (pattern.cellTag(cell) != null) {
                return true;
            }
        }
        return false;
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
        // 只有标准形态用产物槽。核心形态连这一格都不显示，绝不能让宿主里可能残留的样板去覆盖九宫格。
        if (form != ArcaneEncodingMode.STANDARD) {
            return;
        }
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

    /** 产物槽里那张样板对应的奥术配方；不是本模组样板或为空时返回 null。 */
    private @Nullable ThEArcanePattern patternOutputPattern(Level level) {
        ItemStack encoded = patternOutput.getStackInSlot(0);
        if (encoded.isEmpty()) {
            return null;
        }
        ModernArcanePatternData data = ModernArcanePatternData.of(encoded, level.registryAccess());
        return data == null ? null : data.recipe();
    }

    /** 产物槽放的是「可以拿来覆写」的样板：本模组的奥术合成样板，或一张空白样板。 */
    private boolean isReusableOutput(Level level, ItemStack stack) {
        return AEItems.BLANK_PATTERN.is(stack)
                || ModernArcanePatternData.of(stack, level.registryAccess()) != null;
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

    /**
     * 按「允许替代品」重建样板。TECE 2.7.6.4 起记录自带 {@code substitution} 与
     * {@link ThEArcanePattern#withSubstitution(boolean)}：关掉替代只翻这个标志，
     * 格位标签留着，重新打开时无需再从配方解析。
     */
    private static ThEArcanePattern applySubstitution(ThEArcanePattern pattern, boolean substitutes) {
        return pattern.withSubstitution(substitutes);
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
    public void applyEncodedGrid(List<List<ItemStack>> cells) {
        if (isClientSide()) {
            return;
        }
        // JEI 转移给的是配方里那份占位水晶，落格前先换成网络里的第一块具体水晶。
        List<ItemStack> picked = JeiTransferCells.firstOfEach(cells);
        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(picked, super.storage);
        for (int i = 0; i < GRID_SIZE; i++) {
            grid.setItemDirect(i, i < resolved.size() ? resolved.get(i) : ItemStack.EMPTY);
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
        if (form != ArcaneEncodingMode.KNOWLEDGE_CORE) {
            return;
        }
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
        // 标准形态不显示知识核心：核心槽在这份菜单里不存在，选中项与镜像也就没有意义。
        // 仍把 hasCore 归零，免得客户端画出只有核心形态才有的提示。
        if (form != ArcaneEncodingMode.KNOWLEDGE_CORE) {
            hasCore = false;
            storedPatterns = 0;
            selectedPattern = -1;
            return;
        }
        HandlerKnowledgeCore handler = coreHandler(filledLevel());
        hasCore = handler != null;
        storedPatterns = handler == null ? 0 : handler.size();
        if (storage != null && storage.selectedEncodingPattern() >= storedPatterns) {
            storage.setSelectedEncodingPattern(-1);
        }
        selectedPattern = storage == null ? -1 : storage.selectedEncodingPattern();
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
