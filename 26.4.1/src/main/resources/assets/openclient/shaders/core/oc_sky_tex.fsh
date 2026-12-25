#version 330
#extension GL_ARB_separate_shader_objects : require

// OpenClient Game Sky (same look as the 1.8.9 client): your picture wrapped around the sky, or the Nebula picture in your color.
layout(std140) uniform OcSky {
    vec4 C0;      // top of the sky
    vec4 C1;      // middle
    vec4 C2;      // near the ground
    vec4 Params;  // x = brightness, y = time, z = stars on, w = style (1 nebula picture, 2 your picture)
};

layout(location = 0) in vec3 skyDir;

uniform sampler2D Sampler0;

layout(location = 0) out vec4 fragColor;

float hash(vec2 p){ p = fract(p * vec2(0.1031, 0.1030)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x); }
float noise(vec2 p){
    vec2 i = floor(p); vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}
float fbm3(vec2 p){
    float v = 0.0; float a = 0.5;
    for (int i = 0; i < 3; i++) { v += a * noise(p); p = p * 2.03 + vec2(1.7, 9.2); a *= 0.5; }
    return v * 1.14;
}


void main() {
    float amt = Params.x, time = Params.y;
    vec3 d = normalize(skyDir);
    float h = d.y;
    vec3 col;
    if (Params.w > 1.5) {
        // your picture, wrapped all the way round like a panorama (top of the picture = straight up)
        float u = atan(-d.x, d.z) * 0.15915494;       // minus: seen from the inside, so your picture is not backwards
        if (u < 0.0) u += 1.0;
        float v = 0.5 - asin(clamp(h, -1.0, 1.0)) * 0.31830989;
        float edge = 0.5 / float(textureSize(Sampler0, 0).y);
        v = clamp(v, edge, 1.0 - edge);
        col = textureLod(Sampler0, vec2(u, v), 0.0).rgb * amt;
    } else {
        // Nebula: the cloud picture, slowly flowing, in your color
        vec3 c2 = C2.rgb;
        float t = time * 0.06;
        vec2 p = d.xz / (abs(h) + 0.55) * 1.1 + vec2(0.0, h * 0.6);
        vec2 q = vec2(fbm3(p * 1.3 + vec2(0.0, t)), fbm3(p * 1.3 + vec2(5.2, 1.3) - t));
        vec2 uv = vec2(atan(d.z, d.x) * 0.3183099 + t * 0.35, h * 0.55 + 0.5 + t * 0.12);
        uv += (q - 0.5) * 0.45;
        uv = abs(fract(uv * 0.5) * 2.0 - 1.0);
        vec2 edge = 0.5 / vec2(textureSize(Sampler0, 0));       // stay inside the picture, or its far side shows as a thin line
        uv = clamp(uv, edge, 1.0 - edge);
        vec3 tint = c2 / max(max(c2.r, c2.g), max(c2.b, 0.001));
        col = tint * textureLod(Sampler0, uv, 0.0).r * 1.6;
        col *= 0.8 + 0.5 * fbm3(p * 2.2 + 3.2 * q + vec2(t, -t));
        col += tint * pow(1.0 - clamp(abs(h), 0.0, 1.0), 5.0) * 0.18;
        col *= mix(1.0, 0.55, smoothstep(0.0, -0.5, h));
        col *= amt;
    }
    fragColor = vec4(col, 1.0);
}
