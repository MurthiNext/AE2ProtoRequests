package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

public final class SvgDocument {

    private final GroupNode root;
    private final float width;
    private final float height;
    private final ViewBox viewBox;
    private final String preserveAspectRatio;
    private final Map<String, GradientServer> gradients;
    private final Map<String, GaussianBlurFilter> filters;
    private final boolean animated;
    private final long animationEndMillis;

    SvgDocument(
            GroupNode root,
            float width,
            float height,
            ViewBox viewBox,
            String preserveAspectRatio,
            Map<String, GradientServer> gradients,
            Map<String, GaussianBlurFilter> filters,
            boolean animated,
            long animationEndMillis) {
        this.root = root;
        this.width = width;
        this.height = height;
        this.viewBox = viewBox;
        this.preserveAspectRatio = preserveAspectRatio;
        this.gradients = gradients;
        this.filters = filters;
        this.animated = animated;
        this.animationEndMillis = animationEndMillis;
    }

    public static SvgDocument load(InputStream stream) throws IOException {
        return SvgParser.parse(stream);
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    public boolean isAnimated() {
        return animated;
    }

    public long animationEndMillis() {
        return animationEndMillis;
    }

    public void render(Graphics2D graphics, float x, float y, float targetWidth, float targetHeight) {
        render(graphics, x, y, targetWidth, targetHeight, -1L);
    }

    public void render(
            Graphics2D graphics, float x, float y, float targetWidth, float targetHeight, long timestampMillis) {
        if (targetWidth <= 0.0F || targetHeight <= 0.0F) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            g.clip(new Rectangle2D.Float(0.0F, 0.0F, targetWidth, targetHeight));
            AffineTransform viewTransform = viewBox.computeTransform(targetWidth, targetHeight, preserveAspectRatio);
            g.transform(viewTransform);
            g.clip(viewBox.toRect());

            RenderState state = new RenderState(viewBox.width, viewBox.height, timestampMillis, gradients, filters);
            root.render(g, state, SvgStyle.Resolved.ROOT_DEFAULT);
        } finally {
            g.dispose();
        }
    }
}
