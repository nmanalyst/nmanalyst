#version 400

layout(location = 0) out vec4 s0;
layout(location = 1) out vec4 s1;
layout(location = 2) out vec4 s2;
layout(location = 3) out vec4 s3;

uniform sampler2DMS tex;

void main() {
    ivec2 texCoord = ivec2(gl_FragCoord.xy);
    s0 = texelFetch(tex, texCoord, 0);
    s1 = texelFetch(tex, texCoord, 1);
    s2 = texelFetch(tex, texCoord, 2);
    s3 = texelFetch(tex, texCoord, 3);
}
