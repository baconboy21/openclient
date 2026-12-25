#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 uv;
layout(location = 1) in vec4 col;
layout(location = 2) in vec3 eye;

layout(location = 0) out vec4 fragColor;

/** Detailed pictures drawn small: looks at many spots inside one pixel, so nothing sparkles or looks blocky. */
vec4 pic(vec2 dx, vec2 dy, bool smoothly) {
    vec2 size = vec2(textureSize(Sampler0, 0));
    if (!smoothly || max(length(dx * size), length(dy * size)) <= 1.0) return textureLod(Sampler0, uv, 0.0);
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) {
        vec4 t = textureLod(Sampler0, uv + dx * ((float(i) + 0.5) / 4.0 - 0.5) + dy * ((float(j) + 0.5) / 4.0 - 0.5), 0.0);
        sum += vec4(t.rgb * t.a, t.a);
    }
    return sum.a <= 0.0 ? vec4(0.0) : vec4(sum.rgb / sum.a, sum.a / 16.0);
}

void main() {
    vec2 dx = dFdx(uv), dy = dFdy(uv);
    int f = int(ModelOffset.y + 0.5);
    if ((f & 16) != 0 && !gl_FrontFacing) discard;
    if ((f & 32) != 0 && gl_FrontFacing) discard;
    vec4 c = pic(dx, dy, (f & 64) != 0) * col;
    if (c.a <= ModelOffset.x) discard;
    if ((f & 8) != 0) c = apply_fog(c, fog_spherical_distance(eye), fog_cylindrical_distance(eye), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
    fragColor = c;
}
