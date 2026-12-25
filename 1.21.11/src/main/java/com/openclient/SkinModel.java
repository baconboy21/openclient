package com.openclient;

import java.awt.image.BufferedImage;

/** A small 3D picture of a skin, drawn in plain Java, so it looks the same in every Minecraft version. */
public final class SkinModel {
    private SkinModel() {}

    private static int[] px, col;
    private static float[] depth;
    private static int W, H;
    private static float cy, sy, cp, sp, scale;

    /** Draws the skin into out (w x h, 0xAARRGGBB). yaw: 0 = looking at you. */
    public static synchronized void draw(BufferedImage skin, boolean slim, float yaw, int w, int h, int[] out) {
        int ss = w * h < 330000 ? 2 : 1, sw = skin.getWidth(), sh = skin.getHeight();
        W = w * ss; H = h * ss;
        if (col == null || col.length != W * H) { col = new int[W * H]; depth = new float[W * H]; }
        java.util.Arrays.fill(col, 0);
        java.util.Arrays.fill(depth, -1e9f);
        px = skin.getRGB(0, 0, sw, sh, null, 0, sw);
        cy = (float) Math.cos(yaw); sy = (float) Math.sin(yaw);
        cp = (float) Math.cos(0.14); sp = (float) Math.sin(0.14);
        scale = Math.min(W / 19f, H / 35f);
        boolean old = sh < 64;
        int aw = slim && !old ? 3 : 4;
        for (int k = 0; k < 2; k++) {                       // the skin, then its outer layer
            float g = k * 0.27f;
            box(sw, sh, -4, 24, -4, 8, 8, 8, k * 32, 0, k * 0.5f, false);
            if (k == 1 && old) break;
            int d = k * 16;
            box(sw, sh, -4, 12, -2, 8, 12, 4, 16, 16 + d, g, false);
            box(sw, sh, -4 - aw, 12, -2, aw, 12, 4, 40, 16 + d, g, false);
            box(sw, sh, -4, 0, -2, 4, 12, 4, 0, 16 + d, g, false);
            if (old) { box(sw, sh, 4, 12, -2, 4, 12, 4, 40, 16, g, true); box(sw, sh, 0, 0, -2, 4, 12, 4, 0, 16, g, true); }
            else { box(sw, sh, 4, 12, -2, aw, 12, 4, 32 + d, 48, g, false); box(sw, sh, 0, 0, -2, 4, 12, 4, 16 - d, 48, g, false); }
        }
        if (ss == 1) { System.arraycopy(col, 0, out, 0, w * h); return; }
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int a = 0, r = 0, gr = 0, b = 0;
            for (int j = 0; j < 4; j++) { int c = col[(y * 2 + j / 2) * W + x * 2 + j % 2]; if (c != 0) { a++; r += c >> 16 & 255; gr += c >> 8 & 255; b += c & 255; } }
            out[y * w + x] = a == 0 ? 0 : a * 255 / 4 << 24 | r / a << 16 | gr / a << 8 | b / a;
        }
    }

    private static void box(int sw, int sh, float x, float y, float z, int w, int h, int d, int u, int v, float g, boolean mir) {
        float a = x - g, b = x + w + g, c = y - g, e = y + h + g, n = z - g, f = z + d + g;
        int left = mir ? u + d + w : u, right = mir ? u : u + d + w;
        face(sw, sh, new float[]{a, e, f}, new float[]{b, e, f}, new float[]{a, c, f}, 0, 0, 1, u + d, v + d, w, h, mir, g);
        face(sw, sh, new float[]{b, e, n}, new float[]{a, e, n}, new float[]{b, c, n}, 0, 0, -1, u + 2 * d + w, v + d, w, h, mir, g);
        face(sw, sh, new float[]{a, e, n}, new float[]{a, e, f}, new float[]{a, c, n}, -1, 0, 0, left, v + d, d, h, mir, g);
        face(sw, sh, new float[]{b, e, f}, new float[]{b, e, n}, new float[]{b, c, f}, 1, 0, 0, right, v + d, d, h, mir, g);
        face(sw, sh, new float[]{a, e, n}, new float[]{b, e, n}, new float[]{a, e, f}, 0, 1, 0, u + d, v, w, d, mir, g);
        face(sw, sh, new float[]{a, c, n}, new float[]{b, c, n}, new float[]{a, c, f}, 0, -1, 0, u + d + w, v, w, d, mir, g);
    }

    private static float[] turn(float x, float y, float z) {
        float X = x * cy + z * sy, Z = -x * sy + z * cy;
        return new float[]{X, y * cp - Z * sp, y * sp + Z * cp};
    }

    /** One side: o = top left corner, p = top right, q = bottom left. */
    private static void face(int sw, int sh, float[] o, float[] p, float[] q, int nx, int ny, int nz, int u, int v, int w, int h, boolean mir, float g) {
        float[] n = turn(nx, ny, nz);
        if (n[2] <= 0.001f && (g == 0 || ny != 0)) return;                    // you can look through holes in the outer layer
        float light = Math.min(1.08f, 0.62f + 0.30f * Math.max(0, n[2]) + 0.22f * Math.max(0, n[1]) - 0.12f * n[0]);
        if (n[2] <= 0) light *= 0.7f;
        float[] a = turn(o[0], o[1] - 16, o[2]), b = turn(p[0], p[1] - 16, p[2]), c = turn(q[0], q[1] - 16, q[2]);
        float ax = W / 2f + a[0] * scale, ay = H / 2f - a[1] * scale, bx = (b[0] - a[0]) * scale, by = -(b[1] - a[1]) * scale, cx = (c[0] - a[0]) * scale, cY = -(c[1] - a[1]) * scale, det = bx * cY - by * cx;
        if (Math.abs(det) < 0.01f) return;
        int x0 = (int) Math.max(0, Math.floor(ax + Math.min(0, bx) + Math.min(0, cx))), x1 = (int) Math.min(W - 1, Math.ceil(ax + Math.max(0, bx) + Math.max(0, cx)));
        int y0 = (int) Math.max(0, Math.floor(ay + Math.min(0, by) + Math.min(0, cY))), y1 = (int) Math.min(H - 1, Math.ceil(ay + Math.max(0, by) + Math.max(0, cY)));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            float dx = x + 0.5f - ax, dy = y + 0.5f - ay, s = (dx * cY - dy * cx) / det, t = (dy * bx - dx * by) / det;
            if (s < 0 || t < 0 || s >= 1 || t >= 1) continue;
            float z = a[2] + (b[2] - a[2]) * s + (c[2] - a[2]) * t;
            int i = y * W + x;
            if (z <= depth[i]) continue;
            int tu = u + Math.min(w - 1, (int) ((mir ? 1 - s : s) * w)), tv = v + Math.min(h - 1, (int) (t * h));
            if (tu >= sw || tv >= sh) continue;
            int k = px[tv * sw + tu];
            if (g > 0 && k >>> 24 < 26) continue;
            depth[i] = z;
            col[i] = 0xFF000000 | Math.min(255, (int) ((k >> 16 & 255) * light)) << 16 | Math.min(255, (int) ((k >> 8 & 255) * light)) << 8 | Math.min(255, (int) ((k & 255) * light));
        }
    }
}
