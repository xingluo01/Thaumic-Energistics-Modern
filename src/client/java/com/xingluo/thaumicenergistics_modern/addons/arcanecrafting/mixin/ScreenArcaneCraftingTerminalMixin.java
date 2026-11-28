package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.client.Point;
import appeng.client.gui.style.WidgetStyle;
import appeng.core.AEConfig;
import com.beiwu.thaumicenergistics_ce.client.gui.ScreenArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.leclowndu93150.thaumaturge.client.screen.TTTooltips;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 奥术合成终端的样式适配。
 *
 * <p>按钮本体、回调与持久化全部由 TECE 发布版自己创建，本类只把两个上游小按钮
 * 重定位到新样式文档给出的坐标；vis 行只补画发布版不认识的 {@code visUpcoming}。
 * 不替换按钮、不改 WidgetContainer，避免双份控件与 reinitalize 时的重复 id。</p>
 */
@Mixin(ScreenArcaneCraftingTerminal.class)
public abstract class ScreenArcaneCraftingTerminalMixin {

    private static final String LEGACY_BUTTON = "ArcaneGridReturnButton";

    /** 关窗清网格：沿用 AE2 同名客户端选项。 */
    @Inject(method = "removed", at = @At("HEAD"))
    private void modern$clearGridOnClose(CallbackInfo ci) {
        if (AEConfig.instance().isClearGridOnClose()) {
            ((ScreenArcaneCraftingTerminal) (Object) this).getMenu().returnCraftingGrid(true);
        }
    }

    /**
     * 把上游两个清网格按钮搬到新样式的坐标。children 里的顺序固定：
     * 第一个退回网络、第二个退回玩家背包，与样式的 clearCraftingGrid / clearToPlayerInv 对应。
     */

