#version 330
#extension GL_ARB_separate_shader_objects : require

// OpenClient Game Sky (same look as the 1.8.9 client): Swirl, or Gradient with twinkling stars.
layout(std140) uniform OcSky {
    vec4 C0;      // top of the sky
    vec4 C1;      // middle
    vec4 C2;      // near the ground
    vec4 Params;  // x = brightness, y = time, z = stars on, w = style (0 swirl, 1 gradient)
};

layout(location = 0) in vec3 skyDir;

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
    vec3 c0 = C0.rgb, c1 = C1.rgb, c2 = C2.rgb;
    float amt = Params.x, time = Params.y;
    vec3 d = normalize(skyDir);
    float h = d.y;
    vec3 col;
    if (Params.w < 0.5) {
        float t = time * 0.06;
        vec2 uv = d.xz / (abs(h) + 0.55) * 1.1 + vec2(0.0, h * 0.6);
        vec2 q = vec2(fbm3(uv * 1.3 + vec2(0.0, t)), fbm3(uv * 1.3 + vec2(5.2, 1.3) - t));
        float f = fbm3(uv * 1.6 + 3.2 * q + vec2(t * 0.8, -t * 0.5)) * 1.07;
        col = mix(c0, c1, smoothstep(0.15, 0.75, f));
        col = mix(col, c2, smoothstep(0.55, 1.0, f * f * 1.7) * 0.85);
        float rib = pow(0.5 + 0.5 * sin(uv.x * 5.0 + f * 7.0 + t * 5.0), 7.0);
        col += c2 * rib * 0.22 * smoothstep(0.2, 0.9, f);
        col += c2 * pow(1.0 - clamp(abs(h), 0.0, 1.0), 5.0) * 0.12;
        col *= mix(1.0, 0.55, smoothstep(0.0, -0.5, h));
    } else {
        col = mix(c2, c1, smoothstep(-0.05, 0.35, h));
        col = mix(col, c0, smoothstep(0.3, 0.95, h));
        col = mix(col, c0 * 0.55, smoothstep(0.0, -0.6, h));
        if (Params.z > 0.5) {
            vec3 a = abs(d);
            vec2 sp = a.x > a.y && a.x > a.z ? d.yz / a.x : (a.y > a.z ? d.xz / a.y : d.xy / a.z);
            vec2 cell = floor(sp * 70.0 + vec2(a.x > a.y && a.x > a.z ? 300.0 : 0.0, a.y > a.z ? 600.0 : 0.0));
            float s = hash(cell);
            float tw = 0.55 + 0.45 * sin(time * 1.7 + s * 80.0);
            col += vec3(0.85, 0.9, 1.0) * step(0.992, s) * tw * smoothstep(0.08, 0.5, h);
        }
    }
    fragColor = vec4(col * amt, 1.0);
}
