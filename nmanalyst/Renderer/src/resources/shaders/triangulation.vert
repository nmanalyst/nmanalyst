#version 120

varying vec3 norm;
varying vec3 vPos;
varying float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main()
{   
    fogCoord = 0.0;
    vec4 vPos4 = gl_ModelViewMatrix * gl_Vertex;
    vPos = vPos4.xyz;
    norm = normalize(gl_NormalMatrix * gl_Normal);
   
    gl_Position = ftransform();

    gl_ClipVertex = vPos4;
} 