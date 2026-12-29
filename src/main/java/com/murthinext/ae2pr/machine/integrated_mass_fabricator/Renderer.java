package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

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

    private static final float EMITTER_SURFACE = 2.50F;
    private static final float BEAM_END = 0.44F;

    private static final EnergyGeometryRenderer.GyroCageSpec CAGE_SPEC = new EnergyGeometryRenderer.GyroCageSpec(
            0.58F, 0.020F, 0.018, 0.62, 0.012, 0.34F, 0.54F, 0.72F, 0.86F, 0.98F, 0.18F, 0.48F, 0.79F, 0.022F, -0.013,
            0.48, -0.010, 0.32F, 0.52F, 0.76F, 0.32F, 0.44F, 0.92F, 0.16F, 0.44F);

    private static final EnergyGeometryRenderer.CoreRenderer CORE_RENDERER = new EnergyGeometryRenderer.CoreRenderer() {
        @Override
        public void renderSolid(
                PoseStack pose, VertexConsumer consumer, double spin, float presence, float active, float[] accent) {
            renderSolidCrystal(pose, consumer, spin, presence, active, accent);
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
        pose.mulPose(Axis.YP.rotation(MathUtils.wrapAngle(spin * 0.028)));
        pose.mulPose(Axis.XP.rotation((float) (0.35 + Math.sin(spin * 0.025) * 0.12)));
        pose.mulPose(Axis.ZP.rotation(MathUtils.wrapAngle(spin * 0.014)));
        Matrix4f matrix = pose.last().pose();

        float apexR = Mth.lerp(active, Mth.lerp(0.30F, 0.34F, accent[0]), Mth.lerp(0.75F, 0.44F, accent[0]));
        float apexG = Mth.lerp(active, Mth.lerp(0.30F, 0.20F, accent[1]), Mth.lerp(0.75F, 0.26F, accent[1]));
        float apexB = Mth.lerp(active, Mth.lerp(0.30F, 0.56F, accent[2]), Mth.lerp(0.75F, 0.72F, accent[2]));
        float eqR = Mth.lerp(active, 0.11F, 0.24F);
        float eqG = Mth.lerp(active, 0.07F, 0.14F);
        float eqB = Mth.lerp(active, 0.22F, 0.44F);

        EnergyGeometryRenderer.emitOctahedron(
                matrix, consumer, EnergyGeometryRenderer.UNIT_OCTAHEDRON, scale, (faceIndex, idx, rgb) -> {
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
        pose.mulPose(Axis.YP.rotation(MathUtils.wrapAngle(spin * 0.028)));
        pose.mulPose(Axis.XP.rotation((float) (0.35 + Math.sin(spin * 0.025) * 0.12)));
        pose.mulPose(Axis.ZP.rotation(MathUtils.wrapAngle(spin * 0.014)));
        Matrix4f crystalMatrix = pose.last().pose();
        float edgeR = Mth.lerp(active, 0.46F, accent[0]);
        float edgeG = Mth.lerp(active, 0.68F, accent[1]);
        float edgeB = Mth.lerp(active, 0.94F, accent[2]);
        float edgeA = presence * Mth.lerp(active, 0.22F, 0.62F);
        EnergyGeometryRenderer.emitOctahedronEdges(
                crystalMatrix,
                consumer,
                EnergyGeometryRenderer.UNIT_OCTAHEDRON,
                crystalScale,
                0.012F + active * 0.008F,
                edgeA,
                (edgeIndex, rgb) -> {
                    rgb[0] = edgeR;
                    rgb[1] = edgeG;
                    rgb[2] = edgeB;
                });
        pose.popPose();

        EnergyGeometryRenderer.emitCoreCages(
                pose, consumer, spin, pulse, presence, workReveal, active, accent, CAGE_SPEC);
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
        float pulseStrength = MathUtils.smoothstep((workReveal - 0.65F) / 0.35F);

        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                float start = sign * EMITTER_SURFACE;
                float end = sign * reach;
                float mid = (start + end) * 0.5F;
                float halfLen = Math.abs(start - end) * 0.5F;

                EnergyGeometryRenderer.emitAxisBox(
                        matrix, consumer, axis, mid, halfLen, outerHalf, outerR, outerG, outerB, outerA);
                EnergyGeometryRenderer.emitAxisBox(
                        matrix, consumer, axis, mid, halfLen, innerHalf, innerR, innerG, innerB, innerA);
                EnergyGeometryRenderer.emitAxisBox(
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
                        float fade = pulseStrength * MathUtils.edgeFade((float) phase);
                        if (fade > 0.01F) {
                            EnergyGeometryRenderer.emitAxisBox(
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
                            EnergyGeometryRenderer.emitAxisBox(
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

    private static float[] tierAccent(int tier) {
        return switch (tier) {
            case 2 -> new float[] {0.82F, 0.54F, 1.00F};
            case 3 -> new float[] {1.00F, 0.86F, 0.56F};
            default -> new float[] {0.56F, 0.84F, 1.00F};
        };
    }
}
