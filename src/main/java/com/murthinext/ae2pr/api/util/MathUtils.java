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
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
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

    public static int hash2D(int x, int y, int salt) {
        int h = x * 0x1F1F1F1F ^ y * 0x6C8E9CF5 ^ salt;
        h ^= h >>> 16;
        h *= 0x7FEB352D;
        h ^= h >>> 15;
        h *= 0x846CA68B;
        h ^= h >>> 16;
        return h;
    }
}
