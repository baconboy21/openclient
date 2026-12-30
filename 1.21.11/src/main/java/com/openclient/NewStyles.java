package com.openclient;

/** The newer auras, trails, arrow trails and block styles (3.6). Everything here only uses Glow, so it is the same in every Minecraft version. */
final class NewStyles {
    private NewStyles() {}

    private static final float TAU = (float) (Math.PI * 2);
    private static final int[] NEON = {0xFF2A90, 0x20E0FF, 0xFFD020, 0x50FF50, 0xA050FF};

    private static float h(int i, int k) { return Auras.h(i, k); }
    private static float sin(float a) { return (float) Math.sin(a); }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static float fr(float a) { return a - (float) Math.floor(a); }
    private static float cl(float a) { return a < 0f ? 0f : a > 1f ? 1f : a; }
    /** Soft at both ends of a life that goes from 0 to 1. */
    private static float ends(float q) { return Math.min(1f, Math.min(q * 7f, (1f - q) * 5f)); }

    // =================================================================== auras (7 Galaxy, 8 Water Dragon, 9 Money)

    static void aura(int kind, float t, float s, float hi, float n) {
        if (kind == 7) galaxy(t, s, hi, n);
        else if (kind == 8) dragon(t, s, hi, n);
        else money(t, s, hi, n);
    }

    private static void galaxy(float t, float s, float hi, float n) {
        Glow.flat(0, 0.015f, 0, 1.55f * s, 0, Glow.DARK, 0x0A0418, 0.80f, false);
        Glow.flat(0, 0.02f, 0, 1.75f * s, 0, Glow.FLOOR, 0x6A30E8, 0.75f, true);
        Glow.flat(0, 0.03f, 0, 1.75f * s, -t * 0.5f, Glow.SPIRAL, 0xFFFFFF, 1f, false);
        Glow.flat(0, 0.035f, 0, 1.75f * s, -t * 0.5f, Glow.SPIRAL, 0xFFFFFF, 0.9f, true);
        for (int i = 0; i < 90 * n; i++) {                             // two arms of stars that wind up around you
            float q = fr(h(i, 1) + t * 0.09f), e = (i % 2) * TAU / 2f + q * 7.5f + t * 0.9f + (h(i, 2) - 0.5f) * 0.5f, r = (1.15f - 0.25f * q + 0.12f * (h(i, 3) - 0.5f)) * s, z = 0.07f + 0.13f * h(i, 4);
            Glow.bill(r * cos(e), 0.08f + 2.0f * q * hi + 0.1f * (h(i, 5) - 0.5f), r * sin(e), z, z, 0, i % 4 == 0 ? Glow.DOT : Glow.STAR, i % 5 == 0 ? 0xFF9AE8 : i % 3 == 0 ? 0x9AC8FF : 0xFFFFFF, ends(q) * (0.65f + 0.35f * sin(t * 6f + i)), true);
        }
        int[] c = {0xFF9A50, 0x58B0FF, 0xC870FF};
        for (int i = 0; i < 3; i++) {                                  // little planets
            float e = t * (0.9f - 0.2f * i) + i * 2.1f, r = (1.12f + 0.10f * i) * s, y = (0.45f + 0.42f * i + 0.07f * sin(t * 1.6f + i)) * hi, z = 0.24f - 0.04f * i, x = r * cos(e), w = r * sin(e);
            Glow.bill(x, y, w, z * 2.6f, z * 2.6f, 0, Glow.DOT, c[i], 0.5f, true);
            Glow.bill(x, y, w, z, z, 0.3f, Glow.BALL, c[i], 1f, false);
            if (i == 1) for (int k = 0; k < 18; k++) {                 // its ring
                float a = TAU * k / 18f, b = TAU * (k + 1) / 18f, o = 0.19f;
                Glow.line(x + o * cos(a), y + 0.05f * cos(a), w + o * sin(a), x + o * cos(b), y + 0.05f * cos(b), w + o * sin(b), 0.035f, Glow.STREAK, 0xFFE8B0, 0.9f);
            }
        }
    }

