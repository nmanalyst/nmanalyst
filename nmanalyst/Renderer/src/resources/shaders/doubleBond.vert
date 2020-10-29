#version 120

uniform vec3 positions[batchSize];
uniform vec3 colors[batchSize];

varying float colorT;
varying vec3 color1;
varying vec3 color2;
varying float fogCoord;

void main()
{
    int i = int(gl_MultiTexCoord0.x);
    
    colorT = gl_Vertex.x;
    color1 = colors[2*i];
    color2 = colors[2*i+1];

    vec4 fst = gl_ModelViewMatrix * vec4(positions[2*i], 1.0);
    vec4 sec = gl_ModelViewMatrix * vec4(positions[2*i+1], 1.0);

    vec4 dir = sec - fst;
    //vec4 avg = (fst+sec)/2;
    vec3 cam = vec3(0,0,-1);

    vec3 cr = normalize(cross(dir.xyz, cam));

    mat4 transf = mat4(
        dir.x, dir.y, dir.z, dir.w,
        cr.x,  cr.y,  cr.z,  0,
        cam.x, cam.y, cam.z, 0, 
        fst.x, fst.y, fst.z, fst.w
    );

    vec4 vPos = transf * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * vPos;
    fogCoord = length(vPos);

    gl_ClipVertex = vPos;
}
