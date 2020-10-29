#version 130

#pragma include("fog.glsl")

uniform sampler2D aoTexture;
uniform float aoTexPatchSize;
uniform float aoTexShift;
uniform int toon;
uniform int interpolationEnabled;

in vec3 normal;
in vec2 texCoordOffset;
in vec3 basePos;
in vec3 v;

in float colorT;
in vec3 color1;
in vec3 color2;

out vec4 fragColor;

vec2 texPos(vec3 pos) {
    float xyRep = (0.5*pos.y)/(abs(pos.x)+abs(pos.y));
    if (pos.x > 0.0) {
        return vec2((xyRep - 0.5)*0.5 + 0.5, pos.z);
    } else {
        return vec2((-xyRep + 0.5)*0.5 + 0.5, pos.z);
    }
}

void main() {
    vec3 bpn = vec3(normalize(basePos.xy), basePos.z);
    vec2 tc = texCoordOffset + aoTexShift + texPos(bpn) * aoTexPatchSize;
    float ao = texture(aoTexture, tc).r;

    vec3 nn = normalize(normal);

    vec3 E = normalize(-v);
    vec3 R = -reflect(vec3(0.0, 0.0, 1.0), nn);
    float l = clamp(nn.z, 0.0, 1.0);
    float Ispec = pow(max(dot(R, E), 0.0), 100.0);
    if (toon > 0) {
        if (l > 0.3) {
            l = 1;
        } else {
            fragColor = vec4(0,0,0,1);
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
    fragColor = matColor * mix(ao, l, 0.3);

    if (toon == 0) {
        fragColor += vec4(Ispec * ao);
    }

    fragColor = applyFogToAlpha(fragColor.rgb);
}
