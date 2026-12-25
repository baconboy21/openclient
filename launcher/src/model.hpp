// The player's character as triangles: skin boxes and a cape that moves in the wind.
#pragma once
#include "util.hpp"
struct V3 { float x, y, z; }; inline V3 operator+(V3 a, V3 b) { return {a.x + b.x, a.y + b.y, a.z + b.z}; } inline V3 operator-(V3 a, V3 b) { return {a.x - b.x, a.y - b.y, a.z - b.z}; } inline V3 operator*(V3 a, float k) { return {a.x * k, a.y * k, a.z * k}; }
inline V3 cross(V3 a, V3 b) { return {a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x}; } inline V3 unit(V3 a) { float l = sqrtf(a.x * a.x + a.y * a.y + a.z * a.z); return l > 0 ? a * (1 / l) : a; }
struct Vtx { V3 p, n; float u, v, k; };
struct Pose { float yaw = 0, headYaw = 0, headPitch = 0, t = 0; bool slim = false, legacy = false; int capeCols = 0, capeRows = 1, capeFrame = 0; bool sheet = false; };
struct Rot { float ax = 0, ay = 0, az = 0; V3 pivot{}; V3 dir(V3 v) const { float c = cosf(az), s = sinf(az); v = {v.x * c - v.y * s, v.x * s + v.y * c, v.z}; c = cosf(ax), s = sinf(ax); v = {v.x, v.y * c - v.z * s, v.y * s + v.z * c}; c = cosf(ay), s = sinf(ay); return {v.x * c + v.z * s, v.y, -v.x * s + v.z * c}; } V3 at(V3 v) const { return pivot + dir(v - pivot); } };

