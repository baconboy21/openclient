#version 330
#extension GL_ARB_separate_shader_objects : require

// OpenClient title screen backgrounds (same programs as the 1.8.9 client): Swirl / Nebula, Space, Ocean sunset, Night city.
layout(std140) uniform OcMenu {
    vec4 C0;
    vec4 C1;
    vec4 C2;
    vec4 Params;   // x = brightness, y = time, z = width, w = height
    vec4 Extra;    // x = style (0 swirl, 4 space, 5 ocean, 6 city)
};

layout(location = 0) out vec4 fragColor;

// the picture is drawn upside down into its texture, so the menu can show it the normal way round
vec2 FC;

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
float fbm4(vec2 p){
    float v = 0.0; float a = 0.5;
    for (int i = 0; i < 4; i++) { v += a * noise(p); p = p * 2.03 + vec2(1.7, 9.2); a *= 0.5; }
    return v * 1.07;
}

vec3 swirl(vec2 res, float time) {
    vec3 c0 = C0.rgb, c1 = C1.rgb, c2 = C2.rgb;
    vec2 uv = FC / res.y;
    float t = time * 0.06;
    vec2 q = vec2(fbm3(uv * 1.3 + vec2(0.0, t)), fbm3(uv * 1.3 + vec2(5.2, 1.3) - t));
    float f = fbm4(uv * 1.6 + 3.2 * q + vec2(t * 0.8, -t * 0.5));
    vec3 col = mix(c0, c1, smoothstep(0.15, 0.75, f));
    col = mix(col, c2, smoothstep(0.55, 1.0, f * f * 1.7) * 0.85);
    float rib = pow(0.5 + 0.5 * sin(uv.x * 5.0 + f * 7.0 + t * 5.0), 7.0);
    col += c2 * rib * 0.22 * smoothstep(0.2, 0.9, f);
    col *= Params.x;
    vec2 p = FC / res;
    float vig = smoothstep(1.15, 0.25, length(p - 0.5) * 1.25);
    return col * (0.35 + 0.65 * vig);
}

vec3 space(vec2 res, float t) {
    vec2 uv = FC / res.y;
    vec3 col = vec3(0.012, 0.010, 0.040);
    vec2 q = uv * 1.2 + vec2(t * 0.012, 0.0);
    float n = fbm4(q * 1.5 + fbm3(q * 2.0 + t * 0.02));
    col += vec3(0.30, 0.06, 0.42) * smoothstep(0.45, 0.98, n);
    col += vec3(0.04, 0.16, 0.40) * smoothstep(0.55, 1.0, fbm3(q * 2.5 - t * 0.015 + 4.0));
    for (int L = 0; L < 3; L++) {
        float fl = float(L);
        vec2 p = (uv + vec2(t * 0.004 * (fl + 1.0), 0.0)) * (70.0 + fl * 45.0);
        vec2 id = floor(p); vec2 f = fract(p) - 0.5;
        float h = hash(id + fl * 17.0);
        if (h > 0.965) {
            vec2 o = vec2(hash(id + 3.1), hash(id + 7.7)) - 0.5;
            float d = length(f - o * 0.6);
            float tw = 0.55 + 0.45 * sin(t * 2.0 + h * 60.0);
            col += vec3(0.85, 0.92, 1.0) * tw * smoothstep(0.10, 0.0, d) * (0.45 + fl * 0.3);
        }
    }
    float ph = fract(t * 0.06);
    float seed = floor(t * 0.06);
    vec2 st = vec2(0.2 + hash(vec2(seed, 1.0)) * (res.x / res.y), 0.95 - hash(vec2(seed, 2.0)) * 0.3);
    vec2 dir = normalize(vec2(-1.0, -0.45));
    vec2 head = st + dir * ph * 1.4;
    vec2 rel = uv - head; float along = dot(rel, -dir); float side = abs(dot(rel, vec2(-dir.y, dir.x)));
    if (ph < 0.25 && along > 0.0 && along < 0.18) col += vec3(0.9, 0.95, 1.0) * smoothstep(0.004, 0.0, side) * (1.0 - along / 0.18) * (1.0 - ph * 4.0);
    return col * Params.x;
}

