package com.xingluo.thaumicenergistics_modern.addons.extendedassembler.client;

import appeng.client.gui.Icon;
import appeng.client.gui.implementations.UpgradeableScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.PaletteColor;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.ProgressBar;
import appeng.menu.SlotSemantics;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.client.AspectRendering;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client.StyleLoader;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.ExtendedAssemblerSlots;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.ExtendedAssemblerVis;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.MenuExtendedArcaneAssembler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

/**
 * 拓展奥术装配室界面：分页按钮、进度条、装备/法杖空槽覆盖层，以及 6 个元始槽的预估消耗。
 */
public class ScreenExtendedArcaneAssembler extends UpgradeableScreen<MenuExtendedArcaneAssembler> {

    private static final ResourceLocation STATES =
            ResourceLocation.fromNamespaceAndPath("thaumicenergistics_modern", "textures/gui/states.png");
    private static final int[] GEAR_OVERLAY_Y = {0, 16, 32, 48};
    private static final int WAND_OVERLAY_Y = 64;

    /** 样式文档里那一行减免文本的 id。 */
    private static final String DISCOUNT_TEXT = "discount";

    /** AE 界面文本统一用标准像素体；不指定时走 Minecraft 默认字体，会被高清字体资源包替换。 */
    private static final Style AE_FONT = Style.EMPTY.withFont(Minecraft.DEFAULT_FONT);

    /** 上次写进样式文本的减免值，避免每帧重复构造 Component。 */
    private int lastDiscount = Integer.MIN_VALUE;

    private final ProgressBar progressBar;
    private final IconButton nextPage;
    private final IconButton previousPage;
    private final Map<Slot, PrimalRef> primalIndex = new HashMap<>();

    /** 元始槽在页内的序号（0~5）与所属页；只有当前页的槽才画图标，否则 8 页会在同一坐标叠画。 */
    private record PrimalRef(int index, int page) {}

    public ScreenExtendedArcaneAssembler(MenuExtendedArcaneAssembler menu, Inventory playerInventory,
            Component title) {
        super(menu, playerInventory, title,
                StyleLoader.load("/screens/extended_arcane_assembler.json"));

        this.progressBar = new ProgressBar(menu, style.getImage("progressBar"), ProgressBar.Direction.VERTICAL);
        widgets.add("progressBar", progressBar);

        this.nextPage = new IconButton(button -> menu.nextPage()) {
            @Override
            protected Icon getIcon() {
                return Icon.ARROW_RIGHT;
            }
        };
        this.previousPage = new IconButton(button -> menu.previousPage()) {
            @Override
            protected Icon getIcon() {
                return Icon.ARROW_LEFT;
            }
        };
        nextPage.setMessage(Component.translatable("gui.thaumicenergistics_modern.extended_arcane_assembler.next"));
        previousPage.setMessage(
                Component.translatable("gui.thaumicenergistics_modern.extended_arcane_assembler.previous"));
        addToLeftToolbar(nextPage);
        addToLeftToolbar(previousPage);
    }

    @Override
    protected void init() {
        super.init();
        // 每页 6 个元始槽：左列 3、右列 3，顺序与 TTAspects.PRIMALS 一致。
        primalIndex.clear();
        for (int page = 0; page < ExtendedAssemblerSlots.PAGES; page++) {
            List<Slot> slots = new ArrayList<>(getMenu().getSlots(ExtendedAssemblerSlots.PRIMAL_LEFT[page]));
            slots.addAll(getMenu().getSlots(ExtendedAssemblerSlots.PRIMAL_RIGHT[page]));
            for (int i = 0; i < slots.size(); i++) {
                primalIndex.put(slots.get(i), new PrimalRef(i, page));
            }
        }
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        getMenu().showPage();

        int page = getMenu().getPage();
        previousPage.setVisibility(page > 0);
        nextPage.setVisibility(page < getMenu().getMaxPage() - 1);
        progressBar.setFullMsg(Component.translatable(
                "gui.thaumicenergistics_modern.extended_arcane_assembler.progress",
                getMenu().getCurrentProgress()).withStyle(AE_FONT));
    }

    @Override
    public void renderSlot(GuiGraphics graphics, Slot slot) {
        super.renderSlot(graphics, slot);
        drawSlotOverlay(graphics, slot);
    }

