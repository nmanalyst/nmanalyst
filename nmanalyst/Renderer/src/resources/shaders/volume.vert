// this shader render volume data using simple 2D approach
#version 120

varying float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main()
{   
    fogCoord = 0.0;
    // Transforming The Vertex
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    
    // Passing The Texture Coordinate Of Texture Unit 0 To The Fragment Shader
    gl_TexCoord[0] = gl_MultiTexCoord0;
} 