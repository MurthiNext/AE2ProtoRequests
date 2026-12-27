package com.murthinext.ae2pr.machine.mass_energy_conversion_tower;

import static com.murthinext.ae2pr.machine.mass_energy_conversion_tower.Controller.REVEAL_TICKS;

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

// 质能转换塔内部渲染：底部赛特斯电势光柱 → 中央双相转换奇点核 → 顶部紫晶质能凝聚柱
final class Renderer extends RenderStateShard implements BlockEntityRenderer<Controller> {

    private static final RenderType SOLID_CORE = RenderType.create(
            "ae2pr_mass_energy_tower_core_solid",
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
            "ae2pr_mass_energy_tower_energy_glow",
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

    private static final float VERTICAL_EMITTER_Y = 4.50F;
    private static final float HORIZONTAL_EMITTER_DIST = 1.50F;
    private static final float CORE_BEAM_STOP = 0.56F;
    private static final float COIL_RING_Y = 2.0F;
    private static final float COIL_HALO_HALF = 1.18F;

    private static final float[][] OCTAHEDRON_VERTS = {
        {0.0F, 1.35F, 0.0F},
        {0.85F, 0.0F, 0.0F},
        {0.0F, 0.0F, 0.85F},
        {-0.85F, 0.0F, 0.0F},
        {0.0F, 0.0F, -0.85F},
        {0.0F, -1.35F, 0.0F}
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
        super("ae2pr_mass_energy_tower_renderer", () -> {}, () -> {});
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
        float corePresence = smoothstep(Mth.clamp((reveal - 0.20F) / 0.80F, 0.0F, 1.0F));
        float active = controller.smoothActiveBlend(time);

        float[] accent = tierAccent(controller.energyCoreTier());

        BlockPos offset = controller.coreCenter().subtract(controller.getBlockPos());
        pose.pushPose();
        pose.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);

        if (corePresence > 0.001F) {
            renderDualPhaseCrystal(pose, buffers.getBuffer(SOLID_CORE), time, corePresence, active, accent);
        }

        VertexConsumer glow = buffers.getBuffer(ENERGY_GLOW);
        if (beamReveal > 0.001F) {
            renderVerticalConversionColumn(pose, glow, time, beamReveal, active, accent);
            renderHorizontalFocusingBeams(pose, glow, time, beamReveal, active, accent);
            renderResonanceHalos(pose, glow, time, beamReveal, active);
        }
        if (corePresence > 0.001F) {
            renderCoreCagesAndOrbits(pose, glow, time, corePresence, active, accent);
        }

        pose.popPose();
    }

    // 中央拉长八面体相变晶核：下半偏赛特斯青蓝，上半偏福鲁伊克斯紫/核心阶跃强调色
    private static void renderDualPhaseCrystal(
            PoseStack pose, VertexConsumer consumer, double time, float presence, float active, float[] accent) {
        float pulse = (float) Math.sin(time * (0.12 + active * 0.16));
        float scale = presence * (0.48F + active * 0.05F + pulse * (0.018F + active * 0.025F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (time * (0.026 + active * 0.048))));
        pose.mulPose(Axis.XP.rotation((float) (Math.sin(time * 0.03) * 0.14)));
        Matrix4f matrix = pose.last().pose();

        for (int faceIndex = 0; faceIndex < OCTAHEDRON_FACES.length; faceIndex++) {
            int[] face = OCTAHEDRON_FACES[faceIndex];
            boolean upper = faceIndex < 4;
            float shade = (faceIndex & 1) == 0 ? 1.0F : 0.76F;
            for (int corner = 0; corner < 3; corner++) {
                int idx = face[corner];
                float[] v = OCTAHEDRON_VERTS[idx];
                float r;
                float g;
                float b;
                if (idx == 0) {
                    r = Mth.lerp(0.5F + active * 0.35F, 0.68F, accent[0]);
                    g = Mth.lerp(0.5F + active * 0.35F, 0.42F, accent[1]);
                    b = Mth.lerp(0.5F + active * 0.35F, 0.96F, accent[2]);
                } else if (idx == 5) {
                    r = 0.34F + active * 0.28F;
                    g = 0.78F + active * 0.18F;
                    b = 1.00F;
                } else if (upper) {
                    r = 0.22F + active * 0.16F;
                    g = 0.14F + active * 0.10F;
                    b = 0.42F + active * 0.22F;
                } else {
                    r = 0.10F + active * 0.10F;
                    g = 0.26F + active * 0.18F;
                    b = 0.44F + active * 0.22F;
                }
                consumer.vertex(matrix, v[0] * scale, v[1] * scale, v[2] * scale)
                        .color(r * shade, g * shade, b * shade, 1.0F)
                        .endVertex();
            }
        }
        pose.popPose();
    }

