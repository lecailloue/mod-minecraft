#version 120
#include "/lib/common.glsl"
varying vec4 vColor;
varying vec2 vUv;
void main() {
    gl_Position = ftransform();
    vColor = gl_Color;
    vUv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).st;
}
