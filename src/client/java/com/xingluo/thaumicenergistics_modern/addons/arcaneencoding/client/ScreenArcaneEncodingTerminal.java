package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client;

import appeng.api.config.ActionItems;
import appeng.client.Point;
import appeng.client.gui.Icon;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.style.WidgetStyle;
import appeng.client.gui.widgets.ActionButton;
import appeng.client.gui.widgets.ToggleButton;
import appeng.client.gui.me.common.Repo;
import appeng.menu.me.common.IClientRepo;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.client.AspectRendering;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import com.beiwu.thaumicenergistics_ce.client.gui.ScreenEssentiaTerminalBase;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.mixin.RepoAccessor;

/**
 * ME 奥术编码终端。
 *
 * <p>布局全部由样式文档描述：两种编码模式各有一份文档（{@code arcane_encoding_terminal.json} 与
 * {@code arcane_encoding_terminal_standard.json}），底板、样板面板、空槽覆盖层都是文档里的
 * {@code images} + 背景面板控件，槽位显隐用文档的 {@code hidden}，网络工具面板的坐标也各写各的。
 * 本类只负责：按模式挑文档、把文档里的控件挂上去、画随数据变化的 Vis 与要素读数。</p>
 */
public class ScreenArcaneEncodingTerminal extends ScreenEssentiaTerminalBase<MenuArcaneEncodingTerminal> {

    /** 网格上方那行副标题的控件名，与样式文档的 {@code text} 键同名。 */
    private static final String CRAFTING_GRID_TITLE = "crafting_grid_title";

    /** Vis 读数的锚点控件名：文字以这一格为基准居中。 */
    private static final String VIS_COST = "visCost";

    /** 要素消耗条带的控件名：图标在这一格里从左往右排。 */
    private static final String ASPECT_COSTS = "aspectCosts";

    /** 右侧知识核心样板面板的控件名；JEI 避让区要用它的尺寸。 */
    private static final String MODE_PANEL = "modePanel";

    /** 六种元要素，条带最多排这么多。 */
    private static final int ASPECT_MAX = 6;

    /**
     * 样式文档基名（不含 {@code _standard} 后缀）。面板版、无线版、AE2WTLib 通用终端版各一个，
     * 切模式时按同一个基名换成后缀版本。
     */
    protected final String styleBase;

    /** 构造器收到的终端名，重建界面时要原样再传一次。 */
    protected final Component terminalTitle;

    protected final Inventory playerInventory;

    /** 当前这份文档对应的模式；与菜单同步值不一致时重建界面。 */
    protected final ArcaneEncodingMode styleMode;

    /** 编码按钮。做成 AE2 那样的 16x16 图标按钮：核心槽底下只有 48px 宽，放不下文字。 */
    private ActionButton encodeButton;

    /** AE2 合成编码页同款小叉：清空编码网格。 */
    private ActionButton clearButton;

    /** 允许替代品：配方材料写的是标签时，样板收下整个标签而不只是显示的那个成员。 */
    private ToggleButton substitutionsButton;

    /** 允许流体替代：桶装输入可以用网络里的流体顶替。 */
    private ToggleButton fluidSubstitutionsButton;

    /**
     * 控件必须在这里加，不能放到 {@code init()} 里：{@code AEBaseScreen.init()} 是在末尾才调
     * {@code widgets.populateScreen(...)} 的，之后再加的控件既不会被定位也不会被画出来。
     */
    public ScreenArcaneEncodingTerminal(
            MenuArcaneEncodingTerminal menu, Inventory inventory, Component title, String styleBase) {
        this(menu, inventory, title, styleBase, menu.currentMode());
    }

