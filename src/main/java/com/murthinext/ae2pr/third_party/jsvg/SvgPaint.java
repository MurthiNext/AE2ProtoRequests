package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Color;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;

final class SvgPaint {

    private static final int KIND_NONE = 0;
    private static final int KIND_CURRENT_COLOR = 1;
    private static final int KIND_SOLID = 2;
    private static final int KIND_REF = 3;

    static final SvgPaint NONE = new SvgPaint(KIND_NONE, null, null);
    static final SvgPaint CURRENT_COLOR = new SvgPaint(KIND_CURRENT_COLOR, null, null);
    static final SvgPaint BLACK = solid(Color.BLACK);

    private final int kind;
    private final Color color;
    private final String refId;

    private SvgPaint(int kind, Color color, String refId) {
        this.kind = kind;
        this.color = color;
        this.refId = refId;
    }

    static SvgPaint solid(Color color) {
        return new SvgPaint(KIND_SOLID, color, null);
    }

    static SvgPaint ref(String id) {
        return new SvgPaint(KIND_REF, null, id);
    }

    static SvgPaint parse(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty() || "inherit".equalsIgnoreCase(trimmed)) {
            return null;
        }
        if ("none".equalsIgnoreCase(trimmed)) {
            return NONE;
        }
        if ("currentcolor".equalsIgnoreCase(trimmed)) {
            return CURRENT_COLOR;
        }
        String refId = NumberParser.parseUrlRef(trimmed);
        if (refId != null) {
            return ref(refId);
        }
        Color color = ColorParser.parseColor(trimmed, null);
        return color != null ? solid(color) : null;
    }

    boolean isNone() {
        return kind == KIND_NONE;
    }

    Color asColor(Color currentColor) {
        if (kind == KIND_SOLID) {
            return color;
        }
        if (kind == KIND_CURRENT_COLOR) {
            return currentColor;
        }
        return null;
    }

    Paint resolve(RenderState state, Color currentColor, Rectangle2D objectBounds) {
        return switch (kind) {
            case KIND_CURRENT_COLOR -> currentColor;
            case KIND_SOLID -> color;
            case KIND_REF -> {
                GradientServer gradient = state.findGradient(refId);
                yield gradient != null ? gradient.createPaint(state, objectBounds) : null;
            }
            default -> null;
        };
    }
}
