package com.murthinext.ae2pr.api.util;

import net.minecraft.ChatFormatting;
import org.jetbrains.annotations.Nullable;

public final class ColorUtils {

    private ColorUtils() {}

    public static int red(int color) {
        return (color >>> 16) & 0xFF;
    }

    public static int green(int color) {
        return (color >>> 8) & 0xFF;
    }

    public static int blue(int color) {
        return color & 0xFF;
    }

    public static int alpha(int color) {
        return (color >>> 24) & 0xFF;
    }

    public static int rgb(int r, int g, int b) {
        return (clampChannel(r) << 16) | (clampChannel(g) << 8) | clampChannel(b);
    }

    public static int argb(int a, int r, int g, int b) {
        return (clampChannel(a) << 24) | rgb(r, g, b);
    }

    public static int stripAlpha(int color) {
        return color & 0x00FFFFFF;
    }

    public static int withAlpha(int color, int alpha) {
        return (clampChannel(alpha) << 24) | stripAlpha(color);
    }

    public static int withAlpha(int color, float alpha) {
        return withAlpha(color, Math.round(MathUtils.clamp(alpha, 0.0F, 1.0F) * 255.0F));
    }

    public static int withAlpha(int color, double alpha) {
        return withAlpha(color, (float) alpha);
    }

    public static int scaleAlpha(int argb, float factor) {
        return withAlpha(argb, Math.round(alpha(argb) * MathUtils.clamp(factor, 0.0F, 1.0F)));
    }

    public static int fillColorAlpha(@Nullable ChatFormatting formatting, int fallbackRgb) {
        Integer rgb = formatting != null ? formatting.getColor() : null;
        return 0xFF000000 | ((rgb != null ? rgb : fallbackRgb) & 0x00FFFFFF);
    }

    public static int interpolateChannel(int from, int to, float delta) {
        return Math.round(from + (to - from) * delta);
    }

    public static int scaleChannel(int channel, float factor) {
        return Math.round(channel * factor);
    }

    public static int blend(int from, int to, float delta) {
        float clamped = MathUtils.clamp(delta, 0.0F, 1.0F);
        return (interpolateChannel(red(from), red(to), clamped) << 16)
                | (interpolateChannel(green(from), green(to), clamped) << 8)
                | interpolateChannel(blue(from), blue(to), clamped);
    }

    public static int blendOpaque(int from, int to, float delta) {
        return 0xFF000000 | blend(from, to, delta);
    }

    public static int mix(int[] colors, float fraction) {
        float scaled = MathUtils.clamp(fraction, 0.0F, 1.0F) * (colors.length - 1);
        int index = (int) scaled;
        int from = colors[index];
        int to = colors[Math.min(index + 1, colors.length - 1)];
        return blend(from, to, scaled - index);
    }

    public static int lighten(int color, float amount) {
        float t = MathUtils.clamp(amount, 0.0F, 1.0F);
        int r = (int) (red(color) + (0xFF - red(color)) * t);
        int g = (int) (green(color) + (0xFF - green(color)) * t);
        int b = (int) (blue(color) + (0xFF - blue(color)) * t);
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static int darken(int color, float amount) {
        float k = 1.0F - MathUtils.clamp(amount, 0.0F, 1.0F);
        int r = (int) (red(color) * k);
        int g = (int) (green(color) * k);
        int b = (int) (blue(color) * k);
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static float srgbToLinear(float c) {
        return c <= 0.04045F ? c / 12.92F : (float) Math.pow((c + 0.055F) / 1.055F, 2.4D);
    }

    public static float linearToSrgb(float c) {
        float clamped = MathUtils.clamp(c, 0.0F, 1.0F);
        return clamped <= 0.0031308F ? clamped * 12.92F : (float) (1.055D * Math.pow(clamped, 1.0D / 2.4D) - 0.055D);
    }

    public static double linearToSrgb(double c) {
        double clamped = MathUtils.clamp(c, 0.0D, 1.0D);
        return clamped <= 0.0031308D ? clamped * 12.92D : 1.055D * Math.pow(clamped, 1.0D / 2.4D) - 0.055D;
    }

    public static int linearToSrgbChannel(double linear) {
        return (int) Math.round(MathUtils.clamp(linearToSrgb(linear), 0.0D, 1.0D) * 255.0D);
    }

    private static int clampChannel(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