    // 自下而上的双相质能转换主柱：下段电势青蓝注入，上段紫粉星白质能凝聚上升
    private static void renderVerticalConversionColumn(
            PoseStack pose, VertexConsumer consumer, double time, float reveal, float active, float[] accent) {
        Matrix4f matrix = pose.last().pose();
        float pulse = 0.5F + 0.5F * (float) Math.sin(time * (0.11 + active * 0.18));

        float outerHalf = Mth.lerp(active, 0.085F, 0.165F) + pulse * (0.010F + active * 0.022F);
        float innerHalf = Mth.lerp(active, 0.032F, 0.068F);

        // 下段：赛特斯青蓝电势注能柱 (-4.50 -> -0.56)
        float lowEnd = Mth.lerp(reveal, -VERTICAL_EMITTER_Y, -CORE_BEAM_STOP);
        float lowMid = (-VERTICAL_EMITTER_Y + lowEnd) * 0.5F;
        float lowHalfLen = Math.abs(lowEnd + VERTICAL_EMITTER_Y) * 0.5F;
        emitBox(
                matrix,
                consumer,
                0.0F,
                lowMid,
                0.0F,
                outerHalf,
                lowHalfLen,
                outerHalf,
                0.28F + active * 0.16F,
                0.76F + active * 0.16F,
                1.00F,
                reveal * (0.24F + active * 0.26F));
        emitBox(
                matrix,
                consumer,
                0.0F,
                lowMid,
                0.0F,
                innerHalf,
                lowHalfLen,
                innerHalf,
                0.76F,
                0.96F,
                1.00F,
                reveal * (0.48F + active * 0.42F));

        // 上段：福鲁伊克斯紫质能凝聚柱 (+0.56 -> +4.50)
        float highStart = Mth.lerp(reveal, VERTICAL_EMITTER_Y, CORE_BEAM_STOP);
        float highMid = (VERTICAL_EMITTER_Y + highStart) * 0.5F;
        float highHalfLen = Math.abs(VERTICAL_EMITTER_Y - highStart) * 0.5F;
        float highR = Mth.lerp(0.35F, 0.72F, accent[0]);
        float highG = Mth.lerp(0.35F, 0.36F, accent[1]);
        float highB = Mth.lerp(0.35F, 0.96F, accent[2]);
        emitBox(
                matrix,
                consumer,
                0.0F,
                highMid,
                0.0F,
                outerHalf * 1.08F,
                highHalfLen,
                outerHalf * 1.08F,
                highR,
                highG,
                highB,
                reveal * (0.25F + active * 0.28F));
        emitBox(
                matrix,
                consumer,
                0.0F,
                highMid,
                0.0F,
                innerHalf * 1.05F,
                highHalfLen,
                innerHalf * 1.05F,
                0.96F,
                0.86F,
                1.00F,
                reveal * (0.48F + active * 0.42F));

        // 底部与顶部发射口光盘
        float padHalf = 0.26F + active * 0.06F;
        float padA = reveal * (0.36F + active * 0.36F);
        emitBox(
                matrix,
                consumer,
                0.0F,
                -VERTICAL_EMITTER_Y + 0.025F,
                0.0F,
                padHalf,
                0.02F,
                padHalf,
                0.62F,
                0.92F,
                1.00F,
                padA);
        emitBox(
                matrix,
                consumer,
                0.0F,
                VERTICAL_EMITTER_Y - 0.025F,
                0.0F,
                padHalf,
                0.02F,
                padHalf,
                0.88F,
                0.64F,
                1.00F,
                padA);

        // 运行态：下段高速上升电势脉冲包 + 上段螺旋上升质能凝结晶粒
        if (active > 0.02F && reveal > 0.95F) {
            for (int k = 0; k < 3; k++) {
                double p = ((time * 0.055) + k / 3.0) % 1.0;
                float y = Mth.lerp((float) p, -VERTICAL_EMITTER_Y + 0.15F, -CORE_BEAM_STOP - 0.10F);
                float fade = edgeFade((float) p);
                float a = active * fade * 0.82F;
                if (a > 0.01F) {
                    emitBox(matrix, consumer, 0.0F, y, 0.0F, 0.15F, 0.18F, 0.15F, 0.48F, 0.90F, 1.00F, a);
                    emitBox(matrix, consumer, 0.0F, y, 0.0F, 0.08F, 0.12F, 0.08F, 0.92F, 1.00F, 1.00F, a);
                }
            }
            for (int k = 0; k < 4; k++) {
                double p = ((time * 0.038) + k * 0.25) % 1.0;
                float y = Mth.lerp((float) p, CORE_BEAM_STOP + 0.15F, VERTICAL_EMITTER_Y - 0.15F);
                float angle = (float) (p * Math.PI * 3.0 + k * Math.PI * 0.5 + time * 0.04);
                float radius = Mth.lerp((float) p, 0.42F, 0.18F);
                float sx = Mth.cos(angle) * radius;
                float sz = Mth.sin(angle) * radius;
                float fade = edgeFade((float) p);
                float a = active * fade * 0.85F;
                if (a > 0.01F) {
                    emitBox(matrix, consumer, sx, y, sz, 0.075F, 0.095F, 0.075F, accent[0], accent[1], accent[2], a);
                    emitBox(matrix, consumer, sx, y, sz, 0.038F, 0.052F, 0.038F, 0.98F, 0.92F, 1.00F, a);
                }
            }
        }
    }

