#version 130

in vec4 aoPosition;
in vec4 aoTexCoord;

out vec4 tc0;
out vec4 tc1;
out vec2 sourceCoord;
out float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main() {
    fogCoord = 0.0;
    gl_Position = vec4(aoPosition.xy, 0.0, 1.0);
    
    tc0 = vec4(aoPosition.zw, 0.0, 1.0);
    tc1 = aoTexCoord;
    
    sourceCoord = 0.5 * aoPosition.xy + 0.5;
}