    protected ScreenArcaneEncodingTerminal(
            MenuArcaneEncodingTerminal menu,
            Inventory inventory,
            Component title,
            String styleBase,
            ArcaneEncodingMode mode) {
        // 标题在这里换掉，不能放到 init() 里：MEStorageScreen.updateBeforeRender() 每帧
        // 都会把构造器传进来的 title 写回 dialog_title。机器的用途交给样式里的副标题去说。
        super(menu, inventory, Component.translatable("gui.ae2.Terminal"), loadStyle(styleBase, mode));
        this.styleBase = styleBase;
        this.terminalTitle = title;
        this.playerInventory = inventory;
        this.styleMode = mode;

        // 状态走 tooltip 第二行，不写按钮上：那一格只有 16px，长文案会压到左边的编码网格。
        encodeButton = new ActionButton(ActionItems.ENCODE, menu::encode) {
            @Override
            public List<Component> getTooltipMessage() {
                return encodeTooltip();
            }
        };
        widgets.add("encodePattern", encodeButton);

        // 与 AE2 CraftingEncodingPanel 完全一致：ActionItems.S_CLOSE（Icon.S_CLEAR，8x8）
        // 加半尺寸、去底框。这三项缺一不可，换成 CLOSE 会画成 16x16 的大叉。
        clearButton = new ActionButton(ActionItems.S_CLOSE, menu::clearGrid);
        clearButton.setHalfSize(true);
        clearButton.setDisableBackground(true);
        widgets.add("craftingClearPattern", clearButton);

        substitutionsButton = toggle(
                Icon.S_SUBSTITUTION_ENABLED,
                Icon.S_SUBSTITUTION_DISABLED,
                menu::setSubstitution,
                "gui.tooltips.ae2.SubstitutionsOn",
                "gui.tooltips.ae2.SubstitutionsOff",
                "gui.tooltips.ae2.SubstitutionsDescEnabled",
                "gui.tooltips.ae2.SubstitutionsDescDisabled");
        widgets.add("craftingSubstitutions", substitutionsButton);

        fluidSubstitutionsButton = toggle(
                Icon.S_FLUID_SUBSTITUTION_ENABLED,
                Icon.S_FLUID_SUBSTITUTION_DISABLED,
                menu::setFluidSubstitution,
                "gui.tooltips.ae2.FluidSubstitutions",
                "gui.tooltips.ae2.FluidSubstitutions",
                "gui.tooltips.ae2.FluidSubstitutionsDescEnabled",
                "gui.tooltips.ae2.FluidSubstitutionsDescDisabled");
        widgets.add("craftingFluidSubstitutions", fluidSubstitutionsButton);

        // 模式开关放左侧公共按钮区，和帮助按钮同一列；图标随当前模式换，点一下切到另一种。
        addToLeftToolbar(new ArcaneEncodingModeButton(
                menu::currentMode, btn -> menu.setMode(menu.currentMode().toggle().value())));

        // 底板与右侧面板都是纯背景，位置与源矩形交给文档描述。
        widgets.addBackgroundPanel("craftingPanel");
        widgets.addBackgroundPanel(MODE_PANEL);
        if (mode == ArcaneEncodingMode.KNOWLEDGE_CORE) {
            // 核心槽的空槽覆盖层：标准模式没有核心槽，那份文档里也就没有这张图。
            widgets.addBackgroundPanel("slotOverlay");
        }
    }

    /** 文档路径：两种模式各一份，基名相同、标准模式带后缀。 */
    private static ScreenStyle loadStyle(String styleBase, ArcaneEncodingMode mode) {
        return StyleLoader.load(stylePath(styleBase, mode));
    }

    private static String stylePath(String styleBase, ArcaneEncodingMode mode) {
        String suffix = mode == ArcaneEncodingMode.STANDARD ? "_standard" : "";
        return "/screens/" + styleBase + suffix + ".json";
    }

