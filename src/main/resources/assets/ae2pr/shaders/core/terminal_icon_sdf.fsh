#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord;

out vec4 fragColor;

void main() {
    float distance = texture(Sampler0, texCoord).r;
    float grad = length(vec2(dFdx(distance), dFdy(distance)));
    float aa = clamp(grad * 0.7071, 1e-4, 0.45);
    float coverage = smoothstep(0.5 - aa, 0.5 + aa, distance);
    vec4 color = vertexColor * ColorModulator;
    color.a *= coverage;
    if (color.a <= 1e-4) {
        discard;
    }
    fragColor = color;
}
