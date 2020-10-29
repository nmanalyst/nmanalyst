#version 130

#pragma include("fog.glsl")

uniform vec3 ambient;
uniform sampler1D materialTexture;

in vec3 v;
in float materialId1;
in float materialId2;
in float matCoef;
in vec3 col;

out vec4 fragColor;

vec3 getColor(float id) {
    return texture(materialTexture, id).rgb;
}

void main() {
    fragColor = applyFogToAlpha(col);
}
