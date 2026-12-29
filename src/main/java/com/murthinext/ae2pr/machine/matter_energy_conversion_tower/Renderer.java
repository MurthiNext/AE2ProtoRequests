package com.murthinext.ae2pr.machine.matter_energy_conversion_tower;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.client.render.EnergyGeometryRenderer;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

final class Renderer implements BlockEntityRenderer<Controller> {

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

    private static final EnergyGeometryRenderer.GyroCageSpec CAGE_SPEC = new EnergyGeometryRenderer.GyroCageSpec(
            0.64F, 0.022F, 0.020, 0.58, 0.012, 0.32F, 0.46F, 0.72F, 0.86F, 0.96F, 0.18F, 0.50F, 0.86F, 0.022F, -0.015,
            0.45, -0.010, 0.28F, 0.54F, 0.78F, 0.30F, 0.44F, 0.94F, 0.16F, 0.46F);

    private static final EnergyGeometryRenderer.CoreRenderer CORE_RENDERER = new EnergyGeometryRenderer.CoreRenderer() {
        @Override
        public void renderSolid(
                PoseStack pose, VertexConsumer consumer, double spin, float presence, float active, float[] accent) {
            renderDualPhaseCrystal(pose, consumer, spin, presence, active, accent);
        }

        @Override
        public void renderGlow(
                PoseStack pose,
                VertexConsumer consumer,
                double time,
                double spin,
                float presence,
                float workReveal,
                float active,
                float[] accent) {
            renderCoreGlow(pose, consumer, time, spin, presence, workReveal, active, accent);
        }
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
        boolean running = controller.getBlockState().getValue(MultiblockControllerBlock.RUNNING);
        EnergyGeometryRenderer.renderAnimatedCore(
                controller.getLevel(),
                controller.getBlockPos(),
                controller.coreCenter(),
                controller.coreAnimator(),
                running,
                tierAccent(controller.energyCoreTier()),
                partialTick,
                pose,
                buffers,
                CORE_RENDERER);
    }

