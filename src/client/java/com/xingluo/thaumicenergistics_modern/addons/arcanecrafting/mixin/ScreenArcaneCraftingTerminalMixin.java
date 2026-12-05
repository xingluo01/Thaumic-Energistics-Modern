package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.stacks.AmountFormat;
import appeng.client.Point;
import appeng.client.gui.style.WidgetStyle;
import appeng.core.AEConfig;
import com.beiwu.thaumicenergistics_ce.client.gui.ScreenArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.menu.slot.CrystalSlot;
import com.beiwu.thaumicenergistics_ce.network.ArcaneCraftCostPayload;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.client.AspectRendering;
import com.leclowndu93150.thaumaturge.client.screen.TTTooltips;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKeyType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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

    /** 网络存储那一半读数的颜色，与环境值的蓝紫拉开，避免看成同一个数。 */
    private static final int NETWORK_VIS_COLOR = 0xFF4FC3C3;

    @Shadow private List<ArcaneCraftCostPayload.AspectCost> costs;

    @Shadow private List<ArcaneCraftCostPayload.CrystalCost> crystals;

    /** 当前打开的终端；{@code acceptCost} 是静态入口，靠它拿到写字段的实例。 */
    @Shadow private static ScreenArcaneCraftingTerminal open;

    /** 法杖 vis 消耗，按要素画到对应水晶槽上；不包含晶体消耗。 */
    @Unique private List<ArcaneCraftCostPayload.AspectCost> modern$slotVis = List.of();

    /** 网络里存的 vis，按存储单位记；每个 tick 从终端自己的清单刷一次。 */
    @Unique private long modern$networkVisUnits;

    /** 关窗清网格：沿用 AE2 同名客户端选项。 */
    @Inject(method = "removed", at = @At("HEAD"))
    private void modern$clearGridOnClose(CallbackInfo ci) {
        if (AEConfig.instance().isClearGridOnClose()) {
            ((ScreenArcaneCraftingTerminal) (Object) this).getMenu().returnCraftingGrid(true);
        }
    }

    /**
     * 副标题固定显示「奥术合成」。
     *
     * <p>上游在 {@code init()} 里用终端物品名覆写 {@code crafting_grid_title}，面板版与无线版
     * 名称都更长，会把字号缩小。这里在 init 末尾改回固定文案并还原缩放。</p>
     */
    @Inject(method = "init", at = @At("TAIL"))
    private void modern$fixCraftingSubtitle(CallbackInfo ci) {
        var screen = (appeng.client.gui.AEBaseScreen<?>) (Object) this;
        ((AEBaseScreenInvoker) this).modern$setTextContent(
                "crafting_grid_title",
                net.minecraft.network.chat.Component.translatable("gui.thaumicenergistics_modern.arcane_crafting"));
        var subtitle = screen.getStyle().getText().get("crafting_grid_title");
        if (subtitle != null) {
            // 上游按终端名算过缩放，换成固定文案后要还原成原大。
            subtitle.setScale(1.0F);
        }
    }

    /** 把上游两个清网格按钮搬到样式坐标；children 顺序固定：首个退回网络，第二个退回背包。 */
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
     * vis 两行的缩放：上游 {@code drawAuraText} 把上限写死成 0.55 / 0.6，9px 高的条带里偏小。
     * 这里接管 {@code visRequired} 与 {@code visAvailable} 的绘制，动态上限提到 0.8，装不下仍
     * 按条带宽度往下缩；其余行（灵气不足）保持上游比例。
     *
     * <p>{@code visAvailable} 改成两个读数：左边是终端所在位置的环境灵气，右边是网络里存的
     * vis。两者用不同颜色和分隔符区分，悬停提示里各自写明；本行只报数，不表示两者都能付账。</p>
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
        if ("visAvailable".equals(widget)) {
            modern$drawAvailableVis(graphics, strip, at, font, color);
            ci.cancel();
            return;
        }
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
     * 可用行画成「环境值 + 网络值」两段，整体居中。
     *
     * <p>网络值按 AE 的短格式给（千位折 k），环境值本来就是个小整数，不做格式化，
     * 两者的换算都在各自的取数处完成，这里只管排字。</p>
     */
    @Unique
    private void modern$drawAvailableVis(
            GuiGraphics graphics, WidgetStyle strip, Point at, net.minecraft.client.gui.Font font, int envColor) {
        var menu = ((ScreenArcaneCraftingTerminal) (Object) this).getMenu();
        String env = Integer.toString(menu.availableAuraVis);
        String net = VisKey.INSTANCE.formatAmount(modern$networkVisUnits, AmountFormat.SLOT);
        String joiner = " + ";
        int width = font.width(env) + font.width(joiner) + font.width(net);
        float scale = Math.min(0.8F, (float) strip.getWidth() / Math.max(1, width));
        graphics.pose().pushPose();
        graphics.pose().translate(
                at.getX() + strip.getWidth() / 2.0F,
                at.getY() + (strip.getHeight() - font.lineHeight * scale) / 2.0F,
                0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        int x = -width / 2;
        graphics.drawString(font, env, x, 0, envColor, false);
        x += font.width(env);
        graphics.drawString(font, joiner, x, 0, 0xFF6B6B6B, false);
        x += font.width(joiner);
        graphics.drawString(font, net, x, 0, NETWORK_VIS_COLOR, false);
        graphics.pose().popPose();
    }

    /**
     * 网络 vis 每 tick 刷一次：{@code repo} 是终端自己在收的同步清单，逐帧扫没有必要。
     *
     * <p>清单里同一个键只出现一条，累加是为了防万一被拆成多条；数量按存储单位累加，
     * 显示时再由 {@link VisKey} 按 25 单位一 Vis 折算。</p>
     */
    @Inject(method = "containerTick", at = @At("TAIL"))
    private void modern$refreshNetworkVis(CallbackInfo ci) {
        var repo = ((MEStorageScreenRepoAccessor) (Object) this).modern$repo();
        long units = 0;
        if (repo != null) {
            for (var entry : repo.getAllEntries()) {
                if (entry.getWhat() != null && entry.getWhat().getType() == VisKeyType.INSTANCE) {
                    units += Math.max(0L, entry.getStoredAmount());
                }
            }
        }
        modern$networkVisUnits = units;
    }

    /**
     * vis 两行的悬停提示：上游只给费用图标发 tooltip，{@code visRequired} / {@code visAvailable}
     * 没有说明，文案取自 Thaumaturge 的 TTTooltips。
     *
     * <p>数字由 {@code drawFG} 经 {@code drawAuraText} 画出，可用行已由本类接管成双读数，
     * 所以这里在原有说明后面补两行，指明左右两个数各自是什么。</p>
     */
    @Inject(method = "render", at = @At("TAIL"))
    private void modern$renderVisTooltips(
            GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        var screen = (ScreenArcaneCraftingTerminal) (Object) this;
        var menu = screen.getMenu();
        List<Component> tooltip = null;
        if (modern$hovering("visRequired", mouseX, mouseY)) {
            // 无配方时该行不画数字，提示也一并隐藏，避免出现「有说明、没数字」的空行。
            if (menu.requiredAuraVis <= 0) {
                return;
            }
            // 未聚焦时多一行「加价 n%」；只调 workbenchVisCost() 会漏掉这一行。
            tooltip = menu.auraDiscountPercent > 0
                    ? TTTooltips.workbenchVisCostDiscounted(menu.auraDiscountPercent)
                    : TTTooltips.workbenchVisCostUnfocused(
                            Math.round((ThEArcanePattern.CRAFT_AURA_SURCHARGE - 1.0F) * 100.0F));
        } else if (modern$hovering("visAvailable", mouseX, mouseY)) {
            int required = menu.requiredAuraVis;
            boolean insufficient = required > 0 && menu.availableAuraVis < required;
            // 行上只排两个数字，各自是什么靠这几行说明；上游那段解释仍排在最前。
            tooltip = new ArrayList<>(TTTooltips.workbenchVisAvailable(insufficient));
            tooltip.add(Component.translatable(
                    "gui.thaumicenergistics_modern.arcane_terminal.vis_env", menu.availableAuraVis));
            tooltip.add(Component.translatable(
                    "gui.thaumicenergistics_modern.arcane_terminal.vis_network",
                    VisKey.INSTANCE.formatAmount(modern$networkVisUnits, AmountFormat.SLOT)));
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

    /**
     * 费用预览搬家：成品槽下方的费用条整条取消，法杖 vis 改画到对应要素的水晶槽上。
     * 晶体消耗不再显示（水晶只能由 JEI 转移写入，数量不需要玩家自己算）。
     *
     * <p>注入必须落在这个静态入口上：{@code acceptArcaneCraftCost} 只是接口转发，
     * {@code costs} / {@code crystals} 的赋值全在 {@code acceptCost} 里。</p>
     */
    @Inject(method = "acceptCost", at = @At("TAIL"))
    private static void modern$moveCostPreview(ArcaneCraftCostPayload payload, CallbackInfo ci) {
        if (open == null) {
            return;
        }
        ((ScreenArcaneCraftingTerminalMixin) (Object) open).modern$applySlotVis(payload.aspects());
    }

    /** 换引用而不是 clear()：上游赋给这两个字段的可能是不可变列表。 */
    @Unique
    private void modern$applySlotVis(List<ArcaneCraftCostPayload.AspectCost> aspects) {
        modern$slotVis = List.copyOf(aspects);
        costs = List.of();
        crystals = List.of();
    }

    /** 水晶槽上的 vis 预览：要素图标缩到槽内，右下角叠消耗的 vis 数。 */
    @Inject(method = "render", at = @At("TAIL"))
    private void modern$drawCrystalVis(
            GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (modern$slotVis.isEmpty()) {
            return;
        }
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var menu = ((ScreenArcaneCraftingTerminal) (Object) this).getMenu();
        var geometry = (ContainerScreenFieldsAccessor) this;
        var font = Minecraft.getInstance().font;
        List<net.minecraft.world.inventory.Slot> slots =
                new ArrayList<>(menu.getSlots(MenuArcaneCraftingTerminal.CRYSTALS_LEFT));
        slots.addAll(menu.getSlots(MenuArcaneCraftingTerminal.CRYSTALS_RIGHT));
        for (var slot : slots) {
            if (!(slot instanceof CrystalSlot crystal)) {
                continue;
            }
            var key = crystal.requiredAspect();
            var cost = modern$costFor(key.location());
            if (cost == null) {
                continue;
            }
            var aspect = Aspects.resolve(level, key);
            if (aspect == null) {
                continue;
            }
            int slotX = geometry.modern$leftPos() + slot.x;
            int slotY = geometry.modern$topPos() + slot.y;
            // 最后一个参数是要素数量而不是缩放：传 1.0 会在图标角上多印一个 1，
            // 与右下角的 vis 读数重叠。传 0 只画图标，数字留给下面的读数。
            AspectRendering.renderGui(graphics, font, slotX, slotY, aspect, 0.0F);
            String text = modern$visText(cost.centivis());
            float textScale = 0.55F;
            int textWidth = Math.round(font.width(text) * textScale);
            int textHeight = Math.round(font.lineHeight * textScale);
            // 堆叠数已由 AbstractContainerScreenMixin 关掉，右下角只留给 vis 读数。
            int boxX = slotX + 16 - textWidth;
            int boxY = slotY + 16 - textHeight;
            graphics.pose().pushPose();
            graphics.pose().translate(boxX, boxY, 300.0F);
            graphics.pose().scale(textScale, textScale, 1.0F);
            graphics.drawString(font, text, 0, 0, 0xFFFFC04A, true);
            graphics.pose().popPose();
        }
    }


    @Unique
    private ArcaneCraftCostPayload.AspectCost modern$costFor(
            net.minecraft.resources.ResourceLocation aspect) {
        for (var cost : modern$slotVis) {
            if (cost.aspect().equals(aspect)) {
                return cost;
            }
        }
        return null;
    }

    /**
     * centivis 到 vis 的显示：整 vis 不带小数，否则保留两位。
     *
     * <p>载荷按 TECE 口径给的是 centivis（1 Vis = 100），不能拿本仓网络条目的 25 去除——
     * 那会把费用显示成四倍。</p>
     */
    @Unique
    private static String modern$visText(int centivis) {
        int perVis = com.beiwu.thaumicenergistics_ce.recipe.arcane.TerminalAuraPayment.CENTIVIS_PER_VIS;
        if (centivis % perVis == 0) {
            return Integer.toString(centivis / perVis);
        }
        return String.format(Locale.ROOT, "%.2f", centivis / (double) perVis);
    }
}
