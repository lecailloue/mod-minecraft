// ============================================================================
//  Lecture de la carte d'ombres.
//  A inclure APRES avoir declare shadowtex0, shadowtex1 et shadowcolor0.
//  shadowtex0 = tout ce qui bloque la lumiere ; shadowtex1 = seulement l'opaque.
//  Quand les deux ne sont pas d'accord, c'est qu'un bloc translucide (verre
//  teinte, eau, feuilles) est au milieu : on colore l'ombre au lieu de la noircir.
// ============================================================================

vec3 shadowAt(vec3 shadowPos, float bias) {
    if (shadowPos.x < 0.002 || shadowPos.x > 0.998 || shadowPos.y < 0.002 || shadowPos.y > 0.998) return vec3(1.0);

    float z = shadowPos.z - bias;
    vec2 texel = vec2(1.0 / float(shadowMapResolution));

    vec3 sum = vec3(0.0);
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            vec2 uv = shadowPos.xy + vec2(float(x), float(y)) * texel * SHADOW_SOFT;
            float opaque = texture2D(shadowtex1, uv).x;
            if (z < opaque) {
                float tout = texture2D(shadowtex0, uv).x;
                if (z < tout) {
                    sum += vec3(1.0);                       // rien devant : plein soleil
                } else {
                    vec4 tint = texture2D(shadowcolor0, uv);
                    sum += tint.rgb * tint.rgb * (1.0 - tint.a * 0.35) + 0.08;
                }
            }
        }
    }
    return sum / 9.0;
}
