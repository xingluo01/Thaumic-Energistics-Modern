package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client;

import appeng.client.gui.Icon;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.IconButton;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;

/**
 * 编码模式切换按钮。
 *
 * <p>图标来自本 mod 自己的 {@code states.png}：(0,32) 是标准编码模式，(16,32) 是知识核心编码模式。
 * AE2 的 {@link Icon} 是枚举，塞不进自定义精灵，所以继承 {@link IconButton} 只为拿它的
 * 底框、悬停位移与点击音效，图标自己在 {@link #renderWidget} 里画。</p>
 */
public class ArcaneEncodingModeButton extends IconButton {

    private static final ResourceLocation SPRITE =
            ThaumicEnergisticsModern.id("textures/gui/states.png");

    /** 标准模式的图标列，与 {@link #CORE_U} 同一行。 */
    private static final int STANDARD_U = 0;

    private static final int CORE_U = 16;

    private static final int SPRITE_V = 32;

    private final Supplier<ArcaneEncodingMode> mode;

    public ArcaneEncodingModeButton(Supplier<ArcaneEncodingMode> mode, OnPress onPress) {
        super(onPress);
        this.mode = mode;
    }

    /**
     * 图标自己画：{@code IconButton} 在图标为 null 时只铺底框，正好留出这一格。
     */
    @Override
    protected Icon getIcon() {
        return null;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.renderWidget(graphics, mouseX, mouseY, partial);
        if (!visible) {
            return;
        }
        int u = mode.get() == ArcaneEncodingMode.STANDARD ? STANDARD_U : CORE_U;
        // 必须和 IconButton 里的原生图标同一层（zOffset 3）：底框画在 2 层，
        // 直接用 graphics.blit 落在 0 层，会被底框整块盖住，看起来就是「图标没显示」。
        Blitter.texture(SPRITE, 256, 256)
                .src(u, SPRITE_V, 16, 16)
                .dest(getX(), getY() + 1)
                .zOffset(3)
                .blit(graphics);
    }

    @Override
    public List<Component> getTooltipMessage() {
        String id = mode.get().langKey();
        return List.of(
                Component.translatable("gui.thaumicenergistics_modern.arcane_encoding_terminal.mode." + id),
                Component.translatable("gui.thaumicenergistics_modern.arcane_encoding_terminal.mode." + id + ".desc")
                        .withStyle(net.minecraft.ChatFormatting.GRAY),
                Component.translatable("gui.thaumicenergistics_modern.arcane_encoding_terminal.mode.hint")
                        .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }
}
