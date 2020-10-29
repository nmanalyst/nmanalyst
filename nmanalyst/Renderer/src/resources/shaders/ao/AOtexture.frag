#version 130

#define DEPTH_BIAS 0.02
#define SCALE_SHIFT 1.0

uniform sampler2D shadowMap;
uniform sampler2D sourceTexture;
uniform mat4 shadowMatrix;
uniform float addScale;

in vec4 tc0;
in vec4 tc1;
in vec2 sourceCoord;

out vec4 fragColor;

vec3 getPosition(vec2 texCoords) {
    float absU = abs(texCoords.s);
    float absV = abs(texCoords.t);
    float h = 1.0 - absU - absV;
    if (h > 0.0) {
        return vec3(texCoords.st, h);
    } else {
        float c1 = sign(texCoords.s) * (1.0 - absV);
        float c2 = sign(texCoords.t) * (1.0 - absU);
        return vec3(c1, c2, h);
    }
}

void main() {
    vec4 atom = tc1;
    vec3 pos3 = atom.w * normalize(getPosition(tc0.st));
    pos3.z = -pos3.z;
    vec4 pos = shadowMatrix * vec4(atom.xyz + pos3, 1.0);

    vec2 stexCoord = (pos.xy / pos.w) * 0.5 + 0.5;
    float shadowDist = texture(shadowMap, stexCoord).r;

    float source = texture(sourceTexture, sourceCoord).r;

    float tex = (1.0 + pos.z - DEPTH_BIAS) * 0.5 < shadowDist ? 1.0 : 0.0;
    tex = addScale * SCALE_SHIFT * 2.0 * tex + source;

    fragColor = vec4(tex, tex, tex, 1.0);
}
