package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.Locale;

final class ViewBox {

    final float x;
    final float y;
    final float width;
    final float height;

    ViewBox(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    static ViewBox parse(String text) {
        float[] values = NumberParser.parseFloatList(text);
        if (values.length < 4 || values[2] <= 0.0F || values[3] <= 0.0F) {
            return null;
        }
        return new ViewBox(values[0], values[1], values[2], values[3]);
    }

    Rectangle2D.Float toRect() {
        return new Rectangle2D.Float(x, y, width, height);
    }

    AffineTransform computeTransform(float dstWidth, float dstHeight, String preserveAspectRatio) {
        AffineTransform transform = new AffineTransform();
        if (width <= 0.0F || height <= 0.0F || dstWidth <= 0.0F || dstHeight <= 0.0F) {
            return transform;
        }
        float scaleX = dstWidth / width;
        float scaleY = dstHeight / height;

        String alignToken = "xmidymid";
        boolean slice = false;
        if (preserveAspectRatio != null && !preserveAspectRatio.isBlank()) {
            String[] parts = preserveAspectRatio.trim().toLowerCase(Locale.ROOT).split("\\s+");
            int idx = 0;
            if (parts.length > 0 && "defer".equals(parts[0])) {
                idx = 1;
            }
            if (idx < parts.length) {
                alignToken = parts[idx];
            }
            if (idx + 1 < parts.length) {
                slice = "slice".equals(parts[idx + 1]);
            }
        }

        if ("none".equals(alignToken)) {
            transform.scale(scaleX, scaleY);
            transform.translate(-x, -y);
            return transform;
        }

        float scale = slice ? Math.max(scaleX, scaleY) : Math.min(scaleX, scaleY);
        float extraX = dstWidth - width * scale;
        float extraY = dstHeight - height * scale;

        float tx = 0.0F;
        if (alignToken.startsWith("xmid")) {
            tx = extraX * 0.5F;
        } else if (alignToken.startsWith("xmax")) {
            tx = extraX;
        }

        float ty = 0.0F;
        if (alignToken.endsWith("ymid")) {
            ty = extraY * 0.5F;
        } else if (alignToken.endsWith("ymax")) {
            ty = extraY;
        }

        transform.translate(tx, ty);
        transform.scale(scale, scale);
        transform.translate(-x, -y);
        return transform;
    }
}
