#version 120

varying vec3 norm;
varying vec3 vPos;
varying vec3 color;
varying float fogCoord;

void main()
{   
    vec4 vPos4 = gl_ModelViewMatrix * gl_Vertex;
    vPos = vPos4.xyz;
    norm = normalize(gl_NormalMatrix * gl_Normal);
   
    color = gl_Color.xyz;
    gl_Position = ftransform();
    fogCoord = length(vPos4.xyz);

    gl_ClipVertex = vPos4;
}  