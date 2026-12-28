package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

final class ShapeNode extends SvgNode {

    static final int KIND_STATIC = 0;
    static final int KIND_RECT = 1;
    static final int KIND_CIRCLE = 2;
    static final int KIND_ELLIPSE = 3;
    static final int KIND_LINE = 4;

    private final int kind;
    private final Shape staticShape;
    private final Length[] geomArgs;
    private final boolean canBeFilled;
    private final float specifiedPathLength;
    private double cachedPathLength = -1.0;

    private ShapeNode(
            SvgStyle style,
            AffineTransform transform,
            String filterId,
            float baseOpacity,
            boolean displayNone,
            List<AnimationTrack> animations,
            int kind,
            Shape staticShape,
            Length[] geomArgs,
            boolean canBeFilled,
            float specifiedPathLength) {
        super(style, transform, filterId, baseOpacity, displayNone, animations);
        this.kind = kind;
        this.staticShape = staticShape;
        this.geomArgs = geomArgs;
        this.canBeFilled = canBeFilled;
        this.specifiedPathLength = specifiedPathLength;
    }

    static ShapeNode path(
            SvgStyle style,
            AffineTransform transform,
            String filterId,
            float opacity,
            boolean displayNone,
            List<AnimationTrack> animations,
            String d,
            float pathLength) {
        int initialRule = style.fillRule != null ? style.fillRule : Path2D.WIND_NON_ZERO;
        Path2D.Float parsed = PathParser.parse(d, initialRule);
        return new ShapeNode(
                style,
                transform,
                filterId,
                opacity,
                displayNone,
                animations,
                KIND_STATIC,
                parsed,
                null,
                true,
                pathLength);
    }

    static ShapeNode poly(
            SvgStyle style,
            AffineTransform transform,
            String filterId,
            float opacity,
            boolean displayNone,
            List<AnimationTrack> animations,
            float[] points,
            boolean closed,
            float pathLength) {
        int initialRule = style.fillRule != null ? style.fillRule : Path2D.WIND_NON_ZERO;
        Path2D.Float path = new Path2D.Float(initialRule);
        int count = points.length / 2;
        if (count > 0) {
            path.moveTo(points[0], points[1]);
            for (int i = 1; i < count; i++) {
                path.lineTo(points[i * 2], points[i * 2 + 1]);
            }
            if (closed) {
                path.closePath();
            }
        }
        return new ShapeNode(
                style,
                transform,
                filterId,
                opacity,
                displayNone,
                animations,
                KIND_STATIC,
                path,
                null,
                true,
                pathLength);
    }

    static ShapeNode dynamic(
            SvgStyle style,
            AffineTransform transform,
            String filterId,
            float opacity,
            boolean displayNone,
            List<AnimationTrack> animations,
            int kind,
            Length[] geomArgs,
            boolean canBeFilled,
            float pathLength) {
        return new ShapeNode(
                style,
                transform,
                filterId,
                opacity,
                displayNone,
                animations,
                kind,
                null,
                geomArgs,
                canBeFilled,
                pathLength);
    }

    private Shape resolveShape(RenderState state, int fillRule) {
        if (kind == KIND_STATIC) {
            if (staticShape instanceof Path2D.Float path && path.getWindingRule() != fillRule) {
                Path2D.Float copy = new Path2D.Float(fillRule);
                copy.append(path, false);
                return copy;
            }
            return staticShape;
        }
        float vw = state.viewWidth();
        float vh = state.viewHeight();
        return switch (kind) {
            case KIND_RECT -> buildRect(vw, vh);
            case KIND_CIRCLE -> buildCircle(vw, vh);
            case KIND_ELLIPSE -> buildEllipse(vw, vh);
            case KIND_LINE ->
                new Line2D.Float(
                        geomArgs[0].resolve(vw, vh, Length.Axis.WIDTH),
                        geomArgs[1].resolve(vw, vh, Length.Axis.HEIGHT),
                        geomArgs[2].resolve(vw, vh, Length.Axis.WIDTH),
                        geomArgs[3].resolve(vw, vh, Length.Axis.HEIGHT));
            default -> new Rectangle2D.Float();
        };
    }

    private Shape buildRect(float vw, float vh) {
        float w = geomArgs[2].resolve(vw, vh, Length.Axis.WIDTH);
        float h = geomArgs[3].resolve(vw, vh, Length.Axis.HEIGHT);
        if (w <= 0.0F || h <= 0.0F) {
            return new Rectangle2D.Float();
        }
        float x = geomArgs[0].resolve(vw, vh, Length.Axis.WIDTH);
        float y = geomArgs[1].resolve(vw, vh, Length.Axis.HEIGHT);
        float rX = geomArgs[4].isSpecified() ? geomArgs[4].resolve(vw, vh, Length.Axis.WIDTH) : -1.0F;
        float rY = geomArgs[5].isSpecified() ? geomArgs[5].resolve(vw, vh, Length.Axis.HEIGHT) : -1.0F;
        if (rX < 0.0F && rY < 0.0F) {
            return new Rectangle2D.Float(x, y, w, h);
        }
        if (rX < 0.0F) {
            rX = rY;
        } else if (rY < 0.0F) {
            rY = rX;
        }
        rX = Math.min(rX, w * 0.5F);
        rY = Math.min(rY, h * 0.5F);
        if (rX <= 0.0F || rY <= 0.0F) {
            return new Rectangle2D.Float(x, y, w, h);
        }
        return new RoundRectangle2D.Float(x, y, w, h, rX * 2.0F, rY * 2.0F);
    }

