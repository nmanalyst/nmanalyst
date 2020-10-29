#version 130

#pragma include("fog.glsl")

uniform sampler2D aoTexture;
uniform float aoPatchSize;
uniform float aoPixelScale;
uniform float halfPixel;
uniform float aoWeight;

uniform int toon;

in vec3 N;
in vec3 worldN;
in vec3 v;
in vec3 color;
in vec2 AOTexCoordOffset;

out vec4 fragColor;

const float FALLOFF_DIST = 15.0; // distance from camera to disable AO

vec2 getTexCoord(vec3 normal) {
    float d = abs(normal.x)+abs(normal.y)+abs(normal.z);
    if(normal.z < 0.0) {
        return vec2(normal.x/d, normal.y/d);
    } else {
        return vec2(sign(normal.x)*(1.0-abs(normal.y)/d), sign(normal.y)*(1.0-abs(normal.x)/d));
    }
}

void main() {
    vec3 L = normalize(/*gl_LightSource[0].position.xyz*/ - v);
    vec3 NN = normalize(N);

    vec3 E = normalize(-v);
    vec3 R = -reflect(L, NN);

    vec4 matColor = vec4(color.rgb, 1.0);

    float diff = max(dot(NN, L), 0.0);
    if (toon > 0) {
        if (diff > 0.45) {
            diff = 1.0;
        } else {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
    }
    float aoFalloff = clamp(FALLOFF_DIST - fogCoord, 0.0, FALLOFF_DIST) / FALLOFF_DIST; //disabling of AO when camera is too close
    float constAmbient = 0.3 * aoFalloff; // used only when AO is off

    float diffAndAmb = diff * (1.0 - constAmbient) + constAmbient;
    vec4 Idiff = matColor * diffAndAmb;
    Idiff = clamp(Idiff, 0.0, 1.0);
    Idiff.a = 1.0;

    float dre = max(dot(R,E), 0.0);
    float Ispec = pow(dre, 100.0);

    vec3 WN = normalize(worldN);
    vec2 octCoord = getTexCoord(WN);
    vec2 texCoord = AOTexCoordOffset + vec2(halfPixel) + (1.0 + octCoord) * 0.5 * aoPatchSize * aoPixelScale;
    float tex = texture(aoTexture, texCoord).r;
    
    fragColor = mix(tex * matColor, Idiff, 0.3 + 0.7 * max(1.0 - aoWeight, aoFalloff));

    if (toon == 0) {
        fragColor += vec4(Ispec * mix(tex, 1.0, max(1.0 - aoWeight, aoFalloff)));
    }
    
    fragColor = applyFogToAlpha(fragColor.rgb);
}