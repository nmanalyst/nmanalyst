#version 120

varying vec3 normal;
varying vec4 diffuse;

#ifdef BIAS
varying vec4 pos;
#endif

void main()
{
    normal = normalize(gl_NormalMatrix * gl_Normal);

#ifdef COLOR
    diffuse = gl_Color;
#else
    diffuse = vec4(1.0, 0.8431, 0.0, 0.0);
#endif

#ifdef BIAS
    pos = ftransform();
    gl_Position = pos;
#else
    gl_Position = ftransform();
#endif

//#ifdef CHANNEL
    gl_ClipVertex = gl_ModelViewMatrix * gl_Vertex;
//#endif
}
