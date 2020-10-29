#version 130

struct FogParameters {
    vec4 color;
    float density;
    float start;
    float end;
};

uniform FogParameters g_Fog;

in float fogCoord;

float linearFog(float depth) {
    float factor = (depth - g_Fog.start) / (g_Fog.end - g_Fog.start);
    return smoothstep(0.0, 1.0, factor) * g_Fog.density;
}

vec3 applyFog(vec3 color) {
    if (g_Fog.density == 0) {
        return color;
    }
    float factor = linearFog(fogCoord);
    return mix(color, g_Fog.color.rgb, factor);
}

vec4 applyFogToAlpha(vec4 color) {
    if (g_Fog.density == 0) {
        return color;
    }
    float factor = linearFog(fogCoord);
    return vec4(color.rgb, color.a * (1.0 - factor));
}

vec4 applyFogToAlpha(vec3 color) {
    return applyFogToAlpha(vec4(color, 1.0));
}