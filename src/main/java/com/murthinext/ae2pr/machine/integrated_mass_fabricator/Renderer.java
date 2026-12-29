package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import static com.murthinext.ae2pr.machine.integrated_mass_fabricator.Controller.REVEAL_TICKS;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.client.render.EnergyGeometryRenderer;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

final class Renderer implements BlockEntityRenderer<Controller> {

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

    Renderer(BlockEntityRendererProvider.Context context) {}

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
        controller.advanceClientAnimation(time);
        float reveal = Mth.clamp((float) (age / REVEAL_TICKS), 0.0F, 1.0F);
        float corePresence = EnergyGeometryRenderer.smoothstep(reveal);
        float active = controller.activeBlend();
        float workReveal = corePresence * EnergyGeometryRenderer.smoothstep(active);
        double spin = controller.spinTime();

        float[] accent = tierAccent(controller.energyCoreTier());

        BlockPos controllerPos = controller.getBlockPos();
        BlockPos coreCenter = controller.coreCenter();
        if (corePresence > 0.001F) {
            BlockPos offset = coreCenter.subtract(controllerPos);
            pose.pushPose();
            pose.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);
            renderSolidCrystal(
                    pose, buffers.getBuffer(EnergyGeometryRenderer.solidCore()), spin, corePresence, active, accent);
            pose.popPose();
        }
        if (corePresence > 0.001F || workReveal > 0.001F) {
            EnergyGeometryRenderer.renderOrDeferGlow(
                    level,
                    controllerPos,
                    coreCenter,
                    pose,
                    buffers,
                    (glowPose, glow) ->
                            renderCoreGlow(glowPose, glow, time, spin, corePresence, workReveal, active, accent));
        }
    }

    static FormedPreviewRenderer previewRenderer() {
        return new FormedPreviewRenderer() {
            @Override
            public void render(Context context, PoseStack pose, MultiBufferSource buffers) {
                BlockPos center = Structure.coreCenter(context.origin(), context.facing(), false);
                int tier = context.level().getStructureBlockState(center).getBlock() instanceof EnergyCoreBlock core
                        ? core.tier().level()
                        : 1;
                double time = context.time();
                renderPreviewCore(
                        pose,
                        buffers,
                        center.subtract(context.origin()),
                        time,
                        time,
                        1.0F,
                        0.0F,
                        0.0F,
                        tierAccent(tier));
            }

            @Override
            public boolean hidesEnergyCores() {
                return true;
            }
        };
    }

    private static void renderPreviewCore(
            PoseStack pose,
            MultiBufferSource buffers,
            BlockPos offset,
            double time,
            double spin,
            float corePresence,
            float workReveal,
            float active,
            float[] accent) {
        pose.pushPose();
        pose.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);

        if (corePresence > 0.001F) {
            renderSolidCrystal(
                    pose, buffers.getBuffer(EnergyGeometryRenderer.solidCore()), spin, corePresence, active, accent);
        }
        renderCoreGlow(
                pose,
                buffers.getBuffer(EnergyGeometryRenderer.energyGlow()),
                time,
                spin,
                corePresence,
                workReveal,
                active,
                accent);

        pose.popPose();
    }

    private static void renderCoreGlow(
            PoseStack pose,
            VertexConsumer glow,
            double time,
            double spin,
            float corePresence,
            float workReveal,
            float active,
            float[] accent) {
        if (workReveal > 0.001F) {
            renderSixAxisBeams(pose, glow, time, spin, workReveal, active, accent);
        }
        if (corePresence > 0.001F) {
            renderGeometricCoreGlow(pose, glow, spin, corePresence, workReveal, active, accent);
        }
    }

    private static void renderSolidCrystal(
            PoseStack pose, VertexConsumer consumer, double spin, float presence, float active, float[] accent) {
        float pulse = (float) Math.sin(spin * 0.12);
        float scale = presence * (0.39F + active * 0.055F + pulse * (0.011F + active * 0.022F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(EnergyGeometryRenderer.wrapAngle(spin * 0.028)));
        pose.mulPose(Axis.XP.rotation((float) (0.35 + Math.sin(spin * 0.025) * 0.12)));
        pose.mulPose(Axis.ZP.rotation(EnergyGeometryRenderer.wrapAngle(spin * 0.014)));
        Matrix4f matrix = pose.last().pose();

        float apexR = Mth.lerp(active, Mth.lerp(0.30F, 0.34F, accent[0]), Mth.lerp(0.75F, 0.44F, accent[0]));
        float apexG = Mth.lerp(active, Mth.lerp(0.30F, 0.20F, accent[1]), Mth.lerp(0.75F, 0.26F, accent[1]));
        float apexB = Mth.lerp(active, Mth.lerp(0.30F, 0.56F, accent[2]), Mth.lerp(0.75F, 0.72F, accent[2]));
        float eqR = Mth.lerp(active, 0.11F, 0.24F);
        float eqG = Mth.lerp(active, 0.07F, 0.14F);
        float eqB = Mth.lerp(active, 0.22F, 0.44F);

        EnergyGeometryRenderer.emitOctahedron(matrix, consumer, OCTAHEDRON_VERTS, scale, (faceIndex, idx, rgb) -> {
            float shade = (faceIndex & 1) == 0 ? 1.0F : 0.72F;
            if (faceIndex >= 4) {
                shade *= 0.85F;
            }
            boolean pole = idx == 0 || idx == 5;
            rgb[0] = (pole ? apexR : eqR) * shade;
            rgb[1] = (pole ? apexG : eqG) * shade;
            rgb[2] = (pole ? apexB : eqB) * shade;
        });
        pose.popPose();
    }

    private static void renderGeometricCoreGlow(
            PoseStack pose,
            VertexConsumer consumer,
            double spin,
            float presence,
            float workReveal,
            float active,
            float[] accent) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(spin * 0.12);
        float crystalScale = presence * (0.405F + active * 0.055F + (pulse - 0.5F) * (0.022F + active * 0.044F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(EnergyGeometryRenderer.wrapAngle(spin * 0.028)));
        pose.mulPose(Axis.XP.rotation((float) (0.35 + Math.sin(spin * 0.025) * 0.12)));
        pose.mulPose(Axis.ZP.rotation(EnergyGeometryRenderer.wrapAngle(spin * 0.014)));
        Matrix4f crystalMatrix = pose.last().pose();
        float edgeR = Mth.lerp(active, 0.46F, accent[0]);
        float edgeG = Mth.lerp(active, 0.68F, accent[1]);
        float edgeB = Mth.lerp(active, 0.94F, accent[2]);
        float edgeA = presence * Mth.lerp(active, 0.22F, 0.62F);
        EnergyGeometryRenderer.emitOctahedronEdges(
                crystalMatrix,
                consumer,
                OCTAHEDRON_VERTS,
                crystalScale,
                0.012F + active * 0.008F,
                edgeA,
                (edgeIndex, rgb) -> {
                    rgb[0] = edgeR;
                    rgb[1] = edgeG;
                    rgb[2] = edgeB;
                });
        pose.popPose();

        // 内层赛特斯青陀螺方框笼：待机偏暗沉静，工作态恢复明亮发光
        float innerHalf = presence * (0.58F - active * 0.03F + pulse * 0.020F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(EnergyGeometryRenderer.wrapAngle(spin * 0.018)));
        pose.mulPose(Axis.XP.rotation(EnergyGeometryRenderer.wrapAngle(0.62 + spin * 0.012)));
        EnergyGeometryRenderer.emitCubeWireframe(
                pose.last().pose(),
                consumer,
                innerHalf,
                0.014F + active * 0.006F,
                Mth.lerp(active, 0.34F, 0.54F),
                Mth.lerp(active, 0.72F, 0.86F),
                0.98F,
                presence * Mth.lerp(active, 0.18F, 0.48F));
        pose.popPose();

        // 外层福鲁伊克斯紫反向陀螺方框笼 + 仅工作态显现的 8 悬浮压缩节点
        float outerHalf = presence * (0.79F - active * 0.05F + (1.0F - pulse) * 0.022F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(EnergyGeometryRenderer.wrapAngle(-spin * 0.013)));
        pose.mulPose(Axis.ZP.rotation(EnergyGeometryRenderer.wrapAngle(0.48 - spin * 0.010)));
        pose.mulPose(Axis.XP.rotation(0.32F));
        Matrix4f outerMatrix = pose.last().pose();
        EnergyGeometryRenderer.emitCubeWireframe(
                outerMatrix,
                consumer,
                outerHalf,
                0.015F + active * 0.006F,
                Mth.lerp(active, 0.52F, 0.76F),
                Mth.lerp(active, 0.32F, 0.44F),
                0.92F,
                presence * Mth.lerp(active, 0.16F, 0.44F));

        if (workReveal > 0.001F) {
            float nodeDist = outerHalf + workReveal * (0.14F - active * 0.05F * pulse);
            float nodeSize = workReveal * (0.044F + active * 0.016F);
            EnergyGeometryRenderer.emitCornerNodes(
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

    private static void renderSixAxisBeams(
            PoseStack pose,
            VertexConsumer consumer,
            double time,
            double spin,
            float workReveal,
            float active,
            float[] accent) {
        Matrix4f matrix = pose.last().pose();
        float pulse = 0.5F + 0.5F * (float) Math.sin(spin * 0.10);
        float reach = Mth.lerp(workReveal, EMITTER_SURFACE, BEAM_END);

        float outerHalf = Mth.lerp(active, 0.058F, 0.095F) + pulse * (0.008F + active * 0.016F);
        float innerHalf = Mth.lerp(active, 0.024F, 0.042F);

        float outerR = 0.56F;
        float outerG = 0.42F;
        float outerB = 0.94F;
        float outerA = workReveal * 0.26F;

        float innerR = Mth.lerp(0.45F, 0.90F, accent[0]);
        float innerG = Mth.lerp(0.45F, 0.84F, accent[1]);
        float innerB = 1.00F;
        float innerA = workReveal * 0.54F;

        float padHalf = 0.16F + active * 0.04F;
        float padThick = 0.018F;
        float padA = workReveal * 0.44F;
        float pulseStrength = EnergyGeometryRenderer.smoothstep((workReveal - 0.65F) / 0.35F);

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

                if (pulseStrength > 0.01F) {
                    for (int k = 0; k < 2; k++) {
                        double phase = ((time * 0.048) + k * 0.5 + axis * 0.17) % 1.0;
                        float eased = (float) (phase * phase);
                        float dist = Mth.lerp(eased, EMITTER_SURFACE - 0.08F, BEAM_END + 0.08F);
                        float fade = pulseStrength * EnergyGeometryRenderer.edgeFade((float) phase);
                        if (fade > 0.01F) {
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
                                    fade * 0.50F);
                            emitAxisBox(
                                    matrix,
                                    consumer,
                                    axis,
                                    sign * dist,
                                    0.10F,
                                    0.044F,
                                    0.94F,
                                    0.90F,
                                    1.00F,
                                    fade * 0.62F);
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
            EnergyGeometryRenderer.emitBox(
                    matrix, consumer, center, 0.0F, 0.0F, halfLength, halfRadius, halfRadius, r, g, b, a);
        } else if (axis == 1) {
            EnergyGeometryRenderer.emitBox(
                    matrix, consumer, 0.0F, center, 0.0F, halfRadius, halfLength, halfRadius, r, g, b, a);
        } else {
            EnergyGeometryRenderer.emitBox(
                    matrix, consumer, 0.0F, 0.0F, center, halfRadius, halfRadius, halfLength, r, g, b, a);
        }
    }

    private static float[] tierAccent(int tier) {
        return switch (tier) {
            case 2 -> new float[] {0.82F, 0.54F, 1.00F};
            case 3 -> new float[] {1.00F, 0.86F, 0.56F};
            default -> new float[] {0.56F, 0.84F, 1.00F};
        };
    }
}
