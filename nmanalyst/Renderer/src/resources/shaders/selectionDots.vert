#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

out float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main() {
    fogCoord = 0.0;
    vec4 eyePos = g_ModelViewMatrix * vec4(g_Position, 1.0);
    
    gl_Position = g_ProjectionMatrix * eyePos;
    gl_Position.z = 0.0;

    clipVertex(eyePos.xyz);
}