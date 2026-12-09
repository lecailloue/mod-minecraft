#version 120
#include "/lib/common.glsl"
uniform sampler2D gtexture;
varying vec2 vUv;
varying vec4 vColor;
void main() {
    vec4 c = texture2D(gtexture, vUv) * vColor;
    if (c.a < 0.1) discard;
    gl_FragData[0] = c;                      // la couleur sert aux ombres teintees
}
