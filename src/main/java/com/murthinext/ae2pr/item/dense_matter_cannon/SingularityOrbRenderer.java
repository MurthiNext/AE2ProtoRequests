package com.murthinext.ae2pr.item.dense_matter_cannon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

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
        float spinSpeed = 8.0F + 15.0F * readyProgress;

        poseStack.pushPose();
        poseStack.scale(scaleFactor, scaleFactor, scaleFactor);

        // 深空黑蓝正八面体奇点核
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(timeTicks * spinSpeed));
        poseStack.mulPose(Axis.XP.rotationDegrees(timeTicks * spinSpeed * 0.74F));
        VertexConsumer solid = bufferSource.getBuffer(RenderType.debugQuads());
        drawOctahedron(poseStack.last().pose(), solid, coreRadius, 0.05F, 0.06F, 0.14F, 0.98F);
        poseStack.popPose();

        // 外层发光紫晕壳 + 双交叉旋转奇点光环
        VertexConsumer glow = bufferSource.getBuffer(RenderType.lightning());

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-timeTicks * spinSpeed * 0.65F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(timeTicks * spinSpeed * 0.52F));
        drawOctahedron(
                poseStack.last().pose(),
                glow,
                coreRadius * 1.28F,
                0.56F,
                0.22F,
                0.96F,
                0.38F + 0.30F * readyProgress);
        poseStack.popPose();

        float ringAlpha = (0.68F + 0.32F * readyProgress) * emergeCurve;
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(54.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(timeTicks * spinSpeed * 1.6F));
        drawOctagonRing(poseStack.last().pose(), glow, ringRadius, ringThickness, 0.72F, 0.28F, 1.0F, ringAlpha);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(-58.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(26.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(-timeTicks * spinSpeed * 1.9F));
        drawOctagonRing(
                poseStack.last().pose(),
                glow,
                ringRadius * 0.94F,
                ringThickness * 0.88F,
                0.94F,
                0.54F,
                1.0F,
                ringAlpha * 0.95F);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void drawOctahedron(
            Matrix4f matrix, VertexConsumer consumer, float radius, float r, float g, float b, float a) {
        float[] px = {radius, 0.0F, -radius, 0.0F};
        float[] pz = {0.0F, radius, 0.0F, -radius};
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) & 3;
            quad(
                    matrix,
                    consumer,
                    0.0F,
                    radius,
                    0.0F,
                    px[next],
                    0.0F,
                    pz[next],
                    px[i],
                    0.0F,
                    pz[i],
                    0.0F,
                    radius,
                    0.0F,
                    r,
                    g,
                    b,
                    a);
            quad(
                    matrix,
                    consumer,
                    0.0F,
                    -radius,
                    0.0F,
                    px[i],
                    0.0F,
                    pz[i],
                    px[next],
                    0.0F,
                    pz[next],
                    0.0F,
                    -radius,
                    0.0F,
                    r,
                    g,
                    b,
                    a);
        }
    }

    private static void drawOctagonRing(
            Matrix4f matrix,
            VertexConsumer consumer,
            float radius,
            float thickness,
            float r,
            float g,
            float b,
            float a) {
        float inner = Math.max(0.004F, radius - thickness);
        float outer = radius + thickness * 0.35F;
        for (int i = 0; i < RING_SEGMENTS; i++) {
            float a0 = (float) (i * Math.PI * 2.0D / RING_SEGMENTS);
            float a1 = (float) ((i + 1) * Math.PI * 2.0D / RING_SEGMENTS);
            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            quad(
                    matrix,
                    consumer,
                    c0 * inner,
                    0.0F,
                    s0 * inner,
                    c0 * outer,
                    0.0F,
                    s0 * outer,
                    c1 * outer,
                    0.0F,
                    s1 * outer,
                    c1 * inner,
                    0.0F,
                    s1 * inner,
                    r,
                    g,
                    b,
                    a);
            quad(
                    matrix,
                    consumer,
                    c1 * inner,
                    0.0F,
                    s1 * inner,
                    c1 * outer,
                    0.0F,
                    s1 * outer,
                    c0 * outer,
                    0.0F,
                    s0 * outer,
                    c0 * inner,
                    0.0F,
                    s0 * inner,
                    r,
                    g,
                    b,
                    a);
        }
    }

    private static void quad(
            Matrix4f matrix,
            VertexConsumer consumer,
            float x0,
            float y0,
            float z0,
            float x1,
            float y1,
            float z1,
            float x2,
            float y2,
            float z2,
            float x3,
            float y3,
            float z3,
            float r,
            float g,
            float b,
            float a) {
        consumer.vertex(matrix, x0, y0, z0).color(r, g, b, a).endVertex();
        consumer.vertex(matrix, x1, y1, z1).color(r, g, b, a).endVertex();
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).endVertex();
        consumer.vertex(matrix, x3, y3, z3).color(r, g, b, a).endVertex();
    }
}
