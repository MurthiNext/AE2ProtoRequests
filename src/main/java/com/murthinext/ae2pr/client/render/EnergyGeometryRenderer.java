package com.murthinext.ae2pr.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.api.machine.multiblock.CoreRevealAnimator;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import java.util.function.Function;
import java.util.function.IntFunction;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** 核心多方块与奇点特效共用的核心几何与能量发光渲染工具。 */
public final class EnergyGeometryRenderer {

    public static final float[][] UNIT_OCTAHEDRON = {
        {0.0F, 1.0F, 0.0F},
        {1.0F, 0.0F, 0.0F},
        {0.0F, 0.0F, 1.0F},
        {-1.0F, 0.0F, 0.0F},
        {0.0F, 0.0F, -1.0F},
        {0.0F, -1.0F, 0.0F}
    };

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

    public interface CoreRenderer {
        void renderSolid(
                PoseStack pose, VertexConsumer consumer, double spin, float presence, float active, float[] accent);

        void renderGlow(
                PoseStack pose,
                VertexConsumer consumer,
                double time,
                double spin,
                float presence,
                float workReveal,
                float active,
                float[] accent);
    }

    public record GyroCageSpec(
            float innerBaseHalf,
            float innerPulseAmp,
            double innerYawSpeed,
            double innerPitchOffset,
            double innerPitchSpeed,
            float innerIdleR,
            float innerActiveR,
            float innerIdleG,
            float innerActiveG,
            float innerB,
            float innerIdleA,
            float innerActiveA,
            float outerBaseHalf,
            float outerPulseAmp,
            double outerYawSpeed,
            double outerRollOffset,
            double outerRollSpeed,
            float outerPitch,
            float outerIdleR,
            float outerActiveR,
            float outerIdleG,
            float outerActiveG,
            float outerB,
            float outerIdleA,
            float outerActiveA) {}

    private EnergyGeometryRenderer() {}

