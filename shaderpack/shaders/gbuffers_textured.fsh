#version 120
#include "/lib/common.glsl"
uniform sampler2D gtexture;
varying vec4 vColor;
varying vec2 vUv;
/* DRAWBUFFERS:01 */
void main() {
    vec4 c = texture2D(gtexture, vUv) * vColor;
    if (c.a < 0.01) discard;
    gl_FragData[0] = c;
    // les particules vives (braises, lucioles de Morgul) ont le droit de rayonner
    float glow = saturate(luma(c.rgb) - 0.72) * 1.4;
    gl_FragData[1] = vec4((c.rgb * glow) * EMIT_SCALE, c.a);
}