    static FormedPreviewRenderer previewRenderer() {
        return EnergyGeometryRenderer.corePreviewRenderer(
                context -> Structure.coreCenter(context.origin(), context.facing(), false),
                Renderer::tierAccent,
                CORE_RENDERER);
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
            renderVerticalConversionColumn(pose, glow, time, spin, workReveal, active, accent);
            renderHorizontalFocusingBeams(pose, glow, time, workReveal, active, accent);
            renderResonanceHalos(pose, glow, spin, workReveal, active);
        }
        if (corePresence > 0.001F) {
            renderCoreCagesAndOrbits(pose, glow, spin, corePresence, workReveal, active, accent);
        }
    }

    private static void renderDualPhaseCrystal(
            PoseStack pose, VertexConsumer consumer, double spin, float presence, float active, float[] accent) {
        float pulse = (float) Math.sin(spin * 0.12);
        float scale = presence * (0.46F + active * 0.06F + pulse * (0.012F + active * 0.024F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(MathUtils.wrapAngle(spin * 0.026)));
        pose.mulPose(Axis.XP.rotation((float) (Math.sin(spin * 0.03) * 0.14)));
        Matrix4f matrix = pose.last().pose();

        EnergyGeometryRenderer.emitOctahedron(matrix, consumer, OCTAHEDRON_VERTS, scale, (faceIndex, idx, rgb) -> {
            boolean upper = faceIndex < 4;
            float shade = (faceIndex & 1) == 0 ? 1.0F : 0.76F;
            float r;
            float g;
            float b;
            if (idx == 0) {
                r = Mth.lerp(active, 0.48F, Mth.lerp(0.75F, 0.68F, accent[0]));
                g = Mth.lerp(active, 0.30F, Mth.lerp(0.75F, 0.42F, accent[1]));
                b = Mth.lerp(active, 0.72F, Mth.lerp(0.75F, 0.96F, accent[2]));
            } else if (idx == 5) {
                r = Mth.lerp(active, 0.24F, 0.56F);
                g = Mth.lerp(active, 0.56F, 0.92F);
                b = Mth.lerp(active, 0.76F, 1.00F);
            } else if (upper) {
                r = Mth.lerp(active, 0.17F, 0.36F);
                g = Mth.lerp(active, 0.11F, 0.22F);
                b = Mth.lerp(active, 0.32F, 0.60F);
            } else {
                r = Mth.lerp(active, 0.08F, 0.19F);
                g = Mth.lerp(active, 0.20F, 0.42F);
                b = Mth.lerp(active, 0.34F, 0.64F);
            }
            rgb[0] = r * shade;
            rgb[1] = g * shade;
            rgb[2] = b * shade;
        });
        pose.popPose();
    }

    private static void renderVerticalConversionColumn(
            PoseStack pose,
            VertexConsumer consumer,
            double time,
            double spin,
            float workReveal,
            float active,
            float[] accent) {
        Matrix4f matrix = pose.last().pose();
        float pulse = 0.5F + 0.5F * (float) Math.sin(spin * 0.11);

        float outerHalf = Mth.lerp(active, 0.10F, 0.165F) + pulse * (0.010F + active * 0.020F);
        float innerHalf = Mth.lerp(active, 0.042F, 0.068F);

        float lowEnd = Mth.lerp(workReveal, -VERTICAL_EMITTER_Y, -CORE_BEAM_STOP);
        float lowMid = (-VERTICAL_EMITTER_Y + lowEnd) * 0.5F;
        float lowHalfLen = Math.abs(lowEnd + VERTICAL_EMITTER_Y) * 0.5F;
        EnergyGeometryRenderer.emitBox(
                matrix,
                consumer,
                0.0F,
                lowMid,
                0.0F,
                outerHalf,
                lowHalfLen,
                outerHalf,
                0.22F,
                0.74F,
                1.00F,
                workReveal * 0.28F);
        EnergyGeometryRenderer.emitBox(
                matrix,
                consumer,
                0.0F,
                lowMid,
                0.0F,
                innerHalf,
                lowHalfLen,
                innerHalf,
                0.68F,
                0.94F,
                1.00F,
                workReveal * 0.56F);

        float highStart = Mth.lerp(workReveal, VERTICAL_EMITTER_Y, CORE_BEAM_STOP);
        float highMid = (VERTICAL_EMITTER_Y + highStart) * 0.5F;
        float highHalfLen = Math.abs(VERTICAL_EMITTER_Y - highStart) * 0.5F;
        float highR = Mth.lerp(0.35F, 0.68F, accent[0]);
        float highG = Mth.lerp(0.35F, 0.30F, accent[1]);
        float highB = Mth.lerp(0.35F, 0.94F, accent[2]);
        EnergyGeometryRenderer.emitBox(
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
                workReveal * 0.30F);
        EnergyGeometryRenderer.emitBox(
                matrix,
                consumer,
                0.0F,
                highMid,
                0.0F,
                innerHalf * 1.05F,
                highHalfLen,
                innerHalf * 1.05F,
                0.90F,
                0.76F,
                1.00F,
                workReveal * 0.56F);

        float padHalf = 0.26F + active * 0.06F;
        float padA = workReveal * 0.46F;
        EnergyGeometryRenderer.emitBox(
                matrix,
                consumer,
                0.0F,
                -VERTICAL_EMITTER_Y + 0.025F,
                0.0F,
                padHalf,
                0.02F,
                padHalf,
                0.54F,
                0.90F,
                1.00F,
                padA);
        EnergyGeometryRenderer.emitBox(
                matrix,
                consumer,
                0.0F,
                VERTICAL_EMITTER_Y - 0.025F,
                0.0F,
                padHalf,
                0.02F,
                padHalf,
                0.84F,
                0.56F,
                1.00F,
                padA);

        float pulseStrength = MathUtils.smoothstep((workReveal - 0.65F) / 0.35F);
        if (pulseStrength > 0.01F) {
            for (int k = 0; k < 3; k++) {
                double p = ((time * 0.055) + k / 3.0) % 1.0;
                float y = Mth.lerp((float) p, -VERTICAL_EMITTER_Y + 0.15F, -CORE_BEAM_STOP - 0.10F);
                float fade = pulseStrength * MathUtils.edgeFade((float) p);
                if (fade > 0.01F) {
                    EnergyGeometryRenderer.emitBox(
                            matrix, consumer, 0.0F, y, 0.0F, 0.15F, 0.18F, 0.15F, 0.36F, 0.86F, 1.00F, fade * 0.50F);
                    EnergyGeometryRenderer.emitBox(
                            matrix, consumer, 0.0F, y, 0.0F, 0.08F, 0.12F, 0.08F, 0.84F, 0.98F, 1.00F, fade * 0.64F);
                }
            }
            for (int k = 0; k < 4; k++) {
                double p = ((time * 0.038) + k * 0.25) % 1.0;
                float y = Mth.lerp((float) p, CORE_BEAM_STOP + 0.15F, VERTICAL_EMITTER_Y - 0.15F);
                float angle = (float) (p * Math.PI * 3.0 + k * Math.PI * 0.5 + time * 0.04);
                float radius = Mth.lerp((float) p, 0.42F, 0.18F);
                float sx = Mth.cos(angle) * radius;
                float sz = Mth.sin(angle) * radius;
                float fade = pulseStrength * MathUtils.edgeFade((float) p);
                if (fade > 0.01F) {
                    EnergyGeometryRenderer.emitBox(
                            matrix,
                            consumer,
                            sx,
                            y,
                            sz,
                            0.075F,
                            0.095F,
                            0.075F,
                            accent[0],
                            accent[1],
                            accent[2],
                            fade * 0.52F);
                    EnergyGeometryRenderer.emitBox(
                            matrix, consumer, sx, y, sz, 0.038F, 0.052F, 0.038F, 0.94F, 0.84F, 1.00F, fade * 0.64F);
                }
            }
        }
    }

    private static void renderHorizontalFocusingBeams(
            PoseStack pose, VertexConsumer consumer, double time, float workReveal, float active, float[] accent) {
        Matrix4f matrix = pose.last().pose();
        float reach = Mth.lerp(workReveal, HORIZONTAL_EMITTER_DIST, CORE_BEAM_STOP);
        float outerHalf = Mth.lerp(active, 0.048F, 0.082F);
        float innerHalf = Mth.lerp(active, 0.022F, 0.036F);
        float outerA = workReveal * 0.24F;
        float innerA = workReveal * 0.50F;
        float pulseStrength = MathUtils.smoothstep((workReveal - 0.65F) / 0.35F);

        for (int i = 0; i < 2; i++) {
            int axis = i == 0 ? 0 : 2;
            for (int sign = -1; sign <= 1; sign += 2) {
                float start = sign * HORIZONTAL_EMITTER_DIST;
                float end = sign * reach;
                float mid = (start + end) * 0.5F;
                float halfLen = Math.abs(start - end) * 0.5F;

                EnergyGeometryRenderer.emitAxisBox(
                        matrix, consumer, axis, mid, halfLen, outerHalf, 0.44F, 0.56F, 0.98F, outerA);
                EnergyGeometryRenderer.emitAxisBox(
                        matrix, consumer, axis, mid, halfLen, innerHalf, 0.82F, 0.88F, 1.00F, innerA);

                if (pulseStrength > 0.01F) {
                    double p = ((time * 0.065) + i * 0.5) % 1.0;
                    float dist = Mth.lerp((float) (p * p), HORIZONTAL_EMITTER_DIST - 0.06F, CORE_BEAM_STOP + 0.06F);
                    float a = pulseStrength * MathUtils.edgeFade((float) p) * 0.60F;
                    if (a > 0.01F) {
                        EnergyGeometryRenderer.emitAxisBox(
                                matrix, consumer, axis, sign * dist, 0.11F, 0.065F, accent[0], accent[1], accent[2], a);
                    }
                }
            }
        }
    }

    private static void renderResonanceHalos(
            PoseStack pose, VertexConsumer consumer, double spin, float workReveal, float active) {
        Matrix4f matrix = pose.last().pose();
        float pulse = 0.5F + 0.5F * (float) Math.sin(spin * 0.10);
        float bar = 0.022F + active * 0.014F;
        float half = COIL_HALO_HALF - active * 0.06F * pulse;
        float alpha = workReveal * 0.44F;

        EnergyGeometryRenderer.emitSquareRing(matrix, consumer, -COIL_RING_Y, half, bar, 0.26F, 0.80F, 1.00F, alpha);
        EnergyGeometryRenderer.emitSquareRing(matrix, consumer, COIL_RING_Y, half, bar, 0.74F, 0.36F, 0.96F, alpha);
    }

    private static void renderCoreCagesAndOrbits(
            PoseStack pose,
            VertexConsumer consumer,
            double spin,
            float presence,
            float workReveal,
            float active,
            float[] accent) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(spin * 0.12);
        float crystalScale = presence * (0.475F + active * 0.06F + (pulse - 0.5F) * (0.024F + active * 0.048F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotation(MathUtils.wrapAngle(spin * 0.026)));
        pose.mulPose(Axis.XP.rotation((float) (Math.sin(spin * 0.03) * 0.14)));
        Matrix4f crystalMatrix = pose.last().pose();
        float edgeA = presence * Mth.lerp(active, 0.22F, 0.62F);
        EnergyGeometryRenderer.emitOctahedronEdges(
                crystalMatrix,
                consumer,
                OCTAHEDRON_VERTS,
                crystalScale,
                0.012F + active * 0.008F,
                edgeA,
                (edgeIndex, rgb) -> {
                    boolean lower = edgeIndex >= 4 && edgeIndex < 8;
                    if (lower) {
                        rgb[0] = Mth.lerp(active, 0.34F, 0.48F);
                        rgb[1] = Mth.lerp(active, 0.76F, 0.90F);
                        rgb[2] = 0.98F;
                    } else {
                        rgb[0] = Mth.lerp(active, 0.56F, accent[0]);
                        rgb[1] = Mth.lerp(active, 0.40F, accent[1]);
                        rgb[2] = Mth.lerp(active, 0.86F, accent[2]);
                    }
                });
        pose.popPose();

        EnergyGeometryRenderer.emitCoreCages(
                pose, consumer, spin, pulse, presence, workReveal, active, accent, CAGE_SPEC);
    }

    private static float[] tierAccent(int tier) {
        return switch (tier) {
            case 2 -> new float[] {0.86F, 0.54F, 1.00F};
            case 3 -> new float[] {1.00F, 0.86F, 0.56F};
            default -> new float[] {0.72F, 0.60F, 1.00F};
        };
    }
}
