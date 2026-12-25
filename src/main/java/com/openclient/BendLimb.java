package com.openclient;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/** An arm or a leg with a real elbow or knee: the skin's own box, 12 pixels long, curved around the middle. */
final class BendLimb {
    private BendLimb() {}

    private static final int STEPS = 4;             // pieces in the curve
    private static final float SOFT = 3.4f;         // how many pixels of the limb the curve takes
    private static final float[][][] ring = new float[STEPS + 3][4][3];
    private static final float[] at = new float[STEPS + 3];

    /**
     * Call right after the limb's postRender. x0, y0: corner of its box, w: how wide (3 for slim arms), u, v: its place in the skin,
     * grow: how much bigger (the second skin layer), bend: radians around the limb's own x axis.
     */
    static void draw(float x0, float y0, float w, int u, int v, float grow, float bend, float scale) {
        float xa = x0 - grow, xb = x0 + w + grow, d = 2f + grow, y = y0 - grow, z = 0f, mid = y0 + 6f, a = 0f;
        put(0, xa, xb, d, y, z, 0f, 0f);
        y = mid - SOFT / 2f;
        put(1, xa, xb, d, y, z, 0f, 6f - SOFT / 2f);
        for (int i = 1; i <= STEPS; i++) {
            float half = a + bend / STEPS / 2f;
            y += Math.cos(half) * SOFT / STEPS;
            z += Math.sin(half) * SOFT / STEPS;
            a += bend / STEPS;
            put(i + 1, xa, xb, d, y, z, a, 6f - SOFT / 2f + SOFT * i / STEPS);
        }
        float rest = 6f - SOFT / 2f + grow;
        put(STEPS + 2, xa, xb, d, y + (float) Math.cos(a) * rest, z + (float) Math.sin(a) * rest, a, 12f);

        Tessellator t = Tessellator.getInstance();
        WorldRenderer r = t.getWorldRenderer();
        r.begin(7, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int i = 0; i < STEPS + 2; i++) {
            float[][] p = ring[i], q = ring[i + 1];
            float va = v + 4 + at[i], vb = v + 4 + at[i + 1];
            face(r, scale, p[0], p[1], q[1], q[0], u + 4, u + 4 + w, va, vb);                          // front
            face(r, scale, p[3], p[0], q[0], q[3], u, u + 4, va, vb);                                  // its right side
            face(r, scale, p[1], p[2], q[2], q[1], u + 4 + w, u + 8 + w, va, vb);                      // its left side
            face(r, scale, p[2], p[3], q[3], q[2], u + 8 + w, u + 8 + w * 2, va, vb);                  // back
        }
        float[][] p = ring[0], q = ring[STEPS + 2];
        face(r, scale, p[3], p[2], p[1], p[0], u + 4, u + 4 + w, v, v + 4);                            // top
        face(r, scale, q[0], q[1], q[2], q[3], u + 4 + w, u + 4 + w * 2, v + 4, v);                    // hand / foot
        t.draw();
    }

    // ---- Muscle Flex: how much thicker each spot gets, from the shoulder to the hand
    private static final float[] MUSCLE_AT = {0f, 1.2f, 2.6f, 4f, 5.2f, 6f, 6.8f, 7.8f, 9f, 10.4f, 11.2f, 12f};
    private static final float[] MUSCLE = {0.75f, 1.45f, 1.80f, 1.72f, 1.10f, 0.72f, 1.02f, 1.38f, 1.18f, 0.55f, 0.36f, 0.36f};
    private static final float[][][] big = new float[MUSCLE_AT.length][4][3];

    /** The same limb as draw(), with muscles. buff: 0 = normal, 1 = huge. */
    static void drawBuff(float x0, float y0, float w, int u, int v, float grow, float bend, float buff, float scale) {
        int n = MUSCLE_AT.length;
        float cx = x0 + w / 2f, y = y0, z = 0f, done = 0f;
        for (int i = 0; i < n; i++) {
            while (done < MUSCLE_AT[i] - 1e-4f) {                       // walk down the limb, around the elbow
                float step = Math.min(0.2f, MUSCLE_AT[i] - done), a = curve(done + step / 2f) * bend;
                y += Math.cos(a) * step;
                z += Math.sin(a) * step;
                done += step;
            }
            float a = curve(MUSCLE_AT[i]) * bend, s = (float) Math.sin(a), c = (float) Math.cos(a), m = 1f + buff * MUSCLE[i];
            float hw = w / 2f * m + grow, d = 2f * m + grow, up = i == 0 ? -grow : i == n - 1 ? grow : 0f;
            for (int k = 0; k < 4; k++) {
                float zz = k < 2 ? -d : d;
                big[i][k][0] = k == 0 || k == 3 ? cx - hw : cx + hw;
                big[i][k][1] = y - s * zz + c * up;
                big[i][k][2] = z + c * zz + s * up;
            }
        }
        Tessellator t = Tessellator.getInstance();
        WorldRenderer r = t.getWorldRenderer();
        r.begin(7, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int i = 0; i < n - 1; i++) {
            float[][] p = big[i], q = big[i + 1];
            float va = v + 4 + MUSCLE_AT[i], vb = v + 4 + MUSCLE_AT[i + 1];
            face(r, scale, p[0], p[1], q[1], q[0], u + 4, u + 4 + w, va, vb);
            face(r, scale, p[3], p[0], q[0], q[3], u, u + 4, va, vb);
            face(r, scale, p[1], p[2], q[2], q[1], u + 4 + w, u + 8 + w, va, vb);
            face(r, scale, p[2], p[3], q[3], q[2], u + 8 + w, u + 8 + w * 2, va, vb);
        }
        float[][] p = big[0], q = big[n - 1];
        face(r, scale, p[3], p[2], p[1], p[0], u + 4, u + 4 + w, v, v + 4);
        face(r, scale, q[0], q[1], q[2], q[3], u + 4 + w, u + 4 + w * 2, v + 4, v);
        t.draw();
    }

