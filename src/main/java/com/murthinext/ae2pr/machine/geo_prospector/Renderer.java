package com.murthinext.ae2pr.machine.geo_prospector;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.util.MathUtils;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.model.data.ModelData;

final class Renderer implements BlockEntityRenderer<Controller> {

    static final ResourceLocation DRILL_MODEL = Ids.of("block/geo_prospector/geo_prospector_drill");

    private static final float BASE_SPIN_DEG_PER_TICK = 4.0F;
    private static final float PULSE_DURATION_TICKS = 6.0F;
    private static final float PULSE_TRAVEL = 1.2F / 16.0F;

    private static BakedModel drillModel;

    private final ModelBlockRenderer blockRenderer;

    Renderer(BlockEntityRendererProvider.Context context) {
        this.blockRenderer = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
    }

    static void acceptModels(Map<ResourceLocation, BakedModel> models) {
        drillModel = models.get(DRILL_MODEL);
    }

    @Override
    public void render(
            Controller blockEntity,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int combinedLight,
            int combinedOverlay) {
        Level level = blockEntity.getLevel();
        if (level == null || drillModel == null) {
            return;
        }

        float time = level.getGameTime() + partialTicks;
        float angle = 0.0F;
        if (blockEntity.isActivelyDrilling()) {
            float speed = (float) blockEntity.getSpeedMultiplier();
            angle = (time * BASE_SPIN_DEG_PER_TICK * speed) % 360.0F;
        }

        float pulseOffset = 0.0F;
        float pulseAge = time - blockEntity.getLastPulseTime();
        if (pulseAge >= 0.0F && pulseAge < PULSE_DURATION_TICKS) {
            float t = pulseAge / PULSE_DURATION_TICKS;
            float wave = t < 0.35F
                    ? MathUtils.easeOutCubic(t / 0.35F)
                    : 1.0F - MathUtils.easeInOutCubic((t - 0.35F) / 0.65F);
            pulseOffset = PULSE_TRAVEL * wave;
        }

        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());
        poseStack.pushPose();
        poseStack.translate(0.5F, -pulseOffset, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(angle));
        poseStack.translate(-0.5F, 0.0F, -0.5F);

        blockRenderer.renderModel(
                poseStack.last(),
                buffer,
                blockEntity.getBlockState(),
                drillModel,
                1.0F,
                1.0F,
                1.0F,
                combinedLight,
                combinedOverlay,
                ModelData.EMPTY,
                null);
        poseStack.popPose();
    }
}