    /** Where the water dragon is. q: 0 = the tip of its tail, 1 = its head. */
    private static void coil(float q, float t, float s, float hi, float[] o) {
        float e = q * 9.2f + t * 1.5f, r = (1.02f + 0.05f * sin(q * 11f - t * 3f) + 0.16f * q * q) * s;
        o[0] = r * cos(e); o[1] = (0.10f + 1.45f * q * (0.6f + 0.4f * q) + 0.05f * sin(t * 2.2f + q * 6f)) * hi; o[2] = r * sin(e);
    }

    private static void dragon(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.6f * s, 0, Glow.FLOOR, 0x1A70FF, 0.8f, true);
        for (int i = 0; i < 3; i++) { float q = fr(t * 0.45f + i / 3f); Glow.flat(0, 0.03f + 0.004f * i, 0, (0.4f + 1.15f * q) * s, i, Glow.RING, 0x70D0FF, 0.75f * (1f - q), true); }
        for (int i = 0; i < 20; i++) {                                 // a round stream of water on the ground
            float a = TAU * i / 20f, b = TAU * (i + 1) / 20f, r0 = 0.80f * s, r1 = 1.12f * s, y = 0.035f;
            quad(r0 * cos(a), y, r0 * sin(a), r0 * cos(b), y, r0 * sin(b), r1 * cos(b), y, r1 * sin(b), r1 * cos(a), y, r1 * sin(a), Glow.WATER, true, fr(i / 5f - t * 0.6f), 0.2f, 0xD0F0FF, 0.85f, false);
        }
        int K = 46;
        float[] a = new float[3], b = new float[3];
        coil(0f, t, s, hi, a);
        for (int i = 1; i <= K; i++) {
            float q = i / (float) K, w = (0.05f + 0.20f * Math.min(1f, q * 1.9f)) * (0.85f + 0.15f * s);
            coil(q, t, s, hi, b);
            seg(a, b, w * 1.7f, Glow.STREAK, 0x2A90FF, 0.55f, true);
            seg(a, b, w, Glow.SCALES, 0x4AA8FF, 0.97f, false);
            if (i % 2 == 0) { float r = 1f + 0.10f / s; Glow.stand(b[0], b[1] + w * 0.35f, b[2], w * 0.75f, w * 0.85f, (a[0] - b[0]) * 0.6f, (a[2] - b[2]) * 0.6f, Glow.SPIKE, 0xB8F0FF, 0.95f, false); }
            a[0] = b[0]; a[1] = b[1]; a[2] = b[2];
        }
        float[] c = new float[3];
        coil(1f, t, s, hi, a); coil(1.035f, t, s, hi, c);
        Glow.head(a[0], a[1], a[2], c[0] - a[0], c[1] - a[1], c[2] - a[2], 0.66f * (0.8f + 0.2f * s), 0x9CD4FF, 1f);
        for (int i = 0; i < 40 * n; i++) {                             // drops that fly off
            float q = fr(t * (0.5f + 0.4f * h(i, 1)) + h(i, 2)), e = TAU * h(i, 3) + t * 0.8f, r = (0.95f + 0.45f * q) * s, y = (0.1f + 1.1f * h(i, 4) + 0.9f * q - 1.3f * q * q) * hi, z = 0.06f + 0.05f * h(i, 5);
            if (y > 0.02f) Glow.bill(r * cos(e), y, r * sin(e), z, z * 1.3f, 0, Glow.DOT, i % 3 == 0 ? 0xFFFFFF : 0x70CCFF, ends(q), true);
        }
    }

    private static void money(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.6f * s, 0, Glow.FLOOR, 0x20C060, 0.75f, true);
        Glow.flat(0, 0.03f, 0, 1.15f * s, t * 0.3f, Glow.RING, 0xFFD050, 0.9f, true);
        for (int i = 0; i < 18; i++) {                                 // bills lying around you
            float e = TAU * h(i, 20), r = (0.45f + 0.75f * h(i, 21)) * s;
            Glow.flat(r * cos(e), 0.022f + 0.001f * i, r * sin(e), 0.17f, h(i, 22) * TAU, Glow.CASH, i % 3 == 0 ? 0xD8E8D0 : 0xFFFFFF, 0.95f, false);
        }
        int k = 10;
        for (int i = 0; i < k; i++) {                                  // a ring of spinning coins
            float e = TAU * i / k + t * 0.8f, r = 1.10f * s, y = 0.30f + 0.10f * sin(t * 2f + i * 1.3f), f = cos(t * 4f + i);
            coin(r * cos(e), y * hi, r * sin(e), 0.24f, f, 1f);
        }
        for (int i = 0; i < 26 * n; i++) {                             // bills that flutter up around you
            float q = fr(t * (0.10f + 0.06f * h(i, 1)) + h(i, 2)), e = TAU * h(i, 3) + t * (0.6f + 0.4f * h(i, 4)) + q * 2.5f, r = (0.80f + 0.40f * h(i, 5) + 0.08f * sin(t * 2f + i)) * s;
            bill(r * cos(e), 0.1f + 2.2f * q * hi, r * sin(e), 0.34f, e + 1.57f + 0.7f * sin(t * 1.7f + i), t * (1.6f + h(i, 6)) + i * 2f, ends(q));
        }
        for (int i = 0; i < 26 * n; i++) {
            float q = fr(t * 0.3f + h(i, 7)), e = TAU * h(i, 8), r = (0.5f + 0.7f * h(i, 9)) * s;
            Glow.bill(r * cos(e), 0.1f + 2.0f * q * hi, r * sin(e), 0.10f, 0.10f, 0, Glow.STAR, i % 2 == 0 ? 0xFFE890 : 0xA0FFB8, (1f - q) * (0.55f + 0.45f * sin(t * 8f + i)), true);
        }
    }

    // =================================================================== shapes

    private static final float[] Q = new float[12];

    /** Four corners (1-2-3-4 around) with a strip of a picture. across: the picture runs from corner 1 to 2 instead of from 1 to 4. */
    private static void quad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int cell, boolean strip, float from, float len, int c, float a, boolean add) {
        if (strip) {                                                   // the soft sides (u) are the edges 1-2 and 4-3, the picture moves along
            if (from + len > 1f) from = 1f - len;
            Q[0] = x0; Q[1] = y0; Q[2] = z0; Q[3] = x3; Q[4] = y3; Q[5] = z3; Q[6] = x2; Q[7] = y2; Q[8] = z2; Q[9] = x1; Q[10] = y1; Q[11] = z1;
            Glow.quad(Q, cell, 0f, from, 1f, from + len, c, a, a, 0.5f, add);
        } else {
            Q[0] = x0; Q[1] = y0; Q[2] = z0; Q[3] = x1; Q[4] = y1; Q[5] = z1; Q[6] = x2; Q[7] = y2; Q[8] = z2; Q[9] = x3; Q[10] = y3; Q[11] = z3;
            Glow.quad(Q, cell, 0f, 1f, 1f, 0f, c, a, a, 0.5f, add);
        }
    }

    private static void seg(float[] a, float[] b, float w, int cell, int c, float al, boolean add) {
        float k = 0.12f;                                               // a bit longer, so there is no gap in the bends
        Glow.line(a[0] - (b[0] - a[0]) * k, a[1] - (b[1] - a[1]) * k, a[2] - (b[2] - a[2]) * k, b[0] + (b[0] - a[0]) * k, b[1] + (b[1] - a[1]) * k, b[2] + (b[2] - a[2]) * k, w, cell, c, al, add);
    }

    /** A real bill in the air. dir: which way its long side points, roll: how far it has turned over. */
    static void bill(float x, float y, float z, float w, float dir, float roll, float a) {
        float ux = cos(dir) * w * 0.5f, uz = sin(dir) * w * 0.5f, b = w * 0.5f, vy = sin(roll) * b, vh = cos(roll) * b, vx = -sin(dir) * vh, vz = cos(dir) * vh, sh = 0.72f + 0.28f * Math.abs(sin(roll));
        int g = Math.round(255 * sh);
        quad(x - ux - vx, y - vy, z - uz - vz, x + ux - vx, y - vy, z + uz - vz, x + ux + vx, y + vy, z + uz + vz, x - ux + vx, y + vy, z - uz + vz, Glow.CASH, false, 0f, 1f, g << 16 | g << 8 | g, a, false);
    }

    static void coin(float x, float y, float z, float w, float face, float a) {
        float f = Math.max(0.12f, Math.abs(face));
        Glow.bill(x, y, z, w * f, w, 0, Glow.MONEY, face > 0f ? 0xFFC830 : 0xE8A820, a, false);
        if (f > 0.93f) Glow.bill(x, y, z, w * 1.5f, w * 1.5f, 0.5f, Glow.STAR, 0xFFF4C0, a * (f - 0.93f) * 12f, true);
    }

    // =================================================================== trails (6 Money, 7 Water, 8 Pixel, 9 Footprints)

    /** One spot of a path. age: 0 = new, 1 = over. see: 0 to 1, less right in front of your eyes. */
    static final class P { float x, y, z, yaw, along, age, sec, see = 1f; int id; boolean cut; }

    static void trail(int kind, P[] p, float t, float w, float amt) {
        if (kind == 7) for (int i = 1; i < p.length; i++) {
            P a = p[i - 1], b = p[i];
            if (b.cut) continue;
            float dx = b.x - a.x, dz = b.z - a.z, l = (float) Math.sqrt(dx * dx + dz * dz);
            if (l < 1e-4f) continue;
            dx /= l; dz /= l;
            for (int k = 0; k < 2; k++) {                              // a stream on the ground and a wave over it
                float g0 = (k == 0 ? 0.55f : 0.30f) * w * cl((1f - a.age) * 2.5f), g1 = (k == 0 ? 0.55f : 0.30f) * w * cl((1f - b.age) * 2.5f), al = (k == 0 ? 0.9f : 0.75f) * cl((1f - b.age) * 2f) * b.see;
                float y0 = a.y + (k == 0 ? 0.04f : 0.42f + 0.22f * sin(a.along * 2.2f - t * 5f)), y1 = b.y + (k == 0 ? 0.04f : 0.42f + 0.22f * sin(b.along * 2.2f - t * 5f)), s0 = k == 0 ? 0f : 0.35f * w * cos(a.along * 2.2f - t * 5f), s1 = k == 0 ? 0f : 0.35f * w * cos(b.along * 2.2f - t * 5f);
                quad(a.x - dz * (s0 - g0), y0, a.z + dx * (s0 - g0), b.x - dz * (s1 - g1), y1, b.z + dx * (s1 - g1), b.x - dz * (s1 + g1), y1, b.z + dx * (s1 + g1), a.x - dz * (s0 + g0), y0, a.z + dx * (s0 + g0), Glow.WATER, true, fr(a.along * 0.5f - t * 0.6f), Math.min(0.5f, l * 0.5f), 0xE0F4FF, al, false);
                if (k == 1) Glow.line(a.x - dz * s0, y0 + 0.02f, a.z + dx * s0, b.x - dz * s1, y1 + 0.02f, b.z + dx * s1, 0.30f * w, Glow.STREAK, 0x60C8FF, al * 0.8f);
            }
        }
        for (int i = 0; i < p.length; i++) {
            P a = p[i];
            if (a.see <= 0f) continue;
            int id = a.id;
            float left = 1f - a.age;
            if (kind == 6) {
                if (h(id, 1) < 0.55f * amt) {                          // bills that flutter down
                    float r = 0.55f * w * (h(id, 2) - 0.5f) * 2f, r2 = 0.55f * w * (h(id, 3) - 0.5f) * 2f, y = Math.max(0.03f + 0.02f * h(id, 4), 0.35f + 1.4f * h(id, 5) - 0.75f * a.sec * (0.6f + 0.7f * h(id, 6)));
                    boolean down = y < 0.06f;
                    bill(a.x + r + 0.14f * sin(a.sec * 3f + id), a.y + y, a.z + r2 + 0.14f * cos(a.sec * 2.6f + id), 0.38f, h(id, 7) * TAU + (down ? 0f : a.sec * 1.5f), down ? 0f : a.sec * 5f + id, a.see * Math.min(1f, left * 4f));
                }
                if (h(id, 8) < 0.22f * amt) coin(a.x + 0.5f * w * (h(id, 9) - 0.5f) * 2f, a.y + 0.13f + Math.abs(sin(Math.min(2.4f, a.sec * 4f)) * (0.55f - 0.2f * a.sec)), a.z + 0.5f * w * (h(id, 10) - 0.5f) * 2f, 0.24f, cos(t * 7f + id), a.see * Math.min(1f, left * 4f));
                if (h(id, 11) < 0.25f * amt) Glow.bill(a.x + 0.7f * w * (h(id, 12) - 0.5f), a.y + 0.2f + 1.3f * h(id, 13), a.z + 0.7f * w * (h(id, 14) - 0.5f), 0.14f, 0.14f, 0, Glow.STAR, 0xFFE890, a.see * left * (0.5f + 0.5f * sin(t * 9f + id)), true);
            } else if (kind == 7) {
                for (int k = 0; k < 2; k++) {
                    if (h(id, k) > 0.55f * amt) continue;
                    float v = 1.3f + 1.4f * h(id, k + 2), s = a.sec, y = 0.1f + v * s - 3.2f * s * s, e = TAU * h(id, k + 4), o = 0.25f + 0.8f * s, z = 0.06f + 0.06f * h(id, k + 6);
                    if (y > 0f) Glow.bill(a.x + o * w * cos(e), a.y + y, a.z + o * w * sin(e), z, z * 1.4f, 0, Glow.DOT, h(id, k + 8) < 0.4f ? 0xFFFFFF : 0x60C0FF, a.see * Math.min(1f, left * 3f), true);
                }
                if (h(id, 20) < 0.10f * amt) { float q = cl(a.sec / 0.7f); Glow.flat(a.x + 0.4f * w * (h(id, 21) - 0.5f), a.y + 0.05f, a.z + 0.4f * w * (h(id, 22) - 0.5f), 0.1f + 0.5f * q, 0, Glow.RING, 0xB0E8FF, a.see * (1f - q), true); }
            } else if (kind == 8) {
                for (int k = 0; k < 3; k++) {                          // squares that sit in a grid and get smaller in steps
                    if (h(id, k) > 0.8f * amt) continue;
                    float g = 0.12f, x = Math.round((a.x + 0.5f * w * (h(id, k + 3) - 0.5f) * 2f) / g) * g, z = Math.round((a.z + 0.5f * w * (h(id, k + 6) - 0.5f) * 2f) / g) * g, y = Math.round((0.12f + 1.5f * h(id, k + 9) + 0.35f * a.sec) / g) * g, s = g * (0.35f + 0.65f * (float) Math.ceil(left * 4f) / 4f);
                    int c = NEON[(int) (h(id, k + 12) * 4.99f)];
                    Glow.bill(x, a.y + y, z, s, s, 0, Glow.WHITE, c, a.see * Math.min(1f, left * 3f) * 0.95f, false);
                    Glow.bill(x, a.y + y, z, s * 2.6f, s * 2.6f, 0, Glow.DOT, c, a.see * left * 0.45f, true);
                }
            } else if (kind == 9 && i > 0 && !a.cut) {                 // one foot after the other
                P b = p[i - 1];
                int n = (int) Math.floor(a.along / 0.62f);
                if (n == (int) Math.floor(b.along / 0.62f) || Math.abs(a.y - b.y) > 0.02f) continue;
                float side = (n % 2 == 0 ? 0.15f : -0.15f), dx = -sin(a.yaw), dz = cos(a.yaw), l = 0.27f * w, wd = 0.27f * w, x = a.x - dz * side * w, z = a.z + dx * side * w, y = a.y + 0.025f + 0.0004f * (n % 9), m = side > 0 ? 1f : -1f;
                int c = NEON[1];
                Glow.flat(x, y - 0.005f, z, 0.42f * w, 0, Glow.FLOOR, 0x20B0FF, a.see * left * 0.7f, true);
                quad(x - dx * l + dz * wd * m, y, z - dz * l - dx * wd * m, x - dx * l - dz * wd * m, y, z - dz * l + dx * wd * m, x + dx * l - dz * wd * m, y, z + dz * l + dx * wd * m, x + dx * l + dz * wd * m, y, z + dz * l - dx * wd * m, Glow.FOOT, false, 0, 1, 0x30D8FF, a.see * Math.min(1f, left * 1.6f), false);
                quad(x - dx * l + dz * wd * m, y + 0.004f, z - dz * l - dx * wd * m, x - dx * l - dz * wd * m, y + 0.004f, z - dz * l + dx * wd * m, x + dx * l - dz * wd * m, y + 0.004f, z + dz * l + dx * wd * m, x + dx * l + dz * wd * m, y + 0.004f, z + dz * l - dx * wd * m, Glow.FOOT, false, 0, 1, 0x90F0FF, a.see * left * 0.8f, true);
                for (int k = 0; k < 5; k++) { float q = fr(a.sec * 0.8f + h(n, k)); Glow.bill(x + 0.3f * w * (h(n, k + 5) - 0.5f), y + 0.6f * q, z + 0.3f * w * (h(n, k + 9) - 0.5f), 0.07f, 0.07f, 0, k % 2 == 0 ? Glow.STAR : Glow.DOT, 0xA0F0FF, a.see * left * (1f - q), true); }
            }
        }
    }

    // =================================================================== arrow and pearl trails (6 Shadow, 7 Money, 8 Dragon)

    /** One bit of the path of an arrow. a: how strong it still is. */
    static void shotLine(int style, float x0, float y0, float z0, float x1, float y1, float z1, float w, float a, float along, float t) {
        if (style == 6) {
            Glow.line(x0, y0, z0, x1, y1, z1, 0.62f * w * (0.5f + 0.5f * a), Glow.STREAK, 0x0A0416, a, false);
            Glow.line(x0, y0, z0, x1, y1, z1, 0.75f * w * a, Glow.STREAK, 0x7A20F0, a * 0.6f);
            Glow.line(x0, y0, z0, x1, y1, z1, 0.05f * w, Glow.STREAK, 0xD8A0FF, a);
        } else if (style == 7) {
            Glow.line(x0, y0, z0, x1, y1, z1, 0.28f * w * a, Glow.STREAK, 0x30E070, a * 0.8f);
            Glow.line(x0, y0, z0, x1, y1, z1, 0.08f * w, Glow.STREAK, 0xFFF0A0, a * 0.8f);
        } else Glow.line(x0, y0, z0, x1, y1, z1, 0.30f * w * a, Glow.STREAK, 0x2A80FF, a * 0.5f);
    }

    static void shotBit(int style, int k, float x, float y, float z, float w, float s, float b, float age, float t) {
        if (style == 6) {
            Glow.bill(x, y + 0.25f * age, z, 0.50f * w * s * (0.5f + age), 0.50f * w * s * (0.5f + age), k + 0.5f * age, Glow.SMOKE, 0x160A28, b * 0.75f, false);
            if (k % 2 == 0) Glow.bill(x, y, z, 0.12f * w * s, 0.12f * w * s, t + k, Glow.STAR, 0xB060FF, b, true);
        } else if (style == 7) {
            if (k % 3 == 0) coin(x, y - 0.5f * age, z, 0.24f * w * s, cos(t * 7f + k), b);
            else bill(x, y - 0.30f * age, z, 0.34f * w * s, k * 2.4f + age * 2f, age * 5f + k, Math.min(1f, b * 2f));
        } else if (k % 2 == 0) Glow.bill(x, y, z, 0.16f * w * s, 0.16f * w * s, t * 2f + k, Glow.STAR, k % 4 == 0 ? 0xFFFFFF : 0x70C8FF, b, true);
    }

    /** The spirit dragon that follows an arrow. p: the path, newest last (see: how strong at that spot, sec: how wide to draw there). */
    static void shotDragon(P[] p, float t, float strong) {
        if (p.length < 2) return;
        float end = p[p.length - 1].along, len = Math.min(end - p[0].along, 6.5f);
        if (len < 0.4f || strong <= 0.02f) return;
        int K = 40, at = p.length - 1;
        float[] a = new float[3], b = new float[3], w = new float[2];
        for (int i = 0; i <= K; i++) {                                 // from the head to the tail
            float q = i / (float) K, d = end - 0.25f - q * (len - 0.25f);
            while (at > 1 && p[at - 1].along > d) at--;
            P u = p[at - 1], v = p[at];
            float f = cl((d - u.along) / Math.max(1e-4f, v.along - u.along)), wide = u.sec + (v.sec - u.sec) * f, see = (u.see + (v.see - u.see) * f) * strong, sw = 0.20f * wide * Math.min(1f, q * 4f), e = d * 2.6f - t * 5f;
            b[0] = u.x + (v.x - u.x) * f + sw * cos(e) * 0.7f; b[1] = u.y + (v.y - u.y) * f + sw * sin(e); b[2] = u.z + (v.z - u.z) * f + sw * cos(e) * 0.7f;
            if (i > 0) {
                float th = 0.27f * wide * (1f - 0.85f * q);
                seg(b, a, th * 1.9f, Glow.STREAK, 0x2A90FF, see * 0.6f, true);
                seg(b, a, th, Glow.SCALES, 0x4AA8FF, see * 0.97f, false);
                if (i % 3 == 0) Glow.bill(b[0], b[1] + th * 0.6f, b[2], th * 0.6f, th * 0.8f, 0, Glow.SPIKE, 0xB8F0FF, see * 0.9f, false);
                if (i == 1) Glow.head(b[0], b[1], b[2], a[0] - b[0], a[1] - b[1], a[2] - b[2], 0.85f * wide, 0x9CD4FF, see);
            }
            a[0] = b[0]; a[1] = b[1]; a[2] = b[2];
        }
    }

    // =================================================================== blocks you place (3 Ripple, 4 Neon, 5 Petals)

    private static final int[][] FACES = {{0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 3, 2}, {4, 5, 7, 6}}, EDGES = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    static void block(int style, float x, float y, float z, float q, int seed) {
        float a = q < 0.3f ? 1f : (1f - q) / 0.7f, g = 0.006f;
        int c = style == 3 ? 0x58B8FF : style == 5 ? 0xFF8FC4 : java.awt.Color.HSBtoRGB(fr(seed * 0.137f + q * 0.35f), 0.85f, 1f) & 0xFFFFFF;
        if (style == 4 && q < 0.35f && ((int) (q * 40f)) % 3 == 1) a *= 0.25f;                                        // flickers when it goes on
        float[][] k = new float[8][];
        for (int i = 0; i < 8; i++) k[i] = new float[]{x + ((i & 1) == 0 ? -g : 1f + g), y + ((i & 2) == 0 ? -g : 1f + g), z + ((i & 4) == 0 ? -g : 1f + g)};
        for (int f = 0; f < 6; f++) {
            float[] o = k[FACES[f][0]], m = k[FACES[f][1]], r = k[FACES[f][2]], l = k[FACES[f][3]];
            if (style != 4) quad(o[0], o[1], o[2], m[0], m[1], m[2], r[0], r[1], r[2], l[0], l[1], l[2], Glow.FLOOR, false, 0, 1, c, a * 0.55f, true);
            else quad(o[0], o[1], o[2], m[0], m[1], m[2], r[0], r[1], r[2], l[0], l[1], l[2], Glow.WHITE, false, 0, 1, 0x05050C, a * 0.45f, false);
            if (style == 3) for (int n = 0; n < 3; n++) {               // rings of water that grow on every side
                float u = q * 1.7f - 0.28f * n;
                if (u <= 0f || u >= 1f) continue;
                face(o, m, r, l, u, Glow.RING, n == 1 ? 0xFFFFFF : 0x80D8FF, (1f - u) * 0.95f);
            }
        }
        for (int[] e : EDGES) {
            float[] u = k[e[0]], v = k[e[1]];
            if (style == 4) {
                Glow.line(u[0], u[1], u[2], v[0], v[1], v[2], 0.42f, Glow.STREAK, c, a * 0.85f);
                Glow.line(u[0], u[1], u[2], v[0], v[1], v[2], 0.13f, Glow.STREAK, c, a);
                Glow.line(u[0], u[1], u[2], v[0], v[1], v[2], 0.055f, Glow.STREAK, 0xFFFFFF, a);
            } else Glow.line(u[0], u[1], u[2], v[0], v[1], v[2], 0.10f, Glow.STREAK, style == 3 ? 0xB0E8FF : 0xFFD0E4, a * 0.45f);
        }
        if (style == 3) for (int n = 0; n < 2; n++) {                  // and one that leaves the block
            float u = cl(q * 1.4f - 0.2f * n);
            if (u > 0f && u < 1f) Glow.flat(x + 0.5f, y + 1.02f + 0.005f * n, z + 0.5f, 0.5f + 0.8f * u, 0, Glow.RING, 0x80D8FF, (1f - u) * 0.8f, true);
        }
        if (style == 3) for (int i = 0; i < 9; i++) { float e = TAU * h(seed, i), o = 0.15f + 0.9f * q, u = 1.05f + (1.2f + 0.8f * h(seed, i + 9)) * q - 2.2f * q * q; if (u > 1f) Glow.bill(x + 0.5f + o * cos(e), y + u, z + 0.5f + o * sin(e), 0.08f, 0.11f, 0, Glow.DOT, i % 3 == 0 ? 0xFFFFFF : 0x70CCFF, 1f - q, true); }
        if (style == 5) for (int i = 0; i < 20; i++) {                 // petals fly out and float down
            float e = TAU * h(seed + i, 1), o = 0.45f + 0.75f * (1f - (1f - q) * (1f - q)) * (0.5f + 0.7f * h(seed + i, 2)), y1 = 0.5f + 0.9f * h(seed + i, 3) + 0.9f * q - 1.5f * q * q, r = q * 7f + i, z1 = 0.13f + 0.08f * h(seed + i, 4);
            Glow.bill(x + 0.5f + o * cos(e + q), y + y1, z + 0.5f + o * sin(e + q), z1 * (0.35f + 0.65f * Math.abs(sin(r))), z1 * 1.25f, r * 0.5f, Glow.PETAL, i % 3 == 0 ? 0xFFDCEB : i % 3 == 1 ? 0xFFB6D6 : 0xFF8FC0, Math.min(1f, (1f - q) * 3f), false);
        }
    }

    /** A picture in the middle of one side of a block. u: how much of the side it covers. */
    private static void face(float[] o, float[] m, float[] r, float[] l, float u, int cell, int c, float a) {
        float mx = (o[0] + r[0]) / 2, my = (o[1] + r[1]) / 2, mz = (o[2] + r[2]) / 2, k = u;
        quad(mx + (o[0] - mx) * k, my + (o[1] - my) * k, mz + (o[2] - mz) * k, mx + (m[0] - mx) * k, my + (m[1] - my) * k, mz + (m[2] - mz) * k, mx + (r[0] - mx) * k, my + (r[1] - my) * k, mz + (r[2] - mz) * k, mx + (l[0] - mx) * k, my + (l[1] - my) * k, mz + (l[2] - mz) * k, cell, false, 0, 1, c, a, true);
    }
}