    /**
     * 副标题固定显示「奥术合成」。
     *
     * <p>上游 2.7.6.1 在 {@code init()} 里把 {@code crafting_grid_title} 顶成了终端自己的名字，
     * 于是面板版显示「ME奥术合成终端」、无线版显示「无线奥术合成终端」，比其它终端长一截，
     * 还会把字号缩小。开发分支已删掉这行，本仓跑发布版，故在这里改回样式文档里的固定文案。</p>
     */
    @Inject(method = "init", at = @At("TAIL"))
    private void modern$fixCraftingSubtitle(CallbackInfo ci) {
        var screen = (appeng.client.gui.AEBaseScreen<?>) (Object) this;
        ((AEBaseScreenInvoker) this).modern$setTextContent(
                "crafting_grid_title",
                net.minecraft.network.chat.Component.translatable("gui.thaumicenergistics_modern.arcane_crafting"));
        var subtitle = screen.getStyle().getText().get("crafting_grid_title");
        if (subtitle != null) {
            // 上游按长名字算过缩放，改短文案后要还原成原大。
            subtitle.setScale(1.0F);
        }
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void modern$repositionReturnButtons(CallbackInfo ci) {
        var screen = (ScreenArcaneCraftingTerminal) (Object) this;
        var origin = (ContainerScreenFieldsAccessor) this;
        var style = screen.getStyle();
        WidgetStyle toNetwork = style.getWidget("clearCraftingGrid");
        WidgetStyle toPlayer = style.getWidget("clearToPlayerInv");
        if (toNetwork == null && toPlayer == null) {
            return;
        }
        int index = 0;
        for (var child : screen.children()) {
            if (child == null || !child.getClass().getName().endsWith(LEGACY_BUTTON)) {
                continue;
            }
            WidgetStyle target = index++ == 0 ? toNetwork : toPlayer;
            if (target != null && child instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
                Point at = target.resolve(new Rect2i(0, 0, 0, origin.modern$imageHeight()));
                widget.setPosition(origin.modern$leftPos() + at.getX(), origin.modern$topPos() + at.getY());
            }
        }
    }

    /**
     * vis 两行文字的缩放：发布版把上限写死成 0.55 / 0.6，9px 高的条带里显得偏小。
     * 这里接管绘制，把「即将消耗」与「可用」两行提到动态最大 0.8（装不下仍按宽度往下缩），
     * 其余行（灵气不足那行）保持发布版原来的比例。
     */
    @Inject(method = "drawAuraText", at = @At("HEAD"), cancellable = true)
    private void modern$drawAuraText(
            GuiGraphics graphics, String widget, Component text, int color, float maxScale, CallbackInfo ci) {
        boolean visLine = "visRequired".equals(widget) || "visAvailable".equals(widget);
        if (!visLine) {
            return;
        }
        WidgetStyle strip = ((ScreenArcaneCraftingTerminal) (Object) this).getStyle().getWidget(widget);
        if (strip == null || strip.getWidth() <= 0 || strip.getHeight() <= 0) {
            ci.cancel();
            return;
        }
        var geometry = (ContainerScreenFieldsAccessor) this;
        Point at = strip.resolve(new Rect2i(0, 0, geometry.modern$imageWidth(), geometry.modern$imageHeight()));
        var font = Minecraft.getInstance().font;
        float scale = Math.min(0.8F, (float) strip.getWidth() / Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(
                at.getX() + strip.getWidth() / 2.0F,
                at.getY() + (strip.getHeight() - font.lineHeight * scale) / 2.0F,
                0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, -font.width(text) / 2, 0, color, false);
        graphics.pose().popPose();
        ci.cancel();
    }

    /**
     * 补回 dev 分支里 vis 两行的悬停提示：发布版只保留费用图标 tooltip，
     * 样式里的 visRequired / visAvailable 因此没有说明。文案取自 Thaumaturge 的 TTTooltips。
     * <p>数字本身由发布版 {@code drawFG} 自己画（它取的就是 {@code visRequired} 这一格），
     * 这里只管悬停，不重复绘制。</p>
     */
    @Inject(method = "render", at = @At("TAIL"))
    private void modern$renderVisTooltips(
            GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        var screen = (ScreenArcaneCraftingTerminal) (Object) this;
        var menu = screen.getMenu();
        List<Component> tooltip = null;
        if (modern$hovering("visRequired", mouseX, mouseY)) {
            // 没有配方时这一行是空的（发布版按同一条件决定画不画数字），提示也一起消失，
            // 否则会出现「有说明、没数字」的空行。
            if (menu.requiredAuraVis <= 0) {
                return;
            }
            // 未聚焦时 dev 分支多给一条「加价 n%」；只调 workbenchVisCost() 会少这一行。
            tooltip = menu.auraDiscountPercent > 0
                    ? TTTooltips.workbenchVisCostDiscounted(menu.auraDiscountPercent)
                    : TTTooltips.workbenchVisCostUnfocused(
                            Math.round((ThEArcanePattern.CRAFT_AURA_SURCHARGE - 1.0F) * 100.0F));
        } else if (modern$hovering("visAvailable", mouseX, mouseY)) {
            int required = menu.requiredAuraVis;
            boolean insufficient = required > 0 && menu.availableAuraVis < required;
            tooltip = TTTooltips.workbenchVisAvailable(insufficient);
        }
        if (tooltip != null && !tooltip.isEmpty()) {
            screen.drawTooltipWithHeader(graphics, mouseX, mouseY, tooltip);
        }
    }

    /** 样式控件矩形是否含鼠标；isHovering 会自行扣除面板偏移。 */
    private boolean modern$hovering(String id, int mouseX, int mouseY) {
        var screen = (ScreenArcaneCraftingTerminal) (Object) this;
        WidgetStyle strip = screen.getStyle().getWidget(id);
        if (strip == null || strip.getWidth() <= 0 || strip.getHeight() <= 0) {
            return false;
        }
        var geometry = (ContainerScreenFieldsAccessor) this;
        Point at = strip.resolve(new Rect2i(0, 0, 0, geometry.modern$imageHeight()));
        // isHovering 在 AbstractContainerScreen 是 protected，这里按同一语义自行判定：
        // 控件坐标相对面板，鼠标坐标是屏幕坐标，先扣掉面板原点。
        int x = mouseX - geometry.modern$leftPos() - at.getX();
        int y = mouseY - geometry.modern$topPos() - at.getY();
        return x >= 0 && x < strip.getWidth() && y >= 0 && y < strip.getHeight();
    }
}
