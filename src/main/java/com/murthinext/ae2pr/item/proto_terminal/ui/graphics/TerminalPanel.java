package com.murthinext.ae2pr.item.proto_terminal.ui.graphics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.murthinext.ae2pr.api.client.render.GuiPixelUtils;
import com.murthinext.ae2pr.api.util.ColorUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class TerminalPanel {

    public static final int PANEL = 0xFF070E1D;
    public static final int DETAIL_BACKGROUND = 0xFF02040C;
    public static final int BORDER = 0xFF6190B9;
    public static final int ACCENT = 0xFF9AC8E8;
    public static final int TEXT = 0xFFD2E6FA;
    // 未解锁剧情块的暗淡配色
    public static final int LOCKED_PANEL = 0xFF05080F;
    public static final int LOCKED_BORDER = 0xFF35506B;
    public static final int LOCKED_ACCENT = 0xFF5B7791;
    public static final int LOCKED_TEXT = 0xFF7C90A6;
    public static final float EDGE_SLOPE = 38.0F / 324;

    private static int batchDepth;

    private TerminalPanel() {}

    public static void batch(GuiGraphics graphics, Runnable action) {
        if (batchDepth > 0) {
            action.run();
            return;
        }
        batchDepth++;
        try {
            graphics.drawManaged(action);
        } finally {
            batchDepth--;
        }
    }

    public static void flushIfImmediate(GuiGraphics graphics) {
        if (batchDepth == 0) {
            graphics.flush();
        }
    }

    public static float slant(float height) {
        return height * EDGE_SLOPE;
    }

    public static void panel(
            GuiGraphics graphics, float x, float y, int width, int height, float slant, int fill, int border) {
        panel(graphics, x, y, (float) width, (float) height, slant, fill, border);
    }

    public static void panel(
            GuiGraphics graphics, float x, float y, float width, float height, float slant, int fill, int border) {
        if (width <= slant || height <= 0 || (fill | border) >>> 24 == 0) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        float snappedWidth = GuiPixelUtils.snapLength(width, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(height, deviceScale);
        if (snappedWidth <= slant) {
            return;
        }
        if (ShapeRenderer.isReady()) {
            ShapeRenderer.panel(graphics, snappedX, snappedY, snappedWidth, snappedHeight, slant, fill, border);
        } else {
            quad(
                    graphics,
                    snappedX + slant,
                    snappedY,
                    snappedX,
                    snappedY + snappedHeight,
                    snappedX + snappedWidth - slant,
                    snappedY + snappedHeight,
                    snappedX + snappedWidth,
                    snappedY,
                    fill,
                    fill);
            outlineFallback(graphics, snappedX, snappedY, snappedWidth, snappedHeight, slant, border);
        }
        flushIfImmediate(graphics);
    }

    // 绘制上下水平齐平、左右严格平行于面板斜率的填充斜条
    public static void slantStrip(
            GuiGraphics graphics, float x, float y, float stripWidth, float height, float slant, int fill) {
        if (stripWidth <= 0 || height <= 0 || fill >>> 24 == 0) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        float snappedWidth = GuiPixelUtils.snapLength(stripWidth, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(height, deviceScale);
        if (ShapeRenderer.isReady()) {
            ShapeRenderer.slantStrip(graphics, snappedX, snappedY, snappedWidth, snappedHeight, slant, fill);
        } else {
            quad(
                    graphics,
                    snappedX + slant,
                    snappedY,
                    snappedX,
                    snappedY + snappedHeight,
                    snappedX + snappedWidth,
                    snappedY + snappedHeight,
                    snappedX + snappedWidth + slant,
                    snappedY,
                    fill,
                    fill);
        }
        flushIfImmediate(graphics);
    }

    public record ConnectionPath(float[] xs, float[] ys) {}

    public static ConnectionPath connectionPath(
            float x1, float y1, float x2, float y2, float nodeSlant, int nodeHeight, boolean vertical) {
        float middle = vertical ? (y1 + y2) / 2.0F : (x1 + x2) / 2.0F;
        float diagonal = vertical ? -(x2 - x1) * nodeHeight / nodeSlant : -(y2 - y1) * nodeSlant / nodeHeight;
        float[] xs = vertical
                ? new float[] {x1, x1, x2, x2}
                : new float[] {x1, middle - diagonal / 2, middle + diagonal / 2, x2};
        float[] ys = vertical
                ? new float[] {y1, middle - diagonal / 2, middle + diagonal / 2, y2}
                : new float[] {y1, y1, y2, y2};
        return new ConnectionPath(xs, ys);
    }

    // 沿水平段与斜段逐步绘制剧情连线；vertical 指示是否走上下竖直段
    public static void connection(
            GuiGraphics graphics,
            float x1,
            float y1,
            float x2,
            float y2,
            float nodeSlant,
            int nodeHeight,
            boolean vertical,
            float progress,
            int color,
            float width) {
        if (progress <= 0) {
            return;
        }
        ConnectionPath path = connectionPath(x1, y1, x2, y2, nodeSlant, nodeHeight, vertical);
        float[] xs = path.xs();
        float[] ys = path.ys();
        float[] lengths = new float[3];
        float total = 0;
        for (int i = 0; i < 3; i++) {
            lengths[i] = (float) Math.hypot(xs[i + 1] - xs[i], ys[i + 1] - ys[i]);
            total += lengths[i];
        }
        float remaining = total * Mth.clamp(progress, 0, 1);
        for (int i = 0; i < 3 && remaining > 0; i++) {
            if (lengths[i] == 0) {
                continue;
            }
            float fraction = Math.min(1, remaining / lengths[i]);
            line(
                    graphics,
                    xs[i],
                    ys[i],
                    xs[i] + (xs[i + 1] - xs[i]) * fraction,
                    ys[i] + (ys[i + 1] - ys[i]) * fraction,
                    color,
                    width);
            remaining -= lengths[i];
        }
    }

    public static void line(GuiGraphics graphics, float x1, float y1, float x2, float y2, int color) {
        line(graphics, x1, y1, x2, y2, color, 1);
    }

    public static void line(GuiGraphics graphics, float x1, float y1, float x2, float y2, int color, float width) {
        if (color >>> 24 == 0 || width <= 0) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float snappedX1 = GuiPixelUtils.snapX(pose, x1);
        float snappedY1 = GuiPixelUtils.snapY(pose, y1);
        float snappedX2 = GuiPixelUtils.snapX(pose, x2);
        float snappedY2 = GuiPixelUtils.snapY(pose, y2);
        float snappedWidth = GuiPixelUtils.snapLength(width, deviceScale);
        if (ShapeRenderer.isReady()) {
            ShapeRenderer.line(graphics, snappedX1, snappedY1, snappedX2, snappedY2, color, snappedWidth);
        } else {
            pixelLine(graphics, snappedX1, snappedY1, snappedX2, snappedY2, color, snappedWidth);
        }
        flushIfImmediate(graphics);
    }

    public static void pixelLine(GuiGraphics graphics, float x1, float y1, float x2, float y2, int color, float width) {
        float length = (float) Math.hypot(x2 - x1, y2 - y1);
        if (length <= 0 || color >>> 24 == 0) {
            return;
        }
        float nx = -(y2 - y1) / length * width / 2;
        float ny = (x2 - x1) / length * width / 2;
        quad(graphics, x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, color, color);
    }

    public static void outline(GuiGraphics graphics, float x, float y, int width, int height, float slant, int color) {
        if (width <= slant || height <= 0 || color >>> 24 == 0) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        float snappedWidth = GuiPixelUtils.snapLength(width, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(height, deviceScale);
        if (snappedWidth <= slant) {
            return;
        }
        if (ShapeRenderer.isReady()) {
            ShapeRenderer.panel(graphics, snappedX, snappedY, snappedWidth, snappedHeight, slant, 0, color);
        } else {
            outlineFallback(graphics, snappedX, snappedY, snappedWidth, snappedHeight, slant, color);
        }
        flushIfImmediate(graphics);
    }

    private static void outlineFallback(
            GuiGraphics graphics, float x, float y, float width, float height, float slant, int color) {
        if (color >>> 24 == 0 || width <= slant || height <= 0) {
            return;
        }
        float slope = slant / Math.max(1.0F, height);
        quad(graphics, x + slant, y, x + slant - slope, y + 1, x + width - slope, y + 1, x + width, y, color, color);
        quad(
                graphics,
                x + slope,
                y + height - 1,
                x,
                y + height,
                x + width - slant,
                y + height,
                x + width - slant + slope,
                y + height - 1,
                color,
                color);
        quad(graphics, x + slant, y, x, y + height, x + 1, y + height, x + slant + 1, y, color, color);
        quad(
                graphics,
                x + width - 1,
                y,
                x + width - slant - 1,
                y + height,
                x + width - slant,
                y + height,
                x + width,
                y,
                color,
                color);
    }

    public static void text(GuiGraphics graphics, Font font, String content, float x, float y, int color) {
        Matrix4f pose = graphics.pose().last().pose();
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(snappedX, snappedY, 0.0F);
            graphics.drawString(font, content, 0, 0, color, false);
        } finally {
            graphics.pose().popPose();
        }
    }

    public static void text(GuiGraphics graphics, Font font, Component content, float x, float y, int color) {
        Matrix4f pose = graphics.pose().last().pose();
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(snappedX, snappedY, 0.0F);
            graphics.drawString(font, content, 0, 0, color, false);
        } finally {
            graphics.pose().popPose();
        }
    }

    public static void text(
            GuiGraphics graphics, Font font, FormattedCharSequence content, float x, float y, int color) {
        Matrix4f pose = graphics.pose().last().pose();
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(snappedX, snappedY, 0.0F);
            graphics.drawString(font, content, 0, 0, color, false);
        } finally {
            graphics.pose().popPose();
        }
    }

    public static void fill(GuiGraphics graphics, float x1, float y1, float x2, float y2, int color) {
        if (color >>> 24 == 0) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float left = GuiPixelUtils.snapX(pose, Math.min(x1, x2));
        float top = GuiPixelUtils.snapY(pose, Math.min(y1, y2));
        float right = GuiPixelUtils.snapX(pose, Math.max(x1, x2));
        float bottom = GuiPixelUtils.snapY(pose, Math.max(y1, y2));
        if (right <= left || bottom <= top) {
            return;
        }
        quad(graphics, left, top, left, bottom, right, bottom, right, top, color, color);
        flushIfImmediate(graphics);
    }

    public static void sweep(
            GuiGraphics graphics,
            float x,
            float y,
            float span,
            int height,
            float slant,
            float progress,
            float halfWidth,
            float peakAlpha,
            int color) {
        if (peakAlpha < 2.0F / 255.0F || span <= 2.0F || height <= 2) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float deviceScale = GuiPixelUtils.deviceScale(pose);
        float snappedX = GuiPixelUtils.snapX(pose, x);
        float snappedY = GuiPixelUtils.snapY(pose, y);
        float snappedWidth = GuiPixelUtils.snapLength(span + slant, deviceScale);
        float snappedHeight = GuiPixelUtils.snapLength(height, deviceScale);
        float snappedSpan = Math.max(1.0F, snappedWidth - slant);
        float borderInset = GuiPixelUtils.snapBorderPixels(deviceScale) / deviceScale;
        float center = Mth.lerp(progress, -halfWidth, snappedSpan + halfWidth);
        float slope = slant / Math.max(1.0F, snappedHeight);
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        sweepBand(
                vertices,
                pose,
                snappedX,
                snappedY,
                slant,
                slope,
                snappedSpan,
                snappedHeight,
                borderInset,
                center - halfWidth,
                center,
                0.0F,
                peakAlpha,
                color);
        sweepBand(
                vertices,
                pose,
                snappedX,
                snappedY,
                slant,
                slope,
                snappedSpan,
                snappedHeight,
                borderInset,
                center,
                center + halfWidth,
                peakAlpha,
                0.0F,
                color);
        flushIfImmediate(graphics);
    }

    private static void sweepBand(
            VertexConsumer vertices,
            Matrix4f matrix,
            float x,
            float y,
            float slant,
            float slope,
            float span,
            float height,
            float borderInset,
            float startU,
            float endU,
            float startAlpha,
            float endAlpha,
            int color) {
        if (endU <= 0.0F || startU >= span || endU <= startU) {
            return;
        }
        float clampedStart = Math.max(0.0F, startU);
        float clampedEnd = Math.min(span, endU);
        float total = endU - startU;
        int leftColor = ColorUtils.withAlpha(color, Mth.lerp((clampedStart - startU) / total, startAlpha, endAlpha));
        int rightColor = ColorUtils.withAlpha(color, Mth.lerp((clampedEnd - startU) / total, startAlpha, endAlpha));
        float insetY = Math.min(borderInset, height * 0.25F);
        float topLeftX = x + slant + clampedStart - slope * insetY;
        float topRightX = x + slant + clampedEnd - slope * insetY;
        float bottomLeftX = x + slant + clampedStart - slope * (height - insetY);
        float bottomRightX = x + slant + clampedEnd - slope * (height - insetY);
        vertex(vertices, matrix, topLeftX, y + insetY, leftColor);
        vertex(vertices, matrix, bottomLeftX, y + height - insetY, leftColor);
        vertex(vertices, matrix, bottomRightX, y + height - insetY, rightColor);
        vertex(vertices, matrix, topRightX, y + insetY, rightColor);
    }

    private static void quad(
            GuiGraphics graphics,
            float x1,
            float y1,
            float x2,
            float y2,
            float x3,
            float y3,
            float x4,
            float y4,
            int topColor,
            int bottomColor) {
        Matrix4f matrix = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        vertex(vertices, matrix, x1, y1, topColor);
        vertex(vertices, matrix, x2, y2, bottomColor);
        vertex(vertices, matrix, x3, y3, bottomColor);
        vertex(vertices, matrix, x4, y4, topColor);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, float x, float y, int color) {
        vertices.vertex(matrix, x, y, 0)
                .color(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), ColorUtils.alpha(color))
                .endVertex();
    }

    public static boolean contains(double pointX, double pointY, float x, float y, int width, int height, float slant) {
        if (height <= 0 || pointY < y || pointY >= y + height) {
            return false;
        }
        double offset = slant * (1 - (pointY - y) / height);
        return pointX >= x + offset && pointX < x + offset + width - slant;
    }
}
