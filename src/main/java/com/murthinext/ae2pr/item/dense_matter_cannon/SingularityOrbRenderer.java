package com.murthinext.ae2pr.item.dense_matter_cannon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.client.render.EnergyGeometryRenderer;
import com.murthinext.ae2pr.client.render.ModRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class SingularityOrbRenderer {

    private static final int RING_SEGMENTS = 8;

    private SingularityOrbRenderer() {}

    static void renderOrb(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            float chargedTicks,
            float timeTicks,
            float scaleFactor) {
        // 仅在达到可发射阈值（1s）后凝结显现奇点球本体
        if (chargedTicks < DenseMatterCannonItem.MIN_CHARGE_TICKS) {
            return;
        }

        float readyProgress = Mth.clamp(
                (chargedTicks - DenseMatterCannonItem.MIN_CHARGE_TICKS)
                        / (DenseMatterCannonItem.MAX_CHARGE_TICKS - DenseMatterCannonItem.MIN_CHARGE_TICKS),
                0.0F,
                1.0F);
        float emerge = Mth.clamp((chargedTicks - DenseMatterCannonItem.MIN_CHARGE_TICKS) / 4.0F, 0.0F, 1.0F);
        float emergeCurve = 1.0F - (1.0F - emerge) * (1.0F - emerge);
        float pulse = 1.0F + 0.065F * Mth.sin(timeTicks * (0.85F + 0.85F * readyProgress));
        float coreRadius = (0.052F + 0.062F * readyProgress) * emergeCurve * pulse;
        float ringRadius = coreRadius * 1.68F;
        float ringThickness = coreRadius * 0.26F;
        float ringInner = Math.max(0.004F, ringRadius - ringThickness);
        float ringOuter = ringRadius + ringThickness * 0.35F;
        float spinSpeed = 8.0F + 15.0F * readyProgress;

        poseStack.pushPose();
        poseStack.scale(scaleFactor, scaleFactor, scaleFactor);

        // 深空黑蓝正八面体奇点核
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(timeTicks * spinSpeed));
        poseStack.mulPose(Axis.XP.rotationDegrees(timeTicks * spinSpeed * 0.74F));
        VertexConsumer solid = bufferSource.getBuffer(ModRenderTypes.solidTriangles());
        EnergyGeometryRenderer.emitUnitOctahedron(
                poseStack.last().pose(), solid, coreRadius, 0.05F, 0.06F, 0.14F, 1.0F);
        poseStack.popPose();

        // 外层发光紫晕壳
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-timeTicks * spinSpeed * 0.65F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(timeTicks * spinSpeed * 0.52F));
        VertexConsumer halo = bufferSource.getBuffer(ModRenderTypes.additiveTriangles());
        EnergyGeometryRenderer.emitUnitOctahedron(
                poseStack.last().pose(), halo, coreRadius * 1.28F, 0.56F, 0.22F, 0.96F, 0.38F + 0.30F * readyProgress);
        poseStack.popPose();

        // 双交叉旋转奇点光环
        VertexConsumer rings = bufferSource.getBuffer(RenderType.lightning());
        float ringAlpha = (0.68F + 0.32F * readyProgress) * emergeCurve;
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(54.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(timeTicks * spinSpeed * 1.6F));
        EnergyGeometryRenderer.emitPolygonRing(
                poseStack.last().pose(),
                rings,
                RING_SEGMENTS,
                ringInner,
                ringOuter,
                true,
                0.72F,
                0.28F,
                1.0F,
                ringAlpha);
        poseStack.popPose();

        float innerRingInner = Math.max(0.004F, ringRadius * 0.94F - ringThickness * 0.88F);
        float innerRingOuter = ringRadius * 0.94F + ringThickness * 0.88F * 0.35F;
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(-58.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(26.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-timeTicks * spinSpeed * 1.9F));
        EnergyGeometryRenderer.emitPolygonRing(
                poseStack.last().pose(),
                rings,
                RING_SEGMENTS,
                innerRingInner,
                innerRingOuter,
                true,
                0.94F,
                0.54F,
                1.0F,
                ringAlpha * 0.95F);
        poseStack.popPose();

        poseStack.popPose();
    }
}
