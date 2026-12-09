#version 120
// Flou vertical, puis on range le resultat la ou final ira le chercher.
#include "/lib/common.glsl"
uniform sampler2D colortex2;
uniform float viewHeight;
varying vec2 vUv;

const float W[6] = float[6](0.196, 0.175, 0.124, 0.070, 0.031, 0.011);

/* DRAWBUFFERS:1 */
void main() {
    float step = 3.2 / viewHeight;
    vec3 sum = texture2D(colortex2, vUv).rgb * W[0];
    for (int i = 1; i < 6; i++) {
        vec2 o = vec2(0.0, step * float(i));
        sum += texture2D(colortex2, vUv + o).rgb * W[i];
        sum += texture2D(colortex2, vUv - o).rgb * W[i];
    }
    gl_FragData[0] = vec4(sum, 1.0);
}
