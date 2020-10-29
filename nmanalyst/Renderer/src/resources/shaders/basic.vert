/*
 * This shader renders anything as monocolored object with basic phong shading.
 */
#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

out vec3 norm;
out vec3 vPos;
out float fogCoord;

void main() {
    vec4 vPos4 = g_ModelViewMatrix * vec4(g_Position, 1.0);
    vPos = vPos4.xyz;
    norm = normalize(g_NormalMatrix * g_Normal);

    fogCoord = length(vPos);
    gl_Position = g_ModelViewProjectionMatrix * vec4(g_Position, 1.0);

    clipVertex(vPos);
}