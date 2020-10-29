/*
 * Functions defined in this file can be included by other shaders in the whole
 * application.
 */

in float fogCoord;

float linearFog(float depth);

vec3 applyFog(vec3 color);

vec4 applyFogToAlpha(vec3 color);

vec4 applyFogToAlpha(vec4 color);