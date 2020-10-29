#version 400

uniform sampler2DMS backDepthTex;

vec4 shadeFragment();

out vec4 fragColor;

void main() {
    int mask = gl_SampleMaskIn[0];
    ivec2 coord = ivec2(gl_FragCoord.xy);
    for (int s = 0; s < 4; s++) {
        int sampleBit = 1 << s;
        if ((gl_SampleMaskIn[0] & sampleBit) != 0) {
            float backDepth = texelFetch(backDepthTex, coord, s).r;
            if (backDepth <= gl_FragCoord.z) {
                mask &= ~sampleBit;
            }
        }
    }
    
    if (mask == 0) {
        discard;
    }

    gl_SampleMask[0] = mask;
    gl_FragDepth = gl_FragCoord.z;

    fragColor = shadeFragment();
}