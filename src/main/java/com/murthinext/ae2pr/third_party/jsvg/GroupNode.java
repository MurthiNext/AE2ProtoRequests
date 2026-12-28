package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.List;

final class GroupNode extends SvgNode {

    private final List<SvgNode> children;

    GroupNode(
            SvgStyle style,
            AffineTransform transform,
            String filterId,
            float baseOpacity,
            boolean displayNone,
            List<AnimationTrack> animations,
            List<SvgNode> children) {
        super(style, transform, filterId, baseOpacity, displayNone, animations);
        this.children = children;
    }

    @Override
    void renderUnfiltered(Graphics2D graphics, RenderState state, SvgStyle.Resolved inheritedStyle, float opacity) {
        if (children.isEmpty()) {
            return;
        }
        if (opacity < 1.0F) {
            renderIsolatedOpacity(graphics, state, inheritedStyle, opacity);
            return;
        }
        SvgStyle.Resolved currentStyle = style.resolve(inheritedStyle, animations, state.timestampMillis());
        for (SvgNode child : children) {
            child.render(graphics, state, currentStyle);
        }
    }

    @Override
    Rectangle2D objectBounds(RenderState state, SvgStyle.Resolved inheritedStyle) {
        return unionChildBounds(state, inheritedStyle, false);
    }

    @Override
    Rectangle2D paintBounds(RenderState state, SvgStyle.Resolved inheritedStyle) {
        return unionChildBounds(state, inheritedStyle, true);
    }

    private Rectangle2D unionChildBounds(RenderState state, SvgStyle.Resolved inheritedStyle, boolean includeStroke) {
        if (displayNone || children.isEmpty()) {
            return null;
        }
        SvgStyle.Resolved currentStyle = style.resolve(inheritedStyle, animations, state.timestampMillis());
        Rectangle2D union = null;
        for (SvgNode child : children) {
            if (child.displayNone) {
                continue;
            }
            Rectangle2D childBounds =
                    includeStroke ? child.paintBounds(state, currentStyle) : child.objectBounds(state, currentStyle);
            if (childBounds == null || childBounds.isEmpty()) {
                continue;
            }
            if (child.transform != null) {
                childBounds = GaussianBlurFilter.transformBounds(child.transform, childBounds);
            }
            if (union == null) {
                union = childBounds.getBounds2D();
            } else {
                Rectangle2D.union(union, childBounds, union);
            }
        }
        return union;
    }
}
