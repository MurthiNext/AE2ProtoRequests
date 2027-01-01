#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord;

out vec4 fragColor;

void main() {
    float distance = texture(Sampler0, texCoord).r;
    if (distance < 0.5) {
        discard;
    }
    vec4 color = vertexColor * ColorModulator;
    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color;
}
