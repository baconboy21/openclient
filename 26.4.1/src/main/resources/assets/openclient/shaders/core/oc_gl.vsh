#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
layout(location = 3) in vec3 Normal;

uniform sampler2D Sampler2;

layout(location = 0) out vec2 uv;
layout(location = 1) out vec4 col;
layout(location = 2) out vec3 eye;

// ModelOffset: x = smallest see-through that still counts, y = switches.
// TextureMat: how the picture is moved, where in the light map, the two lamps.
void main() {
    int f = int(ModelOffset.y + 0.5);
    vec4 e = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * e;
    eye = e.xyz;
    vec3 n = normalize(mat3(ModelViewMat) * Normal + vec3(0.0, 1e-7, 0.0));
    vec2 t = UV0;
    if ((f & 2) != 0) {                       // shiny: the picture follows the direction (sphere map)
        vec3 r = reflect(normalize(e.xyz), n);
        float m = 2.0 * sqrt(r.x * r.x + r.y * r.y + (r.z + 1.0) * (r.z + 1.0));
        t = r.xy / max(m, 1e-4) + 0.5;
    }
    uv = mat2(TextureMat[0].xy, TextureMat[0].zw) * t + TextureMat[1].xy;
    vec4 c = Color * ColorModulator;
    if ((f & 1) != 0) {
        float l = TextureMat[2].w + 0.6 * max(0.0, dot(n, TextureMat[2].xyz)) + 0.6 * max(0.0, dot(n, TextureMat[3].xyz));
        c.rgb = min(c.rgb * l, vec3(1.0));
    }
    if ((f & 4) != 0) c.rgb *= texture(Sampler2, TextureMat[1].zw).rgb;
    col = c;
}
