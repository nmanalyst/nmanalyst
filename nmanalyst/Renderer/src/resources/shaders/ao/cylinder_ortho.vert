#version 130

uniform mat4 modelViewProjection;
//uniform mat4 normalMatrix;

in vec3 aoPosition;
//in vec3 aoNormal;
in vec2 aoTexCoordOffset;
in vec3 aoBasePos;

//out vec3 normal;
out vec2 texCoordOffset;
out vec3 basePos;

void main() {
    gl_Position = modelViewProjection * vec4(aoPosition, 1.0);
    //normal = (normalMatrix * vec4(aoNormal, 0.0)).xyz;
    texCoordOffset = aoTexCoordOffset;
    basePos = aoBasePos;
}
