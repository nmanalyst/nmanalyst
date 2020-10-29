#version 120

#pragma include("fog.glsl")

uniform vec3 color;

void main() {
    gl_FragColor = applyFogToAlpha(color);
}  