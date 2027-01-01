#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec4 tex = texture(Sampler0, texCoord);
    vec4 tint = vertexColor * ColorModulator;
    vec4 color = vec4(tex.rgb * tint.rgb * tint.a, tex.a * tint.a);
    if (color.a <= 1e-4) {
        discard;
    }
    fragColor = color;
}
