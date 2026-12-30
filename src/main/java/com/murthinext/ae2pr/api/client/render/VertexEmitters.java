package com.murthinext.ae2pr.api.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.util.MathUtils;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class VertexEmitters {

    private VertexEmitters() {}

    public static void emitColoredQuad(
            Matrix4f matrix,
            VertexConsumer consumer,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float cx,
            float cy,
            float cz,
            float dx,
            float dy,
            float dz,
            float r,
            float g,
            float b,
            float a) {
        float cr = MathUtils.clamp(r, 0.0F, 1.0F);
        float cg = MathUtils.clamp(g, 0.0F, 1.0F);
        float cb = MathUtils.clamp(b, 0.0F, 1.0F);
        float ca = MathUtils.clamp(a, 0.0F, 1.0F);
        consumer.vertex(matrix, ax, ay, az).color(cr, cg, cb, ca).endVertex();
        consumer.vertex(matrix, bx, by, bz).color(cr, cg, cb, ca).endVertex();
        consumer.vertex(matrix, cx, cy, cz).color(cr, cg, cb, ca).endVertex();
        consumer.vertex(matrix, dx, dy, dz).color(cr, cg, cb, ca).endVertex();
    }

    public static void emitBlockVertex(
            VertexConsumer consumer,
            Matrix4f matrix,
            float x,
            float y,
            float z,
            float u,
            float v,
            float nx,
            float ny,
            float nz,
            int r,
            int g,
            int b,
            int a) {
        consumer.vertex(matrix, x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(nx, ny, nz)
                .endVertex();
    }

    public static void emitEmissiveVertex(
            VertexConsumer consumer,
            PoseStack.Pose pose,
            float x,
            float y,
            float z,
            float u,
            float v,
            float nx,
            float ny,
            float nz,
            float r,
            float g,
            float b,
            float a) {
        consumer.vertex(pose.pose(), x, y, z)
                .color(r, g, b, a)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), nx, ny, nz)
                .endVertex();
    }

    public static void emitSpriteVertex(
            PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float u, float v, int argb) {
        consumer.vertex(pose.pose(), x, y, z)
                .color(argb)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
