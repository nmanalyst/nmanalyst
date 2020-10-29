#version 130

uniform sampler2D tex;
uniform float patchSize;
uniform float patchTexelSize2;

in vec4 tc1;
in vec2 sourceCoord;

out vec4 fragColor;

void main() {	
    vec2 texCoord = tc1.st;
    vec2 start = tc1.zw;
    if(tc1.s>1.0-patchTexelSize2 || tc1.s<-1.0+patchTexelSize2) texCoord.t=abs(texCoord.t);
    if(tc1.t>1.0-patchTexelSize2 || tc1.t<-1.0+patchTexelSize2) texCoord.s=abs(texCoord.s);
    texCoord = 0.5*texCoord + 0.5;
    texCoord = start + texCoord*patchSize;

    fragColor = vec4(texture(tex, texCoord).r);
    fragColor.a = 1.0;
}
