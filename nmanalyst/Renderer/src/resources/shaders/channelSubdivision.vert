varying vec3 N; 
varying vec3 v;
varying float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main()
{
    fogCoord = 0.0;
    v = vec3(gl_ModelViewMatrix * gl_Vertex);       
    N = normalize(gl_NormalMatrix * gl_Normal);

    gl_FrontColor = gl_Color;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;

    gl_ClipVertex = gl_ModelViewMatrix * gl_Vertex;
}