#version 130

#pragma include("attrib.glsl")

void main(void) {
    gl_Position = vec4(g_Position, 1.0);
}