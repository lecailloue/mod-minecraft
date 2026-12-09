#version 120
#include "/lib/common.glsl"

uniform mat4 gbufferModelViewInverse;
uniform vec3 sunPosition;
uniform vec3 skyColor;
uniform vec3 fogColor;
uniform float rainStrength;
uniform float frameTimeCounter;

varying vec3 vWorldDir;
varying vec4 vColor;

/* DRAWBUFFERS:01 */
void main() {
    vec3 dir = normalize(vWorldDir);
    vec3 sunDir = normalize(mat3(gbufferModelViewInverse) * sunPosition);
    float mordor = mordorAmount(skyColor, fogColor);
    float morgul = morgulAmount(fogColor);

    vec3 sky = skyAt(dir, sunDir, rainStrength, mordor, morgul, frameTimeCounter);
    gl_FragData[0] = vec4(sky, 1.0);
    // le halo du soleil et les etoiles ont le droit de deborder
    gl_FragData[1] = vec4((sky * saturate(luma(sky) - 0.55) * 1.6) * EMIT_SCALE, 1.0);
}
