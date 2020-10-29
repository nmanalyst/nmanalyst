#version 130

in vec3 color;

out vec4 fragColor;

void main() {
    //int x = (int) gl_FragCoord.x;
    //int y = (int) gl_FragCoord.y;
    //if ((x+y)%2 != 0) {
    //    discard;
    //}
    fragColor = vec4(color, 0.33);
    gl_FragDepth = 0.0;
}
