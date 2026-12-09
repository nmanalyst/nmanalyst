#version 130

#pragma include("attrib.glsl")
#pragma include("transform.glsl")

uniform mat4 mvpMatrix;

out vec3 color;
out float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main() {
    fogCoord = 0.0;
    color = g_Color.rgb;

#ifndef CUSTOM_MVP
    gl_Position = g_ModelViewProjectionMatrix * vec4(g_Position, 1.0);
#else
    gl_Position = mvpMatrix * vec4(g_Position, 1.0);
#endif

}