    /**
     * 样式文档随界面一起加载，AE2 没有热切换样式的能力，所以切模式只能重建界面。
     * 但渲染期换界面会打断当前这一帧，而 {@code tick()} / {@code containerTick()} 在 AE2 里都是
     * final，所以这里只登记，真正的重建放到下一个客户端 tick。
     * <p>{@code AbstractContainerScreen.removed()} 只调 {@code menu.removed(player)}、不发关闭包，
     * 服务端那边容器仍然开着，重建不会把终端关掉。</p>
     */
    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        if (menu.currentMode() != styleMode) {
            ArcaneEncodingScreens.scheduleRebuild(this);
            return;
        }
        if (encodeButton != null) {
            if (menu.currentMode() == ArcaneEncodingMode.STANDARD) {
                encodeButton.active = menu.gridEmpty()
                        ? menu.canResetPattern()
                        : menu.hasBlankPattern()
                                && menu.patternOutputEmpty()
                                && menu.status != MenuArcaneEncodingTerminal.STATUS_NO_RECIPE;
            } else {
                encodeButton.active = menu.hasCore
                        && (menu.gridEmpty()
                                ? menu.selectedPattern >= 0
                                : menu.status != MenuArcaneEncodingTerminal.STATUS_NO_RECIPE);
            }
        }
        // 清空按钮不跟着网格状态置灰：{@code IconButton} 对 inactive 的按钮会把图标
        // 按 0.5 不透明度再叠一层，看着像盖了块灰布。清空本身是幂等的，空网格点了也没事。
        if (substitutionsButton != null) {
            substitutionsButton.setState(menu.substitution);
        }
        if (fluidSubstitutionsButton != null) {
            fluidSubstitutionsButton.setState(menu.fluidSubstitution);
        }
    }

    /** 已经画过帧没有；只用来抑制「刚打开时用错布局画一帧」。 */
    private boolean drewFirstFrame;

    /**
     * 只在**首帧**抑制绘制，之后照常画。
     *
     * <p>打开界面时，样式文档是按客户端宿主的值选的，而宿主值可能比界面晚一帧，
     * 于是会先用另一种布局画一帧——首帧不画即可避免这个闪。
     * 但切换模式时屏幕上已经有旧布局在显示，继续画旧布局直到新界面接上，
     * 玩家看到的是「原地换布局」，不会闪；若这时也不画，反而会黑一帧。</p>
     */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean firstFrame = !drewFirstFrame;
        drewFirstFrame = true;
        if (firstFrame && menu.currentMode() != styleMode) {
            ArcaneEncodingScreens.scheduleRebuild(this);
            return;
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** 立即用当前模式的文档重建界面；由 {@link ArcaneEncodingScreens} 在下一个 tick 调用。 */
    public void rebuildNow() {
        // 旧界面的物品列表先记下来：新界面构造时会换成空列表，
        // 服务端补发全量之前那一帧物品会整体消失（闪一帧）。
        // 但新界面的 init() 会把列表视图清空重建，所以不能在这里直接灌，
        // 交给下一个界面的 init() 末尾灌。
        if (menu.getClientRepo() instanceof Repo oldRepo) {
            var entries = ((RepoAccessor) oldRepo).modern$entries();
            if (!entries.isEmpty()) {
                ArcaneEncodingScreens.handOffRepoEntries(new ArrayList<>(entries.values()));
            }
        }
        minecraft.setScreen(recreate());
    }

    /** 换一份文档重开。子类（AE2WTLib 通用终端）覆写 {@link #create} 换成自己的类型。 */
    protected Screen recreate() {
        return create(menu.currentMode());
    }

    /** 用指定模式的文档造一个新界面；子类重写成自己的类型。 */
    protected ScreenArcaneEncodingTerminal create(ArcaneEncodingMode mode) {
        return new ScreenArcaneEncodingTerminal(menu, playerInventory, terminalTitle, styleBase, mode);
    }

    @Override
    public void init() {
        // 重建界面时菜单不会重建，槽位的启用状态留在菜单上；先全部打开，
        // 再让样式文档的 hidden 决定这一模式要藏哪些。
        menu.resetSlotVisibility();
        super.init();
        // 文档已经按 hidden 藏过一轮；再兜底把当前模式该显示的一组打开，
        // 防止重建界面时残留的禁用状态把槽和物品整块吞掉。
        menu.ensureModeSlotsVisible(menu.currentMode());
        // 重建界面会换一个新的物品列表：先把旧条目灌回来（避免闪一帧空列表），
        // 再请服务端补一次全量（保证和服务端一致）。
        var carried = ArcaneEncodingScreens.takeRepoEntries();
        if (carried != null && menu.getClientRepo() instanceof Repo repo) {
            repo.handleUpdate(true, carried);
        }
        menu.refreshRepo();
        var subtitle = getStyle().getText().get(CRAFTING_GRID_TITLE);
        if (subtitle != null) {
            // 和 AE2 合成终端同一套：整行宽度、最多原大，长名字才缩。
            Component shown = subtitle.getText();
            subtitle.setScale(Math.min(1.0F, (imageWidth - 16.0F) / Math.max(1, font.width(shown))));
        }
    }

    /**
     * 装了源质访问卡才有罐与药瓶手势：存储栏里的源质行、右键安瓿存取都归这个开关管。
     * 每次点击重新问，不缓存：卡被取出后下一次点击就没手势了。
     */
    @Override
    protected boolean essentiaGesturesAtAll() {
        return menu.hasEssentiaAccessCard();
    }

    /** 和清空按钮同一套：半尺寸 + 去掉底框，缺任一项都会画成压满整格的大图标。 */
    private ToggleButton toggle(
            Icon on,
            Icon off,
            ToggleButton.Listener listener,
            String onKey,
            String offKey,
            String onDescKey,
            String offDescKey) {
        ToggleButton button = new ToggleButton(on, off, listener);
        button.setHalfSize(true);
        button.setDisableBackground(true);
        button.setTooltipOn(List.of(Component.translatable(onKey), Component.translatable(onDescKey)));
        button.setTooltipOff(List.of(Component.translatable(offKey), Component.translatable(offDescKey)));
        return button;
    }

    @Override
    public void drawFG(GuiGraphics graphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(graphics, offsetX, offsetY, mouseX, mouseY);
        if (menu.currentMode() == ArcaneEncodingMode.KNOWLEDGE_CORE) {
            drawSelectionFrame(graphics);
        }

        ThEArcanePattern pattern = menu.currentPattern();
        if (pattern == null) {
            return;
        }
        // drawFG 已经平移到 GUI 原点，所以这里用界面自身的局部坐标。

        // Vis 压在底板产物框正上方 2px，水平居中：那一列只有产物框这么宽，偏一点就压到箭头。
        WidgetStyle anchor = getStyle().getWidget(VIS_COST);
        Point at = anchor.resolve(new Rect2i(0, 0, imageWidth, imageHeight));
        String vis = pattern.chargedVis() + " Vis";
        int visX = at.getX() + anchor.getWidth() / 2 - font.width(vis) / 2;
        int visY = at.getY() - 4 - font.lineHeight;
        graphics.drawString(font, vis, visX, visY, 0xFF6E6EEE, false);

        drawAspectCosts(graphics, pattern);
    }

    /**
     * 要素消耗：六个 aspect 图标排一行，范围由样式文档的 {@code aspectCosts} 给出。
     * 图标边长按条带宽度除出来（64/6=10），数字用 ME 奥术合成终端那套
     * 白色带阴影写在图标右下角，而不是让 {@code AspectRendering} 用自己那层暗色小字。
     */
    private void drawAspectCosts(GuiGraphics graphics, ThEArcanePattern pattern) {
        WidgetStyle band = getStyle().getWidget(ASPECT_COSTS);
        Point origin = band.resolve(new Rect2i(0, 0, imageWidth, imageHeight));
        int bandX = origin.getX();
        int bandY = origin.getY();
        int bandWidth = band.getWidth();
        int bandHeight = band.getHeight();
        int chip = Math.min(bandHeight, bandWidth / ASPECT_MAX);
        if (chip <= 0) {
            return;
        }
        int pitch = ASPECT_MAX > 1 && bandWidth - chip * ASPECT_MAX > 0
                ? chip + (bandWidth - chip * ASPECT_MAX) / (ASPECT_MAX - 1)
                : chip;
        int y = bandY + (bandHeight - chip) / 2;
        int x = bandX + (bandWidth - pitch * ASPECT_MAX + pitch - chip) / 2;
        float shrink = (float) chip / AspectRendering.GUI_ICON_SIZE;
        int drawn = 0;
        for (AspectInstance entry : pattern.crystals().entries()) {
            if (drawn >= ASPECT_MAX) {
                break;
            }
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            graphics.pose().scale(shrink, shrink, 1.0F);
            // amount 传 0：数量自己画，Thaumaturge 那层暗色小字在半尺寸下看不清。
            AspectRendering.renderGui(graphics, font, 0, 0, entry.aspect(), 0.0F);
            String text = String.valueOf(Math.round(entry.amount()));
            graphics.drawString(
                    font,
                    text,
                    AspectRendering.GUI_ICON_SIZE - font.width(text) + 1,
                    AspectRendering.GUI_ICON_SIZE - 6,
                    0xFFFFFF,
                    true);
            graphics.pose().popPose();
            x += pitch;
            drawn++;
        }
    }

    /**
     * 选中样板的虹色外框：1px 描边绕槽位一圈，颜色沿周长走色相、随时间流动。
     * 画在槽位外面（slot.x-1 起 18px），不会盖住样板自己的图标。
     */
    private void drawSelectionFrame(GuiGraphics graphics) {
        List<Slot> slots = menu.patternSlots();
        int index = menu.selectedPattern;
        if (index < 0 || index >= slots.size()) {
            return;
        }
        Slot slot = slots.get(index);
        int x = slot.x - 1;
        int y = slot.y - 1;
        int size = 18;
        long tick = System.currentTimeMillis() / 24L;
        for (int i = 0; i < size; i++) {
            graphics.fill(x + i, y, x + i + 1, y + 1, rainbow(tick, i));
            graphics.fill(x + i, y + size - 1, x + i + 1, y + size, rainbow(tick, size * 3 - i));
        }
        for (int i = 1; i < size - 1; i++) {
            graphics.fill(x, y + i, x + 1, y + i + 1, rainbow(tick, size * 4 - i));
            graphics.fill(x + size - 1, y + i, x + size, y + i + 1, rainbow(tick, size + i));
        }
    }

    private static int rainbow(long tick, int offset) {
        float hue = Math.floorMod(tick + offset * 6L, 360L) / 360.0F;
        return 0xFF000000 | Mth.hsvToRgb(hue, 0.85F, 1.0F);
    }

    /**
     * 样板槽点击只做选中，不搬东西：那些槽位是只读镜像，真正的数据在核心物品里。
     * 再次点同一个槽取消选中。标准模式下这些槽是隐藏的，这个分支自然走不到。
     */
    @Override
    protected void slotClicked(Slot slot, int slotId, int mouseButton, ClickType type) {
        var patternSlots = menu.patternSlots();
        int index = patternSlots.indexOf(slot);
        if (index >= 0) {
            menu.selectPattern(menu.selectedPattern == index ? -1 : index);
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    /**
     * 第一行直接用 AE2 样板编码终端那句 Encode Pattern，第二行才是这台机器自己的状态。
     * 没有额外状态（可以正常编码）时只留一行，免得多一行废话。
     */
    private List<Component> encodeTooltip() {
        List<Component> lines = new ArrayList<>(2);
        lines.add(Component.translatable("gui.tooltips.ae2.Encode"));
        Component state = encodeState();
        if (state != null) {
            lines.add(state);
        }
        return lines;
    }

    private @Nullable Component encodeState() {
        if (menu.currentMode() == ArcaneEncodingMode.STANDARD) {
            if (menu.gridEmpty()) {
                return menu.canResetPattern() ? label("reset_blank") : label("empty");
            }
            if (!menu.hasBlankPattern()) {
                return label("no_blank");
            }
            if (!menu.patternOutputEmpty()) {
                return label("output_full");
            }
            return switch (menu.status) {
                case MenuArcaneEncodingTerminal.STATUS_NO_RECIPE -> Component.translatable("gui.ae2.InvalidPattern");
                case MenuArcaneEncodingTerminal.STATUS_RESEARCH_LOCKED -> label("locked");
                default -> null;
            };
        }
        if (!menu.hasCore) {
            return label("no_core");
        }
        if (menu.gridEmpty()) {
            return label(menu.selectedPattern >= 0 ? "delete" : "empty");
        }
        return switch (menu.status) {
            // 网格填了但解析不出配方，AE2 那边就叫这个。
            case MenuArcaneEncodingTerminal.STATUS_NO_RECIPE -> Component.translatable("gui.ae2.InvalidPattern");
            case MenuArcaneEncodingTerminal.STATUS_CORE_FULL -> label("full");
            case MenuArcaneEncodingTerminal.STATUS_ALREADY_STORED -> label("stored");
            case MenuArcaneEncodingTerminal.STATUS_RESEARCH_LOCKED -> label("locked");
            default -> null;
        };
    }

    private static Component label(String key) {
        return Component.translatable("gui.thaumicenergistics_modern.arcane_encoding_terminal." + key);
    }
}
