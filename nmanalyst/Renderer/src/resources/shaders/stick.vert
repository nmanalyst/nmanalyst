#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

uniform vec3 positions[batchSize];
uniform vec3 colors[batchSize];
uniform float stickRadiusScales[batchSize/2];

out vec3 N;
out vec3 v;

out float colorT;
out vec3 color1;
out vec3 color2;
out float fogCoord;

void main() {
    int i = int(g_ID);

    colorT = g_Position.x * scaleS + offsetS;
    color1 = colors[2*i];
    color2 = colors[2*i+1];
    
    vec3 fst = positions[2*i];
    vec3 sec = positions[2*i+1];

    vec3 dir = sec - fst;
    vec3 up = vec3(-dir.y, dir.x, 0);
    
    up = normalize(up);
    vec3 dirN = normalize(dir);
    vec3 cr = cross(dirN, up);
    
    mat4 matM;
    matM[0][0] = dir.x * scaleS;
    matM[0][1] = dir.y * scaleS;
    matM[0][2] = dir.z * scaleS;
    matM[0][3] = 0.0;
    
    matM[1][0] = up.x * bondWidth;
    matM[1][1] = up.y * bondWidth;
    matM[1][2] = up.z * bondWidth;
    matM[1][3] = 0.0;

    matM[2][0] = cr.x * bondWidth;
    matM[2][1] = cr.y * bondWidth;
    matM[2][2] = cr.z * bondWidth;
    matM[2][3] = 0.0;

    matM[3][0] = fst.x + offsetS * (sec.x - fst.x); 
    matM[3][1] = fst.y + offsetS * (sec.y - fst.y); 
    matM[3][2] = fst.z + offsetS * (sec.z - fst.z); 
    matM[3][3] = 1.0;
    
    mat3 matN;
    matN[0][0] = dirN.x; matN[0][1] = dirN.y; matN[0][2] = dirN.z; 
    matN[1][0] = up.x;   matN[1][1] = up.y;   matN[1][2] = up.z; 
    matN[2][0] = cr.x;   matN[2][1] = cr.y;   matN[2][2] = cr.z;
    
    float rscale = stickRadiusScales[i];
    vec4 pos = vec4(g_Position.x, g_Position.y * rscale, g_Position.z * rscale, 1.0);
    vec4 realv = matM * pos;

    v = vec3(g_ModelViewMatrix * realv);  
    N = normalize(g_NormalMatrix * (matN * g_Normal));

    gl_Position = g_ModelViewProjectionMatrix * realv;
    vec4 eyePos = g_ModelViewMatrix * realv;
    fogCoord = length(eyePos.xyz);

    clipVertex(eyePos.xyz);

}