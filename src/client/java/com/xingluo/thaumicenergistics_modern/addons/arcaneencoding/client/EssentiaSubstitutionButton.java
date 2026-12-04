package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client;

import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.ToggleButton;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * 源质替换开关：与 AE2 的流体替换同款 8×8 小按钮，图标取自本模组 states.png。
 *
 * <p>图集里 240,248 是开启（绿色），248,248 是关闭（红色），各占 8×8。
 * AE2 的 {@link ToggleButton} 只接受内置 Icon 枚举，装不下自定义 UV，
 * 所以这里只借用它的状态与 tooltip，绘制换成自己的 Blitter。</p>
 */
public final class EssentiaSubstitutionButton extends ToggleButton {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "textures/gui/states.png");

    private boolean state;

    public EssentiaSubstitutionButton(Listener listener) {
        super(null, null, listener);
        setHalfSize(true);
        setDisableBackground(true);
    }

    @Override
    public void setState(boolean value) {
        super.setState(value);
        this.state = value;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        if (!this.visible) {
            return;
        }
        int srcX = state ? 240 : 248;
        Blitter.texture(TEXTURE)
                .src(srcX, 248, 8, 8)
                .dest(getX(), getY())
                .zOffset(20)
                .opacity(active ? 1.0F : 0.5F)
                .blit(graphics);
    }
}
