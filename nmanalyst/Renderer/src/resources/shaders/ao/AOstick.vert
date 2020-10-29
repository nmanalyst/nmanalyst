#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

uniform vec3 positions[batchSize];
uniform vec2 aoCoords[batchSize/2];
uniform vec3 colors[batchSize];
uniform float stickRadiusScales[batchSize/2];

out vec3 v;
out vec3 normal;
out vec2 texCoordOffset;
out vec3 basePos;

out float colorT;
out vec3 color1;
out vec3 color2;
out float fogCoord;

void main() {
    int i = int(g_ID);
    
    vec3 fst = positions[2*i];
    vec3 sec = positions[2*i+1];

    vec3 dir = sec - fst;
    vec3 nd = normalize(dir);

    vec3 b0;
    if (abs(nd.x) < abs(nd.y)) {
        b0.x = 0.0;
        b0.y = nd.z;
        b0.z = -nd.y;
    } else {
        b0.x = -nd.z;
        b0.y = 0.0;
        b0.z = nd.x;
    }
    b0 = normalize(b0);
    vec3 b1 = cross(nd, b0);

    // different cylinder orientation
    float rscale = stickRadiusScales[i];
    vec4 pos = vec4(g_Position.y * rscale, g_Position.z * rscale, g_Position.x, 1.0);
    basePos = pos.xyz;
    basePos.z = clamp(basePos.z * scaleS + offsetS, 0.0, 1.0);

    if(basePos.x == 0.0 && basePos.y ==0.0) basePos.x = 1.0;
    basePos.xy = normalize(basePos.xy);
    
    mat4 matM;
    matM[0][0] = b0.x* bondWidth;
    matM[0][1] = b0.y* bondWidth;
    matM[0][2] = b0.z* bondWidth;
    matM[0][3] = 0.0;
    
    matM[1][0] = b1.x * bondWidth;
    matM[1][1] = b1.y * bondWidth;
    matM[1][2] = b1.z * bondWidth;
    matM[1][3] = 0.0;

    matM[2][0] = dir.x * scaleS;
    matM[2][1] = dir.y * scaleS;
    matM[2][2] = dir.z * scaleS;
    matM[2][3] = 0.0;

    matM[3][0] = fst.x + offsetS*(sec.x - fst.x); 
    matM[3][1] = fst.y + offsetS*(sec.y - fst.y); 
    matM[3][2] = fst.z + offsetS*(sec.z - fst.z); 
    matM[3][3] = 1.0;
    
    mat3 matN;
    matN[0][0] = b0.x; matN[0][1] = b0.y; matN[0][2] = b0.z; 
    matN[1][0] = b1.x; matN[1][1] = b1.y; matN[1][2] = b1.z; 
    matN[2][0] = nd.x; matN[2][1] = nd.y; matN[2][2] = nd.z;
    
    vec4 realv = matM * pos;
    gl_Position = g_ModelViewProjectionMatrix * realv;
    fogCoord = length((g_ModelViewMatrix * realv).xyz);

    vec3 n = vec3(g_Normal.y, g_Normal.z, g_Normal.x);
    normal = normalize(g_NormalMatrix * (matN * n));
    texCoordOffset = aoCoords[i];

    colorT = g_Position.x * scaleS + offsetS;
    color1 = colors[2*i];
    color2 = colors[2*i+1];

    vec4 fv = g_ModelViewMatrix * realv;
    v = fv.xyz;

    clipVertex(v);
}