    // Y=6 四向水平聚焦光束（±X / ±Z 射向中央相变核）
    private static void renderHorizontalFocusingBeams(
            PoseStack pose, VertexConsumer consumer, double time, float reveal, float active, float[] accent) {
        Matrix4f matrix = pose.last().pose();
        float reach = Mth.lerp(reveal, HORIZONTAL_EMITTER_DIST, CORE_BEAM_STOP);
        float outerHalf = Mth.lerp(active, 0.042F, 0.082F);
        float innerHalf = Mth.lerp(active, 0.018F, 0.036F);
        float outerA = reveal * (0.20F + active * 0.26F);
        float innerA = reveal * (0.42F + active * 0.40F);

        for (int axis = 0; axis < 2; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                float start = sign * HORIZONTAL_EMITTER_DIST;
                float end = sign * reach;
                float mid = (start + end) * 0.5F;
                float halfLen = Math.abs(start - end) * 0.5F;

                if (axis == 0) {
                    emitBox(
                            matrix, consumer, mid, 0.0F, 0.0F, halfLen, outerHalf, outerHalf, 0.54F, 0.62F, 0.98F,
                            outerA);
                    emitBox(
                            matrix, consumer, mid, 0.0F, 0.0F, halfLen, innerHalf, innerHalf, 0.88F, 0.90F, 1.00F,
                            innerA);
                } else {
                    emitBox(
                            matrix, consumer, 0.0F, 0.0F, mid, outerHalf, outerHalf, halfLen, 0.54F, 0.62F, 0.98F,
                            outerA);
                    emitBox(
                            matrix, consumer, 0.0F, 0.0F, mid, innerHalf, innerHalf, halfLen, 0.88F, 0.90F, 1.00F,
                            innerA);
                }

                if (active > 0.02F && reveal > 0.95F) {
                    double p = ((time * 0.065) + axis * 0.5) % 1.0;
                    float dist = Mth.lerp((float) (p * p), HORIZONTAL_EMITTER_DIST - 0.06F, CORE_BEAM_STOP + 0.06F);
                    float a = active * edgeFade((float) p) * 0.80F;
                    if (a > 0.01F) {
                        if (axis == 0) {
                            emitBox(
                                    matrix,
                                    consumer,
                                    sign * dist,
                                    0.0F,
                                    0.0F,
                                    0.11F,
                                    0.065F,
                                    0.065F,
                                    accent[0],
                                    accent[1],
                                    accent[2],
                                    a);
                        } else {
                            emitBox(
                                    matrix,
                                    consumer,
                                    0.0F,
                                    0.0F,
                                    sign * dist,
                                    0.065F,
                                    0.065F,
                                    0.11F,
                                    accent[0],
                                    accent[1],
                                    accent[2],
                                    a);
                        }
                    }
                }
            }
        }
    }

    // Y=4（电势青蓝）与 Y=8（质能紫粉）双层谐振感应光环
    private static void renderResonanceHalos(
            PoseStack pose, VertexConsumer consumer, double time, float reveal, float active) {
        Matrix4f matrix = pose.last().pose();
        float pulse = 0.5F + 0.5F * (float) Math.sin(time * (0.10 + active * 0.16));
        float bar = 0.022F + active * 0.014F;
        float half = COIL_HALO_HALF - active * 0.06F * pulse;
        float alpha = reveal * (0.24F + active * 0.36F);

        emitSquareRing(matrix, consumer, -COIL_RING_Y, half, bar, 0.36F, 0.84F, 1.00F, alpha);
        emitSquareRing(matrix, consumer, COIL_RING_Y, half, bar, 0.78F, 0.46F, 0.98F, alpha);
    }

    // 相变核心棱光 + 双层反向旋转方框笼 + 8 顶点悬浮量子节点
    private static void renderCoreCagesAndOrbits(
            PoseStack pose, VertexConsumer consumer, double time, float presence, float active, float[] accent) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(time * (0.12 + active * 0.16));
        float crystalScale = presence * (0.495F + active * 0.05F + (pulse - 0.5F) * (0.036F + active * 0.05F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (time * (0.026 + active * 0.048))));
        pose.mulPose(Axis.XP.rotation((float) (Math.sin(time * 0.03) * 0.14)));
        Matrix4f crystalMatrix = pose.last().pose();
        float edgeA = presence * (0.52F + active * 0.38F);
        for (int i = 0; i < OCTAHEDRON_EDGES.length; i++) {
            int[] edge = OCTAHEDRON_EDGES[i];
            float[] a = OCTAHEDRON_VERTS[edge[0]];
            float[] b = OCTAHEDRON_VERTS[edge[1]];
            boolean lower = i >= 4 && i < 8;
            float r = lower ? 0.52F : Mth.lerp(active, 0.72F, accent[0]);
            float g = lower ? 0.90F : Mth.lerp(active, 0.64F, accent[1]);
            float bl = lower ? 1.00F : Mth.lerp(active, 1.00F, accent[2]);
            emitBeamBar(
                    crystalMatrix,
                    consumer,
                    a[0] * crystalScale,
                    a[1] * crystalScale,
                    a[2] * crystalScale,
                    b[0] * crystalScale,
                    b[1] * crystalScale,
                    b[2] * crystalScale,
                    0.017F + active * 0.008F,
                    r,
                    g,
                    bl,
                    edgeA);
        }
        pose.popPose();

        // 内层赛特斯青陀螺框
        float innerHalf = presence * (0.64F - active * 0.03F + pulse * 0.025F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (time * (0.020 + active * 0.034))));
        pose.mulPose(Axis.XP.rotation((float) (0.58 + time * (0.012 + active * 0.020))));
        emitCubeWireframe(
                pose.last().pose(),
                consumer,
                innerHalf,
                0.018F + active * 0.006F,
                0.48F,
                0.86F,
                1.00F,
                presence * (0.34F + active * 0.30F));
        pose.popPose();

        // 外层福鲁伊克斯紫反向陀螺框 + 8 悬浮节点
        float outerHalf = presence * (0.86F - active * 0.05F + (1.0F - pulse) * 0.025F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation((float) (-time * (0.015 + active * 0.028))));
        pose.mulPose(Axis.ZP.rotation((float) (0.45 - time * (0.010 + active * 0.018))));
        pose.mulPose(Axis.XP.rotation(0.28F));
        Matrix4f outerMatrix = pose.last().pose();
        emitCubeWireframe(
                outerMatrix,
                consumer,
                outerHalf,
                0.020F + active * 0.007F,
                Mth.lerp(active, 0.64F, 0.84F),
                Mth.lerp(active, 0.44F, 0.52F),
                0.98F,
                presence * (0.30F + active * 0.28F));

        float nodeDist = outerHalf + presence * (0.14F - active * 0.05F * pulse);
        float nodeSize = presence * (0.046F + active * 0.018F);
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
                    Mth.lerp(0.5F, accent[0], 0.96F),
                    Mth.lerp(0.5F, accent[1], 0.90F),
                    1.00F,
                    nodeA);
        }
        pose.popPose();
    }

    private static void emitSquareRing(
            Matrix4f matrix,
            VertexConsumer consumer,
            float y,
            float half,
            float bar,
            float r,
            float g,
            float b,
            float a) {
        emitBox(matrix, consumer, 0.0F, y, -half, half + bar, bar, bar, r, g, b, a);
        emitBox(matrix, consumer, 0.0F, y, half, half + bar, bar, bar, r, g, b, a);
        emitBox(matrix, consumer, -half, y, 0.0F, bar, bar, half - bar, r, g, b, a);
        emitBox(matrix, consumer, half, y, 0.0F, bar, bar, half - bar, r, g, b, a);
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
            case 2 -> new float[] {0.86F, 0.56F, 1.00F};
            case 3 -> new float[] {1.00F, 0.88F, 0.60F};
            default -> new float[] {0.74F, 0.64F, 1.00F};
        };
    }

    private static float edgeFade(float phase) {
        return smoothstep(Mth.clamp(phase / 0.16F, 0.0F, 1.0F))
                * (1.0F - smoothstep(Mth.clamp((phase - 0.82F) / 0.18F, 0.0F, 1.0F)));
    }

    private static float smoothstep(float value) {
        float t = Mth.clamp(value, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
