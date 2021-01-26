#version 130

#pragma include("attrib.glsl")
#pragma include("transform.glsl")

uniform mat4 mvpMatrix;

out vec3 color;

void main() {
    color = g_Color.rgb;

#ifndef CUSTOM_MVP
    gl_Position = g_ModelViewProjectionMatrix * vec4(g_Position, 1.0);
#else
    gl_Position = mvpMatrix * vec4(g_Position, 1.0);
#endif

}
