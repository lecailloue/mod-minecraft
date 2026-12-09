// ============================================================================
//  Sommet commun aux surfaces eclairees (terrain, entites, main, eau).
//  Definir NO_SHADOW avant l'include pour les geometries dont la position
//  monde n'a pas de sens (la main tenue par le joueur).
// ============================================================================

uniform mat4 gbufferModelViewInverse;
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;

varying vec4 vColor;
varying vec2 vUv;
varying vec2 vLm;
varying vec3 vNormal;      // repere vue
varying vec3 vWorld;       // position relative a la camera
varying vec3 vShadow;      // coordonnees dans la carte d'ombres, deja en 0..1

void solidVertex() {
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * viewPos;

    vColor  = gl_Color;
    vUv     = (gl_TextureMatrix[0] * gl_MultiTexCoord0).st;
    vLm     = (gl_TextureMatrix[1] * gl_MultiTexCoord1).st;
    vNormal = normalize(gl_NormalMatrix * gl_Normal);
    vWorld  = (gbufferModelViewInverse * viewPos).xyz;

#ifdef NO_SHADOW
    vShadow = vec3(0.5, 0.5, -1.0);          // hors carte : toujours eclaire
#else
    vec3 sp = (shadowProjection * (shadowModelView * vec4(vWorld, 1.0))).xyz;
    vShadow = distortShadow(sp) * 0.5 + 0.5;
#endif
}
