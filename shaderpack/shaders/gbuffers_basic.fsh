#version 120
#include "/lib/common.glsl"
varying vec4 vColor;
/* DRAWBUFFERS:01 */
void main() {
    gl_FragData[0] = vColor;
    gl_FragData[1] = vec4(0.0);
}
