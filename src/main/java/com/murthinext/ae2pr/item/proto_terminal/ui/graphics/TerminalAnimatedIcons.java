package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.client.render.GuiPixelUtils;
import com.murthinext.ae2pr.api.util.ColorUtils;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
final class TerminalAnimatedIcons {

    private static final int SPINNER_COLOR_ACTIVE = 0xFFDDF6FF;
    private static final int SPINNER_COLOR_BASE = 0xFF5CE8FF;
    private static final int DOTS_COLOR = 0xFF5CE8FF;
    private static final long SPINNER_PERIOD_MILLIS = 380L;
    private static final long DOTS_PERIOD_MILLIS = 880L;
    private static final float[] SPINNER_X = {1.5F, 4.5F, 4.5F, 1.5F};
    private static final float[] SPINNER_Y = {1.5F, 1.5F, 4.5F, 4.5F};
    private static final float[] SPINNER_OPACITY = {1.0F, 0.58F, 0.28F, 0.14F, 1.0F};
    private static final float[] DOTS_X = {1.0F, 5.0F, 9.0F};
    private static final float[] DOTS_OPACITY = {
        0.625F, 0.890F, 1.000F, 0.890F, 0.625F, 0.360F, 0.250F, 0.360F, 0.625F,
        0.291F, 0.509F, 0.795F, 0.982F, 0.959F, 0.741F, 0.455F, 0.268F, 0.291F,
        0.322F, 0.255F, 0.404F, 0.683F, 0.928F, 0.995F, 0.846F, 0.567F, 0.322F
    };

    private TerminalAnimatedIcons() {}

    static void renderSpinner(
            GuiGraphics graphics, float x, float y, float width, float height, float opacity, long elapsedMillis) {
        float alpha = clamp01(opacity);
        if (alpha <= 1.0F / 255.0F || width <= 0.0F || height <= 0.0F) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float time = (Math.floorMod(elapsedMillis, SPINNER_PERIOD_MILLIS)) / (float) SPINNER_PERIOD_MILLIS;
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        float unitX = width / 8.0F;
        float unitY = height / 8.0F;
        for (int i = 0; i < SPINNER_X.length; i++) {
            float progress = time - 0.25F * i;
            progress -= (float) Math.floor(progress);
            int color = spinnerColor(progress);
            float tileOpacity = alpha * spinnerOpacity(progress);
            float left = x + SPINNER_X[i] * unitX;
            float top = y + SPINNER_Y[i] * unitY;
            float snappedLeft = GuiPixelUtils.snapX(pose, left);
            float snappedTop = GuiPixelUtils.snapY(pose, top);
            float snappedWidth = GuiPixelUtils.snapLength(2.0F * unitX, deviceScale);
            float snappedHeight = GuiPixelUtils.snapLength(2.0F * unitY, deviceScale);
            quad(
                    vertices,
                    pose,
                    snappedLeft,
                    snappedTop,
                    snappedWidth,
                    snappedHeight,
                    ColorUtils.withAlpha(color, tileOpacity));
        }
        TerminalPanel.flushIfImmediate(graphics);
    }

    static void renderRunningDots(
            GuiGraphics graphics, float x, float y, float width, float height, float opacity, long elapsedMillis) {
        float alpha = clamp01(opacity);
        if (alpha <= 1.0F / 255.0F || width <= 0.0F || height <= 0.0F) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float position = (Math.floorMod(elapsedMillis, DOTS_PERIOD_MILLIS)) / (float) DOTS_PERIOD_MILLIS * 8.0F;
        int keyIndex = Math.min(7, (int) Math.floor(position));
        float fraction = position - keyIndex;
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        float unitX = width / 12.0F;
        float unitY = height / 4.0F;
        for (int i = 0; i < DOTS_X.length; i++) {
            int offset = i * 9;
            float from = DOTS_OPACITY[offset + keyIndex];
            float to = DOTS_OPACITY[offset + keyIndex + 1];
            float tileOpacity = alpha * (from + (to - from) * fraction);
            float left = x + DOTS_X[i] * unitX;
            float top = y + unitY;
            float snappedLeft = GuiPixelUtils.snapX(pose, left);
            float snappedTop = GuiPixelUtils.snapY(pose, top);
            float snappedWidth = GuiPixelUtils.snapLength(2.0F * unitX, deviceScale);
            float snappedHeight = GuiPixelUtils.snapLength(2.0F * unitY, deviceScale);
            quad(
                    vertices,
                    pose,
                    snappedLeft,
                    snappedTop,
                    snappedWidth,
                    snappedHeight,
                    ColorUtils.withAlpha(DOTS_COLOR, tileOpacity));
        }
        TerminalPanel.flushIfImmediate(graphics);
    }

    private static int spinnerColor(float progress) {
        if (progress < 0.25F) {
            return ColorUtils.blendOpaque(SPINNER_COLOR_ACTIVE, SPINNER_COLOR_BASE, progress / 0.25F);
        }
        if (progress > 0.75F) {
            return ColorUtils.blendOpaque(SPINNER_COLOR_BASE, SPINNER_COLOR_ACTIVE, (progress - 0.75F) / 0.25F);
        }
        return SPINNER_COLOR_BASE;
    }

    private static float spinnerOpacity(float progress) {
        float scaled = progress * 4.0F;
        int index = Math.min(3, (int) Math.floor(scaled));
        float fraction = scaled - index;
        return SPINNER_OPACITY[index] + (SPINNER_OPACITY[index + 1] - SPINNER_OPACITY[index]) * fraction;
    }

    private static void quad(
            VertexConsumer vertices, Matrix4f pose, float x, float y, float width, float height, int color) {
        float red = ColorUtils.red(color) / 255.0F;
        float green = ColorUtils.green(color) / 255.0F;
        float blue = ColorUtils.blue(color) / 255.0F;
        float alpha = ColorUtils.alpha(color) / 255.0F;
        vertices.vertex(pose, x, y, 0.0F).color(red, green, blue, alpha).endVertex();
        vertices.vertex(pose, x, y + height, 0.0F)
                .color(red, green, blue, alpha)
                .endVertex();
        vertices.vertex(pose, x + width, y + height, 0.0F)
                .color(red, green, blue, alpha)
                .endVertex();
        vertices.vertex(pose, x + width, y, 0.0F).color(red, green, blue, alpha).endVertex();
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
