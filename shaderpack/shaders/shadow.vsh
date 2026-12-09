#version 120
#include "/lib/common.glsl"
varying vec2 vUv;
varying vec4 vColor;
void main() {
    vec4 pos = ftransform();                 // la projection d'ombre est orthographique : w vaut 1
    pos.xyz = distortShadow(pos.xyz);
    gl_Position = pos;
    vUv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).st;
    vColor = gl_Color;
}
