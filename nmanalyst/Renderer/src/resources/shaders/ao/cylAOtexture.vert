#version 130

in vec3 aoPosition;
in vec3 aoNormal;
in vec4 aoTexCoord;

// for transforming to specific cylinder space
out vec3 offset;
out mat3 cylMat;

// coordinates for the AO texture and parameter space 
out vec2 sourceCoord;
out vec2 paramSpace;
out float fogCoord; // read by lib/fog.frag, linked into every program; 0.0 means no fog

void main() {
    fogCoord = 0.0;
    gl_Position = vec4(aoTexCoord.xy, 0.0, 1.0);
    paramSpace = aoTexCoord.zw;
    vec3 d = aoNormal.xyz - aoPosition.xyz;
    vec3 dir = d;
    d = normalize(d);
    vec3 b0;
    // must match the program code!
    if (abs(d.x) < abs(d.y)) {
        b0.x = 0.0;
        b0.y = d.z;
        b0.z = -d.y; 
    } else {
        b0.x = -d.z;
        b0.y = 0.0;
        b0.z = d.x;
    }
    b0 = normalize(b0);
    vec3 b1 = cross(d, b0);

    cylMat = mat3(b0, b1, dir);
    offset = aoPosition.xyz;

    sourceCoord = 0.5 * aoTexCoord.xy + 0.5;
}
