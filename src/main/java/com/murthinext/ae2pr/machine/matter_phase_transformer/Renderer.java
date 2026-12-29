package com.murthinext.ae2pr.machine.matter_phase_transformer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.client.render.BillboardVfx;
import com.murthinext.ae2pr.client.render.CameraBasis;
import com.murthinext.ae2pr.client.render.scene.FormedPreviewRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;

final class Renderer implements BlockEntityRenderer<Controller> {

    private static final RenderType FLARE =
            RenderType.beaconBeam(Ids.of("textures/particle/matter_particle.png"), true);
    private static final RenderType BEAM = RenderType.beaconBeam(Ids.of("textures/vfx/matter_beam.png"), true);
    private static final RenderType APERTURE_FACE =
            RenderType.entityTranslucent(Ids.of("textures/vfx/matter_aperture.png"));
    private static final double PACKET_TICKS = 9;
    private static final float APERTURE_INSET = 0.002F;
    private static final double LENS_HALF = 0.45;
    private static final Vec3 EMITTER = new Vec3(0, Structure.EMITTER_Y - 0.008, 0);
    private static final Vec3[] POLES = new Vec3[3];

    static {
        for (int i = 0; i < POLES.length; i++) {
            double angle = i * 2 * Math.PI / POLES.length;
            POLES[i] = EMITTER.add(0.64 * LENS_HALF * Math.cos(angle), 0, 0.64 * LENS_HALF * Math.sin(angle));
        }
    }

    Renderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            Controller controller,
            float partialTick,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        Level level = controller.getLevel();
        if (!controller.isFormed() || level == null) {
            return;
        }
        BlockPos core = controller.getCorePos();
        BlockState coreState = level.getBlockState(core);
        if (!EnergyCoreBlock.isHidden(coreState)) {
            return;
        }
        BlockPos origin = controller.getBlockPos();
        Animation animation = controller.animation();
        float power = animation.power(partialTick);
        float heat = animation.heat(partialTick);
        double pourTime = animation.pourTime(partialTick);
        double time = (double) level.getGameTime() + partialTick + (core.hashCode() & 255);
        CameraBasis camera = CameraBasis.fromMainCamera(Vec3.atBottomCenterOf(core));
        renderChamber(pose, buffers, core.subtract(origin), camera, time, power, heat, controller.melt(), pourTime);
    }

    static FormedPreviewRenderer previewRenderer() {
        return new FormedPreviewRenderer() {
            @Override
            public void render(Context context, PoseStack pose, MultiBufferSource buffers) {
                BlockPos core = Structure.corePos(context.origin(), context.facing(), false);
                renderChamber(
                        pose,
                        buffers,
                        core.subtract(context.origin()),
                        CameraBasis.fromPreview(context),
                        context.time(),
                        0.0F,
                        0.0F,
                        FluidStack.EMPTY,
                        0.0);
            }

            @Override
            public boolean hidesEnergyCores() {
                return true;
            }
        };
    }

    private static void renderChamber(
            PoseStack pose,
            MultiBufferSource buffers,
            BlockPos offset,
            CameraBasis camera,
            double time,
            float power,
            float heat,
            FluidStack melt,
            double pourTime) {
        pose.pushPose();
        pose.translate(offset.getX() + 0.5, offset.getY(), offset.getZ() + 0.5);
        PoseStack.Pose last = pose.last();
        PhaseChamberMesh cap = new PhaseChamberMesh(last, buffers.getBuffer(APERTURE_FACE), APERTURE_INSET);
        cap.panel(Structure.EMITTER_Y, 0xFFFFFFFF);
        PhaseMeltRenderer.crystal(pose, buffers, heat);
        Vec3 focus = PhaseMeltRenderer.IMPACT;
        PhaseMeltRenderer.pour(pose, buffers, melt, pourTime, heat);
        float phase = (float) Mth.frac(time / PACKET_TICKS);
        beams(last, buffers.getBuffer(BEAM), camera.eye(), focus, phase, power);
        VertexConsumer flares = buffers.getBuffer(FLARE);
        discharge(last, flares, camera, focus, phase, power);
        if (power > 0) {
            sparks(last, flares, camera.eye(), focus, time, power);
        }
        pose.popPose();
    }

    private static void beams(
            PoseStack.Pose pose, VertexConsumer consumer, Vec3 eye, Vec3 focus, float phase, float power) {
        BillboardVfx.emitTexturedRibbon(
                pose,
                consumer,
                eye,
                EMITTER,
                focus,
                0.07 + 0.12 * power,
                0.04 + 0.065 * power,
                -phase,
                2 - phase,
                ColorUtils.withAlpha(0xFFFFFF, 0.18 + 0.82 * power));
        if (power > 0) {
            for (Vec3 pole : POLES) {
                BillboardVfx.emitTexturedRibbon(
                        pose,
                        consumer,
                        eye,
                        pole,
                        focus,
                        0.080 * power,
                        0.037 * power,
                        -phase,
                        2 - phase,
                        ColorUtils.withAlpha(0xB3C8FF, 0.83 * power));
            }
        }
    }

    private static void discharge(
            PoseStack.Pose pose, VertexConsumer consumer, CameraBasis camera, Vec3 focus, float phase, float power) {
        Vec3 right = camera.right();
        Vec3 up = camera.up();
        Vec3 eye = camera.eye();
        for (Vec3 pole : POLES) {
            BillboardVfx.emitSprite(
                    pose,
                    consumer,
                    pole.add(0, -0.05, 0),
                    right.scale(0.10),
                    up.scale(0.046),
                    ColorUtils.withAlpha(0x8CEBFF, 0.37 + 0.57 * power));
            for (int i = 0; i < 2; i++) {
                double head = (phase + i) * 0.5;
                Vec3 tail = pole.lerp(focus, Math.max(0, head - 0.025 - 0.072 * power));
                BillboardVfx.emitTexturedRibbon(
                        pose,
                        consumer,
                        eye,
                        tail,
                        pole.lerp(focus, head),
                        0.009,
                        0.026 + 0.013 * power,
                        0,
                        1,
                        ColorUtils.withAlpha(0xD9FAFF, 0.32 + 0.68 * power));
            }
        }
        double pulse = Math.pow(0.5 + 0.5 * Math.cos(2 * Math.PI * phase), 4);
        double size = 0.11 + 0.11 * power + 0.045 * pulse * power;
        BillboardVfx.emitSprite(
                pose,
                consumer,
                focus.add(0, 0.009, 0),
                right.scale(size),
                up.scale(size * 0.65),
                ColorUtils.withAlpha(0xFF9C39, power * (0.72 + 0.28 * pulse)));
        BillboardVfx.emitSprite(
                pose,
                consumer,
                focus.add(0, 0.015, 0),
                right.scale(size * 0.72),
                up.scale(size * 0.27),
                ColorUtils.withAlpha(0xFFF6D8, 0.2 + 0.8 * power));
    }

    private static void sparks(
            PoseStack.Pose pose, VertexConsumer consumer, Vec3 eye, Vec3 focus, double time, float power) {
        for (int i = 0; i < 8; i++) {
            double beat = time / PACKET_TICKS - i * 0.037;
            double f = Mth.frac(beat);
            double tail = Math.max(0, f - 0.17);
            double angle = ((long) Math.floor(beat) & 255) * 1.73 + i * 2.39996;
            double reach = 0.21 + 0.045 * (i % 3);
            double x = Math.cos(angle) * reach;
            double z = Math.sin(angle) * reach;
            double rise = 1.18 + 0.23 * (i % 4);
            Vec3 a = focus.add(tail * x, rise * tail * (1 - tail), tail * z);
            Vec3 b = focus.add(f * x, rise * f * (1 - f), f * z);
            BillboardVfx.emitTexturedRibbon(
                    pose,
                    consumer,
                    eye,
                    a,
                    b,
                    0.009,
                    0.023,
                    0,
                    1,
                    ColorUtils.withAlpha(i % 3 == 0 ? 0xFF8839 : 0xFFE6A3, power * (1 - f * f)));
        }
    }
}
