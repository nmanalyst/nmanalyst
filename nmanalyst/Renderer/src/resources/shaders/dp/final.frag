#version 400

#pragma include("fog.glsl")

// viewport dimension
uniform float invWidth;
uniform float invHeight;

// projection
uniform bool ortho;

// eye coordinates of frustum
uniform float zNear;
uniform float zFar;
uniform float rightNear;
uniform float topNear;

uniform sampler2DMS backColorTex;
uniform sampler2DMS backDepthTex;
uniform sampler2DMS transparentColorTex;
uniform sampler2DMS transparentDepthTex;
uniform sampler2DMS frontDepthTex;

out vec4 fragColor;

void main(void) {
    vec3 avgColor = vec3(0.0, 0.0, 0.0);
    ivec2 texCoord = ivec2(gl_FragCoord.xy);
    
    int s = gl_SampleID;
    //for (int s = 0; s < 4; s++) {
        vec4 backColor = texelFetch(backColorTex, texCoord, s);
        vec4 transparentColor = texelFetch(transparentColorTex, texCoord, s);
        avgColor += mix(backColor.rgb, transparentColor.rgb, transparentColor.a);
    //}
    //avgColor = avgColor / 4.0;

    // compute fog
    float backDepth = texelFetch(backDepthTex, texCoord, s).r;
    float transparentDepth = texelFetch(transparentDepthTex, texCoord, s).r;
    float depth = min(backDepth, transparentDepth);

    vec2 ndc;
    vec3 eye;
    
    ndc.x = ((gl_FragCoord.x * invWidth) - 0.5) * 2.0;
    ndc.y = ((gl_FragCoord.y * invHeight) - 0.5) * 2.0;

    eye.z = 2.0 * depth - 1.0;
    if (ortho) {
        eye.z = -(zFar - zNear) / 2.0 * eye.z - (zFar + zNear) / 2.0;
        eye.x = rightNear * ndc.x;
	eye.y = topNear * ndc.y;
    } else {
        // perspective
        eye.z = 2.0 * zNear * zFar / (zFar + zNear - eye.z * (zFar - zNear));
        eye.x = (-ndc.x * eye.z) * rightNear / zNear;
        eye.y = (-ndc.y * eye.z) * topNear / zNear;
    }

    float fogFactor = linearFog(length(eye));
    float frontDepth = texelFetch(frontDepthTex, texCoord, s).r;

    if (frontDepth < depth) {
        // fragment will receive less fog
        fogFactor *= 0.5;
    }
    //if (noFogDepth < 1.0 && depth >= 1.0) {
    //    fogFactor = 0.0;
    //}

    fragColor.rgb = /*vec3(fogFactor, 0.0, 0.0)*/ avgColor;
    fragColor.a = 1.0 - fogFactor;
}