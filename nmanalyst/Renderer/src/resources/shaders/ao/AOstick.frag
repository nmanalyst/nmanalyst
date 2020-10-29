#version 130

#pragma include("fog.glsl")

uniform sampler2D aoTexture;
uniform float aoTexPatchSize;
uniform float aoTexShift;
uniform float aoWeight;

uniform int interpolationEnabled;
uniform int toon;

in vec3 v;
in vec3 normal;
in vec2 texCoordOffset;
in vec3 basePos;

in float colorT;
in vec3 color1;
in vec3 color2;

out vec4 fragColor;

const float FALLOFF_DIST = 15.0; // distance from camera to disable AO

vec2 texPos(vec3 pos) {
    float xyRep = (0.5*pos.y)/(abs(pos.x)+abs(pos.y));
    if (pos.x > 0.0) {
        return vec2((xyRep - 0.5)*0.5 + 0.5, pos.z);
    }
    else {
        return vec2((-xyRep + 0.5)*0.5 + 0.5, pos.z);
    }
}

void main() {
    vec3 bpn = vec3(normalize(basePos.xy), basePos.z);
    vec2 tc = texCoordOffset + aoTexShift + texPos(bpn) * aoTexPatchSize;
    float ao = texture(aoTexture, tc).r;

    vec3 L = normalize(/*gl_LightSource[0].position.xyz*/ - v);
    vec3 NN = normalize(normal);

    vec3 E = normalize(-v);
    vec3 R = -reflect(vec3(0.0, 0.0, 1.0), NN);

    // disabling of AO when camera is too close
    float aoFalloff = clamp(FALLOFF_DIST - fogCoord, 0.0, FALLOFF_DIST) / FALLOFF_DIST;
    float constAmbient = 0.3 * aoFalloff; // used only when AO is off

    float diff = clamp(abs(NN.z), 0.0, 1.0);
    float diffAndAmb = diff * (1.0 - constAmbient) + constAmbient;

    float Ispec = pow(max(dot(R, E), 0.0), 100.0);
//    if (toon > 0) {
//        diff=floor(diff*3)/3;
//        if (diff < 0.45) {
//            fragColor = vec4(0,0,0,1);
//            return;
//        } 
//        Ispec = 0;
//    }
    if (toon > 0) {
        if (diff > 0.45) {
            diff = 1;
        } else {
            fragColor = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
    }
    
    vec3 color;
    if (interpolationEnabled > 0) {
        color = mix(color1, color2, colorT);
    } else {
        color = colorT < 0.5 ? color1 : color2;
    }

    vec4 matColor = vec4(color.xyz, 1.0);
    //float aoFalloff = clamp(fogCoord, 0.0, 1.0);
    fragColor = matColor * mix(ao, diffAndAmb, 0.3 + 0.7 * max(1.0 - aoWeight, aoFalloff));

    if (toon == 0) {
        fragColor += vec4(Ispec * mix(ao, 1.0, max(1.0 - aoWeight, aoFalloff)));
    }

    fragColor = applyFogToAlpha(fragColor.rgb);
}
