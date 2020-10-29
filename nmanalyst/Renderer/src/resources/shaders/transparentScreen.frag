#version 400

uniform sampler2DMS colorTex;

out vec4 fragColor;

void main(void)
{
    vec3 avgColor = vec3(0.0, 0.0, 0.0);
    float avgAlpha = 0.0;
    ivec2 texCoord = ivec2(gl_FragCoord.xy);
    
    for (int s = 0; s < 4; s++) {
        vec4 color = texelFetch(colorTex, texCoord, s);
        avgColor += color.a * color.rgb;
        avgAlpha += color.a;
    }
    avgColor = avgColor / avgAlpha;
    avgAlpha = avgAlpha / 4.0;
    
    fragColor.rgb = avgColor;
    fragColor.a = avgAlpha;
}