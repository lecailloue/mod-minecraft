#version 120
#define ALPHA_CUT 0.01
#include "/lib/common.glsl"
#include "/lib/frag_solid.glsl"

uniform vec3 cameraPosition;

/** une houle courte croisee d'une longue : la normale suffit, on ne deplace pas la geometrie */
vec3 waveNormal(vec2 p, float t) {
    float e = 0.12;
    vec2 q = p * 0.55 + vec2(t * 0.09, t * 0.055);
    float h  = fbm(q) * 0.65 + fbm(p * 1.9 - vec2(t * 0.14, 0.0)) * 0.35;
    float hx = fbm(q + vec2(e, 0.0)) * 0.65 + fbm((p + vec2(e, 0.0)) * 1.9 - vec2(t * 0.14, 0.0)) * 0.35;
    float hz = fbm(q + vec2(0.0, e)) * 0.65 + fbm((p + vec2(0.0, e)) * 1.9 - vec2(t * 0.14, 0.0)) * 0.35;
    return normalize(vec3((h - hx) * 1.9, 1.0, (h - hz) * 1.9));
}

/* DRAWBUFFERS:01 */
void main() {
    vec4 albedo = texture2D(gtexture, vUv) * vColor;
    if (albedo.a < ALPHA_CUT) discard;

    vec3 nWorld = normalize(mat3(gbufferModelViewInverse) * vNormal);
    bool isSurface = nWorld.y > 0.85;                  // la surface, pas les parois

    // la houle ne sert qu'au reflet : l'eclairage diffus de l'eau doit rester lisse
    if (isSurface) nWorld = normalize(mix(nWorld, waveNormal(vWorld.xz + cameraPosition.xz, frameTimeCounter), 0.85));

    vec3 emissive;
    vec3 col = shadeSurface(albedo.rgb, vNormal, SHADOW_BIAS * 2.0, emissive);

    if (isSurface) {
        float mordor = mordorAmount(skyColor, fogColor);
        float morgul = morgulAmount(fogColor);
        vec3 sunDir = sunDirWorld();
        Daylight D = daylight(sunDir, rainStrength, mordor, morgul);

        vec3 viewDir = normalize(vWorld);               // de la camera vers le fragment
        vec3 refl = reflect(viewDir, nWorld);
        refl.y = abs(refl.y);
        vec3 sky = skyAt(refl, sunDir, rainStrength, mordor, morgul, frameTimeCounter);

        float fres = pow(1.0 - saturate(dot(-viewDir, nWorld)), 4.0);
        float amount = 0.18 + 0.72 * fres;
        col = mix(col, sky, amount);

        // le reflet du soleil sur l'eau : une tache longue et vive
        float spec = pow(max(dot(refl, sunDir), 0.0), 220.0);
        vec3 glint = D.sun * spec * 3.2;
        col += glint;
        emissive += glint * 0.6;

        albedo.a = mix(albedo.a, 1.0, fres * 0.6);
    }

    gl_FragData[0] = vec4(col, albedo.a);
    gl_FragData[1] = vec4((emissive) * EMIT_SCALE, 1.0);
}
