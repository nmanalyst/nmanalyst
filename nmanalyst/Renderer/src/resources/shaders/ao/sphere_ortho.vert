#version 130

uniform mat4 modelView;
uniform mat4 projection;

in vec3 aoPosition;
in vec3 aoTexCoord;

out vec4 sphereInfo;
out vec4 vertex;

void main() {
    vertex = vec4(aoPosition, 1.0);
    float r = aoTexCoord.z;
    
    gl_Position = modelView * vertex;
    gl_Position.x += r * aoTexCoord.x;
    gl_Position.y += r * aoTexCoord.y;
    gl_Position = projection * gl_Position;
    
    sphereInfo = vec4(aoTexCoord.x, aoTexCoord.y, r, 1.0);
}
