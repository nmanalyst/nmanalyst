// this shader renders anything as solid monocolored object with no shading
#version 120

varying float fogCoord;

void main()
{
    fogCoord = length((gl_ModelViewMatrix * gl_Vertex).xyz);
    gl_Position = ftransform();
} 