#version 130

#pragma include("fog.glsl")

in vec3 color;

out vec4 fragColor;

void main() {
    fragColor = applyFogToAlpha(color);
}