package com.murthinext.ae2pr.integration.jei.render;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

public final class JeiArrows {

    public static final int DEFAULT_COLOR = 0xFF8B8B8B;
    public static final int DEFAULT_HEAD_LENGTH = 6;
    private static final int SHAFT_HALF = 1;

    private JeiArrows() {}

    public record Point(int x, int y) {}

    public static void drawStraight(GuiGraphics graphics, int fromX, int fromY, int toX, int toY) {
        drawPolyline(graphics, List.of(new Point(fromX, fromY), new Point(toX, toY)), DEFAULT_COLOR, DEFAULT_HEAD_LENGTH);
    }

    public static void drawPolyline(GuiGraphics graphics, List<Point> points) {
        drawPolyline(graphics, points, DEFAULT_COLOR, DEFAULT_HEAD_LENGTH);
    }

    public static void drawPolyline(GuiGraphics graphics, List<Point> points, int color, int headLength) {
        if (points.size() < 2) {
            return;
        }
        int lastIndex = points.size() - 1;
        for (int i = 0; i < lastIndex - 1; i++) {
            drawSegment(graphics, points.get(i), points.get(i + 1), color);
        }
        drawFinalSegment(graphics, points.get(lastIndex - 1), points.get(lastIndex), color, headLength);
    }

    private static void drawSegment(GuiGraphics graphics, Point from, Point to, int color) {
        if (from.y() == to.y()) {
            int minX = Math.min(from.x(), to.x());
            int maxX = Math.max(from.x(), to.x());
            graphics.fill(minX - SHAFT_HALF, from.y() - SHAFT_HALF, maxX + SHAFT_HALF + 1, from.y() + SHAFT_HALF + 1, color);
            return;
        }
        if (from.x() == to.x()) {
            int minY = Math.min(from.y(), to.y());
            int maxY = Math.max(from.y(), to.y());
            graphics.fill(from.x() - SHAFT_HALF, minY - SHAFT_HALF, from.x() + SHAFT_HALF + 1, maxY + SHAFT_HALF + 1, color);
            return;
        }
        throw new IllegalArgumentException("JEI arrow segments must be horizontal or vertical");
    }

    private static void drawFinalSegment(GuiGraphics graphics, Point from, Point to, int color, int headLength) {
        int dx = to.x() - from.x();
        int dy = to.y() - from.y();
        if (dx == 0 && dy == 0) {
            return;
        }
        if (dy == 0) {
            int head = Math.min(headLength, Math.abs(dx));
            if (dx > 0) {
                int shaftEnd = to.x() - head + 1;
                if (shaftEnd > from.x() - SHAFT_HALF) {
                    graphics.fill(from.x() - SHAFT_HALF, to.y() - SHAFT_HALF, shaftEnd, to.y() + SHAFT_HALF + 1, color);
                }
                for (int i = 0; i < head; i++) {
                    graphics.fill(to.x() - i, to.y() - i, to.x() - i + 1, to.y() + i + 1, color);
                }
            } else {
                int shaftStart = to.x() + head;
                if (from.x() + SHAFT_HALF + 1 > shaftStart) {
                    graphics.fill(shaftStart, to.y() - SHAFT_HALF, from.x() + SHAFT_HALF + 1, to.y() + SHAFT_HALF + 1, color);
                }
                for (int i = 0; i < head; i++) {
                    graphics.fill(to.x() + i, to.y() - i, to.x() + i + 1, to.y() + i + 1, color);
                }
            }
            return;
        }
        if (dx == 0) {
            int head = Math.min(headLength, Math.abs(dy));
            if (dy > 0) {
                int shaftEnd = to.y() - head + 1;
                if (shaftEnd > from.y() - SHAFT_HALF) {
                    graphics.fill(to.x() - SHAFT_HALF, from.y() - SHAFT_HALF, to.x() + SHAFT_HALF + 1, shaftEnd, color);
                }
                for (int i = 0; i < head; i++) {
                    graphics.fill(to.x() - i, to.y() - i, to.x() + i + 1, to.y() - i + 1, color);
                }
            } else {
                int shaftStart = to.y() + head;
                if (from.y() + SHAFT_HALF + 1 > shaftStart) {
                    graphics.fill(to.x() - SHAFT_HALF, shaftStart, to.x() + SHAFT_HALF + 1, from.y() + SHAFT_HALF + 1, color);
                }
                for (int i = 0; i < head; i++) {
                    graphics.fill(to.x() - i, to.y() + i, to.x() + i + 1, to.y() + i + 1, color);
                }
            }
            return;
        }
        throw new IllegalArgumentException("JEI arrow segments must be horizontal or vertical");
    }
}
