#version 120

varying vec3 norm; 
varying vec3 vPos;

uniform vec3 positions[batchSize*4];
uniform vec3 yDirections[batchSize*4];

uniform float curvature;

vec3 calcTangent(vec3 prev, vec3 next, float x) {
    vec3 f;
    f = next - prev;

    f = f * curvature;

    return f;
}

vec3 hermiteInterpolate(vec3 start, vec3 end, vec3 prev, vec3 next, float t) {
    vec3 tgStart = calcTangent(prev, end, t);
    vec3 tgEnd = calcTangent(start, next, t);

    float k0 = 2*t*t*t - 3*t*t + 1;
    float k1 = t*t*t - 2*t*t + t;
    float k2 = -2*t*t*t + 3*t*t;
    float k3 = t*t*t - t*t;

    return k0*start + k1*tgStart + k2*end + k3*tgEnd;
}

vec3 hermiteInterpolateDerivate(vec3 start, vec3 end, vec3 prev, vec3 next, float t) {
    vec3 tgStart = calcTangent(prev, end, t);
    vec3 tgEnd = calcTangent(start, next, t);

    float k0 = 6*t*t - 6*t;
    float k1 = 3*t*t - 4*t + 1;
    float k2 = -6*t*t + 6*t;
    float k3 = 3*t*t - 2*t;

    return k0*start + k1*tgStart + k2*end + k3*tgEnd;
}

void main()
{
    int i = int(gl_MultiTexCoord0.x);

    vec3 pos[4];
    vec3 yDirs[4];

    for (int k=0; k<4; k++) {
        pos[k] = positions[4*i+k];
        yDirs[k] = yDirections[4*i+k];
    }
    
    float t = 1.0 - (gl_Vertex.x * 0.5 + 0.5);
	
    vec3 iPos = hermiteInterpolate(pos[1], pos[2], pos[0], pos[3], t);
    vec3 xDir = normalize(hermiteInterpolateDerivate(pos[1], pos[2], pos[0], pos[3], t));
    vec3 yDir = normalize(hermiteInterpolate(yDirs[1], yDirs[2], yDirs[0], yDirs[3], t));
    vec3 zDir = normalize(cross(xDir, yDir));
    yDir = normalize(cross(xDir, zDir));

    mat4 transf = mat4(
        0.0, 0.0, 0.0, 0.0,
        yDir.x, yDir.y, yDir.z, 0.0,
        zDir.x, zDir.y, zDir.z, 0.0, 
        iPos.x, iPos.y, iPos.z, 1.0
    );

    mat3 transfN = mat3(
        xDir.x, xDir.y, xDir.z, 
        yDir.x, yDir.y, yDir.z, 
        zDir.x, zDir.y, zDir.z
    );

    vec4 vert = transf*gl_Vertex;
    vPos = (gl_ModelViewMatrix * vert).xyz;
    norm = gl_NormalMatrix*(transfN*gl_Normal);
	
    gl_Position = gl_ModelViewProjectionMatrix * vert;

    gl_ClipVertex = gl_ModelViewMatrix * vert;
}