vec3 ocean(vec2 res, float t) {
    vec2 g = FC / res; float asp = res.x / res.y; vec2 p = vec2(g.x * asp, g.y);
    float hz = 0.42; float sx = asp * 0.5;
    vec3 col;
    if (g.y > hz) {
        float k = (g.y - hz) / (1.0 - hz);
        col = mix(vec3(1.0, 0.62, 0.40), vec3(0.16, 0.28, 0.58), pow(k, 0.6));
        float sun = length(p - vec2(sx, hz + 0.11));
        col += vec3(1.0, 0.82, 0.55) * smoothstep(0.085, 0.075, sun) + vec3(1.0, 0.55, 0.28) * 0.4 * exp(-sun * 5.0);
        float cl = fbm3(vec2(p.x * 1.6 + t * 0.02, g.y * 7.0));
        col = mix(col, vec3(1.0, 0.78, 0.72), smoothstep(0.62, 0.9, cl) * 0.35 * k);
    } else {
        float d = (hz - g.y) / hz;
        vec2 wp = vec2((p.x - sx) / (d + 0.06), 1.0 / (d + 0.06));
        float wv = fbm3(wp * vec2(0.9, 0.55) + vec2(0.0, t * 0.5));
        col = mix(vec3(0.62, 0.42, 0.45), vec3(0.03, 0.13, 0.28), smoothstep(0.0, 0.55, d));
        col += (wv - 0.5) * 0.18;
        float glit = exp(-abs(p.x - sx) * (5.0 + d * 3.0)) * smoothstep(0.52, 0.72, wv);
        col += vec3(1.0, 0.75, 0.45) * glit * (1.2 - d * 0.8);
    }
    return col * Params.x;
}

vec3 city(vec2 res, float t) {
    vec2 g = FC / res; float asp = res.x / res.y; vec2 p = vec2(g.x * asp, g.y);
    vec3 col = mix(vec3(0.20, 0.09, 0.30), vec3(0.015, 0.02, 0.07), smoothstep(0.1, 0.9, g.y));
    vec2 sp = p * 90.0; vec2 sid = floor(sp); float sh = hash(sid);
    if (sh > 0.985 && g.y > 0.45) col += vec3(0.8, 0.85, 1.0) * smoothstep(0.12, 0.0, length(fract(sp) - 0.5)) * (0.5 + 0.5 * sin(t * 1.5 + sh * 40.0));
    float moon = length(p - vec2(asp * 0.78, 0.80));
    col += vec3(0.95, 0.93, 0.85) * smoothstep(0.062, 0.055, moon) + vec3(0.5, 0.45, 0.6) * 0.25 * exp(-moon * 7.0);
    for (int L = 0; L < 3; L++) {
        float fl = float(L);
        float x = p.x * (5.0 + fl * 3.0) + t * 0.03 * (fl + 1.0) + fl * 13.7;
        float id = floor(x); float fx = fract(x);
        float hgt = 0.30 + 0.32 * hash(vec2(id, fl * 3.1)) - fl * 0.09;
        if (g.y < hgt && fx > 0.04 && fx < 0.96) {
            col = mix(vec3(0.10, 0.07, 0.19), vec3(0.012, 0.012, 0.03), fl / 2.0);
            float rows = 46.0 + fl * 22.0;
            vec2 cell = vec2(floor(fx * 5.0), floor(g.y * rows));
            vec2 f = vec2(fract(fx * 5.0), fract(g.y * rows));
            float flick = floor(t * 0.12 + hash(cell + id * 1.7) * 9.0);
            float on = step(0.63, hash(cell + vec2(id * 13.0 + fl * 7.0, flick)));
            if (f.x > 0.28 && f.x < 0.72 && f.y > 0.30 && f.y < 0.72 && g.y < hgt - 0.012) col += vec3(1.0, 0.80, 0.42) * on * (0.30 + 0.28 * fl);
        }
    }
    return col * Params.x;
}

void main() {
    vec2 res = Params.zw;
    float t = Params.y;
    float s = Extra.x;
    FC = vec2(gl_FragCoord.x, res.y - gl_FragCoord.y);
    if (s > 6.5) FC.y = res.y - 0.5;           // Midnight: the very top of the night city sky, all the way down
    vec3 col = s < 3.5 ? swirl(res, t) : (s < 4.5 ? space(res, t) : (s < 5.5 ? ocean(res, t) : city(res, t)));
    fragColor = vec4(col, 1.0);
}
