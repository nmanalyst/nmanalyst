#version 400

uniform sampler2DMS depthTex;

out vec4 fragColor;

void main(void) {
    ivec2 texCoord = ivec2(gl_FragCoord.xy);
    fragColor.r = texelFetch(depthTex, texCoord, gl_SampleID).r;
}