package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import static com.murthinext.ae2pr.machine.integrated_mass_fabricator.Controller.REVEAL_TICKS;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

// AE2 几何压缩奇点与六轴聚焦能量导束渲染器
final class Renderer extends RenderStateShard implements BlockEntityRenderer<Controller> {

    private static final RenderType SOLID_CORE = RenderType.create(
            "ae2pr_mass_fabricator_core_solid",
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

    private static final RenderType ENERGY_GLOW = RenderType.create(
            "ae2pr_mass_fabricator_energy_glow",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(ADDITIVE_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final float EMITTER_SURFACE = 2.50F;
    private static final float BEAM_END = 0.44F;
    private static final float[][] OCTAHEDRON_VERTS = {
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

    Renderer(BlockEntityRendererProvider.Context context) {
        super("ae2pr_mass_fabricator_renderer", () -> {}, () -> {});
    }

    @Override
    public boolean shouldRenderOffScreen(Controller controller) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void render(
            Controller controller,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!controller.isFormed()) {
            return;
        }
        Level level = controller.getLevel();
        double age = controller.coreAnimationAge(partialTick);
        if (level == null || age < 0.0) {
            return;
        }

        double time = (double) level.getGameTime() + partialTick;
        float reveal = Mth.clamp((float) (age / REVEAL_TICKS), 0.0F, 1.0F);
        float beamReveal = smoothstep(Mth.clamp(reveal / 0.55F, 0.0F, 1.0F));
        float corePresence = smoothstep(Mth.clamp((reveal - 0.22F) / 0.78F, 0.0F, 1.0F));
        float active = controller.smoothActiveBlend(time);

        int tier = controller.energyCoreTier();
        float[] accent = tierAccent(tier);

        BlockPos offset = controller.coreCenter().subtract(controller.getBlockPos());
        pose.pushPose();
        pose.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);

        if (corePresence > 0.001F) {
            renderSolidCrystal(pose, buffers.getBuffer(SOLID_CORE), time, corePresence, active, accent);
        }

        VertexConsumer glow = buffers.getBuffer(ENERGY_GLOW);
        if (beamReveal > 0.001F) {
            renderSixAxisBeams(pose, glow, time, beamReveal, active, accent);
        }
        if (corePresence > 0.001F) {
            renderGeometricCoreGlow(pose, glow, time, corePresence, active, accent);
        }

        pose.popPose();
    }

    // 中央实心正八面体压晶核，给予核心稳重锐利的实体重量感
    private static void renderSolidCrystal(
            PoseStack pose, VertexConsumer consumer, double time, float presence, float active, float[] accent) {
        float pulse = (float) Math.sin(time * (0.12 + active * 0.14));
        float scale = presence * (0.41F + active * 0.045F + pulse * (0.015F + active * 0.025F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (time * (0.028 + active * 0.042))));
        pose.mulPose(Axis.XP.rotation((float) (0.35 + Math.sin(time * 0.025) * 0.12)));
        pose.mulPose(Axis.ZP.rotation((float) (time * 0.014)));
        Matrix4f matrix = pose.last().pose();

        float apexR = Mth.lerp(0.55F + active * 0.25F, 0.42F, accent[0]);
        float apexG = Mth.lerp(0.55F + active * 0.25F, 0.24F, accent[1]);
        float apexB = Mth.lerp(0.55F + active * 0.25F, 0.68F, accent[2]);

        for (int faceIndex = 0; faceIndex < OCTAHEDRON_FACES.length; faceIndex++) {
            int[] face = OCTAHEDRON_FACES[faceIndex];
            float shade = (faceIndex & 1) == 0 ? 1.0F : 0.72F;
            if (faceIndex >= 4) {
                shade *= 0.85F;
            }
            for (int corner = 0; corner < 3; corner++) {
                int idx = face[corner];
                float[] v = OCTAHEDRON_VERTS[idx];
                boolean pole = idx == 0 || idx == 5;
                float r = (pole ? apexR : 0.13F + active * 0.12F) * shade;
                float g = (pole ? apexG : 0.08F + active * 0.06F) * shade;
                float b = (pole ? apexB : 0.26F + active * 0.18F) * shade;
                consumer.vertex(matrix, v[0] * scale, v[1] * scale, v[2] * scale)
                        .color(r, g, b, 1.0F)
                        .endVertex();
            }
        }
        pose.popPose();
    }

    // 晶核亮棱 + 双层反向 AE2 空间方框笼 + 8 顶点悬浮节点
    private static void renderGeometricCoreGlow(
            PoseStack pose, VertexConsumer consumer, double time, float presence, float active, float[] accent) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(time * (0.12 + active * 0.14));
        float crystalScale = presence * (0.425F + active * 0.045F + (pulse - 0.5F) * (0.03F + active * 0.05F));

        // 1. 正八面体 12 条自发光锐利棱边
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (time * (0.028 + active * 0.042))));
        pose.mulPose(Axis.XP.rotation((float) (0.35 + Math.sin(time * 0.025) * 0.12)));
        pose.mulPose(Axis.ZP.rotation((float) (time * 0.014)));
        Matrix4f crystalMatrix = pose.last().pose();
        float edgeR = Mth.lerp(active, 0.62F, accent[0]);
        float edgeG = Mth.lerp(active, 0.82F, accent[1]);
        float edgeB = Mth.lerp(active, 1.00F, accent[2]);
        float edgeA = presence * (0.55F + active * 0.35F);
        for (int[] edge : OCTAHEDRON_EDGES) {
            float[] a = OCTAHEDRON_VERTS[edge[0]];
            float[] b = OCTAHEDRON_VERTS[edge[1]];
            emitBeamBar(
                    crystalMatrix,
                    consumer,
                    a[0] * crystalScale,
                    a[1] * crystalScale,
                    a[2] * crystalScale,
                    b[0] * crystalScale,
                    b[1] * crystalScale,
                    b[2] * crystalScale,
                    0.018F + active * 0.008F,
                    edgeR,
                    edgeG,
                    edgeB,
                    edgeA);
        }
        pose.popPose();

