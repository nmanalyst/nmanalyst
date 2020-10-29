#version 120

#pragma include("fog.glsl")

varying float colorT;
varying vec3 color1;
varying vec3 color2;
uniform int interpolationEnabled;

void main()
{
    vec3 color;
    if (interpolationEnabled > 0) {
        color = mix(color1, color2, colorT);
    } else {
        color = colorT < 0.5 ? color1 : color2;
    }
    gl_FragColor = applyFogToAlpha(color);
  #ifdef ZERO_DEPTH
    gl_FragDepth = 0.0;
  #endif
}
