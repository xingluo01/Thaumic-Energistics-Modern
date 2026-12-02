package com.xingluo.thaumicenergistics_modern.addons.visstorage.client;

import appeng.api.client.AEKeyRenderHandler;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.client.AspectRendering;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** 用 Thaumaturge 的 Auram（灵气）要素图标画 Vis 条目。 */
public final class VisKeyRenderHandler implements AEKeyRenderHandler<VisKey> {

    private static final Component NAME = Component.translatable("ae2.keytype.thaumicenergistics_modern.vis");

    @Override
    public void drawInGui(Minecraft minecraft, GuiGraphics graphics, int x, int y, VisKey key) {
        Level level = minecraft.level;
        if (level == null) {
            return;
        }
        var aspect = Aspects.resolve(level, TTAspects.AURAM);
        if (aspect == null) {
            return;
        }
        AspectRendering.renderGui(graphics, minecraft.font, x, y, aspect, 1.0F);
    }

    @Override
    public void drawOnBlockFace(
            PoseStack poseStack,
            MultiBufferSource buffers,
            VisKey key,
            float scale,
            int packedLight,
            Level level) {
        // 第一阶段只做终端图标；方块面渲染留到后续
    }

    @Override
    public Component getDisplayName(VisKey key) {
        return NAME;
    }

    @Override
    public List<Component> getTooltip(VisKey key) {
        return List.of(NAME);
    }
}
