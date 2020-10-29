#version 120

varying vec3 norm;
varying vec3 vPos;

void main()
{   
    vec4 vPos4 = gl_ModelViewMatrix * gl_Vertex;
    vPos = vPos4.xyz;
    norm = normalize(gl_NormalMatrix * gl_Normal);
   
    gl_Position = ftransform();

    gl_ClipVertex = vPos4;
} 