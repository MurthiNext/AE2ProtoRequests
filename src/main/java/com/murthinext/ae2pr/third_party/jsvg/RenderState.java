package com.murthinext.ae2pr.third_party.jsvg;

import java.util.Map;

final class RenderState {

    private final float viewWidth;
    private final float viewHeight;
    private final long timestampMillis;
    private final Map<String, GradientServer> gradients;
    private final Map<String, GaussianBlurFilter> filters;

    RenderState(
            float viewWidth,
            float viewHeight,
            long timestampMillis,
            Map<String, GradientServer> gradients,
            Map<String, GaussianBlurFilter> filters) {
        this.viewWidth = viewWidth;
        this.viewHeight = viewHeight;
        this.timestampMillis = timestampMillis;
        this.gradients = gradients;
        this.filters = filters;
    }

    float viewWidth() {
        return viewWidth;
    }

    float viewHeight() {
        return viewHeight;
    }

    long timestampMillis() {
        return timestampMillis;
    }

    GradientServer findGradient(String id) {
        return gradients.get(id);
    }

    GaussianBlurFilter findFilter(String id) {
        return filters.get(id);
    }
}
