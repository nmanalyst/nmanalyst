uniform vec4 color;
uniform sampler2D glyphTex;

// thresholding by alpha
uniform float minAlpha;

in vec2 tc;

out vec4 fragColor;

void main() {
    float gray = texture(glyphTex, tc).r;
    
    // alpha test
    if (gray < minAlpha) {
        discard;
    }
    
    fragColor = vec4(gray * color);
}
