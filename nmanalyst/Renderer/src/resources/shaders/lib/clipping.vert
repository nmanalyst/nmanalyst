#version 130

//uniform int g_ClipPlaneCount;
uniform vec4 g_ClipPlanes[g_MaxClipPlanes];

void clipVertex(vec3 pos) {
    for (int i = 0; i < g_MaxClipPlanes; i++) {
        gl_ClipDistance[i] = dot(g_ClipPlanes[i], vec4(pos, 1.0));
    }
}