inline void quad(vector<Vtx>& o, V3 a, V3 b, V3 c, V3 d, V3 n, float u0, float v0, float u1, float v1, float k) { Vtx A{a, n, u0, v0, k}, B{b, n, u1, v0, k}, C{c, n, u1, v1, k}, D{d, n, u0, v1, k}; o.insert(o.end(), {A, B, C, A, C, D}); }
/** A Minecraft skin box. lo = lowest corner, (tu, tv) = where it starts on the skin. */
inline void box(vector<Vtx>& o, V3 lo, float w, float h, float d, float tu, float tv, float grow, bool mirror, float th, const Rot& r, const Rot& body) {
    V3 a = lo - V3{grow, grow, grow}, b = lo + V3{w + grow, h + grow, d + grow}; auto P = [&](float x, float y, float z) { return body.dir(r.at({x, y, z})); }; auto N = [&](V3 n) { return body.dir(r.dir(n)); };
    auto f = [&](V3 p0, V3 p1, V3 p2, V3 p3, V3 n, float u, float v, float fw, float fh) { float u0 = u / 64, u1 = (u + fw) / 64; if (mirror) std::swap(u0, u1); if (grow > 0 && n.y != 0) { V3 k = N(n), e = V3{0, 18, 150} - p0; if (k.x * e.x + k.y * e.y + k.z * e.z < 0) return; } quad(o, p0, p1, p2, p3, N(n), u0, v / th, u1, (v + fh) / th, 0); };
    float L = tu, R = tu + d + w; if (mirror) std::swap(L, R);
    f(P(a.x, b.y, b.z), P(b.x, b.y, b.z), P(b.x, a.y, b.z), P(a.x, a.y, b.z), {0, 0, 1}, tu + d, tv + d, w, h); f(P(b.x, b.y, a.z), P(a.x, b.y, a.z), P(a.x, a.y, a.z), P(b.x, a.y, a.z), {0, 0, -1}, tu + 2 * d + w, tv + d, w, h);
    f(P(a.x, b.y, a.z), P(a.x, b.y, b.z), P(a.x, a.y, b.z), P(a.x, a.y, a.z), {-1, 0, 0}, L, tv + d, d, h); f(P(b.x, b.y, b.z), P(b.x, b.y, a.z), P(b.x, a.y, a.z), P(b.x, a.y, b.z), {1, 0, 0}, R, tv + d, d, h);
    f(P(a.x, b.y, a.z), P(b.x, b.y, a.z), P(b.x, b.y, b.z), P(a.x, b.y, b.z), {0, 1, 0}, tu + d, tv, w, d); f(P(a.x, a.y, a.z), P(b.x, a.y, a.z), P(b.x, a.y, b.z), P(a.x, a.y, b.z), {0, -1, 0}, tu + d + w, tv, w, d);
}
inline void capeMesh(vector<Vtx>& o, const Pose& p, const Rot& body) {
    const int R = 16, C = 8; V3 m[R + 1][C + 1], n[R + 1][C + 1]; Rot back; back.ay = -body.ay; V3 wind = back.dir({1, 0, -.25f}); wind.z = std::min(wind.z, -.15f);
    for (int j = 0; j <= C; j++) { V3 q{-5 + 10.f * j / C, 24, -2.35f}; for (int i = 0; i <= R; i++) { float f = (float)i / R, g = .5f + .5f * sinf(p.t * .9f + sinf(p.t * .37f) * 2); m[i][j] = q; float rip = sinf(p.t * 3.1f - i * .42f + j * .5f) * .55f * f + sinf(p.t * 1.7f - i * .25f - j * .3f) * .4f * f; m[i][j].z -= rip + .3f * f; float a = .16f + .2f * g + .18f * f; V3 d = V3{0, -cosf(a), -sinf(a)} + wind * ((.5f + .32f * g) * (.25f + f)); q = q + unit(d) * (16.f / R); } }
    for (int i = 0; i <= R; i++) for (int j = 0; j <= C; j++) n[i][j] = unit(cross(m[std::min(i + 1, R)][j] - m[std::max(i - 1, 0)][j], m[i][std::min(j + 1, C)] - m[i][std::max(j - 1, 0)]));   // points away from the player's back
    float cu = 1.f / std::max(1, p.capeCols), cv = 1.f / p.capeRows, ou = p.capeCols ? p.capeFrame % p.capeCols * cu : 0, ov = p.capeCols ? p.capeFrame / p.capeCols * cv : p.capeFrame * cv;
    auto uv = [&](float x, float y, bool in, float& u, float& v) { if (p.sheet) { u = ou + cu * (.01f + .98f * (in ? x : 1 - x)); v = ov + cv * (.01f + .98f * y); } else { u = (in ? 12 + x * 10 : 1 + (1 - x) * 10) / 64; v = ov + cv * (1 + y * 16) / 32; } };
    auto put = [&](int i, int j, bool in) { Vtx x; V3 k = n[i][j]; if (k.z > 0) k = k * -1; x.p = body.dir(m[i][j] + k * (in ? 0.f : .7f)); x.n = body.dir(in ? k * -1 : k); uv((float)j / C, (float)i / R, in, x.u, x.v); x.k = in && p.sheet ? 2.f : 1.f; return x; };
    for (int in = 0; in < 2; in++) for (int i = 0; i < R; i++) for (int j = 0; j < C; j++) { Vtx a = put(i, j, in), b = put(i, j + 1, in), c = put(i + 1, j + 1, in), d = put(i + 1, j, in); o.insert(o.end(), {a, b, c, a, c, d}); }
    auto rim = [&](int i0, int j0, int i1, int j1) { Vtx a = put(i0, j0, false), b = put(i0, j0, true), c = put(i1, j1, true), d = put(i1, j1, false); V3 k = unit(cross(b.p - a.p, d.p - a.p)); b.u = a.u; b.v = a.v; c.u = d.u; c.v = d.v; a.n = b.n = c.n = d.n = k; a.k = b.k = c.k = d.k = 2; o.insert(o.end(), {a, b, c, a, c, d}); };
    for (int i = 0; i < R; i++) rim(i, 0, i + 1, 0), rim(i, C, i + 1, C); for (int j = 0; j < C; j++) rim(R, j, R, j + 1), rim(0, j, 0, j + 1);
}
inline void character(vector<Vtx>& o, const Pose& p, bool cape) {
    o.clear(); Rot body; body.ay = p.yaw; float t = p.t, br = sinf(t * 1.6f), aw = p.slim ? 3.f : 4.f, th = p.legacy ? 32.f : 64.f; Rot head{p.headPitch, p.headYaw, 0, {0, 24, 0}}, still, ra{.05f + .04f * sinf(t * 1.1f), 0, -.06f - .025f * br, {-5, 22, 0}}, la{-.05f - .04f * sinf(t * 1.1f), 0, .06f + .025f * br, {5, 22, 0}}, rl{-.05f, 0, -.03f, {-2, 12, 0}}, ll{.05f, 0, .03f, {2, 12, 0}};
    for (int k = 0; k < 2; k++) {   // first the skin, then its outer layer
        float g = k ? .27f : 0; if (k && p.legacy) { box(o, {-4, 24, -4}, 8, 8, 8, 32, 0, .5f, false, th, head, body); break; }
        box(o, {-4, 24, -4}, 8, 8, 8, k ? 32 : 0, 0, k ? .5f : 0, false, th, head, body); box(o, {-4, 12, -2}, 8, 12, 4, 16, k ? 32 : 16, g, false, th, still, body);
        box(o, {-4 - aw, 12, -2}, aw, 12, 4, 40, k ? 32 : 16, g, false, th, ra, body); if (p.legacy) box(o, {4, 12, -2}, aw, 12, 4, 40, 16, g, true, th, la, body); else box(o, {4, 12, -2}, aw, 12, 4, k ? 48 : 32, 48, g, false, th, la, body);
        box(o, {-4, 0, -2}, 4, 12, 4, 0, k ? 32 : 16, g, false, th, rl, body); if (p.legacy) box(o, {0, 0, -2}, 4, 12, 4, 0, 16, g, true, th, ll, body); else box(o, {0, 0, -2}, 4, 12, 4, k ? 0 : 16, 48, g, false, th, ll, body);
    }
    if (cape) capeMesh(o, p, body);
}
