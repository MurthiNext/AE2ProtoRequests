package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Color;
import java.awt.LinearGradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class GradientServer {

    enum Type {
        LINEAR,
        RADIAL
    }

    static final class Stop {
        final float offset;
        final Color color;

        Stop(float offset, Color color) {
            this.offset = offset;
            this.color = color;
        }
    }

    private final Type type;
    private final String templateId;
    private Boolean objectBoundingBox;
    private MultipleGradientPaint.CycleMethod cycleMethod;
    private AffineTransform gradientTransform;
    private List<Stop> rawStops;

    // linear 参数
    private Length x1;
    private Length y1;
    private Length x2;
    private Length y2;

    // radial 参数
    private Length cx;
    private Length cy;
    private Length r;
    private Length fx;
    private Length fy;

    private float[] fractions;
    private Color[] colors;
    private boolean resolved;

    GradientServer(
            Type type,
            String templateId,
            Boolean objectBoundingBox,
            MultipleGradientPaint.CycleMethod cycleMethod,
            AffineTransform gradientTransform,
            List<Stop> rawStops) {
        this.type = type;
        this.templateId = templateId;
        this.objectBoundingBox = objectBoundingBox;
        this.cycleMethod = cycleMethod;
        this.gradientTransform = gradientTransform;
        this.rawStops = rawStops;
    }

    void setLinearCoords(Length x1, Length y1, Length x2, Length y2) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
    }

    void setRadialCoords(Length cx, Length cy, Length r, Length fx, Length fy) {
        this.cx = cx;
        this.cy = cy;
        this.r = r;
        this.fx = fx;
        this.fy = fy;
    }

    void resolveTemplates(Map<String, GradientServer> gradients) {
        resolveTemplates(gradients, 0);
    }

    private void resolveTemplates(Map<String, GradientServer> gradients, int depth) {
        if (resolved) {
            return;
        }
        resolved = true;
        GradientServer template = (templateId != null && depth < 16) ? gradients.get(templateId) : null;
        if (template != null && template != this) {
            template.resolveTemplates(gradients, depth + 1);
            if (objectBoundingBox == null) {
                objectBoundingBox = template.objectBoundingBox;
            }
            if (cycleMethod == null) {
                cycleMethod = template.cycleMethod;
            }
            if (gradientTransform == null) {
                gradientTransform = template.gradientTransform;
            }
            if (rawStops.isEmpty()) {
                rawStops = template.rawStops;
            }
            if (template.type == type) {
                if (type == Type.LINEAR) {
                    if (x1 == null) x1 = template.x1;
                    if (y1 == null) y1 = template.y1;
                    if (x2 == null) x2 = template.x2;
                    if (y2 == null) y2 = template.y2;
                } else {
                    if (cx == null) cx = template.cx;
                    if (cy == null) cy = template.cy;
                    if (r == null) r = template.r;
                    if (fx == null) fx = template.fx;
                    if (fy == null) fy = template.fy;
                }
            }
        }
        if (objectBoundingBox == null) {
            objectBoundingBox = Boolean.TRUE;
        }
        if (cycleMethod == null) {
            cycleMethod = MultipleGradientPaint.CycleMethod.NO_CYCLE;
        }
        if (type == Type.LINEAR) {
            if (x1 == null) x1 = Length.ofPercent(0.0F);
            if (y1 == null) y1 = Length.ofPercent(0.0F);
            if (x2 == null) x2 = Length.ofPercent(100.0F);
            if (y2 == null) y2 = Length.ofPercent(0.0F);
        } else {
            if (cx == null) cx = Length.ofPercent(50.0F);
            if (cy == null) cy = Length.ofPercent(50.0F);
            if (r == null) r = Length.ofPercent(50.0F);
            if (fx == null) fx = cx;
            if (fy == null) fy = cy;
        }
        normalizeStops(rawStops);
    }

    private void normalizeStops(List<Stop> input) {
        if (input.isEmpty()) {
            fractions = new float[0];
            colors = new Color[0];
            return;
        }
        List<Stop> sorted = new ArrayList<>(input);
        sorted.sort(Comparator.comparingDouble(stop -> stop.offset));

        List<Float> outOffsets = new ArrayList<>(sorted.size() + 2);
        List<Color> outColors = new ArrayList<>(sorted.size() + 2);
        boolean hasMultipleEffective = false;
        for (Stop stop : sorted) {
            float offset = Math.max(0.0F, Math.min(1.0F, stop.offset));
            Color color = stop.color;
            boolean first = outOffsets.isEmpty();
            boolean effective = first
                    || offset > outOffsets.get(outOffsets.size() - 1)
                    || !color.equals(outColors.get(outColors.size() - 1));
            if (!first && effective) {
                hasMultipleEffective = true;
            }
            if (first && offset != 0.0F) {
                outOffsets.add(0.0F);
                outColors.add(color);
            }
            if (effective) {
                outOffsets.add(offset);
                outColors.add(color);
            }
        }
        if (!outOffsets.isEmpty() && outOffsets.get(outOffsets.size() - 1) != 1.0F) {
            outOffsets.add(1.0F);
            outColors.add(outColors.get(outColors.size() - 1));
        }

        if (!hasMultipleEffective) {
            fractions = new float[] {0.0F};
            colors = new Color[] {outColors.get(0)};
            return;
        }

        float[] fracs = new float[outOffsets.size()];
        for (int i = 0; i < fracs.length; i++) {
            fracs[i] = outOffsets.get(i);
        }
        makeStrictlyIncreasing(fracs);
        fractions = fracs;
        colors = outColors.toArray(new Color[0]);
    }

    // Java2D 要求渐变节点严格递增，重复 offset 需微调 1 ULP
    private static void makeStrictlyIncreasing(float[] fracs) {
        for (int i = 1; i < fracs.length; i++) {
            if (fracs[i] <= fracs[i - 1]) {
                fracs[i] = Math.nextUp(fracs[i - 1]);
            }
        }
        for (int i = fracs.length - 1; i >= 0; i--) {
            if (fracs[i] >= 1.0F) {
                fracs[i] = 1.0F;
            }
        }
        for (int i = fracs.length - 2; i >= 0; i--) {
            if (fracs[i] >= fracs[i + 1]) {
                fracs[i] = Math.nextDown(fracs[i + 1]);
            }
        }
    }

    Paint createPaint(RenderState state, Rectangle2D objectBounds) {
        if (colors.length == 0) {
            return Color.BLACK;
        }
        if (colors.length == 1) {
            return colors[0];
        }
        boolean obb = Boolean.TRUE.equals(objectBoundingBox);
        float measureW = obb ? 1.0F : state.viewWidth();
        float measureH = obb ? 1.0F : state.viewHeight();

        if (obb && (objectBounds == null || objectBounds.getWidth() <= 0.0 || objectBounds.getHeight() <= 0.0)) {
            if (type == Type.LINEAR && objectBounds != null && gradientTransform == null) {
                float px1 = (float)
                        (objectBounds.getX() + x1.resolve(1.0F, 1.0F, Length.Axis.WIDTH) * objectBounds.getWidth());
                float py1 = (float)
                        (objectBounds.getY() + y1.resolve(1.0F, 1.0F, Length.Axis.HEIGHT) * objectBounds.getHeight());
                float px2 = (float)
                        (objectBounds.getX() + x2.resolve(1.0F, 1.0F, Length.Axis.WIDTH) * objectBounds.getWidth());
                float py2 = (float)
                        (objectBounds.getY() + y2.resolve(1.0F, 1.0F, Length.Axis.HEIGHT) * objectBounds.getHeight());
                if (px1 == px2 && py1 == py2) {
                    return colors[0];
                }
                return new LinearGradientPaint(
                        new Point2D.Float(px1, py1),
                        new Point2D.Float(px2, py2),
                        fractions,
                        colors,
                        cycleMethod,
                        MultipleGradientPaint.ColorSpaceType.SRGB,
                        new AffineTransform());
            }
            return colors[colors.length - 1];
        }

        AffineTransform viewTransform = new AffineTransform();
        if (obb && objectBounds != null) {
            viewTransform.translate(objectBounds.getX(), objectBounds.getY());
            viewTransform.scale(objectBounds.getWidth(), objectBounds.getHeight());
        }
        if (gradientTransform != null) {
            viewTransform.concatenate(gradientTransform);
        }

        if (type == Type.LINEAR) {
            Point2D.Float p1 = new Point2D.Float(
                    x1.resolve(measureW, measureH, Length.Axis.WIDTH),
                    y1.resolve(measureW, measureH, Length.Axis.HEIGHT));
            Point2D.Float p2 = new Point2D.Float(
                    x2.resolve(measureW, measureH, Length.Axis.WIDTH),
                    y2.resolve(measureW, measureH, Length.Axis.HEIGHT));
            if (p1.equals(p2)) {
                return colors[0];
            }
            return new LinearGradientPaint(
                    p1, p2, fractions, colors, cycleMethod, MultipleGradientPaint.ColorSpaceType.SRGB, viewTransform);
        }

        float radius = r.resolve(measureW, measureH, Length.Axis.NORMALIZED);
        if (radius <= 0.0F) {
            return colors[colors.length - 1];
        }
        Point2D.Float center = new Point2D.Float(
                cx.resolve(measureW, measureH, Length.Axis.WIDTH), cy.resolve(measureW, measureH, Length.Axis.HEIGHT));
        Point2D.Float focus = new Point2D.Float(
                fx.resolve(measureW, measureH, Length.Axis.WIDTH), fy.resolve(measureW, measureH, Length.Axis.HEIGHT));
        return new RadialGradientPaint(
                center,
                radius,
                focus,
                fractions,
                colors,
                cycleMethod,
                MultipleGradientPaint.ColorSpaceType.SRGB,
                viewTransform);
    }
}
