#version 130

#pragma include("fog.glsl")

uniform vec3 ambient;

in vec3 N; 
in vec3 v;
in vec3 color;

out vec4 fragColor;

void main() {
    vec3 L = normalize(/*gl_LightSource[0].position.xyz*/ - v);
    vec3 NN = normalize(N);

    vec3 E = normalize(-v);
    vec3 R = -reflect(L, NN);

    vec4 matColor = vec4(color.rgb, 1.0f);

    vec4 Idiff = matColor * (max(dot(NN, L), 0.0) + max(dot(-NN, L), 0.0));
    Idiff = clamp(Idiff, 0.0, 1.0);
    Idiff.a = 1.0;

    float Ispec = pow(max(dot(R, E), 0.0), 50.0);

    vec3 color1 = ambient + Idiff.rgb + vec3(Ispec);
    fragColor = applyFogToAlpha(color1);
}