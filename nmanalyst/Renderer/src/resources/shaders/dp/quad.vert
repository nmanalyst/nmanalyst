#version 130

#pragma include("attrib.glsl")

out float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main(void) {
    gl_Position = vec4(g_Position, 1.0);
    fogCoord = 0.0;
}