    /** 0 above the elbow, 1 below it. */
    private static float curve(float at) { return Math.max(0f, Math.min(1f, (at - 6f + SOFT / 2f) / SOFT)); }

    // the upper body from the neck to the belt: how wide, and how far the chest sticks out
    private static final float[] BODY_AT = {0f, 1f, 2.4f, 4f, 5.2f, 5.9f, 8f, 10f, 12f};
    private static final float[] BODY_W = {7.4f, 10.8f, 12.8f, 12.6f, 11.2f, 9.4f, 6.8f, 5.3f, 4.4f};
    private static final float[] BODY_F = {2.8f, 5.2f, 8.2f, 9.4f, 8.4f, 3.6f, 3.7f, 3.2f, 2.3f};
    private static final float[] COL = {-1f, -0.46f, 0f, 0.46f, 1f}, COL_F = {0.55f, 1f, 0.5f, 1f, 0.55f};
    private static final float[][][] body = new float[BODY_AT.length][7][3];

    /** The chest of Muscle Flex: a wide back, a big chest and a small waist. The back stays flat, so capes and wings still fit. */
    static void drawBuffBody(int u, int v, float grow, float buff, float scale) {
        int n = BODY_AT.length;
        for (int i = 0; i < n; i++) {
            float hw = 4f + (BODY_W[i] - 4f) * buff + grow, f = 2f + (BODY_F[i] - 2f) * buff, y = BODY_AT[i] + (i == 0 ? -grow : i == n - 1 ? grow : 0f);
            for (int k = 0; k < 5; k++) set(body[i][k], COL[k] * hw, y, -(2f + (f * COL_F[k] - 2f) * Math.min(1f, buff) + grow));
            for (int k = 0; k < 5; k++) if (body[i][k][2] > -2f - grow) body[i][k][2] = -2f - grow;
            set(body[i][5], hw, y, 2f + grow);
            set(body[i][6], -hw, y, 2f + grow);
        }
        Tessellator t = Tessellator.getInstance();
        WorldRenderer r = t.getWorldRenderer();
        r.begin(7, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int i = 0; i < n - 1; i++) {
            float[][] p = body[i], q = body[i + 1];
            float va = v + 4 + BODY_AT[i], vb = v + 4 + BODY_AT[i + 1];
            for (int k = 0; k < 4; k++) face(r, scale, p[k], p[k + 1], q[k + 1], q[k], u + 8 + COL[k] * 4f, u + 8 + COL[k + 1] * 4f, va, vb);
            face(r, scale, p[6], p[0], q[0], q[6], u, u + 4, va, vb);
            face(r, scale, p[4], p[5], q[5], q[4], u + 12, u + 16, va, vb);
            face(r, scale, p[5], p[6], q[6], q[5], u + 16, u + 24, va, vb);
        }
        float[][] p = body[0], q = body[n - 1];
        for (int k = 0; k < 4; k++) {
            float a = (COL[k] + 1f) / 2f, b = (COL[k + 1] + 1f) / 2f;
            float[] pa = mix(p[6], p[5], a), pb = mix(p[6], p[5], b), qa = mix(q[6], q[5], a), qb = mix(q[6], q[5], b);
            face(r, scale, pa, pb, p[k + 1], p[k], u + 4 + a * 8f, u + 4 + b * 8f, v, v + 4);
            face(r, scale, q[k], q[k + 1], qb, qa, u + 12 + a * 8f, u + 12 + b * 8f, v + 4, v);
        }
        t.draw();
    }

    private static void set(float[] p, float x, float y, float z) { p[0] = x; p[1] = y; p[2] = z; }

    private static float[] mix(float[] a, float[] b, float t) { return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }

    /** The four corners of a slice: front right, front left, back left, back right. */
    private static void put(int i, float xa, float xb, float d, float y, float z, float a, float skin) {
        float s = (float) Math.sin(a), c = (float) Math.cos(a);
        for (int k = 0; k < 4; k++) {
            float zz = k < 2 ? -d : d;
            ring[i][k][0] = k == 0 || k == 3 ? xa : xb;
            ring[i][k][1] = y - s * zz;
            ring[i][k][2] = z + c * zz;
        }
        at[i] = skin;
    }

    static void face(WorldRenderer r, float s, float[] a, float[] b, float[] c, float[] d, float u0, float u1, float v0, float v1) {
        float ax = c[0] - a[0], ay = c[1] - a[1], az = c[2] - a[2], bx = d[0] - b[0], by = d[1] - b[1], bz = d[2] - b[2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-5f) return;
        nx /= -l; ny /= -l; nz /= -l;
        v(r, s, b, u1, v0, nx, ny, nz);
        v(r, s, a, u0, v0, nx, ny, nz);
        v(r, s, d, u0, v1, nx, ny, nz);
        v(r, s, c, u1, v1, nx, ny, nz);
    }

    private static void v(WorldRenderer r, float s, float[] p, float u, float v, float nx, float ny, float nz) {
        r.pos(p[0] * s, p[1] * s, p[2] * s).tex(u / 64f, v / 64f).normal(nx, ny, nz).endVertex();
    }
}
