#version 150

in vec2 shapePoint;
flat in vec2 shapeSize;
in vec4 fillColor;
flat in vec4 borderColor;
flat in vec2 borderWidth;

uniform vec4 ColorModulator;

out vec4 fragColor;

bool inside(vec2 point, float inset) {
    return point.x >= inset
            && point.x <= shapeSize.x - inset
            && point.y >= inset
            && point.y <= shapeSize.y - inset;
}

void main() {
    if (!inside(shapePoint, 0.0)) {
        discard;
    }
    bool onBorder = borderColor.a > 0.0 && !inside(shapePoint, borderWidth.x);
    vec4 color = onBorder ? borderColor : fillColor;
    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}
