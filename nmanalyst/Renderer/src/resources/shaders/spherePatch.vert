#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

uniform vec3 positions[batchSize];
uniform float radii[batchSize];
uniform vec3 colors[batchSize];
uniform float scaleF;

uniform vec4 clipPlane;

uniform mat4 modelMatrix;
uniform mat4 viewMatrix;

out vec3 color;
out float discardFactor;

out vec2 pos_zw;
out float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

#define BIAS_FACTOR 0.001

void main() {
    fogCoord = 0.0;
    int i = int(g_ID);
    vec3 pos = positions[i];
    color = colors[i];
    float radius = radii[i] * scaleF;

    vec4 realv = modelMatrix * vec4(g_Position * radius + pos, 1.0);

    // are the center and the vertex on the same side?
    float dist = dot(clipPlane, realv);
    float centerDist = dot(clipPlane, modelMatrix * vec4(pos, 1.0));
    discardFactor = dist * centerDist;

    // shift depth of neighboring patches in order to lower z-fighting
    float gray = dot(vec3(0.21, 0.72, 0.07), color);
    dist += BIAS_FACTOR + 10 * BIAS_FACTOR * gray; // BIAS_FACTOR * float(i)
    realv.xyz -= clipPlane.xyz * dist;

    vec4 eyePos = viewMatrix * realv;
    gl_Position = g_ProjectionMatrix * eyePos;

    pos_zw = gl_Position.zw;

    clipVertex(eyePos.xyz);
}
