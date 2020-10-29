#version 130

uniform mat4 modelViewTranspose;
uniform mat4 modelViewProjection;

in vec4 sphereInfo;
in vec4 vertex;

void main() {
    float x = sphereInfo.x;
    float y = sphereInfo.y;
    float r = sphereInfo.z;
    float test = x * x + y * y;
    
    if (test > 1.0) {
        discard;
    }
    
    float nz = sqrt(1.0 - test);
    vec3 n = vec3(x, y, nz);
    vec4 tn = vec4(n, 0);
    tn = modelViewTranspose * tn;
    vec4 pos = vertex + tn * r;
    pos.w = 1.0;
    pos = modelViewProjection * pos;
    
    gl_FragDepth = 0.5 * (1.0 + pos.z / pos.w);
}
