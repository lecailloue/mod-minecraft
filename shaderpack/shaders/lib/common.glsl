// ============================================================================
//  Les Anneaux de Cendre - fond commun a tous les programmes
//  Ciel, lumiere du jour, ombres, et les deux signaux qui disent au shader
//  ou il se trouve : le Mordor et Minas Morgul.
// ============================================================================

#define PI 3.1415926535

// --------------------------------------------------------------- reglages
#define SHADOW_DISTORT 0.86        // concentre la carte d'ombres pres du joueur
#define SHADOW_BIAS    0.00045
#define SHADOW_SOFT    1.4         // rayon du flou des ombres, en texels

// Iris ne lit (et ne retire) les directives « const int ...Format = RGBA16F » que
// dans le fichier du programme lui-meme, jamais dans un #include : mises ici elles
// arriveraient telles quelles au compilateur GLSL, pour qui RGBA16F n'existe pas,
// et tout le pack serait refuse. Elles vivent donc dans final.fsh. Seule la finesse
// de la carte d'ombres est reprise ici, parce que le calcul en a besoin : elle doit
// rester egale a shadowMapResolution de final.fsh.
#define SHADOW_RES 2048.0
// L'aura est rangee divisee par quatre pour tenir dans un tampon de 8 bits par
// composante au cas ou Iris n'aurait pas lu les formats ; final.fsh la remultiplie.
#define EMIT_SCALE 0.25

float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

float saturate(float x) { return clamp(x, 0.0, 1.0); }

// --------------------------------------------------------------- ou sommes-nous
// Le mod peint le ciel des biomes de cendre en rouge sombre ; aucun biome de
// vanilla n'a un ciel plus rouge que bleu, donc le signal est sans ambiguite.
// Le brouillard sert de second temoin, au cas ou skyColor manquerait : un
// brouillard a la fois rouge ET sombre n'existe qu'en Mordor (celui d'un
// coucher de soleil est rouge mais clair, d'ou le second facteur).
float mordorAmount(vec3 sky, vec3 fog) {
    float bySky = saturate((sky.r - sky.b) * 3.6);
    float byFog = saturate((fog.r - fog.b - 0.06) * 6.0) * saturate((0.34 - luma(fog)) * 7.0);
    return max(bySky, byFog);
}

// Pres de Minas Morgul le mod pousse le brouillard vers un vert franc que
// ni une foret ni un marais de vanilla ne produisent.
float morgulAmount(vec3 fog) {
    return saturate((fog.g - max(fog.r, fog.b) - 0.10) * 7.0);
}

// --------------------------------------------------------------- bruit
float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash12(i), b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0)), d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) { v += valueNoise(p) * a; p *= 2.03; a *= 0.5; }
    return v;
}

// --------------------------------------------------------------- lumiere du jour
// hauteur du soleil : 1 en plein jour, 0 la nuit, avec les deux crepuscules entre
float sunVisibility(vec3 sunDirWorld) { return saturate(sunDirWorld.y * 6.0 + 0.22); }

// 1 quand le soleil rase l'horizon : c'est la lumiere doree du matin et du soir
float horizonAmount(vec3 sunDirWorld) {
    return saturate(1.0 - abs(sunDirWorld.y) * 5.0) * saturate(sunDirWorld.y * 12.0 + 0.9);
}

struct Daylight {
    vec3 sun;        // lumiere directe
    vec3 ambient;    // lumiere du ciel
    vec3 block;      // lumiere des torches
};

Daylight daylight(vec3 sunDirWorld, float rain, float mordor, float morgul) {
    float day = sunVisibility(sunDirWorld);
    float gold = horizonAmount(sunDirWorld);

    // Ces valeurs se lisent apres la courbe filmique de final.fsh : la somme du
    // soleil et du ciel doit rester autour de 1,3, sinon toute surface claire brule.
    vec3 sunDay   = vec3(1.00, 0.97, 0.90) * 1.02;
    vec3 sunGold  = vec3(1.00, 0.56, 0.28) * 0.92;
    vec3 sunNight = vec3(0.24, 0.32, 0.52) * 0.20;

    vec3 ambDay   = vec3(0.40, 0.49, 0.62) * 0.34;
    vec3 ambGold  = vec3(0.46, 0.38, 0.38) * 0.30;
    vec3 ambNight = vec3(0.048, 0.060, 0.098);

    Daylight d;
    d.sun     = mix(sunNight, mix(sunDay, sunGold, gold), day);
    d.ambient = mix(ambNight, mix(ambDay, ambGold, gold), day);
    d.block   = vec3(1.00, 0.63, 0.31);

    // la pluie ecrase tout et rend la lumiere grise
    d.sun     = mix(d.sun, vec3(luma(d.sun)) * 0.45, rain);
    d.ambient = mix(d.ambient, vec3(luma(d.ambient)) * 1.10, rain * 0.7);

    // Mordor : le soleil ne perce plus qu'en cuivre terne, et l'air meme est chaud
    d.sun     = mix(d.sun, vec3(1.00, 0.40, 0.14) * 0.42, mordor);
    d.ambient = mix(d.ambient, vec3(0.30, 0.125, 0.065), mordor);

    // Minas Morgul : tout ce que la citadelle eclaire vire au vert de cadavre
    d.sun     = mix(d.sun, vec3(0.26, 0.52, 0.30) * 0.35, morgul);
    d.ambient = mix(d.ambient, vec3(0.085, 0.300, 0.165), morgul);
    d.block   = mix(d.block, vec3(0.42, 1.00, 0.56), morgul * 0.45);

    return d;
}

