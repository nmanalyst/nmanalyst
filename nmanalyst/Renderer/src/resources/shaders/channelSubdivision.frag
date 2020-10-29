varying vec3 N; 
varying vec3 v;

uniform vec3 ambient;

void main()
{
    vec3 L = normalize(gl_LightSource[0].position.xyz - v);
    vec3 NN = normalize(N);

    vec3 E = normalize(-v);
    vec3 R = -reflect(L,NN);

    vec4 Idiff = gl_Color * (max(dot(NN,L), 0.0) + max(dot(-NN,L), 0.0));
    Idiff = clamp(Idiff, 0.0, 1.0);
    Idiff.a = 1.0;

    float Ispec = pow(max(dot(R,E),0.0),50.0);

    vec4 color = vec4(ambient, 0.0) + Idiff + vec4(Ispec);


    float fogFactor = (gl_Fog.end - gl_FogFragCoord) * gl_Fog.scale;
    fogFactor = clamp(fogFactor, 0.0, 1.0);
    gl_FragColor = mix(gl_Fog.color, color, fogFactor);
}