#version 120
#define ALPHA_CUT 0.05
#include "/lib/common.glsl"
#include "/lib/frag_solid.glsl"

uniform int entityId;
uniform vec4 entityColor;

/* DRAWBUFFERS:01 */
void main() {
    vec4 albedo = texture2D(gtexture, vUv) * vColor;
    if (albedo.a < ALPHA_CUT) discard;
    albedo.rgb = mix(albedo.rgb, entityColor.rgb, entityColor.a);   // clignotement des degats

    vec3 emissive;
    vec3 col = shadeSurface(albedo.rgb, vNormal, SHADOW_BIAS, emissive);

    // ------------------------------------------------- l'Oeil de Sauron
    // Il ne recoit pas la lumiere : il la fait. Le halo que le mod dessine autour
    // de lui est capte ici a pleine puissance, et c'est le flou de composite2 qui
    // en fait une aura qui deborde dans le ciel.
    if (entityId == 10001) {
        float heat = saturate(luma(albedo.rgb) * 1.3);
        vec3 fire = albedo.rgb * vec3(1.35, 0.45, 0.16) * (0.7 + 1.9 * heat);
        col = fire;
        emissive = fire * (1.1 + 2.6 * heat);
    }
    // ------------------------------------------------- les spectres de Morgul
    else if (entityId == 10002) {
        vec3 pale = albedo.rgb * vec3(0.45, 1.25, 0.65);
        col = mix(col, pale, 0.55);
        emissive += pale * 0.55 * saturate(luma(albedo.rgb) - 0.35);
    }

    gl_FragData[0] = vec4(col, albedo.a);
    gl_FragData[1] = vec4((emissive) * EMIT_SCALE, 1.0);
}
