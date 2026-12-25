#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec2 uv;
in vec4 col;
in vec3 eye;

out vec4 fragColor;

void main() {
    int f = int(ModelOffset.y + 0.5);
    if ((f & 16) != 0 && !gl_FrontFacing) discard;
    if ((f & 32) != 0 && gl_FrontFacing) discard;
    vec4 c = texture(Sampler0, uv) * col;
    if (c.a <= ModelOffset.x) discard;
    if ((f & 8) != 0) c = apply_fog(c, fog_spherical_distance(eye), fog_cylindrical_distance(eye), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
    fragColor = c;
}