    public static void renderAnimatedCore(
            @Nullable Level level,
            BlockPos controllerPos,
            BlockPos coreCenter,
            CoreRevealAnimator animator,
            boolean running,
            float[] accent,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            CoreRenderer renderer) {
        double age = animator.animationAge(level, partialTick);
        if (level == null || age < 0.0) {
            return;
        }
        double time = (double) level.getGameTime() + partialTick;
        animator.advanceClient(time, running);
        float reveal = Mth.clamp((float) (age / animator.revealTicks()), 0.0F, 1.0F);
        float corePresence = MathUtils.smoothstep(reveal);
        float active = animator.activeBlend();
        float workReveal = corePresence * MathUtils.smoothstep(active);
        double spin = animator.spinTime();

        if (corePresence > 0.001F) {
            BlockPos offset = coreCenter.subtract(controllerPos);
            pose.pushPose();
            pose.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);
            renderer.renderSolid(
                    pose, buffers.getBuffer(ModRenderTypes.solidTriangles()), spin, corePresence, active, accent);
            pose.popPose();
        }
        if (corePresence > 0.001F || workReveal > 0.001F) {
            renderOrDeferGlow(
                    level,
                    controllerPos,
                    coreCenter,
                    pose,
                    buffers,
                    (glowPose, glow) ->
                            renderer.renderGlow(glowPose, glow, time, spin, corePresence, workReveal, active, accent));
        }
    }

    public static FormedPreviewRenderer corePreviewRenderer(
            Function<FormedPreviewRenderer.Context, BlockPos> centerResolver,
            IntFunction<float[]> accentResolver,
            CoreRenderer renderer) {
        return new FormedPreviewRenderer() {
            @Override
            public void render(Context context, PoseStack pose, MultiBufferSource buffers) {
                BlockPos center = centerResolver.apply(context);
                int tier = context.level().getStructureBlockState(center).getBlock() instanceof EnergyCoreBlock core
                        ? core.tier().level()
                        : 1;
                double time = context.time();
                float[] accent = accentResolver.apply(tier);
                BlockPos offset = center.subtract(context.origin());
                pose.pushPose();
                pose.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);
                renderer.renderSolid(
                        pose, buffers.getBuffer(ModRenderTypes.solidTriangles()), time, 1.0F, 0.0F, accent);
                renderer.renderGlow(
                        pose,
                        buffers.getBuffer(ModRenderTypes.translucentQuads()),
                        time,
                        time,
                        1.0F,
                        0.0F,
                        0.0F,
                        accent);
                pose.popPose();
            }

            @Override
            public boolean hidesEnergyCores() {
                return true;
            }
        };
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
        emitter.emit(pose, buffers.getBuffer(ModRenderTypes.translucentQuads()));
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

    public static void emitUnitOctahedron(
            Matrix4f matrix, VertexConsumer consumer, float radius, float r, float g, float b, float a) {
        if (radius <= 1.0E-4F || a <= 1.0E-4F) {
            return;
        }
        float cr = clamp01(r);
        float cg = clamp01(g);
        float cb = clamp01(b);
        float ca = clamp01(a);
        for (int[] face : OCTAHEDRON_FACES) {
            for (int corner = 0; corner < 3; corner++) {
                float[] v = UNIT_OCTAHEDRON[face[corner]];
                consumer.vertex(matrix, v[0] * radius, v[1] * radius, v[2] * radius)
                        .color(cr, cg, cb, ca)
                        .endVertex();
            }
        }
    }

    public static void emitCoreCages(
            PoseStack pose,
            VertexConsumer consumer,
            double spin,
            float pulse,
            float presence,
            float workReveal,
            float active,
            float[] accent,
            GyroCageSpec spec) {
        float innerHalf = presence * (spec.innerBaseHalf() - active * 0.03F + pulse * spec.innerPulseAmp());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(MathUtils.wrapAngle(spin * spec.innerYawSpeed())));
        pose.mulPose(Axis.XP.rotation(MathUtils.wrapAngle(spec.innerPitchOffset() + spin * spec.innerPitchSpeed())));
        emitCubeWireframe(
                pose.last().pose(),
                consumer,
                innerHalf,
                0.014F + active * 0.006F,
                Mth.lerp(active, spec.innerIdleR(), spec.innerActiveR()),
                Mth.lerp(active, spec.innerIdleG(), spec.innerActiveG()),
                spec.innerB(),
                presence * Mth.lerp(active, spec.innerIdleA(), spec.innerActiveA()));
        pose.popPose();

        float outerHalf = presence * (spec.outerBaseHalf() - active * 0.05F + (1.0F - pulse) * spec.outerPulseAmp());
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(MathUtils.wrapAngle(spin * spec.outerYawSpeed())));
        pose.mulPose(Axis.ZP.rotation(MathUtils.wrapAngle(spec.outerRollOffset() + spin * spec.outerRollSpeed())));
        pose.mulPose(Axis.XP.rotation(spec.outerPitch()));
        Matrix4f outerMatrix = pose.last().pose();
        emitCubeWireframe(
                outerMatrix,
                consumer,
                outerHalf,
                0.015F + active * 0.006F,
                Mth.lerp(active, spec.outerIdleR(), spec.outerActiveR()),
                Mth.lerp(active, spec.outerIdleG(), spec.outerActiveG()),
                spec.outerB(),
                presence * Mth.lerp(active, spec.outerIdleA(), spec.outerActiveA()));

        if (workReveal > 0.001F) {
            float nodeDist = outerHalf + workReveal * (0.14F - active * 0.05F * pulse);
            float nodeSize = workReveal * (0.044F + active * 0.016F);
            emitCornerNodes(
                    outerMatrix,
                    consumer,
                    nodeDist,
                    nodeSize,
                    Mth.lerp(0.45F, accent[0], 0.94F),
                    Mth.lerp(0.45F, accent[1], 0.86F),
                    1.00F,
                    workReveal * 0.60F);
        }
        pose.popPose();
    }

    public static void emitAxisBox(
            Matrix4f matrix,
            VertexConsumer consumer,
            int axis,
            float center,
            float halfLength,
            float halfRadius,
            float r,
            float g,
            float b,
            float a) {
        if (axis == 0) {
            emitBox(matrix, consumer, center, 0.0F, 0.0F, halfLength, halfRadius, halfRadius, r, g, b, a);
        } else if (axis == 1) {
            emitBox(matrix, consumer, 0.0F, center, 0.0F, halfRadius, halfLength, halfRadius, r, g, b, a);
        } else {
            emitBox(matrix, consumer, 0.0F, 0.0F, center, halfRadius, halfRadius, halfLength, r, g, b, a);
        }
    }

    public static void emitPolygonRing(
            Matrix4f matrix,
            VertexConsumer consumer,
            int segments,
            float innerRadius,
            float outerRadius,
            boolean doubleSided,
            float r,
            float g,
            float b,
            float a) {
        if (segments < 3 || outerRadius <= innerRadius || a <= 1.0E-4F) {
            return;
        }
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2.0D / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2.0D / segments);
            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            quad(
                    matrix,
                    consumer,
                    c0 * innerRadius,
                    0.0F,
                    s0 * innerRadius,
                    c0 * outerRadius,
                    0.0F,
                    s0 * outerRadius,
                    c1 * outerRadius,
                    0.0F,
                    s1 * outerRadius,
                    c1 * innerRadius,
                    0.0F,
                    s1 * innerRadius,
                    r,
                    g,
                    b,
                    a);
            if (doubleSided) {
                quad(
                        matrix,
                        consumer,
                        c1 * innerRadius,
                        0.0F,
                        s1 * innerRadius,
                        c1 * outerRadius,
                        0.0F,
                        s1 * outerRadius,
                        c0 * outerRadius,
                        0.0F,
                        s0 * outerRadius,
                        c0 * innerRadius,
                        0.0F,
                        s0 * innerRadius,
                        r,
                        g,
                        b,
                        a);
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

    private static float clamp01(float value) {
        return MathUtils.clamp(value, 0.0F, 1.0F);
    }
}
