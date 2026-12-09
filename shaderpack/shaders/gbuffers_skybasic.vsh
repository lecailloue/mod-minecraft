#version 120
#include "/lib/common.glsl"
uniform mat4 gbufferModelViewInverse;
varying vec3 vWorldDir;
varying vec4 vColor;
void main() {
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * viewPos;
    vWorldDir = (gbufferModelViewInverse * vec4(viewPos.xyz, 0.0)).xyz;
    vColor = gl_Color;
}
