#version 130

vec4 shadeFragment();

out vec4 fragColor;

void main() {
    fragColor = shadeFragment();
}