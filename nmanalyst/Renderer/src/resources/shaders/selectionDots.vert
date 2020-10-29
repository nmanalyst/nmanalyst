#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

void main() {
    vec4 eyePos = g_ModelViewMatrix * vec4(g_Position, 1.0);
    
    gl_Position = g_ProjectionMatrix * eyePos;
    gl_Position.z = 0.0;

    clipVertex(eyePos.xyz);
}