#version 400

uniform sampler2DMS colorTex;

out vec4 fragColor;

void main(void)
{
    vec3 avgColor = vec3(0.0, 0.0, 0.0);
    float avgAlpha = 0.0;
    ivec2 texCoord = ivec2(gl_FragCoord.xy);

    int mask = gl_SampleMaskIn[0];
    for (int s = 0; s < 4; s++) {
        int sampleBit = 1 << s;
        vec4 color = texelFetch(colorTex, texCoord, s);
        if (color.a == 0.0) {
            mask &= ~sampleBit;
        } else {
            avgColor += color.a * color.rgb;
            avgAlpha += color.a;
        }
    }

    if (mask == 0) {
        discard;
    }
    gl_SampleMask[0] = mask;

    avgColor = avgColor / avgAlpha;
    avgAlpha = avgAlpha / 4.0;
    
    fragColor.rgb = avgAlpha * avgColor;
    fragColor.a = avgAlpha;
}