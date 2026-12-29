package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** 质能转换塔与集成式质量发生器共用的核心几何与能量发光渲染工具。 */
public final class EnergyGeometryRenderer extends RenderStateShard {

    private static final RenderType SOLID_CORE = RenderType.create(
            "ae2pr_energy_core_solid",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(NO_TRANSPARENCY)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .createCompositeState(false));

    // 使用标准半透明混合（与 position_color 着色器内置混合一致），避免不同视角状态切换导致的加法过曝
    private static final RenderType ENERGY_GLOW = RenderType.create(
            "ae2pr_energy_glow",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final RenderType ENERGY_GLOW_DEPTH = RenderType.create(
            "ae2pr_energy_glow_depth",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(NO_TRANSPARENCY)
                    .setCullState(CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(DEPTH_WRITE)
                    .createCompositeState(false));

    private static final int[][] OCTAHEDRON_FACES = {
        {0, 2, 1}, {0, 3, 2}, {0, 4, 3}, {0, 1, 4},
        {5, 1, 2}, {5, 2, 3}, {5, 3, 4}, {5, 4, 1}
    };

    private static final int[][] OCTAHEDRON_EDGES = {
        {0, 1}, {0, 2}, {0, 3}, {0, 4},
        {5, 1}, {5, 2}, {5, 3}, {5, 4},
        {1, 2}, {2, 3}, {3, 4}, {4, 1}
    };

    private static final int[][] CUBE_CORNERS = {
        {-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1},
        {-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}
    };

    private static final int[][] CUBE_EDGES = {
        {0, 1}, {1, 2}, {2, 3}, {3, 0},
        {4, 5}, {5, 6}, {6, 7}, {7, 4},
        {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    @FunctionalInterface
    public interface OctahedronColor {
        void apply(int faceIndex, int vertexIndex, float[] rgbOut);
    }

    @FunctionalInterface
    public interface EdgeColor {
        void apply(int edgeIndex, float[] rgbOut);
    }

    @FunctionalInterface
    public interface GlowEmitter {
        void emit(PoseStack pose, VertexConsumer consumer);
    }

    private EnergyGeometryRenderer() {
        super("ae2pr_energy_geometry_renderer", () -> {}, () -> {});
    }

    public static RenderType solidCore() {
        return SOLID_CORE;
    }

    public static RenderType energyGlow() {
        return ENERGY_GLOW;
    }

    static RenderType energyGlowDepth() {
        return ENERGY_GLOW_DEPTH;
    }

    public static void renderOrDeferGlow(
            @Nullable Level level,
            BlockPos controllerPos,
            BlockPos coreCenter,
            PoseStack pose,
            MultiBufferSource buffers,
            GlowEmitter emitter) {
        if (EnergyGlowPass.shouldDefer(level)) {
            EnergyGlowPass.enqueue(controllerPos, coreCenter, emitter);
            return;
        }
        pose.pushPose();
        BlockPos offset = coreCenter.subtract(controllerPos);
        pose.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);
        emitter.emit(pose, buffers.getBuffer(ENERGY_GLOW));
        pose.popPose();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        EnergyGlowPass.onRenderLevelStage(event);
    }

    public static void clearDeferredGlow() {
        EnergyGlowPass.clear();
    }

    public static void emitOctahedron(
            Matrix4f matrix, VertexConsumer consumer, float[][] verts, float scale, OctahedronColor colorizer) {
        if (scale <= 1.0E-4F) {
            return;
        }
        float[] rgb = new float[3];
        for (int faceIndex = 0; faceIndex < OCTAHEDRON_FACES.length; faceIndex++) {
            int[] face = OCTAHEDRON_FACES[faceIndex];
            for (int corner = 0; corner < 3; corner++) {
                int idx = face[corner];
                float[] v = verts[idx];
                colorizer.apply(faceIndex, idx, rgb);
                consumer.vertex(matrix, v[0] * scale, v[1] * scale, v[2] * scale)
                        .color(clamp01(rgb[0]), clamp01(rgb[1]), clamp01(rgb[2]), 1.0F)
                        .endVertex();
            }
        }
    }

    public static void emitOctahedronEdges(
            Matrix4f matrix,
            VertexConsumer consumer,
            float[][] verts,
            float scale,
            float halfWidth,
            float alpha,
            EdgeColor colorizer) {
        if (scale <= 1.0E-4F || halfWidth <= 1.0E-5F || alpha <= 1.0E-4F) {
            return;
        }
        float[] rgb = new float[3];
        for (int i = 0; i < OCTAHEDRON_EDGES.length; i++) {
            int[] edge = OCTAHEDRON_EDGES[i];
            float[] a = verts[edge[0]];
            float[] b = verts[edge[1]];
            colorizer.apply(i, rgb);
            emitBeamBar(
                    matrix,
                    consumer,
                    a[0] * scale,
                    a[1] * scale,
                    a[2] * scale,
                    b[0] * scale,
                    b[1] * scale,
                    b[2] * scale,
                    halfWidth,
                    rgb[0],
                    rgb[1],
                    rgb[2],
                    alpha);
        }
    }

    public static void emitCornerNodes(
            Matrix4f matrix, VertexConsumer consumer, float dist, float size, float r, float g, float b, float a) {
        if (size <= 1.0E-5F || a <= 1.0E-4F) {
            return;
        }
        for (int[] corner : CUBE_CORNERS) {
            emitBox(
                    matrix,
                    consumer,
                    corner[0] * dist,
                    corner[1] * dist,
                    corner[2] * dist,
                    size,
                    size,
                    size,
                    r,
                    g,
                    b,
                    a);
        }
    }

    public static void emitSquareRing(
            Matrix4f matrix,
            VertexConsumer consumer,
            float y,
            float half,
            float bar,
            float r,
            float g,
            float b,
            float a) {
        if (half <= 1.0E-4F || bar <= 1.0E-5F || a <= 1.0E-4F) {
            return;
        }
        float sideHalf = Math.max(0.0F, half - bar);
        emitBox(matrix, consumer, 0.0F, y, -half, half + bar, bar, bar, r, g, b, a);
        emitBox(matrix, consumer, 0.0F, y, half, half + bar, bar, bar, r, g, b, a);
        emitBox(matrix, consumer, -half, y, 0.0F, bar, bar, sideHalf, r, g, b, a);
        emitBox(matrix, consumer, half, y, 0.0F, bar, bar, sideHalf, r, g, b, a);
    }

    public static void emitCubeWireframe(
            Matrix4f matrix, VertexConsumer consumer, float half, float radius, float r, float g, float b, float a) {
        if (half <= 1.0E-4F || radius <= 1.0E-5F || a <= 1.0E-4F) {
            return;
        }
        float innerSpan = Math.max(0.0F, half - radius);
        for (int[] edge : CUBE_EDGES) {
            int[] p0 = CUBE_CORNERS[edge[0]];
            int[] p1 = CUBE_CORNERS[edge[1]];
            float cx = (p0[0] + p1[0]) * 0.5F * half;
            float cy = (p0[1] + p1[1]) * 0.5F * half;
            float cz = (p0[2] + p1[2]) * 0.5F * half;
            // X 轴棱涵盖角点，Y/Z 轴棱缩进至内跨度，避免角点重叠过亮
            float hx = p0[0] != p1[0] ? half + radius : radius;
            float hy = p0[1] != p1[1] ? innerSpan : radius;
            float hz = p0[2] != p1[2] ? innerSpan : radius;
            emitBox(matrix, consumer, cx, cy, cz, hx, hy, hz, r, g, b, a);
        }
    }

    // 沿任意两点绘制闭合四棱柱，配合背面剔除确保任意视角恒定单层亮度
    public static void emitBeamBar(
            Matrix4f matrix,
            VertexConsumer consumer,
            float ax,
            float ay,
            float az,
            float bx,
            float by,
            float bz,
            float halfWidth,
            float r,
            float g,
            float b,
            float a) {
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-5F || halfWidth <= 1.0E-5F || a <= 1.0E-4F) {
            return;
        }
        float ux = dx / len;
        float uy = dy / len;
        float uz = dz / len;

        float rx = Math.abs(uy) < 0.9F ? 0.0F : 1.0F;
        float ry = Math.abs(uy) < 0.9F ? 1.0F : 0.0F;
        float rz = 0.0F;

        float radius = halfWidth * 0.72F;
        float px = uy * rz - uz * ry;
        float py = uz * rx - ux * rz;
        float pz = ux * ry - uy * rx;
        float plen = Mth.sqrt(px * px + py * py + pz * pz);
        px = px / plen * radius;
        py = py / plen * radius;
        pz = pz / plen * radius;

        float qx = uy * pz - uz * py;
        float qy = uz * px - ux * pz;
        float qz = ux * py - uy * px;

        float c0x = px + qx;
        float c0y = py + qy;
        float c0z = pz + qz;
        float c1x = -px + qx;
        float c1y = -py + qy;
        float c1z = -pz + qz;
        float c2x = -px - qx;
        float c2y = -py - qy;
        float c2z = -pz - qz;
        float c3x = px - qx;
        float c3y = py - qy;
        float c3z = pz - qz;

        quad(
                matrix, consumer, ax + c0x, ay + c0y, az + c0z, ax + c1x, ay + c1y, az + c1z, bx + c1x, by + c1y,
                bz + c1z, bx + c0x, by + c0y, bz + c0z, r, g, b, a);
        quad(
                matrix, consumer, ax + c1x, ay + c1y, az + c1z, ax + c2x, ay + c2y, az + c2z, bx + c2x, by + c2y,
                bz + c2z, bx + c1x, by + c1y, bz + c1z, r, g, b, a);
        quad(
                matrix, consumer, ax + c2x, ay + c2y, az + c2z, ax + c3x, ay + c3y, az + c3z, bx + c3x, by + c3y,
                bz + c3z, bx + c2x, by + c2y, bz + c2z, r, g, b, a);
        quad(
                matrix, consumer, ax + c3x, ay + c3y, az + c3z, ax + c0x, ay + c0y, az + c0z, bx + c0x, by + c0y,
                bz + c0z, bx + c3x, by + c3y, bz + c3z, r, g, b, a);
    }

    public static void emitBox(
            Matrix4f matrix,
            VertexConsumer consumer,
            float cx,
            float cy,
            float cz,
            float hx,
            float hy,
            float hz,
            float r,
            float g,
            float b,
            float a) {
        if (hx <= 1.0E-5F || hy <= 1.0E-5F || hz <= 1.0E-5F || a <= 1.0E-4F) {
            return;
        }
        float x0 = cx - hx;
        float x1 = cx + hx;
        float y0 = cy - hy;
        float y1 = cy + hy;
        float z0 = cz - hz;
        float z1 = cz + hz;

        quad(matrix, consumer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
        quad(matrix, consumer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, r, g, b, a);
        quad(matrix, consumer, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a);
        quad(matrix, consumer, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, r, g, b, a);
        quad(matrix, consumer, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, a);
        quad(matrix, consumer, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, r, g, b, a);
    }

    public static void quad(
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
        float cr = clamp01(r);
        float cg = clamp01(g);
        float cb = clamp01(b);
        float ca = clamp01(a);
        consumer.vertex(matrix, ax, ay, az).color(cr, cg, cb, ca).endVertex();
        consumer.vertex(matrix, bx, by, bz).color(cr, cg, cb, ca).endVertex();
        consumer.vertex(matrix, cx, cy, cz).color(cr, cg, cb, ca).endVertex();
        consumer.vertex(matrix, dx, dy, dz).color(cr, cg, cb, ca).endVertex();
    }

    public static float edgeFade(float phase) {
        return smoothstep(Mth.clamp(phase / 0.16F, 0.0F, 1.0F))
                * (1.0F - smoothstep(Mth.clamp((phase - 0.82F) / 0.18F, 0.0F, 1.0F)));
    }

    public static float smoothstep(float value) {
        float t = Mth.clamp(value, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    public static float wrapAngle(double radians) {
        return (float) (radians % (Math.PI * 2.0));
    }

    private static float clamp01(float value) {
        return Mth.clamp(value, 0.0F, 1.0F);
    }
}
