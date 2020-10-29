#version 130

//for handling intersection artifacts
#define DEPTH_BIAS 0.02
//ad hoc value... nonscaled values exceeds 1.0
#define SCALE_SHIFT 1.0

uniform sampler2D shadowMap;
uniform sampler2D sourceTexture;
uniform mat4 shadowMatrix;
uniform float addScale;

uniform float radius;

in vec2 sourceCoord;
in vec2 paramSpace;

// for transforming to specific cylinder space
in vec3 offset;
in mat3 cylMat;

out vec4 fragColor;

vec3 getPosition(vec2 texCoords) {
    float tUmo = 2.0 * abs(texCoords.s)-1.0;
    float abstUmo = abs(tUmo); 
    if (texCoords.s >= 0.0) {
        return vec3(-radius * normalize(vec2(1.0 - abstUmo, tUmo)), texCoords.t * 0.5 + 0.5);
    } else {
        return vec3(-radius * normalize(vec2(abstUmo - 1.0, tUmo)), texCoords.t * 0.5 + 0.5);
    }
}

void main() {
    vec3 pos3 = getPosition(paramSpace);
    pos3 = offset + cylMat * pos3;
    vec4 pos = shadowMatrix * vec4(pos3, 1.0);
    vec2 stexCoord = (pos.xy / pos.w) * 0.5 + 0.5;
    float shadowDist = texture(shadowMap, stexCoord).r;

    float source = texture(sourceTexture, sourceCoord).r;
    float tex = (1.0 + pos.z - DEPTH_BIAS) * 0.5 < shadowDist ? 1.0 : 0.0;
    tex = SCALE_SHIFT * addScale * 2.0 * tex + source;
    fragColor = vec4(tex, tex, tex, 1.0);
}