// --------------------------------------------------------------- le ciel
// Un degrade physique approche : horizon pale, zenith profond, halo autour du
// soleil, et les etoiles la nuit. En Mordor le bleu disparait completement.
vec3 skyAt(vec3 dir, vec3 sunDirWorld, float rain, float mordor, float morgul, float time) {
    float day = sunVisibility(sunDirWorld);
    float gold = horizonAmount(sunDirWorld);
    float up = saturate(dir.y);
    float horizon = pow(1.0 - up, 4.0);

    vec3 zenithDay  = vec3(0.17, 0.35, 0.72);
    vec3 horizDay   = vec3(0.62, 0.74, 0.92);
    vec3 zenithNight = vec3(0.012, 0.020, 0.052);
    vec3 horizNight  = vec3(0.045, 0.058, 0.105);

    vec3 zenith = mix(zenithNight, zenithDay, day);
    vec3 horiz  = mix(horizNight, horizDay, day);

    // le feu du couchant ne mord que le bas du ciel, et du cote du soleil
    float sunSide = saturate(dot(normalize(vec3(dir.x, 0.0, dir.z)), normalize(vec3(sunDirWorld.x, 0.0, sunDirWorld.z))));
    horiz = mix(horiz, vec3(1.00, 0.46, 0.22), gold * sunSide * 0.85);

    vec3 sky = mix(zenith, horiz, horizon);

    // halo autour du soleil
    float sunDot = saturate(dot(dir, sunDirWorld));
    sky += mix(vec3(0.0), vec3(1.00, 0.72, 0.42), pow(sunDot, 10.0) * 0.45 * day);
    sky += vec3(1.00, 0.88, 0.70) * pow(sunDot, 160.0) * 0.9 * day;

    // etoiles : on remplace celles de vanilla pour les garder sous notre controle
    if (day < 0.5 && up > 0.0) {
        vec2 sp = dir.xz / max(0.08, abs(dir.y)) * 7.0;
        float st = valueNoise(floor(sp * 14.0));
        float twinkle = 0.75 + 0.25 * sin(time * 2.1 + st * 90.0);
        float star = step(0.9955, hash12(floor(sp * 14.0))) * twinkle;
        sky += vec3(0.85, 0.88, 1.00) * star * (1.0 - day * 2.0) * saturate(up * 3.0);
    }

    // sous la pluie le ciel devient une plaque grise
    sky = mix(sky, vec3(luma(sky)) * vec3(0.92, 0.95, 1.0), rain * 0.85);

    // ------------------------------------------------- Mordor
    // un ciel bas, orange sombre, charge de cendre, plus noir au zenith
    vec3 mordorSky = mix(vec3(0.055, 0.018, 0.010), vec3(0.42, 0.14, 0.045), horizon);
    mordorSky += vec3(0.30, 0.09, 0.02) * pow(saturate(1.0 - up), 12.0);
    float soot = fbm(dir.xz / max(0.12, abs(dir.y) + 0.12) * 2.4 + vec2(time * 0.012, 0.0));
    mordorSky *= 0.72 + 0.55 * soot;
    sky = mix(sky, mordorSky, mordor);

    // ------------------------------------------------- Minas Morgul
    sky = mix(sky, mix(vec3(0.015, 0.045, 0.028), vec3(0.055, 0.26, 0.135), horizon), morgul * 0.85);

    return sky;
}

// --------------------------------------------------------------- ombres
vec3 distortShadow(vec3 pos) {
    float d = length(pos.xy);
    d = (1.0 - SHADOW_DISTORT) + d * SHADOW_DISTORT;
    return vec3(pos.xy / d, pos.z * 0.5);
}
