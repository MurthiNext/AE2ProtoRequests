package com.murthinext.ae2pr.machine.crystal_workstation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.Ids;
import com.murthinext.ae2pr.api.util.ColorUtils;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.client.render.BillboardVfx;
import com.murthinext.ae2pr.client.render.CameraBasis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

record Infusion(Direction outward, float sourceReach, float beat) {

    private static final RenderType BEAM = RenderType.beaconBeam(Ids.of("textures/vfx/infusion_beam.png"), true);
    private static final RenderType FLARE =
            RenderType.beaconBeam(Ids.of("textures/particle/workstation_mote.png"), true);
    private static final int SECTIONS = 16;
    private static final float FLIGHT_CYCLES = 0.55F;
    private static final float FADE_DISTANCE = 0.80F;
    private static final float ABSORPTION_DEPTH = 0.16F;

    static void render(
            PoseStack.Pose pose,
            MultiBufferSource buffers,
            CameraBasis camera,
            Infusion left,
            Infusion right,
            float contact,
            float activity) {
        VertexConsumer beams = buffers.getBuffer(BEAM);
        left.beam(pose, beams, camera.eye(), contact, activity);
        right.beam(pose, beams, camera.eye(), contact, activity);
        VertexConsumer flares = buffers.getBuffer(FLARE);
        left.flares(pose, flares, camera.right(), camera.up(), contact, activity);
        right.flares(pose, flares, camera.right(), camera.up(), contact, activity);
    }

    private void beam(PoseStack.Pose pose, VertexConsumer vertices, Vec3 eye, float contact, float activity) {
        Vec3 axis = Vec3.atLowerCornerOf(outward.getNormal());
        Vec3 width = BillboardVfx.ribbonSide(eye, Vec3.ZERO, axis.scale(-1.0));
        float endProgress = 1 + ABSORPTION_DEPTH / (sourceReach - contact);
        Section previous = section(axis, width, contact, 0, activity);
        for (int i = 1; i <= SECTIONS; i++) {
            Section next = section(axis, width, contact, endProgress * i / SECTIONS, activity);
            BillboardVfx.emitTexturedSegment(
                    pose,
                    vertices,
                    previous.center,
                    previous.span,
                    previous.v,
                    previous.color,
                    next.center,
                    next.span,
                    next.v,
                    next.color);
            previous = next;
        }
    }

    private Section section(Vec3 axis, Vec3 width, float contact, float progress, float activity) {
        float packet = pulse(progress);
        float lip = Math.max(0, 1 - progress);
        float radius = (0.19F + 0.22F * lip * lip * lip + 0.085F * packet) * (0.35F + 0.65F * activity);
        float reach = Mth.lerp(progress, sourceReach, contact);
        float alpha = (0.72F + 0.28F * packet) * activity * transmission(reach - contact);
        return new Section(
                axis.scale(reach),
                width.scale(radius),
                FLIGHT_CYCLES * progress - beat,
                ColorUtils.withAlpha(0xF4FFFF, alpha));
    }

    private static float transmission(float distanceToFace) {
        return MathUtils.smoothstep((distanceToFace + ABSORPTION_DEPTH) / (FADE_DISTANCE + ABSORPTION_DEPTH));
    }

    private void flares(
            PoseStack.Pose pose, VertexConsumer vertices, Vec3 across, Vec3 up, float contact, float activity) {
        Vec3 axis = Vec3.atLowerCornerOf(outward.getNormal());
        float launch = pulse(0);
        float arrival = pulse(1);
        float launchRadius = (0.19F + 0.07F * launch) * activity;
        BillboardVfx.emitSprite(
                pose,
                vertices,
                axis.scale(sourceReach),
                across.scale(launchRadius),
                up.scale(launchRadius * 0.83),
                ColorUtils.withAlpha(0x8EE8F4, (0.38F + 0.36F * launch) * activity));
        float arrivalRadius = (0.22F + 0.08F * arrival) * activity;
        BillboardVfx.emitSprite(
                pose,
                vertices,
                axis.scale(contact),
                across.scale(arrivalRadius),
                up.scale(arrivalRadius * 0.83),
                ColorUtils.withAlpha(0xC5E8F4, transmission(0) * (0.35F + 0.55F * arrival) * activity));
    }

    private float pulse(float progress) {
        float light = 0.5F + 0.5F * Mth.cos(Mth.TWO_PI * (beat - progress * FLIGHT_CYCLES));
        return light * light * light * light;
    }

    private record Section(Vec3 center, Vec3 span, float v, int color) {}
}
