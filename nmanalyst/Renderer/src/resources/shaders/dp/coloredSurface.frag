#version 130

#pragma include("fog.glsl")

uniform int toon;
uniform float alpha = 1.0;

// coloring symmetries by chain
uniform bool colorByChain = false;
uniform vec3 chainColor;

in vec3 norm;
in vec3 vPos;
in vec3 color;

vec4 shadeFragment() {
    vec3 normal = normalize(norm);
    vec3 light = normalize(-vPos);
    vec3 viewVec = normalize(-vPos);
    vec3 raySum = normalize(light + viewVec);

    float diffuse = max(dot(light, normal), 0.0);
    float specular = pow(max(dot(raySum, normal), 0.0), 32.0);

    float diffuseInv = 0.5 * max(dot(light, -normal), 0.0);
    float specularInv = 0.5 * pow(max(dot(raySum, -normal), 0.0), 32.0);
    
    float ambient = gl_FrontFacing ? 0.4 : 0.2;

    diffuse = gl_FrontFacing ? diffuse : diffuseInv;
    specular = gl_FrontFacing ? specular : specularInv;
    if (toon > 0) {
        diffuse = floor(3.0 * diffuse) / 3.0;
        if (diffuse == 0.0) {
            return vec4(0.0, 0.0, 0.0, 1.0);
        }
        //specular = 0.5 * floor(2.0 * specular);
    }

    vec3 surfColor = colorByChain ? chainColor : color;
    vec3 tColor = surfColor * (0.6 * diffuse + ambient);
    if (toon == 0) {
        tColor += 0.4 * specular;
    }

    float fAlpha = alpha + (1.0 - abs(normal.z)) * (1.0 - alpha);
    //float fAlpha = alpha;

    /*if (!gl_FrontFacing) {
        tColor = mix(gl_Fog.color.rgb, tColor, fAlpha);
    }*/

    return vec4(tColor, fAlpha);
}