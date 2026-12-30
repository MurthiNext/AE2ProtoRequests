package com.murthinext.ae2pr.api.util;

public final class MathUtils {

    private MathUtils() {}

    public static long satAdd(long a, long b) {
        long sum = a + b;
        return sum < 0 ? Long.MAX_VALUE : sum;
    }

    public static long satMul(long a, int b) {
        if (a <= 0 || b <= 0) {
            return 0L;
        }
        return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }

    public static float clamp(float value, float min, float max) {
        if (Float.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    public static int saturateInt(long value) {
        return (int) Math.min(value, Integer.MAX_VALUE);
    }

    // 速度倍率封顶 INT MAX，非法值回退为 1.0，单次作业至少 1 tick
    public static int scaledDuration(int baseTicks, double speedMultiplier) {
        if (baseTicks <= 1) {
            return 1;
        }
        double speed = Double.isFinite(speedMultiplier) && speedMultiplier > 0.0D
                ? Math.min(speedMultiplier, Integer.MAX_VALUE)
                : 1.0D;
        return (int) Math.max(1L, Math.min((long) Math.ceil(baseTicks / speed), Integer.MAX_VALUE));
    }

    public static float smoothstep(float t) {
        float c = clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    public static double smoothstep(double t) {
        double c = clamp(t, 0.0D, 1.0D);
        return c * c * (3.0D - 2.0D * c);
    }

    public static float easeInCubic(float t) {
        float c = clamp(t, 0.0F, 1.0F);
        return c * c * c;
    }

    public static float easeOutCubic(float t) {
        float inv = 1.0F - clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv;
    }

    public static float easeInOutCubic(float t) {
        float c = clamp(t, 0.0F, 1.0F);
        if (c < 0.5F) {
            return 4.0F * c * c * c;
        }
        float k = -2.0F * c + 2.0F;
        return 1.0F - (k * k * k) * 0.5F;
    }

    public static float edgeFade(float phase) {
        return smoothstep(clamp(phase / 0.16F, 0.0F, 1.0F))
                * (1.0F - smoothstep(clamp((phase - 0.82F) / 0.18F, 0.0F, 1.0F)));
    }

    public static float wrapAngle(double radians) {
        return (float) (radians % (Math.PI * 2.0));
    }

    public static int mix32(int value) {
        value ^= value >>> 16;
        value *= 0x7FEB352D;
        value ^= value >>> 15;
        value *= 0x846CA68B;
        return value ^ (value >>> 16);
    }

    public static int hash2D(int x, int y, int salt) {
        return mix32(x * 0x1F1F1F1F ^ y * 0x6C8E9CF5 ^ salt);
    }

    public static float hashUnit(int hash, int salt) {
        return (mix32(hash ^ (salt * 0x45D9F3B)) >>> 8) / 16777216.0F;
    }
}
