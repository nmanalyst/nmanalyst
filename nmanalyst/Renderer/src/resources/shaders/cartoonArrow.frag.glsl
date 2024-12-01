#version 130

#pragma include("fog.glsl")

uniform int toon;

in vec3 norm; 
in vec3 vPos;
in vec3 color;

out vec4 fragColor;

void main() {
    vec3 light = normalize(-vPos);
    vec3 normal = normalize(norm);
    vec3 viewVec = normalize(-vPos);
    vec3 raySum = normalize(light + viewVec);

    float diffuse = max(dot(light, normal), 0.0);
    float specular = pow(max(dot(raySum, normal), 0.0), 50.0);
    
    if (toon > 0) {
        diffuse = floor(diffuse * 3) / 3;
        if (diffuse == 0) {
            fragColor = vec4(0, 0, 0, 1);
            return;
        }
        specular = floor(specular * 2) / 2;
    }
        
    vec3 fColor = color * (0.45 * diffuse + 0.55);
    fColor += specular * 0.7;

    fragColor = applyFogToAlpha(fColor);
}