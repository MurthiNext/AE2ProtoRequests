package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class MatterSingularity extends RenderStateShard {

    static final float CENTER_Y = 6.5F;

    private static final TransparencyStateShard PREMULTIPLIED = new TransparencyStateShard(
            "ae2pr_mass_singularity_premultiplied",
            () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(
                        GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            },
            RenderSystem::disableBlend);

    private static final RenderType HORIZON = RenderType.create(
            "ae2pr_mass_singularity_horizon",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(PREMULTIPLIED)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .createCompositeState(false));

    private static final RenderType GLOW = RenderType.create(
            "ae2pr_mass_singularity_glow",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES,
            RenderType.TRANSIENT_BUFFER_SIZE,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(PREMULTIPLIED)
                    .setCullState(CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private static final float HORIZON_RADIUS = 0.60F;
    private static final int SPHERE_LAT = 12;
    private static final int SPHERE_LON = 24;
    private static final float[] SPHERE_X;
    private static final float[] SPHERE_Y;
    private static final float[] SPHERE_Z;

    private static final int DISK_THETA = 96;
    private static final int DISK_RADIAL = 12;
    private static final float DISK_INNER = 0.68F;
    private static final float DISK_OUTER = 1.40F;
    private static final float[] DISK_COS;
    private static final float[] DISK_SIN;
    private static final float[] DISK_RADIUS;
    private static final float DISK_TILT_X = 0.36F;
    private static final float DISK_TILT_Z = 0.16F;

    private static final int RING_SEGMENTS = 72;
    private static final int RING_BANDS = 10;
    private static final float RING_INNER = 0.60F;
    private static final float RING_OUTER = 1.06F;

    private static final int STREAM_COUNT = 22;
    private static final int STREAM_TRAIL = 4;
    private static final double STREAM_STEP = 0.048;

    static {
        int sphereSize = (SPHERE_LAT + 1) * (SPHERE_LON + 1);
        SPHERE_X = new float[sphereSize];
        SPHERE_Y = new float[sphereSize];
        SPHERE_Z = new float[sphereSize];
        for (int lat = 0; lat <= SPHERE_LAT; lat++) {
            double phi = -Math.PI / 2 + lat * Math.PI / SPHERE_LAT;
            float y = (float) Math.sin(phi);
            float ring = (float) Math.cos(phi);
            for (int lon = 0; lon <= SPHERE_LON; lon++) {
                double theta = lon * 2 * Math.PI / SPHERE_LON;
                int index = lat * (SPHERE_LON + 1) + lon;
                SPHERE_X[index] = ring * (float) Math.cos(theta);
                SPHERE_Y[index] = y;
                SPHERE_Z[index] = ring * (float) Math.sin(theta);
            }
        }

        DISK_COS = new float[DISK_THETA + 1];
        DISK_SIN = new float[DISK_THETA + 1];
        for (int i = 0; i <= DISK_THETA; i++) {
            double theta = i * 2 * Math.PI / DISK_THETA;
            DISK_COS[i] = (float) Math.cos(theta);
            DISK_SIN[i] = (float) Math.sin(theta);
        }
        DISK_RADIUS = new float[DISK_RADIAL + 1];
        for (int i = 0; i <= DISK_RADIAL; i++) {
            DISK_RADIUS[i] = Mth.lerp((float) i / DISK_RADIAL, DISK_INNER, DISK_OUTER);
        }
    }

    private final float[][][] diskColors = new float[DISK_RADIAL + 1][DISK_THETA + 1][4];

    MatterSingularity() {
        super("ae2pr_mass_singularity", () -> {}, () -> {});
    }

    void render(PoseStack pose, MultiBufferSource buffers, Vec3 eye, double time, float presence) {
        if (presence <= 0) {
            return;
        }
        Vec3 view = eye.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : eye.normalize();
        float scale = 0.35F + 0.65F * presence;
        pose.pushPose();
        pose.translate(0, CENTER_Y, 0);
        pose.scale(scale, scale, scale);

        renderHorizon(pose, buffers.getBuffer(HORIZON), view, presence);
        VertexConsumer glow = buffers.getBuffer(GLOW);

        float yaw = (float) (time * 0.006);
        Quaternionf diskRotation = new Quaternionf(Axis.YP.rotation(yaw))
                .mul(Axis.XP.rotation(DISK_TILT_X))
                .mul(Axis.ZP.rotation(DISK_TILT_Z));
        Vector3f localEye = diskRotation.transformInverse(
                new Vector3f((float) view.x, (float) view.y, (float) view.z));
        updateDiskColors(time, presence);

        renderDisk(pose, glow, diskRotation, localEye);
        renderStreams(pose, glow, view, time, presence);
        renderGlowShell(pose, glow, view, time, presence);
        renderPhotonRing(pose, glow, view, time, presence);

        pose.popPose();
    }

    private void updateDiskColors(double time, float presence) {
        float pulse = 0.90F + 0.10F * (float) Math.sin(time * 0.11);
        for (int rj = 0; rj <= DISK_RADIAL; rj++) {
            float radius = DISK_RADIUS[rj];
            float x = (radius - DISK_INNER) / (DISK_OUTER - DISK_INNER);
            float innerFade = smoothstep(0, 0.09F, x);
            float outerFade = 1 - smoothstep(0.42F, 1, x);
            float logRadius = (float) Math.log(radius / DISK_INNER);
            for (int i = 0; i <= DISK_THETA; i++) {
                float theta = i * (float) (2 * Math.PI / DISK_THETA);
                float arm1 = 0.5F + 0.5F * (float) Math.sin(3 * theta + 7.0F * logRadius - time * 0.16);
                float arm2 = 0.5F + 0.5F * (float) Math.sin(5 * theta - 11.0F * logRadius + time * 0.23 + 1.4);
                float arms = 0.42F + 0.40F * arm1 * arm1 + 0.18F * arm2 * arm2;
                float beam = 0.72F + 0.28F * (float) Math.cos(theta - 0.7);
                float brightness = innerFade * outerFade * arms * beam * pulse * presence * 0.96F;
                float t = Mth.clamp(x, 0, 1);
                float paletteRed;
                float paletteGreen;
                if (t < 0.32F) {
                    float k = t / 0.32F;
                    paletteRed = Mth.lerp(k, 1.00F, 0.88F);
                    paletteGreen = Mth.lerp(k, 0.95F, 0.52F);
                } else {
                    float k = (t - 0.32F) / 0.68F;
                    paletteRed = Mth.lerp(k, 0.88F, 0.34F);
                    paletteGreen = Mth.lerp(k, 0.52F, 0.48F);
                }
                float cool = arm2 * arm2 * arm2 * 0.35F * x;
                float[] out = diskColors[rj][i];
                out[0] = Mth.clamp(paletteRed - cool * 0.35F, 0, 1) * brightness;
                out[1] = Mth.clamp(paletteGreen + cool * 0.22F, 0, 1) * brightness;
                out[2] = Mth.clamp(1.00F + cool * 0.05F, 0, 1) * brightness;
                out[3] = Mth.clamp(brightness * 0.78F, 0.004F, 0.92F);
            }
        }
    }

    private void renderDisk(
            PoseStack pose, VertexConsumer vertices, Quaternionf rotation, Vector3f localEye) {
        pose.pushPose();
        pose.mulPose(rotation);
        PoseStack.Pose last = pose.last();
        boolean flip = localEye.y < 0;
        for (int rj = 0; rj < DISK_RADIAL; rj++) {
            float r0 = DISK_RADIUS[rj];
            float r1 = DISK_RADIUS[rj + 1];
            for (int i = 0; i < DISK_THETA; i++) {
                float[] c00 = diskColors[rj][i];
                float[] c01 = diskColors[rj][i + 1];
                float[] c10 = diskColors[rj + 1][i];
                float[] c11 = diskColors[rj + 1][i + 1];
                if (flip) {
                    diskVertex(last, vertices, r0, DISK_COS[i], DISK_SIN[i], c00);
                    diskVertex(last, vertices, r1, DISK_COS[i + 1], DISK_SIN[i + 1], c11);
                    diskVertex(last, vertices, r0, DISK_COS[i + 1], DISK_SIN[i + 1], c01);
                    diskVertex(last, vertices, r0, DISK_COS[i], DISK_SIN[i], c00);
                    diskVertex(last, vertices, r1, DISK_COS[i], DISK_SIN[i], c10);
                    diskVertex(last, vertices, r1, DISK_COS[i + 1], DISK_SIN[i + 1], c11);
                } else {
                    diskVertex(last, vertices, r0, DISK_COS[i], DISK_SIN[i], c00);
                    diskVertex(last, vertices, r0, DISK_COS[i + 1], DISK_SIN[i + 1], c01);
                    diskVertex(last, vertices, r1, DISK_COS[i + 1], DISK_SIN[i + 1], c11);
                    diskVertex(last, vertices, r0, DISK_COS[i], DISK_SIN[i], c00);
                    diskVertex(last, vertices, r1, DISK_COS[i + 1], DISK_SIN[i + 1], c11);
                    diskVertex(last, vertices, r1, DISK_COS[i], DISK_SIN[i], c10);
                }
            }
        }
        pose.popPose();
    }

    private static void diskVertex(
            PoseStack.Pose pose, VertexConsumer vertices, float radius, float cos, float sin, float[] color) {
        emit(pose, vertices, radius * cos, 0, radius * sin, color[0], color[1], color[2], color[3]);
    }

    private static void renderHorizon(PoseStack pose, VertexConsumer vertices, Vec3 view, float presence) {
        PoseStack.Pose last = pose.last();
        for (int lat = 0; lat < SPHERE_LAT; lat++) {
            for (int lon = 0; lon < SPHERE_LON; lon++) {
                int a = lat * (SPHERE_LON + 1) + lon;
                int b = (lat + 1) * (SPHERE_LON + 1) + lon;
                int c = (lat + 1) * (SPHERE_LON + 1) + lon + 1;
                int d = lat * (SPHERE_LON + 1) + lon + 1;
                horizonVertex(last, vertices, a, view, presence);
                horizonVertex(last, vertices, b, view, presence);
                horizonVertex(last, vertices, c, view, presence);
                horizonVertex(last, vertices, a, view, presence);
                horizonVertex(last, vertices, c, view, presence);
                horizonVertex(last, vertices, d, view, presence);
            }
        }
    }

    private static void horizonVertex(
            PoseStack.Pose pose, VertexConsumer vertices, int index, Vec3 view, float presence) {
        float nx = SPHERE_X[index];
        float ny = SPHERE_Y[index];
        float nz = SPHERE_Z[index];
        float dot = nx * (float) view.x + ny * (float) view.y + nz * (float) view.z;
        float rim = (float) Math.pow(1 - Mth.clamp(dot, 0, 1), 4.0F);
        float r = (0.006F + 0.22F * rim) * presence;
        float g = (0.005F + 0.10F * rim) * presence;
        float b = (0.018F + 0.38F * rim) * presence;
        emit(pose, vertices, nx * HORIZON_RADIUS, ny * HORIZON_RADIUS, nz * HORIZON_RADIUS, r, g, b, presence);
    }

    private static void renderGlowShell(
            PoseStack pose, VertexConsumer vertices, Vec3 view, double time, float presence) {
        PoseStack.Pose last = pose.last();
        float radius = HORIZON_RADIUS * 1.07F;
        float pulse = 0.82F + 0.18F * (float) Math.sin(time * 0.17);
        for (int lat = 0; lat < SPHERE_LAT; lat++) {
            for (int lon = 0; lon < SPHERE_LON; lon++) {
                int a = lat * (SPHERE_LON + 1) + lon;
                int b = (lat + 1) * (SPHERE_LON + 1) + lon;
                int c = (lat + 1) * (SPHERE_LON + 1) + lon + 1;
                int d = lat * (SPHERE_LON + 1) + lon + 1;
                glowVertex(last, vertices, a, view, radius, presence, pulse);
                glowVertex(last, vertices, b, view, radius, presence, pulse);
                glowVertex(last, vertices, c, view, radius, presence, pulse);
                glowVertex(last, vertices, a, view, radius, presence, pulse);
                glowVertex(last, vertices, c, view, radius, presence, pulse);
                glowVertex(last, vertices, d, view, radius, presence, pulse);
            }
        }
    }

    private static void glowVertex(
            PoseStack.Pose pose,
            VertexConsumer vertices,
            int index,
            Vec3 view,
            float radius,
            float presence,
            float pulse) {
        float nx = SPHERE_X[index];
        float ny = SPHERE_Y[index];
        float nz = SPHERE_Z[index];
        float dot = nx * (float) view.x + ny * (float) view.y + nz * (float) view.z;
        float rim = (float) Math.pow(1 - Mth.clamp(dot, 0, 1), 3.2F);
        float intensity = rim * presence * pulse * 0.62F;
        float r = 0.72F * intensity;
        float g = 0.36F * intensity;
        float b = 1.00F * intensity;
        emit(pose, vertices, nx * radius, ny * radius, nz * radius, r, g, b, intensity * 0.7F);
    }

    private static void renderPhotonRing(
            PoseStack pose, VertexConsumer vertices, Vec3 view, double time, float presence) {
        Vec3 right = new Vec3(0, 1, 0).cross(view);
        if (right.lengthSqr() < 1.0E-4) {
            right = new Vec3(1, 0, 0).cross(view);
        }
        right = right.normalize();
        Vec3 up = view.cross(right).normalize();
        PoseStack.Pose last = pose.last();
        float pulse = 0.86F + 0.14F * (float) Math.sin(time * 0.09);
        for (int band = 0; band < RING_BANDS; band++) {
            float r0 = Mth.lerp((float) band / RING_BANDS, RING_INNER, RING_OUTER);
            float r1 = Mth.lerp((float) (band + 1) / RING_BANDS, RING_INNER, RING_OUTER);
            for (int segment = 0; segment < RING_SEGMENTS; segment++) {
                double a0 = segment * 2 * Math.PI / RING_SEGMENTS;
                double a1 = (segment + 1) * 2 * Math.PI / RING_SEGMENTS;
                ringVertex(last, vertices, right, up, r0, a0, presence, pulse);
                ringVertex(last, vertices, right, up, r1, a0, presence, pulse);
                ringVertex(last, vertices, right, up, r1, a1, presence, pulse);
                ringVertex(last, vertices, right, up, r0, a0, presence, pulse);
                ringVertex(last, vertices, right, up, r1, a1, presence, pulse);
                ringVertex(last, vertices, right, up, r0, a1, presence, pulse);
            }
        }
    }

    private static void ringVertex(
            PoseStack.Pose pose,
            VertexConsumer vertices,
            Vec3 right,
            Vec3 up,
            float radius,
            double angle,
            float presence,
            float pulse) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float x = (float) (right.x * cos + up.x * sin) * radius;
        float y = (float) (right.y * cos + up.y * sin) * radius;
        float z = (float) (right.z * cos + up.z * sin) * radius;
        float peak = (float) Math.exp(-sq((radius - 0.655F) / 0.032F));
        float halo = 0.30F * (float) Math.exp(-sq((radius - 0.72F) / 0.14F));
        float fade = Mth.clamp((radius - HORIZON_RADIUS) / 0.03F, 0, 1);
        float intensity = (peak + halo) * fade * presence * pulse * 0.95F;
        float t = Mth.clamp((radius - 0.63F) / 0.35F, 0, 1);
        float red = Mth.lerp(t, 1.00F, 0.72F) * intensity;
        float green = Mth.lerp(t, 0.96F, 0.44F) * intensity;
        float blue = Mth.lerp(t, 1.00F, 1.00F) * intensity;
        emit(pose, vertices, x, y, z, red, green, blue, intensity * 0.86F);
    }

    private static void renderStreams(
            PoseStack pose, VertexConsumer vertices, Vec3 view, double time, float presence) {
        double[] xs = new double[STREAM_TRAIL];
        double[] ys = new double[STREAM_TRAIL];
        double[] zs = new double[STREAM_TRAIL];
        for (int i = 0; i < STREAM_COUNT; i++) {
            double period = 70.0 + (i % 7) * 12.0;
            double life = (time / period + i * 0.173) % 1.0;
            if (life <= 0) {
                continue;
            }
            int count = 0;
            for (int k = 0; k < STREAM_TRAIL; k++) {
                double t = life - k * STREAM_STEP;
                if (t <= 0) {
                    break;
                }
                streamPoint(i, t, xs, ys, zs, count);
                count++;
            }
            if (count < 2) {
                continue;
            }
            float envelope = smoothstep(0, 0.12F, (float) life) * (1 - smoothstep(0.86F, 1, (float) life));
            for (int k = 0; k < count - 1; k++) {
                float tail = k == 0 ? 1.0F : k == 1 ? 0.55F : 0.28F;
                float brightness = envelope * tail * presence * 0.82F;
                emitStreamSegment(
                        pose.last(), vertices, view, xs[k], ys[k], zs[k], xs[k + 1], ys[k + 1], zs[k + 1],
                        brightness, (float) life);
            }
        }
    }

    private static void streamPoint(
            int index, double t, double[] xs, double[] ys, double[] zs, int slot) {
        double phase = index * 2.399963229728653;
        double turns = 0.75 + (index % 5) * 0.28;
        double radius = Mth.lerp(Math.pow(t, 0.75), 1.43, 0.615);
        double angle = phase + turns * 2 * Math.PI * Math.pow(t, 1.4);
        double startY = ((index % 5) - 2) * 0.22 + ((index & 1) == 0 ? 0.15 : -0.15);
        double y = startY * (1 - t) * (1 - t) + 0.06 * Math.sin(angle * 2 + phase) * (1 - t);
        xs[slot] = radius * Math.cos(angle);
        ys[slot] = y;
        zs[slot] = radius * Math.sin(angle);
    }

    private static void emitStreamSegment(
            PoseStack.Pose pose,
            VertexConsumer vertices,
            Vec3 view,
            double ax,
            double ay,
            double az,
            double bx,
            double by,
            double bz,
            float brightness,
            float life) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-5) {
            return;
        }
        double sx = dy * view.z - dz * view.y;
        double sy = dz * view.x - dx * view.z;
        double sz = dx * view.y - dy * view.x;
        double sideLength = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sideLength < 1.0E-6) {
            sx = 0.014;
            sy = 0;
            sz = 0;
        } else {
            double width = 0.019 / sideLength;
            sx *= width;
            sy *= width;
            sz *= width;
        }
        float t = 1 - Mth.clamp(life, 0, 1);
        float paletteRed;
        float paletteGreen;
        if (t < 0.32F) {
            float k = t / 0.32F;
            paletteRed = Mth.lerp(k, 1.00F, 0.88F);
            paletteGreen = Mth.lerp(k, 0.95F, 0.52F);
        } else {
            float k = (t - 0.32F) / 0.68F;
            paletteRed = Mth.lerp(k, 0.88F, 0.34F);
            paletteGreen = Mth.lerp(k, 0.52F, 0.48F);
        }
        float r = paletteRed * brightness;
        float g = paletteGreen * brightness;
        float b = brightness;
        float a = Mth.clamp(brightness * 0.72F, 0.004F, 0.85F);
        streamVertex(pose, vertices, ax, ay, az, r, g, b, a);
        streamVertex(pose, vertices, ax + sx, ay + sy, az + sz, r, g, b, a);
        streamVertex(pose, vertices, bx + sx, by + sy, bz + sz, r, g, b, a);
        streamVertex(pose, vertices, ax, ay, az, r, g, b, a);
        streamVertex(pose, vertices, bx + sx, by + sy, bz + sz, r, g, b, a);
        streamVertex(pose, vertices, bx, by, bz, r, g, b, a);
    }

    private static void streamVertex(
            PoseStack.Pose pose,
            VertexConsumer vertices,
            double x,
            double y,
            double z,
            float r,
            float g,
            float b,
            float a) {
        emit(pose, vertices, (float) x, (float) y, (float) z, r, g, b, a);
    }

    private static void emit(
            PoseStack.Pose pose,
            VertexConsumer vertices,
            float x,
            float y,
            float z,
            float r,
            float g,
            float b,
            float a) {
        vertices.vertex(pose.pose(), x, y, z)
                .color(Mth.clamp(r, 0, 1), Mth.clamp(g, 0, 1), Mth.clamp(b, 0, 1), Mth.clamp(a, 0.004F, 1))
                .endVertex();
    }

    private static float smoothstep(float edge0, float edge1, float value) {
        float t = Mth.clamp((value - edge0) / (edge1 - edge0), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float sq(float value) {
        return value * value;
    }
}
