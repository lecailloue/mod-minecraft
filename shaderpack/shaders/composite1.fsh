#version 120
// Flou horizontal de ce qui doit rayonner. Le pas est large : c'est ce qui fait
// une aura qui deborde loin autour de l'Oeil, et pas un simple lisere.
#include "/lib/common.glsl"
uniform sampler2D colortex1;
uniform float viewWidth;
varying vec2 vUv;

const float W[6] = float[6](0.196, 0.175, 0.124, 0.070, 0.031, 0.011);

/* DRAWBUFFERS:2 */
void main() {
    float step = 3.2 / viewWidth;
    vec3 sum = texture2D(colortex1, vUv).rgb * W[0];
    for (int i = 1; i < 6; i++) {
        vec2 o = vec2(step * float(i), 0.0);
        sum += texture2D(colortex1, vUv + o).rgb * W[i];
        sum += texture2D(colortex1, vUv - o).rgb * W[i];
    }
    gl_FragData[0] = vec4(sum, 1.0);
}
