#version 130

uniform vec3 color;

out vec4 fragColor;

void main() {
    vec2 coord = gl_PointCoord - vec2(0.5);
    float dist = length(coord);
    if (dist > 0.5) {
        discard;
    }

    float alpha = 1.0 - smoothstep(0.45, 0.5, dist);
    fragColor = vec4(color, alpha);
    gl_FragDepth = 0.0;
}