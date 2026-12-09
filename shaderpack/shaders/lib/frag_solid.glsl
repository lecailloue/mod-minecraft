// ============================================================================
//  Fragment commun aux surfaces eclairees.
//  Avant l'include : #define ALPHA_CUT <seuil>, et au besoin NO_SHADOW.
// ============================================================================

uniform sampler2D gtexture;
uniform sampler2D shadowtex0;
uniform sampler2D shadowtex1;
uniform sampler2D shadowcolor0;

uniform mat4 gbufferModelViewInverse;
uniform vec3 sunPosition;
uniform vec3 shadowLightPosition;
uniform vec3 skyColor;
uniform vec3 fogColor;
uniform float rainStrength;
uniform float frameTimeCounter;

varying vec4 vColor;
varying vec2 vUv;
varying vec2 vLm;
varying vec3 vNormal;
varying vec3 vWorld;
varying vec3 vShadow;

#include "/lib/shadowmap.glsl"

#ifndef ALPHA_CUT
#define ALPHA_CUT 0.1
#endif

vec3 sunDirWorld() { return normalize(mat3(gbufferModelViewInverse) * sunPosition); }

/** eclaire une couleur d'album avec le soleil, le ciel et les torches */
vec3 shadeSurface(vec3 albedo, vec3 normalView, float bias, out vec3 emissive) {
    float mordor = mordorAmount(skyColor, fogColor);
    float morgul = morgulAmount(fogColor);
    vec3 sunDir = sunDirWorld();
    Daylight D = daylight(sunDir, rainStrength, mordor, morgul);

    vec3 n = normalize(normalView);
    vec3 l = normalize(shadowLightPosition);
    float ndl = max(dot(n, l), 0.0);

    float lmBlock = saturate((vLm.x - 0.03) / 0.95);
    float lmSky   = saturate((vLm.y - 0.03) / 0.95);

    vec3 shade = vec3(1.0);
#ifndef NO_SHADOW
    if (ndl > 0.0) shade = shadowAt(vShadow, bias);
#endif
    // a l'interieur d'une grotte le soleil n'entre pas, quoi qu'en dise la carte d'ombres
    float outdoor = smoothstep(0.08, 0.42, lmSky);

    vec3 direct = D.sun * ndl * shade * outdoor * (1.0 - rainStrength * 0.7);
    // le ciel eclaire surtout ce qui regarde vers le haut
    float skyFacing = 0.55 + 0.45 * (normalize(mat3(gbufferModelViewInverse) * n).y * 0.5 + 0.5);
    vec3 ambient = D.ambient * (0.14 + 0.86 * lmSky * lmSky) * skyFacing;
    vec3 block = D.block * lmBlock * lmBlock * 1.75;

    emissive = albedo * (saturate(luma(albedo) - 0.76) * 1.6 + saturate(lmBlock - 0.86) * 2.2);
    return albedo * (direct + ambient + block);
}
