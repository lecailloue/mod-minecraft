#version 120
#include "/lib/common.glsl"
uniform sampler2D gtexture;
uniform vec3 skyColor;
uniform vec3 fogColor;
varying vec4 vColor;
varying vec2 vUv;
/* DRAWBUFFERS:01 */
void main() {
    vec4 c = texture2D(gtexture, vUv) * vColor;
    if (c.a < 0.01) discard;
    float mordor = mordorAmount(skyColor, fogColor);
    float morgul = morgulAmount(fogColor);
    // en Mordor le soleil ne traverse plus : un disque de cuivre derriere la cendre
    c.rgb = mix(c.rgb, c.rgb * vec3(1.15, 0.34, 0.12) * 0.75, mordor);
    c.rgb = mix(c.rgb, c.rgb * vec3(0.45, 1.05, 0.60) * 0.70, morgul);
    gl_FragData[0] = c;
    gl_FragData[1] = vec4((c.rgb * 0.85) * EMIT_SCALE, c.a);
}
