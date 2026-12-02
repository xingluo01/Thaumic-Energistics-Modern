package com.xingluo.thaumicenergistics_modern.addons.extendedassembler.client;

import appeng.client.render.effects.ParticleTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.BlockEntityExtendedArcaneAssembler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * 拓展奥术装配室的外观层，两件事：
 *
 * <ul>
 *   <li><b>呼吸灯</b>：供电时在方块内侧叠一层 {@code extended_arcane_assembler_lights} 模型。贴图本身带
 *       {@code .mcmeta} 逐帧动画（12 帧，frametime 3），所以「呼吸」是动画贴图跑出来的，不是代码里做插值——
 *       这一点与 AE2 分子装配室完全一致：它也只是用 tripwire 渲染层把那张灯模型再画一遍。</li>
 *   <li><b>合成预览</b>：把正在合成的那件产物浮在方块中心，并按合成状态撒 {@code CRAFTING} 粒子。
 *       八页并行时只展示第一件（服务端在 {@code previewStack()} 里挑好、随方块更新包同步下来），
 *       与高效分子装配室同一策略——八件物品叠在同一个中心只会互相穿插。</li>
 * </ul>
 */
public class ExtendedAssemblerRenderer implements BlockEntityRenderer<BlockEntityExtendedArcaneAssembler> {

    public static final ModelResourceLocation LIGHTS_MODEL =
            ModelResourceLocation.standalone(
                    ThaumicEnergisticsModern.id("block/extended_arcane_assembler_lights"));

    private final RandomSource particleRandom = RandomSource.create();

    /** 粒子节流：每 4 帧最多撒一次，避免满速时一帧几十个粒子。 */
    private int particleCooldown;

    /** 浮动用的相位，与 clientTick 无关，纯视觉。 */
    private float phase;

    public ExtendedAssemblerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(BlockEntityExtendedArcaneAssembler blockEntity, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        boolean paused = minecraft.isPaused();
        if (!paused) {
            phase += partialTick;
        }

        ItemStack preview = blockEntity.clientPreview();
        if (!preview.isEmpty()) {
            renderPreview(minecraft, preview, poseStack, buffer, packedLight, paused);
        }

        if (blockEntity.isCrafting() && !paused) {
            spawnParticles(blockEntity);
        }

        if (blockEntity.isPowered()) {
            renderPowerLight(poseStack, buffer, packedLight, packedOverlay);
        }
    }

    /**
     * 把产物放在方块中心稍微偏上的位置，带一点上下浮动。
     *
     * <p>AE2 的分子装配室对非方块物品下移 0.3、方块物品下移 0.2，是为了让物品落在内腔而不是穿到方块底；
     * 这里沿用同样的偏移，再叠一个 ±0.02 的正弦浮动，让「正在合成」与「产物还堆在输出槽」有视觉区分。</p>
     */
    private void renderPreview(Minecraft minecraft, ItemStack stack, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, boolean paused) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        if (stack.getItem() instanceof BlockItem) {
            poseStack.translate(0, -0.2f, 0);
        } else {
            poseStack.translate(0, -0.3f, 0);
        }
        if (!paused) {
            poseStack.translate(0, Mth.sin(phase / 16.0F) * 0.02F, 0);
        }
        minecraft.getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND, packedLight,
                OverlayTexture.NO_OVERLAY, poseStack, buffer, minecraft.level, 0);
        poseStack.popPose();
    }

    private void spawnParticles(BlockEntityExtendedArcaneAssembler blockEntity) {
        if (particleCooldown > 0) {
            particleCooldown--;
            return;
        }
        particleCooldown = 4;
        if (!shouldAddParticles(particleRandom)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        double centerX = blockEntity.getBlockPos().getX() + 0.5;
        double centerY = blockEntity.getBlockPos().getY() + 0.5;
        double centerZ = blockEntity.getBlockPos().getZ() + 0.5;
        minecraft.particleEngine.createParticle(ParticleTypes.CRAFTING, centerX, centerY, centerZ, 0, 0, 0);
    }

    private boolean shouldAddParticles(RandomSource random) {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> true;
            case DECREASED -> random.nextBoolean();
            case MINIMAL -> false;
        };
    }

    /**
     * 呼吸灯：tripwire 渲染层同时具备 alpha 裁剪与半透明，是 AE2 给这张灯模型挑的层，
     * 换成 cutout/solid 都会让灯条边缘发黑或者完全不透明。
     */
    private void renderPowerLight(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel lightsModel = minecraft.getModelManager().getModel(LIGHTS_MODEL);
        VertexConsumer consumer = buffer.getBuffer(RenderType.tripwire());
        minecraft.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), consumer, null,
                lightsModel, 1, 1, 1, packedLight, packedOverlay, ModelData.EMPTY, null);
    }
}
