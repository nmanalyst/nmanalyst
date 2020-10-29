#version 130

#pragma include("fog.glsl")

const vec3 color = vec3(0.976, 0.498, 0.0);

in vec3 norm;
in vec3 vPos;

out vec4 fragColor;

void main() {  
    vec3 normal = normalize(norm);
    vec3 light = normalize(-vPos);
    vec3 viewVec = normalize(-vPos);
    vec3 raySum = normalize(light + viewVec);

    float diffuse = max(dot(light, normal), 0.0);
    float specular = pow(max(dot(raySum, normal), 0.0), 8.0);
    float ambient = 0.4;

    vec3 tColor = color * (0.6 * diffuse + ambient);
    tColor += 0.5 * specular;

    fragColor = applyFogToAlpha(tColor);
}