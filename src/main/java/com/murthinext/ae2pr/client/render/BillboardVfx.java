package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class BillboardVfx {

    private static final double EPSILON_SQ = 1.0E-10;

    private BillboardVfx() {}

    public static Vec3 ribbonSide(Vec3 eye, Vec3 start, Vec3 direction) {
        Vec3 side = eye.subtract(start).cross(direction);
        if (side.lengthSqr() < EPSILON_SQ) {
            side = direction.cross(
                    Math.abs(direction.y) > Math.abs(direction.x) ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0));
        }
        return side.normalize();
    }

    // POSITION_COLOR 纯色丝带（适用于 RenderType.lightning 等无贴图层）
    public static void emitColoredRibbon(
            Matrix4f matrix,
            VertexConsumer consumer,
            Vec3 start,
            Vec3 end,
            Vec3 side,
            float r,
            float g,
            float b,
            float a) {
        consumer.vertex(matrix, (float) (start.x - side.x), (float) (start.y - side.y), (float) (start.z - side.z))
                .color(r, g, b, a)
                .endVertex();
        consumer.vertex(matrix, (float) (end.x - side.x), (float) (end.y - side.y), (float) (end.z - side.z))
                .color(r, g, b, a)
                .endVertex();
        consumer.vertex(matrix, (float) (end.x + side.x), (float) (end.y + side.y), (float) (end.z + side.z))
                .color(r, g, b, a)
                .endVertex();
        consumer.vertex(matrix, (float) (start.x + side.x), (float) (start.y + side.y), (float) (start.z + side.z))
                .color(r, g, b, a)
                .endVertex();
    }

    public static void emitTexturedRibbon(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            Vec3 eye,
            Vec3 start,
            Vec3 end,
            double startHalfWidth,
            double endHalfWidth,
            float v0,
            float v1,
            int argb) {
        Vec3 side = ribbonSide(eye, start, end.subtract(start));
        emitTexturedSegment(
                pose, consumer, start, side.scale(startHalfWidth), v0, argb, end, side.scale(endHalfWidth), v1, argb);
    }

    public static void emitTexturedSegment(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            Vec3 startCenter,
            Vec3 startHalfSpan,
            float startV,
            int startArgb,
            Vec3 endCenter,
            Vec3 endHalfSpan,
            float endV,
            int endArgb) {
        texturedVertex(pose, consumer, startCenter.subtract(startHalfSpan), 0.0F, startV, startArgb);
        texturedVertex(pose, consumer, endCenter.subtract(endHalfSpan), 0.0F, endV, endArgb);
        texturedVertex(pose, consumer, endCenter.add(endHalfSpan), 1.0F, endV, endArgb);
        texturedVertex(pose, consumer, startCenter.add(startHalfSpan), 1.0F, startV, startArgb);
    }

    public static void emitSprite(
            PoseStack.Pose pose, VertexConsumer consumer, Vec3 center, Vec3 rightHalf, Vec3 upHalf, int argb) {
        Vec3 left = center.subtract(rightHalf);
        Vec3 right = center.add(rightHalf);
        texturedVertex(pose, consumer, left.subtract(upHalf), 0.0F, 1.0F, argb);
        texturedVertex(pose, consumer, right.subtract(upHalf), 1.0F, 1.0F, argb);
        texturedVertex(pose, consumer, right.add(upHalf), 1.0F, 0.0F, argb);
        texturedVertex(pose, consumer, left.add(upHalf), 0.0F, 0.0F, argb);
    }

    private static void texturedVertex(
            PoseStack.Pose pose, VertexConsumer consumer, Vec3 point, float u, float v, int argb) {
        consumer.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .color(argb)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
