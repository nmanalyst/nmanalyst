#version 130

#pragma include("attrib.glsl")
#pragma include("clipping.glsl")
#pragma include("transform.glsl")

uniform vec3 positions[batchSize*4];
uniform vec3 yDirections[batchSize*4];
uniform vec3 colors[batchSize*4];

uniform int colorBySS;

out vec3 norm; 
out vec3 vPos;
out vec3 color;
out float fogCoord;

vec3 BSplineInterpolate(vec3 points[4], float t) {
    float k0 = (pow(1-t, 3.0))/6.0;
    float k1 = (3*t*t*t - 6*t*t + 4)/6.0;
    float k2 = (-3*t*t*t + 3*t*t + 3*t + 1)/6.0;
    float k3 = (t*t*t)/6.0;

    return k0*points[0] + k1*points[1] + k2*points[2] + k3*points[3];
}

vec3 BSplineInterpolateDerivation(vec3 points[4], float t) {
    float k0 = (-3*pow(1-t, 2.0))/6.0;
    float k1 = (9*t*t - 12*t)/6.0;
    float k2 = (-9*t*t + 6*t + 3)/6.0;
    float k3 = (3*t*t)/6.0;

    return k0*points[0] + k1*points[1] + k2*points[2] + k3*points[3];
}

void main() {
    int i = int(g_ID);

    vec3 pos[4];
    vec3 yDirs[4];
    vec3 clrs[4];

    for (int k=0; k < 4; k++) {
        pos[k] = positions[4 * i + k];
        yDirs[k] = yDirections[4 * i + k];
        if (colorBySS == 0) {
            clrs[k] = colors[4 * i + k];
        }
    }
    
    float t = 1.0 - (g_Position.x * 0.5 + 0.5);
	
    vec3 iPos = BSplineInterpolate(pos, t);
    vec3 xDir = normalize(BSplineInterpolateDerivation(pos, t));
    vec3 yDir = normalize(BSplineInterpolate(yDirs, t));
    vec3 zDir = normalize(cross(xDir, yDir));
    yDir = normalize(cross(xDir, zDir));

    if (colorBySS == 0) {
        color = BSplineInterpolate(clrs, t);
    }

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

    vec4 vert = transf * vec4(g_Position, 1.0);
    vPos = (g_ModelViewMatrix * vert).xyz;
    norm = g_NormalMatrix * (transfN * g_Normal);

    gl_Position = g_ModelViewProjectionMatrix * vert;
    fogCoord = length(vPos);

    clipVertex(vPos);
}