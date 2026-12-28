package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Stroke;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SvgStyle {

    final SvgPaint fill;
    final Float fillOpacity;
    final Integer fillRule;
    final SvgPaint stroke;
    final Float strokeOpacity;
    final Length strokeWidth;
    final Integer lineCap;
    final Integer lineJoin;
    final Float miterLimit;
    final Length[] dashArray;
    final boolean dashArraySpecified;
    final Length dashOffset;
    final Color color;
    final Boolean visible;

    private SvgStyle(
            SvgPaint fill,
            Float fillOpacity,
            Integer fillRule,
            SvgPaint stroke,
            Float strokeOpacity,
            Length strokeWidth,
            Integer lineCap,
            Integer lineJoin,
            Float miterLimit,
            Length[] dashArray,
            boolean dashArraySpecified,
            Length dashOffset,
            Color color,
            Boolean visible) {
        this.fill = fill;
        this.fillOpacity = fillOpacity;
        this.fillRule = fillRule;
        this.stroke = stroke;
        this.strokeOpacity = strokeOpacity;
        this.strokeWidth = strokeWidth;
        this.lineCap = lineCap;
        this.lineJoin = lineJoin;
        this.miterLimit = miterLimit;
        this.dashArray = dashArray;
        this.dashArraySpecified = dashArraySpecified;
        this.dashOffset = dashOffset;
        this.color = color;
        this.visible = visible;
    }

    static SvgStyle parse(Map<String, String> attrs) {
        SvgPaint fill = SvgPaint.parse(attrs.get("fill"));
        Float fillOpacity = parseOptionalOpacity(attrs.get("fill-opacity"));
        Integer fillRule = parseFillRule(attrs.get("fill-rule"));
        SvgPaint stroke = SvgPaint.parse(attrs.get("stroke"));
        Float strokeOpacity = parseOptionalOpacity(attrs.get("stroke-opacity"));
        Length strokeWidth = parseOptionalLength(attrs.get("stroke-width"));
        Integer lineCap = parseLineCap(attrs.get("stroke-linecap"));
        Integer lineJoin = parseLineJoin(attrs.get("stroke-linejoin"));
        Float miterLimit = parseOptionalPositiveFloat(attrs.get("stroke-miterlimit"));

        String dashAttr = attrs.get("stroke-dasharray");
        boolean dashSpecified = dashAttr != null && !dashAttr.isBlank() && !"inherit".equalsIgnoreCase(dashAttr.trim());
        Length[] dashArray = dashSpecified ? NumberParser.parseLengthList(dashAttr) : null;
        Length dashOffset = parseOptionalLength(attrs.get("stroke-dashoffset"));

        Color color = ColorParser.parseColor(attrs.get("color"), null);
        Boolean visible = parseVisibility(attrs.get("visibility"));

        return new SvgStyle(
                fill,
                fillOpacity,
                fillRule,
                stroke,
                strokeOpacity,
                strokeWidth,
                lineCap,
                lineJoin,
                miterLimit,
                dashArray,
                dashSpecified,
                dashOffset,
                color,
                visible);
    }

    Resolved resolve(Resolved parent, List<AnimationTrack> tracks, long timestampMillis) {
        SvgPaint resolvedFill = fill != null ? fill : parent.fill;
        float resolvedFillOpacity = fillOpacity != null ? fillOpacity : parent.fillOpacity;
        int resolvedFillRule = fillRule != null ? fillRule : parent.fillRule;
        SvgPaint resolvedStroke = stroke != null ? stroke : parent.stroke;
        float resolvedStrokeOpacity = strokeOpacity != null ? strokeOpacity : parent.strokeOpacity;
        Length resolvedStrokeWidth = strokeWidth != null ? strokeWidth : parent.strokeWidth;
        int resolvedLineCap = lineCap != null ? lineCap : parent.lineCap;
        int resolvedLineJoin = lineJoin != null ? lineJoin : parent.lineJoin;
        float resolvedMiterLimit = miterLimit != null ? miterLimit : parent.miterLimit;
        Length[] resolvedDashArray = dashArraySpecified ? dashArray : parent.dashArray;
        Length resolvedDashOffset = dashOffset != null ? dashOffset : parent.dashOffset;
        Color resolvedColor = color != null ? color : parent.color;
        boolean resolvedVisible = visible != null ? visible : parent.visible;

        if (!tracks.isEmpty()) {
            for (AnimationTrack track : tracks) {
                switch (track.attributeName()) {
                    case "fill" -> resolvedFill = track.evaluatePaint(timestampMillis, resolvedFill, resolvedColor);
                    case "fill-opacity" ->
                        resolvedFillOpacity = clamp01(track.evaluateFloat(timestampMillis, resolvedFillOpacity));
                    case "stroke" ->
                        resolvedStroke = track.evaluatePaint(timestampMillis, resolvedStroke, resolvedColor);
                    case "stroke-opacity" ->
                        resolvedStrokeOpacity = clamp01(track.evaluateFloat(timestampMillis, resolvedStrokeOpacity));
                    case "stroke-width" -> {
                        float baseW = resolvedStrokeWidth.isSpecified() ? resolvedStrokeWidth.rawValue() : 1.0F;
                        resolvedStrokeWidth = Length.ofRaw(track.evaluateFloat(timestampMillis, baseW));
                    }
                    case "stroke-dashoffset" -> {
                        float baseOff = resolvedDashOffset.isSpecified() ? resolvedDashOffset.rawValue() : 0.0F;
                        resolvedDashOffset = Length.ofRaw(track.evaluateFloat(timestampMillis, baseOff));
                    }
                    default -> {}
                }
            }
        }

        return new Resolved(
                resolvedFill,
                resolvedFillOpacity,
                resolvedFillRule,
                resolvedStroke,
                resolvedStrokeOpacity,
                resolvedStrokeWidth,
                resolvedLineCap,
                resolvedLineJoin,
                resolvedMiterLimit,
                resolvedDashArray,
                resolvedDashOffset,
                resolvedColor,
                resolvedVisible);
    }

    private static Float parseOptionalOpacity(String text) {
        if (text == null || text.isBlank() || "inherit".equalsIgnoreCase(text.trim())) {
            return null;
        }
        float v = NumberParser.parsePercentageOrFraction(text, Float.NaN);
        return Float.isNaN(v) ? null : clamp01(v);
    }

    private static Length parseOptionalLength(String text) {
        if (text == null || text.isBlank() || "inherit".equalsIgnoreCase(text.trim())) {
            return null;
        }
        Length length = Length.parse(text, Length.UNSPECIFIED);
        return length.isSpecified() ? length : null;
    }

    private static Float parseOptionalPositiveFloat(String text) {
        if (text == null || text.isBlank() || "inherit".equalsIgnoreCase(text.trim())) {
            return null;
        }
        float v = NumberParser.parseFloat(text, Float.NaN);
        return Float.isNaN(v) ? null : Math.max(1.0F, v);
    }

    private static Integer parseFillRule(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim().toLowerCase(Locale.ROOT);
        if ("evenodd".equals(trimmed)) {
            return Path2D.WIND_EVEN_ODD;
        }
        if ("nonzero".equals(trimmed)) {
            return Path2D.WIND_NON_ZERO;
        }
        return null;
    }

    private static Integer parseLineCap(String text) {
        if (text == null) {
            return null;
        }
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "butt" -> BasicStroke.CAP_BUTT;
            case "round" -> BasicStroke.CAP_ROUND;
            case "square" -> BasicStroke.CAP_SQUARE;
            default -> null;
        };
    }

    private static Integer parseLineJoin(String text) {
        if (text == null) {
            return null;
        }
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "miter", "miter-clip", "arcs" -> BasicStroke.JOIN_MITER;
            case "round" -> BasicStroke.JOIN_ROUND;
            case "bevel" -> BasicStroke.JOIN_BEVEL;
            default -> null;
        };
    }

    private static Boolean parseVisibility(String text) {
        if (text == null) {
            return null;
        }
        return switch (text.trim().toLowerCase(Locale.ROOT)) {
            case "visible" -> Boolean.TRUE;
            case "hidden", "collapse" -> Boolean.FALSE;
            default -> null;
        };
    }

    static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    static final class Resolved {

        static final Resolved ROOT_DEFAULT = new Resolved(
                SvgPaint.BLACK,
                1.0F,
                Path2D.WIND_NON_ZERO,
                SvgPaint.NONE,
                1.0F,
                Length.ofRaw(1.0F),
                BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER,
                4.0F,
                new Length[0],
                Length.ZERO,
                Color.BLACK,
                true);

        final SvgPaint fill;
        final float fillOpacity;
        final int fillRule;
        final SvgPaint stroke;
        final float strokeOpacity;
        final Length strokeWidth;
        final int lineCap;
        final int lineJoin;
        final float miterLimit;
        final Length[] dashArray;
        final Length dashOffset;
        final Color color;
        final boolean visible;

        Resolved(
                SvgPaint fill,
                float fillOpacity,
                int fillRule,
                SvgPaint stroke,
                float strokeOpacity,
                Length strokeWidth,
                int lineCap,
                int lineJoin,
                float miterLimit,
                Length[] dashArray,
                Length dashOffset,
                Color color,
                boolean visible) {
            this.fill = fill;
            this.fillOpacity = fillOpacity;
            this.fillRule = fillRule;
            this.stroke = stroke;
            this.strokeOpacity = strokeOpacity;
            this.strokeWidth = strokeWidth;
            this.lineCap = lineCap;
            this.lineJoin = lineJoin;
            this.miterLimit = miterLimit;
            this.dashArray = dashArray;
            this.dashOffset = dashOffset;
            this.color = color;
            this.visible = visible;
        }

        Stroke createStroke(RenderState state, float pathLengthFactor) {
            float width = strokeWidth.resolve(state.viewWidth(), state.viewHeight(), Length.Axis.NORMALIZED);
            if (width <= 0.0F) {
                return null;
            }
            float miter = Math.max(1.0F, miterLimit);
            if (dashArray.length == 0) {
                return new BasicStroke(width, lineCap, lineJoin, miter);
            }
            int dashLen = dashArray.length;
            float[] dashes = new float[dashLen];
            float sum = 0.0F;
            for (int i = 0; i < dashLen; i++) {
                float d = Math.max(
                        0.0F,
                        dashArray[i].resolve(state.viewWidth(), state.viewHeight(), Length.Axis.NORMALIZED)
                                * pathLengthFactor);
                dashes[i] = d;
                sum += d;
            }
            if (sum <= 0.0F) {
                return new BasicStroke(width, lineCap, lineJoin, miter);
            }
            float period = (dashLen & 1) == 1 ? sum * 2.0F : sum;
            float offset = dashOffset.resolve(state.viewWidth(), state.viewHeight(), Length.Axis.NORMALIZED)
                    * pathLengthFactor;
            if (offset < 0.0F) {
                offset = ((offset % period) + period) % period;
            }
            return new BasicStroke(width, lineCap, lineJoin, miter, dashes, offset);
        }
    }
}
