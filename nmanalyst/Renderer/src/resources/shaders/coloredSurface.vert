#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

out vec3 norm;
out vec3 vPos;
out vec3 color;
out float fogCoord;

void main() {   
    vec4 vPos4 = g_ModelViewMatrix * vec4(g_Position, 1.0);
    vPos = vPos4.xyz;
    norm = normalize(g_NormalMatrix * g_Normal);
   
    color = g_Color.xyz;
    gl_Position = g_ProjectionMatrix * vPos4;
    fogCoord = length(vPos4.xyz);

    clipVertex(vPos4.xyz);
}