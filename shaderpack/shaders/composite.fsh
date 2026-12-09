#version 120
// ============================================================================
//  Brouillard aerien et rayons de soleil.
//  Le brouillard ne tire pas vers une couleur fixe mais vers le ciel qu'on
//  regarde : c'est ce qui donne la profondeur aux lointains. En Mordor ce ciel
//  est orange sombre, donc la distance s'y noie dans la cendre toute seule.
// ============================================================================
#include "/lib/common.glsl"

#define GODRAY_SAMPLES 22
#define GODRAY_DECAY   0.962

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D depthtex0;

uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferModelViewInverse;

uniform vec3 sunPosition;
uniform vec3 skyColor;
uniform vec3 fogColor;
uniform float rainStrength;
uniform float frameTimeCounter;
uniform float far;
uniform float blindness;
uniform int isEyeInWater;

varying vec2 vUv;

vec3 viewFromDepth(vec2 uv, float depth) {
    vec4 ndc = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 v = gbufferProjectionInverse * ndc;
    return v.xyz / v.w;
}

void main() {
    vec3 color = texture2D(colortex0, vUv).rgb;
    float depth = texture2D(depthtex0, vUv).x;

    float mordor = mordorAmount(skyColor, fogColor);
    float morgul = morgulAmount(fogColor);
    vec3 sunDir = normalize(mat3(gbufferModelViewInverse) * sunPosition);

    vec3 viewPos = viewFromDepth(vUv, depth);
    vec3 worldDir = normalize(mat3(gbufferModelViewInverse) * viewPos);
    float dist = length(viewPos);

    // ------------------------------------------------- brouillard aerien
    if (depth < 1.0) {
        vec3 air = skyAt(normalize(vec3(worldDir.x, max(worldDir.y, -0.08), worldDir.z)),
                         sunDir, rainStrength, mordor, morgul, frameTimeCounter);

        float density = 1.0 / max(60.0, far * 0.75);
        density *= 1.0 + rainStrength * 1.6;
        density *= 1.0 + mordor * 2.4;                       // l'air du Mordor est epais
        density *= 1.0 + morgul * 3.0;                       // et celui de Morgul encore plus
        float fogAmt = 1.0 - exp(-dist * density);
        fogAmt = saturate(fogAmt * (0.85 + 0.35 * mordor + 0.45 * morgul));

        if (isEyeInWater == 1) {
            air = vec3(0.045, 0.14, 0.20);
            fogAmt = saturate(1.0 - exp(-dist * 0.09));
        } else if (isEyeInWater == 2) {
            air = vec3(1.0, 0.32, 0.05);
            fogAmt = saturate(1.0 - exp(-dist * 1.4));
        }
        color = mix(color, air, fogAmt);
    }

    // ------------------------------------------------- rayons de lumiere
    vec4 sunClip = gbufferProjection * vec4(sunPosition, 1.0);
    if (sunClip.w > 0.0 && isEyeInWater == 0) {
        vec2 sunUv = (sunClip.xy / sunClip.w) * 0.5 + 0.5;
        // on coupe doucement quand le soleil sort du cadre, sinon les rayons sautent
        vec2 off = max(abs(sunUv - 0.5) - 0.5, vec2(0.0));
        float onScreen = saturate(1.0 - length(off) * 3.0);

        if (onScreen > 0.001) {
            vec2 delta = (sunUv - vUv) * (0.62 / float(GODRAY_SAMPLES));
            vec2 coord = vUv + delta * hash12(gl_FragCoord.xy + frameTimeCounter * 60.0);
            float weight = 1.0;
            vec3 acc = vec3(0.0);
            for (int i = 0; i < GODRAY_SAMPLES; i++) {
                coord += delta;
                float d = texture2D(depthtex0, coord).x;
                if (d >= 1.0) acc += texture2D(colortex0, coord).rgb * weight;
                weight *= GODRAY_DECAY;
            }
            acc /= float(GODRAY_SAMPLES);

            float strength = 0.55 * onScreen * (1.0 - rainStrength * 0.6);
            vec3 tint = vec3(1.0, 0.93, 0.80);
            tint = mix(tint, vec3(1.0, 0.42, 0.16), mordor);
            tint = mix(tint, vec3(0.40, 1.0, 0.55), morgul);
            color += acc * tint * strength;
        }
    }

    // ------------------------------------------------- la cendre du Mordor
    if (mordor > 0.01) {
        float h = fbm(worldDir.xz * 3.0 + vec2(frameTimeCounter * 0.05, frameTimeCounter * 0.02));
        color += vec3(0.16, 0.055, 0.02) * mordor * (0.35 + 0.65 * h) * saturate(dist / 90.0);
    }
    if (blindness > 0.0) color *= 1.0 - blindness;

    gl_FragData[0] = vec4(color, 1.0);
}
