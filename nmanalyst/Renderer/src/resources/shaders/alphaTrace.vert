#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

uniform vec3 positions[batchSize];
uniform float materialCount;
uniform vec3 colors[batchSize];

in float objectID;

out vec3 v;
out float materialId1;
out float materialId2;
out float matCoef;
out vec3 col;
out float fogCoord;

void main() {
    int i = int(g_ID);

    col = colors[2*i+1];
    vec3 fst = positions[2*i];
    vec3 sec = positions[2*i+1];

    vec3 dir = sec - fst;
    vec3 up = vec3(-dir.y, dir.x, 0);

    up = normalize(up);
    vec3 dirN = normalize(dir);
    vec3 cr = cross(dirN, up);

    mat4 matM;

    matM[0][0] = dir.x;
    matM[0][1] = dir.y;
    matM[0][2] = dir.z;
    matM[0][3] = 0.0;

    matM[1][0] = up.x;
    matM[1][1] = up.y;
    matM[1][2] = up.z;
    matM[1][3] = 0.0;

    matM[2][0] = cr.x;
    matM[2][1] = cr.y;
    matM[2][2] = cr.z;
    matM[2][3] = 0.0;

    matM[3][0] = fst.x;
    matM[3][1] = fst.y;
    matM[3][2] = fst.z;
    matM[3][3] = 1.0;

    vec4 realv = matM * vec4(g_Position, 1.0);

    v = vec3(g_ModelViewMatrix * realv);
    gl_Position = g_ModelViewProjectionMatrix * realv;
    vec4 eyePos = g_ModelViewMatrix * realv;
    fogCoord = length(eyePos.xyz);

    clipVertex(eyePos.xyz);
}
