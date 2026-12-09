#version 120
// ============================================================================
//  Composition finale : on ajoute l'aura, on ramene la lumiere dans l'ecran
//  (tonemap), puis on etalonne l'image. C'est ici que le Mordor devient rouge
//  et Minas Morgul verte, pour de bon.
// ============================================================================
#include "/lib/common.glsl"

#define BLOOM_STRENGTH  0.72  // [0.0 0.2 0.4 0.55 0.72 0.9 1.2 1.6]
#define EXPOSURE        1.00  // [0.7 0.85 1.0 1.12 1.25 1.4 1.6]
#define VIGNETTE        0.38  // [0.0 0.15 0.25 0.38 0.55 0.75]

// Ces lignes-ci doivent rester dans un fichier de programme : Iris les lit puis les
// retire avant de compiler, ce qu'il ne fait pas dans un #include.
const int   shadowMapResolution     = 2048;    // [512 1024 2048 4096] egal a SHADOW_RES de lib/common.glsl
const float shadowDistance          = 160.0;   // [64.0 96.0 128.0 160.0 224.0 320.0]
const bool  shadowHardwareFiltering = false;
const float sunPathRotation         = -32.0;   // [-50.0 -40.0 -32.0 -20.0 0.0 20.0 32.0]
// RGBA16F n'est pas un identifiant GLSL : seul Iris le comprend, et il lit le
// fichier tel quel. Le compilateur, lui, s'etrangle dessus et refuse tout le pack.
// On le cache donc derriere un #if 0 : Iris lit la ligne, le compilateur la saute.
// Si une version d'Iris ne la lisait pas, les tampons retomberaient en 8 bits par
// composante : c'est pour cela que l'aura est rangee divisee par quatre (EMIT_SCALE).
#if 0
const int colortex0Format = RGBA16F;
const int colortex1Format = RGBA16F;
const int colortex2Format = RGBA16F;
#endif

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform vec3 skyColor;
uniform vec3 fogColor;
uniform float nightVision;

varying vec2 vUv;

/** courbe filmique ACES : les hautes lumieres se tassent au lieu de bruler */
vec3 tonemap(vec3 x) {
    const float a = 2.51, b = 0.03, c = 2.43, d = 0.59, e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec3 color = texture2D(colortex0, vUv).rgb;
    vec3 bloom = texture2D(colortex1, vUv).rgb / EMIT_SCALE;

    float mordor = mordorAmount(skyColor, fogColor);
    float morgul = morgulAmount(fogColor);

    // ------------------------------------------------- l'aura
    // En Mordor elle est rouge et plus large ; autour de Morgul elle est verte.
    vec3 bloomTint = vec3(1.0);
    bloomTint = mix(bloomTint, vec3(1.45, 0.55, 0.22), mordor);
    bloomTint = mix(bloomTint, vec3(0.45, 1.35, 0.62), morgul);
    color += bloom * bloomTint * (BLOOM_STRENGTH * (1.0 + 0.6 * mordor + 0.5 * morgul));

    // ------------------------------------------------- exposition et courbe
    color *= EXPOSURE * (1.0 + nightVision * 1.4);
    color = tonemap(color);

    // ------------------------------------------------- etalonnage
    // Un peu de froid dans les ombres, un peu de chaud dans les lumieres :
    // c'est ce qui distingue une image de cinema d'une capture d'ecran.
    float l = luma(color);
    color = mix(color, color * vec3(0.92, 0.97, 1.08), (1.0 - l) * 0.45);
    color = mix(color, color * vec3(1.06, 1.01, 0.93), l * 0.35);
    color = mix(vec3(l), color, 1.12);                       // saturation

    // Mordor : plus rien de vert ni de bleu ne survit
    vec3 ash = vec3(l) * vec3(1.35, 0.62, 0.34);
    color = mix(color, mix(color, ash, 0.62), mordor);
    color = mix(color, color * vec3(1.18, 0.82, 0.68), mordor);

    // Morgul : une lumiere de cadavre, froide et verte
    vec3 corpse = vec3(l) * vec3(0.55, 1.30, 0.78);
    color = mix(color, mix(color, corpse, 0.58), morgul);

    // ------------------------------------------------- vignette
    vec2 d = vUv - 0.5;
    color *= 1.0 - dot(d, d) * VIGNETTE * (1.0 + mordor * 0.8 + morgul * 0.6);

    gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
