#version 120
#define NO_SHADOW
#define ALPHA_CUT 0.1
#include "/lib/common.glsl"
#include "/lib/frag_solid.glsl"
/* DRAWBUFFERS:01 */
void main() {
    vec4 albedo = texture2D(gtexture, vUv) * vColor;
    if (albedo.a < ALPHA_CUT) discard;
    vec3 emissive;
    vec3 col = shadeSurface(albedo.rgb, vNormal, SHADOW_BIAS, emissive);
    gl_FragData[0] = vec4(col, albedo.a);
    gl_FragData[1] = vec4((emissive) * EMIT_SCALE, 1.0);
}
