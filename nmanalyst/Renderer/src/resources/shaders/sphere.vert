#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

uniform vec3 positions[batchSize];
uniform float radii[batchSize];
uniform vec3 colors[batchSize];
uniform float scaleF;

out vec3 N;
out vec3 v;
out vec3 color;
out float fogCoord;

void main() {
    int i = int(g_ID);
    vec3 pos = positions[i];
    color = colors[i];
    float radius = radii[i] * scaleF;

    vec4 realv = vec4(g_Position * radius + pos, 1.0);
    v = vec3(g_ModelViewMatrix * realv);  

    N = normalize(g_NormalMatrix * g_Position);

    gl_Position = g_ModelViewProjectionMatrix * realv;
    vec4 eyePos = g_ModelViewMatrix * realv;
    fogCoord = length(eyePos.xyz);

    clipVertex(eyePos.xyz);
}