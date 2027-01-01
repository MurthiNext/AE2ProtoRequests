#version 150

in vec2 shapePoint;
flat in vec2 shapeSize;
in vec4 fillColor;
flat in vec4 borderColor;
flat in vec2 borderWidth;

uniform vec4 ColorModulator;

out vec4 fragColor;

float rectCoverage(vec2 dist0, vec2 dist1) {
    vec2 overlap = min(dist1, vec2(0.5)) + min(dist0, vec2(0.5));
    vec2 covered = clamp(overlap, 0.0, 1.0);
    return covered.x * covered.y;
}

void main() {
    vec2 gradU = vec2(dFdx(shapePoint.x), dFdy(shapePoint.x));
    vec2 gradV = vec2(dFdx(shapePoint.y), dFdy(shapePoint.y));
    vec2 invPx = 1.0 / max(vec2(length(gradU), length(gradV)), vec2(1e-5));
    vec2 dist0 = shapePoint * invPx;
    vec2 dist1 = (shapeSize - shapePoint) * invPx;

    float outer = rectCoverage(dist0, dist1);
    if (outer <= 0.0) {
        discard;
    }

    float inner = borderColor.a > 0.0 && borderWidth.x > 0.0
            ? rectCoverage(dist0 - vec2(borderWidth.x), dist1 - vec2(borderWidth.x))
            : outer;
    float borderCov = max(0.0, outer - inner);

    vec4 fillPremul = vec4(fillColor.rgb * fillColor.a, fillColor.a) * inner;
    vec4 borderPremul = vec4(borderColor.rgb * borderColor.a, borderColor.a) * borderCov;
    vec4 outPremul = fillPremul + borderPremul;
    if (outPremul.a <= 1e-4) {
        discard;
    }
    fragColor = vec4(outPremul.rgb / outPremul.a, outPremul.a) * ColorModulator;
}
