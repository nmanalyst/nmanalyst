#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

out vec3 color;
out float fogCoord;

void main() {
    vec4 mvVertex = g_ModelViewMatrix * vec4(g_Position, 1.0);

    color = g_Color.rgb;
    fogCoord = length(mvVertex.xyz);

    gl_Position = g_ProjectionMatrix * mvVertex;
    clipVertex(mvVertex.xyz);
}