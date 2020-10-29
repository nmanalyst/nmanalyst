#version 120

#pragma include("fog.glsl")

varying vec3 norm;
varying vec3 vPos;

uniform vec3 color;

void main()
{  
    vec3 normal = normalize(norm);
    vec3 light = normalize(-vPos);
    vec3 viewVec = normalize(-vPos);
    vec3 raySum = normalize(light + viewVec);

    float diffuse = max(dot(light, normal), 0.0);
    float specular = pow(max(dot(raySum, normal), 0.0), 8.0);
    float ambient = 0.4;
   
    vec3 tColor = color*(0.6 * diffuse + ambient);
    tColor += specular*0.5;
   
    gl_FragColor = applyFogToAlpha(tColor);
}