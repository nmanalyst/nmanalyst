#version 130

#pragma include("fog.glsl")

uniform int interpolationEnabled;

in float colorT;
in vec3 color1;
in vec3 color2;

out vec4 fragColor;

void main() {
    vec3 color;
    if (interpolationEnabled > 0) {
        color = mix(color1, color2, colorT);
    } else {
        color = colorT < 0.5 ? color1 : color2;
    }

    fragColor = applyFogToAlpha(color);

#ifdef ZERO_DEPTH
    gl_FragDepth = 0.0;
#endif
}
