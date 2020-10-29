#version 130

in vec3 color;

out vec4 fragColor;

void main() {
    fragColor = vec4(color, 1.0);
    gl_FragDepth = 0.0;
}
