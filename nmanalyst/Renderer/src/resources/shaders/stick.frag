#version 130

#pragma include("fog.glsl")

uniform vec3 ambient;
uniform int interpolationEnabled;

in vec3 N; 
in vec3 v;
in float colorT;
in vec3 color1;
in vec3 color2;

out vec4 fragColor;

void main() {
    vec3 color;
    if (interpolationEnabled > 0) {
        color = mix(color1, color2, colorT);
    } else {
        color = colorT < 0.5 ? color1 : color2;
    }

    vec3 NN = normalize(N);

    vec3 E = normalize(-v);
    vec3 R = -reflect(vec3(0.0, 0.0, 1.0), NN);

    float l = clamp(NN.z, 0.0, 1.0);

    float Ispec = pow(max(dot(R, E), 0.0), 50.0);

    vec3 fcolor = ambient + l * color + vec3(Ispec);
    
    fragColor = applyFogToAlpha(fcolor);
}