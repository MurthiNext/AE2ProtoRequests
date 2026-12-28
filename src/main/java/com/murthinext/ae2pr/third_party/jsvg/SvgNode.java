package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

abstract class SvgNode {

    final SvgStyle style;
    final AffineTransform transform;
    final String filterId;
    final float baseOpacity;
    final boolean displayNone;
    final List<AnimationTrack> animations;

    SvgNode(
            SvgStyle style,
            AffineTransform transform,
            String filterId,
            float baseOpacity,
            boolean displayNone,
            List<AnimationTrack> animations) {
        this.style = style;
        this.transform = transform;
        this.filterId = filterId;
        this.baseOpacity = baseOpacity;
        this.displayNone = displayNone;
        this.animations = animations;
    }

    final void render(Graphics2D graphics, RenderState state, SvgStyle.Resolved inheritedStyle) {
        if (displayNone) {
            return;
        }
        float opacity = resolveOpacity(state.timestampMillis());
        if (opacity <= 0.0F) {
            return;
        }
        AffineTransform savedTransform = null;
        if (transform != null) {
            savedTransform = graphics.getTransform();
            graphics.transform(transform);
        }
        try {
            GaussianBlurFilter filter = filterId != null ? state.findFilter(filterId) : null;
            if (filter != null && filter.isEffective()) {
                filter.renderFiltered(graphics, state, this, inheritedStyle, opacity);
            } else {
                renderUnfiltered(graphics, state, inheritedStyle, opacity);
            }
        } finally {
            if (savedTransform != null) {
                graphics.setTransform(savedTransform);
            }
        }
    }

    abstract void renderUnfiltered(
            Graphics2D graphics, RenderState state, SvgStyle.Resolved inheritedStyle, float opacity);

    abstract Rectangle2D objectBounds(RenderState state, SvgStyle.Resolved inheritedStyle);

    abstract Rectangle2D paintBounds(RenderState state, SvgStyle.Resolved inheritedStyle);

    final float resolveOpacity(long timestampMillis) {
        float opacity = baseOpacity;
        for (AnimationTrack track : animations) {
            if ("opacity".equals(track.attributeName())) {
                opacity = SvgStyle.clamp01(track.evaluateFloat(timestampMillis, opacity));
            }
        }
        return opacity;
    }

    final void renderIsolatedOpacity(
            Graphics2D target, RenderState state, SvgStyle.Resolved inheritedStyle, float opacity) {
        Rectangle2D bounds = paintBounds(state, inheritedStyle);
        if (bounds == null || bounds.isEmpty()) {
            return;
        }
        Rectangle2D clipBounds = target.getClipBounds();
        if (clipBounds != null) {
            bounds = bounds.createIntersection(clipBounds);
        }
        if (bounds.isEmpty()) {
            return;
        }
        AffineTransform currentTransform = target.getTransform();
        Rectangle2D deviceBounds = GaussianBlurFilter.transformBounds(currentTransform, bounds);
        int devX = (int) Math.floor(deviceBounds.getMinX());
        int devY = (int) Math.floor(deviceBounds.getMinY());
        int devW = (int) Math.ceil(deviceBounds.getMaxX()) - devX;
        int devH = (int) Math.ceil(deviceBounds.getMaxY()) - devY;
        if (devW <= 0 || devH <= 0) {
            return;
        }
        BufferedImage buffer = new BufferedImage(devW, devH, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D offscreen = buffer.createGraphics();
        try {
            offscreen.setRenderingHints(target.getRenderingHints());
            AffineTransform offTransform = AffineTransform.getTranslateInstance(-devX, -devY);
            offTransform.concatenate(currentTransform);
            offscreen.setTransform(offTransform);
            renderUnfiltered(offscreen, state, inheritedStyle, 1.0F);
        } finally {
            offscreen.dispose();
        }
        AffineTransform savedTransform = target.getTransform();
        Composite savedComposite = target.getComposite();
        try {
            target.setTransform(new AffineTransform());
            target.setComposite(GaussianBlurFilter.deriveOpacity(savedComposite, opacity));
            target.drawImage(buffer, devX, devY, null);
        } finally {
            target.setTransform(savedTransform);
            target.setComposite(savedComposite);
        }
    }

    static Composite applyAlpha(Composite base, float alpha) {
        if (alpha >= 1.0F) {
            return base;
        }
        if (base instanceof AlphaComposite ac) {
            return ac.derive(SvgStyle.clamp01(ac.getAlpha() * alpha));
        }
        return AlphaComposite.getInstance(AlphaComposite.SRC_OVER, SvgStyle.clamp01(alpha));
    }
}
