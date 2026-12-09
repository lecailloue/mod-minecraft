#version 120
#include "/lib/common.glsl"
uniform sampler2D gtexture;
uniform mat4 gbufferModelViewInverse;
uniform vec3 sunPosition;
uniform vec3 skyColor;
uniform vec3 fogColor;
uniform float rainStrength;
varying vec4 vColor;
varying vec2 vUv;
/* DRAWBUFFERS:01 */
void main() {
    vec4 c = texture2D(gtexture, vUv) * vColor;
    if (c.a < 0.01) discard;
    float mordor = mordorAmount(skyColor, fogColor);
    float morgul = morgulAmount(fogColor);
    vec3 sunDir = normalize(mat3(gbufferModelViewInverse) * sunPosition);
    Daylight D = daylight(sunDir, rainStrength, mordor, morgul);
    // les nuages prennent la couleur de la lumiere du moment
    c.rgb *= D.ambient * 1.7 + D.sun * 0.42;
    gl_FragData[0] = c;
    gl_FragData[1] = vec4((c.rgb * saturate(luma(c.rgb) - 0.7)) * EMIT_SCALE, c.a);
}
