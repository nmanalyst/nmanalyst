#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

uniform vec3 positions[batchSize];
uniform float radii[batchSize];
uniform vec3 colors[batchSize];
uniform vec2 aoCoords[batchSize];
uniform float scaleF;

out vec3 N;
out vec3 worldN;
out vec3 projectedN;
out vec3 v;
out vec3 color;
out vec2 AOTexCoordOffset;
out float fogCoord;

void main() {
    int i = int(g_ID);
    vec3 pos = positions[i];
    color = colors[i];
    AOTexCoordOffset = aoCoords[i];

    float radius = radii[i] * scaleF;

    vec4 realv = vec4(g_Position * radius + pos, 1.0);
    v = vec3(g_ModelViewMatrix * realv);  

    N = normalize(g_NormalMatrix * g_Position);
    vec4 pn = g_ProjectionMatrix * vec4(N, 1.0);
    projectedN = normalize(pn.xyz);
    worldN = g_Position;

    gl_Position = g_ModelViewProjectionMatrix * realv;
    vec4 eyePos = g_ModelViewMatrix * realv;
    fogCoord = length(eyePos.xyz);

    clipVertex(eyePos.xyz);
}