    private Shape buildCircle(float vw, float vh) {
        float r = geomArgs[2].resolve(vw, vh, Length.Axis.NORMALIZED);
        if (r <= 0.0F) {
            return new Ellipse2D.Float();
        }
        float x = geomArgs[0].resolve(vw, vh, Length.Axis.WIDTH) - r;
        float y = geomArgs[1].resolve(vw, vh, Length.Axis.HEIGHT) - r;
        return new Ellipse2D.Float(x, y, r * 2.0F, r * 2.0F);
    }

    private Shape buildEllipse(float vw, float vh) {
        float rx = geomArgs[2].resolve(vw, vh, Length.Axis.WIDTH);
        float ry = geomArgs[3].resolve(vw, vh, Length.Axis.HEIGHT);
        if (rx <= 0.0F || ry <= 0.0F) {
            return new Ellipse2D.Float();
        }
        float x = geomArgs[0].resolve(vw, vh, Length.Axis.WIDTH) - rx;
        float y = geomArgs[1].resolve(vw, vh, Length.Axis.HEIGHT) - ry;
        return new Ellipse2D.Float(x, y, rx * 2.0F, ry * 2.0F);
    }

    private float computePathLengthFactor(Shape shape) {
        if (!(specifiedPathLength > 0.0F)) {
            return 1.0F;
        }
        double actual;
        if (kind == KIND_STATIC) {
            if (cachedPathLength < 0.0) {
                cachedPathLength = PathLengthCalculator.pathLength(staticShape);
            }
            actual = cachedPathLength;
        } else {
            actual = PathLengthCalculator.pathLength(shape);
        }
        return (float) (actual / specifiedPathLength);
    }

    @Override
    void renderUnfiltered(Graphics2D graphics, RenderState state, SvgStyle.Resolved inheritedStyle, float opacity) {
        SvgStyle.Resolved resolved = style.resolve(inheritedStyle, animations, state.timestampMillis());
        if (!resolved.visible) {
            return;
        }
        boolean hasFill = canBeFilled && !resolved.fill.isNone() && resolved.fillOpacity > 0.0F;
        boolean hasStroke = !resolved.stroke.isNone() && resolved.strokeOpacity > 0.0F;
        if (!hasFill && !hasStroke) {
            return;
        }
        if (opacity < 1.0F && hasFill && hasStroke) {
            renderIsolatedOpacity(graphics, state, inheritedStyle, opacity);
            return;
        }

        Shape shape = resolveShape(state, resolved.fillRule);
        Rectangle2D bounds = shape.getBounds2D();

        Paint savedPaint = graphics.getPaint();
        Stroke savedStroke = graphics.getStroke();
        Composite savedComposite = graphics.getComposite();
        try {
            if (hasFill) {
                Paint fillPaint = resolved.fill.resolve(state, resolved.color, bounds);
                if (fillPaint != null) {
                    graphics.setPaint(fillPaint);
                    graphics.setComposite(applyAlpha(savedComposite, resolved.fillOpacity * opacity));
                    graphics.fill(shape);
                }
            }
            if (hasStroke) {
                float factor = computePathLengthFactor(shape);
                Stroke stroke = resolved.createStroke(state, factor);
                if (stroke != null) {
                    Paint strokePaint = resolved.stroke.resolve(state, resolved.color, bounds);
                    if (strokePaint != null) {
                        graphics.setStroke(stroke);
                        graphics.setPaint(strokePaint);
                        graphics.setComposite(applyAlpha(savedComposite, resolved.strokeOpacity * opacity));
                        graphics.draw(shape);
                    }
                }
            }
        } finally {
            graphics.setPaint(savedPaint);
            graphics.setStroke(savedStroke);
            graphics.setComposite(savedComposite);
        }
    }

    @Override
    Rectangle2D objectBounds(RenderState state, SvgStyle.Resolved inheritedStyle) {
        if (displayNone) {
            return null;
        }
        SvgStyle.Resolved resolved = style.resolve(inheritedStyle, animations, state.timestampMillis());
        return resolveShape(state, resolved.fillRule).getBounds2D();
    }

    @Override
    Rectangle2D paintBounds(RenderState state, SvgStyle.Resolved inheritedStyle) {
        Rectangle2D bounds = objectBounds(state, inheritedStyle);
        if (bounds == null) {
            return null;
        }
        SvgStyle.Resolved resolved = style.resolve(inheritedStyle, animations, state.timestampMillis());
        if (!resolved.stroke.isNone()) {
            float strokeWidth =
                    resolved.strokeWidth.resolve(state.viewWidth(), state.viewHeight(), Length.Axis.NORMALIZED);
            if (strokeWidth > 0.0F) {
                double pad = strokeWidth * Math.max(1.0, resolved.miterLimit * 0.5);
                return new Rectangle2D.Double(
                        bounds.getX() - pad,
                        bounds.getY() - pad,
                        bounds.getWidth() + pad * 2.0,
                        bounds.getHeight() + pad * 2.0);
            }
        }
        return bounds;
    }
}