        // 2. 内层赛特斯青陀螺方框笼
        float innerHalf = presence * (0.58F - active * 0.03F + pulse * 0.02F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (time * (0.018 + active * 0.030))));
        pose.mulPose(Axis.XP.rotation((float) (0.62 + time * (0.012 + active * 0.018))));
        Matrix4f innerMatrix = pose.last().pose();
        emitCubeWireframe(
                innerMatrix,
                consumer,
                innerHalf,
                0.019F + active * 0.006F,
                Mth.lerp(active, 0.45F, 0.62F),
                Mth.lerp(active, 0.78F, 0.86F),
                1.00F,
                presence * (0.36F + active * 0.28F));
        pose.popPose();

        // 3. 外层福鲁伊克斯紫反向陀螺方框笼 + 8 顶点悬浮压缩节点
        float outerHalf = presence * (0.79F - active * 0.05F + (1.0F - pulse) * 0.025F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (-time * (0.013 + active * 0.024))));
        pose.mulPose(Axis.ZP.rotation((float) (0.48 - time * (0.010 + active * 0.016))));
        pose.mulPose(Axis.XP.rotation(0.32F));
        Matrix4f outerMatrix = pose.last().pose();
        float cageR = Mth.lerp(active, 0.58F, 0.78F);
        float cageG = Mth.lerp(active, 0.42F, 0.48F);
        float cageB = Mth.lerp(active, 0.88F, 0.96F);
        emitCubeWireframe(
                outerMatrix,
                consumer,
                outerHalf,
                0.021F + active * 0.007F,
                cageR,
                cageG,
                cageB,
                presence * (0.30F + active * 0.26F));

        // 8 个外悬浮小方晶节点，运行时随聚能脉冲微幅向内收缩
        float nodeDist = outerHalf + presence * (0.14F - active * 0.05F * pulse);
        float nodeSize = presence * (0.048F + active * 0.018F);
        float nodeR = Mth.lerp(0.5F, accent[0], 0.96F);
        float nodeG = Mth.lerp(0.5F, accent[1], 0.88F);
        float nodeB = Mth.lerp(0.5F, accent[2], 1.00F);
        float nodeA = presence * (0.45F + active * 0.42F);
        for (int[] corner : CUBE_CORNERS) {
            emitBox(
                    outerMatrix,
                    consumer,
                    corner[0] * nodeDist,
                    corner[1] * nodeDist,
                    corner[2] * nodeDist,
                    nodeSize,
                    nodeSize,
                    nodeSize,
                    nodeR,
                    nodeG,
                    nodeB,
                    nodeA);
        }
        pose.popPose();
    }

    // 六轴聚焦导束（上下、前后、左右）+ 发射口微光环 + 运行态向心脉冲能量块
    private static void renderSixAxisBeams(
            PoseStack pose, VertexConsumer consumer, double time, float reveal, float active, float[] accent) {
        Matrix4f matrix = pose.last().pose();
        float pulse = 0.5F + 0.5F * (float) Math.sin(time * (0.10 + active * 0.16));
        float reach = Mth.lerp(reveal, EMITTER_SURFACE, BEAM_END);

        float outerHalf = Mth.lerp(active, 0.052F, 0.095F) + pulse * (0.008F + active * 0.018F);
        float innerHalf = Mth.lerp(active, 0.020F, 0.042F);

        float outerR = Mth.lerp(active, 0.34F, 0.64F);
        float outerG = Mth.lerp(active, 0.66F, 0.40F);
        float outerB = Mth.lerp(active, 0.94F, 0.92F);
        float outerA = reveal * (0.20F + active * 0.24F);

        float innerR = Mth.lerp(active, 0.72F, Mth.lerp(0.45F, 0.96F, accent[0]));
        float innerG = Mth.lerp(active, 0.92F, Mth.lerp(0.45F, 0.86F, accent[1]));
        float innerB = 1.00F;
        float innerA = reveal * (0.42F + active * 0.40F);

        float padHalf = 0.16F + active * 0.04F;
        float padThick = 0.018F;
        float padA = reveal * (0.34F + active * 0.36F);

        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                float start = sign * EMITTER_SURFACE;
                float end = sign * reach;
                float mid = (start + end) * 0.5F;
                float halfLen = Math.abs(start - end) * 0.5F;

                emitAxisBox(matrix, consumer, axis, mid, halfLen, outerHalf, outerR, outerG, outerB, outerA);
                emitAxisBox(matrix, consumer, axis, mid, halfLen, innerHalf, innerR, innerG, innerB, innerA);
                emitAxisBox(
                        matrix,
                        consumer,
                        axis,
                        sign * (EMITTER_SURFACE - 0.025F),
                        padThick,
                        padHalf,
                        innerR,
                        innerG,
                        innerB,
                        padA);

                // 运行态沿六轴飞向奇点的 AE2 几何能量脉冲块
                if (active > 0.02F && reveal > 0.95F) {
                    for (int k = 0; k < 2; k++) {
                        double phase = ((time * 0.048) + k * 0.5 + axis * 0.17) % 1.0;
                        float eased = (float) (phase * phase);
                        float dist = Mth.lerp(eased, EMITTER_SURFACE - 0.08F, BEAM_END + 0.08F);
                        float fade = smoothstep(Mth.clamp((float) phase / 0.16F, 0.0F, 1.0F))
                                * (1.0F - smoothstep(Mth.clamp(((float) phase - 0.80F) / 0.20F, 0.0F, 1.0F)));
                        float pA = active * fade * 0.78F;
                        if (pA > 0.01F) {
                            emitAxisBox(
                                    matrix,
                                    consumer,
                                    axis,
                                    sign * dist,
                                    0.15F,
                                    0.082F,
                                    accent[0],
                                    accent[1],
                                    accent[2],
                                    pA);
                            emitAxisBox(matrix, consumer, axis, sign * dist, 0.10F, 0.044F, 0.96F, 0.94F, 1.00F, pA);
                        }
                    }
                }
            }
        }
    }

    private static void emitAxisBox(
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

    private static void emitCubeWireframe(
            Matrix4f matrix, VertexConsumer consumer, float half, float radius, float r, float g, float b, float a) {
        for (int[] edge : CUBE_EDGES) {
            int[] p0 = CUBE_CORNERS[edge[0]];
            int[] p1 = CUBE_CORNERS[edge[1]];
            float cx = (p0[0] + p1[0]) * 0.5F * half;
            float cy = (p0[1] + p1[1]) * 0.5F * half;
            float cz = (p0[2] + p1[2]) * 0.5F * half;
            float hx = p0[0] != p1[0] ? half + radius : radius;
            float hy = p0[1] != p1[1] ? half + radius : radius;
            float hz = p0[2] != p1[2] ? half + radius : radius;
            emitBox(matrix, consumer, cx, cy, cz, hx, hy, hz, r, g, b, a);
        }
    }

    // 沿任意两点绘制双正交细光带，避免 3D 棱边出现视角扁平消失
    private static void emitBeamBar(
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
        if (len < 1.0E-5F) {
            return;
        }
        float ux = dx / len;
        float uy = dy / len;
        float uz = dz / len;

        // 选取不共线的参考向量构造正交基 (p, q)
        float rx = Math.abs(uy) < 0.9F ? 0.0F : 1.0F;
        float ry = Math.abs(uy) < 0.9F ? 1.0F : 0.0F;
        float rz = 0.0F;

        float px = uy * rz - uz * ry;
        float py = uz * rx - ux * rz;
        float pz = ux * ry - uy * rx;
        float plen = Mth.sqrt(px * px + py * py + pz * pz);
        px = px / plen * halfWidth;
        py = py / plen * halfWidth;
        pz = pz / plen * halfWidth;

        float qx = uy * pz - uz * py;
        float qy = uz * px - ux * pz;
        float qz = ux * py - uy * px;

        quad(
                matrix, consumer, ax - px, ay - py, az - pz, ax + px, ay + py, az + pz, bx + px, by + py, bz + pz,
                bx - px, by - py, bz - pz, r, g, b, a);
        quad(
                matrix, consumer, ax - qx, ay - qy, az - qz, ax + qx, ay + qy, az + qz, bx + qx, by + qy, bz + qz,
                bx - qx, by - qy, bz - qz, r, g, b, a);
    }

    private static void emitBox(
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

    private static void quad(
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
        consumer.vertex(matrix, ax, ay, az).color(r, g, b, a).endVertex();
        consumer.vertex(matrix, bx, by, bz).color(r, g, b, a).endVertex();
        consumer.vertex(matrix, cx, cy, cz).color(r, g, b, a).endVertex();
        consumer.vertex(matrix, dx, dy, dz).color(r, g, b, a).endVertex();
    }

    private static float[] tierAccent(int tier) {
        return switch (tier) {
            case 2 -> new float[] {0.82F, 0.56F, 1.00F};
            case 3 -> new float[] {1.00F, 0.88F, 0.58F};
            default -> new float[] {0.58F, 0.86F, 1.00F};
        };
    }

    private static float smoothstep(float value) {
        float t = Mth.clamp(value, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
