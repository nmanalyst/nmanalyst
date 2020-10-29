#version 120

uniform sampler2D my_texture;
uniform sampler2D my_texture2;
void main()
{  
    // Sampling The Texture And Passing It To The Frame Buffer
    vec4 tex0 = texture2D( my_texture, gl_TexCoord[0].xy);
    vec4 tex1 = texture2D( my_texture2, gl_TexCoord[1].xy);
    gl_FragColor = mix(tex0,tex1,gl_TexCoord[0].z);
}
