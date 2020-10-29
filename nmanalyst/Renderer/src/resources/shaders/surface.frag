#version 120

varying vec3 normal;
varying vec4 diffuse;

//for depth biasing the channels
#define BIAS_FACTOR 0.01
#ifdef BIAS
uniform float bias;
varying vec4 pos;
#endif

void main()
{
    vec3 lightDir = vec3(0.0,0.0,1.0);
    vec4 ambient = vec4(0.1, 0.1, 0.1, 0.0);
    vec4 specular = vec4(0.3, 0.3, 0.3, 1.0);
    float shininess = 500.0;

    vec4 color = ambient;
    vec3 n = normalize(normal);
    float NdotL = max(dot(n,lightDir),0.0);

    vec3 halfVector = normalize(n+lightDir);

    if (NdotL > 0.0) {
        color += diffuse * NdotL;
        float NdotHV = max(dot(n,halfVector),0.0);
        color += specular *
                pow(NdotHV, shininess);
    }

    color.a = 1.0;
    gl_FragColor = color;

    #ifdef BIAS
        gl_FragDepth = max((1.0+(pos.z - BIAS_FACTOR * bias)/pos.w)*0.5, 0.0);
    #endif
}
