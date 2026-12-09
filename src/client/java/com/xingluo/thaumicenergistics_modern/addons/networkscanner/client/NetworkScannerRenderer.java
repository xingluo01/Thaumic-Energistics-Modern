package com.xingluo.thaumicenergistics_modern.addons.networkscanner.client;

import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.xingluo.thaumicenergistics_modern.addons.networkscanner.BlockEntityNetworkScanner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 网络扫描器的外观层：基座上方悬浮一枚魔导透镜。
 *
 * <p>基座本身就是方块模型（沿用蕴魔观测器没插手册的那套），这里只画会动的那一件：
 * 透镜在基座顶面上下来回浮约 ±0.05 格、绕竖轴慢转，扫描中转速翻倍并偶尔撒一点附魔粒子。
 * 与奥术基座上摆物品的观感一致，也不需要为「有透镜／没透镜」拆两套方块状态——
 * 透镜不是可拆部件，拆了方块才算拆。</p>
 */
public class NetworkScannerRenderer implements BlockEntityRenderer<BlockEntityNetworkScanner> {

    /** 悬浮高度：基座顶面在 0.5 格，再抬到 1.05 让透镜完全离地。 */
    private static final double LENS_HEIGHT = 1.05;

    /**
     * 绘制倍数。这里不能按「物品模型都是 1 格」估：魔导透镜是自定义网格模型
     * （{@code thaumaturge:models/mesh/scanner.ttmesh}），本身 2.8 × 2.42 × 2.8 模型单位，
     * 而它的 {@code display.ground} 还带 0.2 的缩放。所以世界尺寸 = 2.8 × 0.2 × 本倍数
     * = 0.56 × 本倍数：1.43 时最大边 0.8 格，正落在基座（16 × 16、高 8）上方。
     */
    private static final float LENS_SCALE = 1.43F;

    private final ItemStack lens = new ItemStack(TTItems.THAUMOMETER.get());

    /** 视觉相位，只跟帧走，不跟存档或刻走。 */
    private float phase;

    /** 粒子节流：每 8 帧最多撒一次。 */
    private int particleCooldown;

    public NetworkScannerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            BlockEntityNetworkScanner blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !blockEntity.hasLensOnClient()) {
            return;
        }
        boolean paused = minecraft.isPaused();
        boolean active = blockEntity.isScannerActive();
        if (!paused) {
            phase += partialTick * (active ? 2.5F : 1.0F);
        }

        double bob = Mth.sin(phase / 20.0F) * 0.05;
        poseStack.pushPose();
        poseStack.translate(0.5, LENS_HEIGHT + bob, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(phase * 2.0F));
        poseStack.scale(LENS_SCALE, LENS_SCALE, LENS_SCALE);
        minecraft.getItemRenderer().renderStatic(
                lens,
                ItemDisplayContext.GROUND,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                buffer,
                minecraft.level,
                0);
        poseStack.popPose();

        if (active && !paused) {
            spawnSparkle(minecraft, blockEntity);
        }
    }

    private void spawnSparkle(Minecraft minecraft, BlockEntityNetworkScanner blockEntity) {
        if (particleCooldown > 0) {
            particleCooldown--;
            return;
        }
        particleCooldown = 8;
        if (minecraft.options.particles().get() == net.minecraft.client.ParticleStatus.MINIMAL) {
            return;
        }
        double x = blockEntity.getBlockPos().getX() + 0.5;
        double y = blockEntity.getBlockPos().getY() + LENS_HEIGHT;
        double z = blockEntity.getBlockPos().getZ() + 0.5;
        minecraft.particleEngine.createParticle(
                ParticleTypes.ENCHANT, x, y, z, (minecraft.level.random.nextDouble() - 0.5) * 0.1, -0.02, (minecraft.level.random.nextDouble() - 0.5) * 0.1);
    }
}
