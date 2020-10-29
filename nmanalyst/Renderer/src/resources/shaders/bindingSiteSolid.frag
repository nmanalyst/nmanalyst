#version 120

varying vec3 color;

void main()
{
    gl_FragColor = vec4(color, 1.0);
    //gl_FragDepth = gl_FragCoord.z - 0.00001;
}