    private void drawSlotOverlay(GuiGraphics graphics, Slot slot) {
        // 装备槽空位显示部位图标；索引与 GEAR 语义的槽位顺序一致。
        List<Slot> gear = getMenu().getSlots(ExtendedAssemblerSlots.GEAR);
        int gearIndex = gear.indexOf(slot);
        if (gearIndex >= 0 && slot.getItem().isEmpty()) {
            Blitter.texture(STATES)
                    .src(224, GEAR_OVERLAY_Y[Math.min(gearIndex, GEAR_OVERLAY_Y.length - 1)], 16, 16)
                    .dest(slot.x, slot.y)
                    .zOffset(20)
                    .blit(graphics);
            return;
        }

        if (getMenu().getSlots(ExtendedAssemblerSlots.WAND).contains(slot) && slot.getItem().isEmpty()) {
            Blitter.texture(STATES)
                    .src(224, WAND_OVERLAY_Y, 16, 16)
                    .dest(slot.x, slot.y)
                    .zOffset(20)
                    .blit(graphics);
            return;
        }

        PrimalRef primal = primalIndex.get(slot);
        // 没插样板的页不画元始图标与读数：暗底上还亮着六个图案，看起来不像「未运行」。
        if (primal != null && primal.page() == getMenu().getPage() && getMenu().pageHasPattern) {
            drawPrimalCost(graphics, slot, primal.index());
        }
    }

    private void drawPrimalCost(GuiGraphics graphics, Slot slot, int index) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var aspect = Aspects.resolve(level, TTAspects.PRIMALS.get(index));
        if (aspect == null) {
            return;
        }
        var font = Minecraft.getInstance().font;
        // 最后一个参数是「要素数量」，不是缩放：传 1.0 会在图标角上多印一个 1，
        // 与下面的消耗读数叠成两个数。这里传 0 只画图标，数字由下面的读数独占那个角。
        AspectRendering.renderGui(graphics, font, slot.x, slot.y, aspect, 0.0F);
        int cost = getMenu().getPrimalCost(index);
        // 槽位数字用注册文本，并显式指定 AE 用的标准像素体：
        // 不指定时走 Minecraft 默认字体，会被高清字体资源包替换掉。
        String text = Component.translatable(
                "gui.thaumicenergistics_modern.extended_arcane_assembler.vis",
                ExtendedAssemblerVis.visText(cost)).withStyle(AE_FONT).getString();
        // 读数占的就是要素数量那个角：右下、右对齐贴边、底部贴边。
        float textScale = 0.55F;
        int textWidth = Math.round(font.width(text) * textScale);
        int textHeight = Math.round(font.lineHeight * textScale);
        int x = slot.x + 16 - textWidth;
        int y = slot.y + 16 - textHeight;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 300.0F);
        graphics.pose().scale(textScale, textScale, 1.0F);
        // 不画阴影：AEBaseScreen 渲染样式文本时也不带阴影，两者字形观感才能对齐。
        graphics.drawString(font, text, 0, 0, 0xFFFFC04A, false);
        graphics.pose().popPose();
    }

    @Override
    public void drawFG(GuiGraphics graphics, int offsetX, int offsetY, int mouseX, int mouseY) {
        super.drawFG(graphics, offsetX, offsetY, mouseX, mouseY);
        drawPageLabel(graphics);
        updateDiscountText();
    }

    /**
     * 页码文案。减免那行不走这里：它已改为样式文档里的 {@code discount} 文本元素，
     * 位置与缩放由 json 定义，客户端只负责改内容。
     */
    private void drawPageLabel(GuiGraphics graphics) {
        graphics.drawString(
                getMinecraft().font,
                Component.translatable("gui.thaumicenergistics_modern.extended_arcane_assembler.page",
                        getMenu().getPage() + 1, getMenu().getMaxPage()),
                8,
                18,
                style.getColor(PaletteColor.DEFAULT_TEXT_COLOR).toARGB(),
                false);
    }

    /**
     * 把服务端同步过来的减免写进样式文档的 {@code discount} 文本元素。
     *
     * <p>数值由服务端算好随字段包同步，客户端不重复读装备槽——装备槽的物品包和字段包谁先到
     * 没有保证，自己算会出现「读数是上一 tick 的」这种闪动。</p>
     *
     * <p>走 AE 的文本覆盖通道（{@code setTextContent}）而不是直接改样式文档里的 Component：
     * 覆盖内容只换内容，位置、缩放仍由样式文档决定；同时显式带上 AE 用的标准像素体，
     * 否则会落到 Minecraft 默认字体，被高清字体资源包换掉。</p>
     */
    private void updateDiscountText() {
        if (getStyle().getText().get(DISCOUNT_TEXT) == null) {
            return;
        }
        int value = getMenu().gearDiscount;
        if (value == lastDiscount) {
            return;
        }
        lastDiscount = value;
        setTextContent(DISCOUNT_TEXT, Component.translatable(
                "gui.thaumicenergistics_modern.extended_arcane_assembler.discount", value)
                .withStyle(AE_FONT));
    }
}
