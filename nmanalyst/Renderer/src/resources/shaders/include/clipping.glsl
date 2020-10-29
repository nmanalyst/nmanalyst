/*
 * Uniform variables that hold clip plane equations.
 */

uniform int g_ClipPlaneCount;
uniform vec4 g_ClipPlanes[6];

void clipVertex(vec3 pos);