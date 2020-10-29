#version 130

uniform float zeroDepth;

in vec3 color;
in float discardFactor;

in vec2 pos_zw;

out vec4 fragColor;

void main() {
    if (discardFactor > 0.0) {
        discard;
    }

    fragColor = vec4(color.rgb, 1.0);
    gl_FragDepth = zeroDepth * (1.0 + pos_zw.x / pos_zw.y) * 0.5;
}