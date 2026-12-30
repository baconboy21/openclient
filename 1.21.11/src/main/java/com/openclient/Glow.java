package com.openclient;

import com.openclient.compat.Old;
import com.openclient.gl.GLAllocation;
import com.openclient.gl.GL11;
import com.openclient.gl.GL12;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/**
 * Draws lots of small pictures at once (flames, petals, sparks, rings): the auras and trails are made of these.
 * Everything is collected first and then drawn in two goes: normal see-through things, then things that add light.
 * All places are in blocks with y up.
 */
final class Glow {
    private Glow() {}

    // the pictures in fx2.png (4 in a row, 8 rows)
    static final int DOT = 0, STAR = 1, RING = 2, SHOCK = 3, FLAME = 4, SMOKE = 7, CIRCLE = 8, PETAL = 9, FLAKE = 10, FEATHER = 11, BOLT = 12, BEAM = 14, COIN = 15,
            GALAXY = 16, ICE = 17, VOID = 18, STAR5 = 19, WHITE = 20, STREAK = 21, RUNES = 26, FLOOR = 27, SPIKE = 29, DARK = 31;
    // ... and in glow3.png (2 more rows, put under fx2.png when it is read)
    static final int CASH = 32, FOOT = 33, WATER = 34, SCALES = 35, BALL = 36, SPIRAL = 37, HEAD = 38, MONEY = 39;
    private static final float ROWS = 10f;

    private static float[] solid = new float[9 * 4 * 512], light = new float[9 * 4 * 512];
    private static int ns = 0, nl = 0;
    private static final int[] tex = {-1, -1};
    private static BufferedImage pic;
    private static boolean asked = false;

    /** Which way is right and up on your screen, seen from the drawing space. */
    private static float rx, ry, rz, ux, uy, uz;
    private static float strength = 1f, top = 99f;
    private static CosModel.Paint paint;
    private static float cr, cg, cb;

    private static boolean ready() {
        if (pic != null) return true;
        if (asked) return false;
        asked = true;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    BufferedImage a = ImageIO.read(Glow.class.getResourceAsStream("/assets/openclient/textures/killfx/fx2.png")), b = ImageIO.read(Glow.class.getResourceAsStream("/assets/openclient/textures/killfx/glow3.png"));
                    int w = a.getWidth(), h = a.getHeight(), h2 = b.getHeight();
                    BufferedImage both = new BufferedImage(w, h + h2, BufferedImage.TYPE_INT_ARGB);
                    both.setRGB(0, 0, w, h, a.getRGB(0, 0, w, h, null, 0, w), 0, w);
                    both.setRGB(0, h, w, h2, b.getRGB(0, 0, w, h2, null, 0, w), 0, w);
                    pic = both;
                }
                catch (Throwable e) { System.out.println("[OpenClient] fx2.png could not be read: " + e); }
            }
        }, "OpenClient effect pictures");
        t.setDaemon(true);
        t.start();
        return false;
    }

    private static int texture(boolean gray) {
        int g = gray ? 1 : 0;
        if (tex[g] >= 0) return tex[g];
        int w = pic.getWidth(), h = pic.getHeight();
        int[] px = pic.getRGB(0, 0, w, h, null, 0, w);
        ByteBuffer b = ByteBuffer.allocateDirect(w * h * 4);
        for (int c : px) {
            int r = (c >> 16) & 255, gg = (c >> 8) & 255, bl = c & 255;
            if (gray) r = gg = bl = Math.min(255, Math.round((float) Math.pow(Math.max(r, Math.max(gg, bl)) / 255f, 0.8) * 255f));
            b.put((byte) r).put((byte) gg).put((byte) bl).put((byte) (c >>> 24));
        }
        ((java.nio.Buffer) b).flip();
        int t = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, t);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
        return tex[g] = t;
    }

    private static final FloatBuffer M = GLAllocation.createDirectFloatBuffer(16), P = GLAllocation.createDirectFloatBuffer(16);

    /** Starts a new picture in the drawing space that is set up now. alpha: how strong, maxY: nothing goes higher than this. False = still loading. */
    static boolean start(CosModel.Paint p, float alpha, float maxY) {
        if (!ready()) return false;
        ns = nl = 0;
        eye = false;
        paint = p; strength = alpha; top = maxY;
        int c = p.mode == 3 ? java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 5000L) / 5000f, 0.75f, 1f) : p.c1;
        cr = ((c >> 16) & 255) / 255f; cg = ((c >> 8) & 255) / 255f; cb = (c & 255) / 255f;
        ((java.nio.Buffer) M).clear(); ((java.nio.Buffer) P).clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, M);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, P);
        float s = (float) Math.sqrt(M.get(0) * M.get(0) + M.get(1) * M.get(1) + M.get(2) * M.get(2)), f = P.get(5) < 0f ? -1f : 1f;
        if (s < 1e-6f) s = 1f;
        s = 1f / s;                                                   // the space can be scaled: sizes stay in blocks
        rx = M.get(0) * s; ry = M.get(4) * s; rz = M.get(8) * s;
        ux = M.get(1) * s * f; uy = M.get(5) * s * f; uz = M.get(9) * s * f;
        return true;
    }

    private static void corner(boolean add, float x, float y, float z, int cell, float u, float v, float r, float g, float b, float a) {
        float[] q = add ? light : solid;
        int n = add ? nl : ns;
        if (n + 9 > q.length) { q = java.util.Arrays.copyOf(q, q.length * 2); if (add) light = q; else solid = q; }
        q[n] = x; q[n + 1] = y; q[n + 2] = z;
        q[n + 3] = (cell % 4 + 0.006f + 0.988f * u) / 4f; q[n + 4] = (cell / 4 + 0.006f + 0.988f * v) / ROWS;
        q[n + 5] = r; q[n + 6] = g; q[n + 7] = b; q[n + 8] = a;
        if (add) nl = n + 9; else ns = n + 9;
    }

    private static final float[] C = new float[3];

    /** The color of one thing: its own, or yours. k (0 to 1) is where it is from inside to outside, for two colors. */
    private static void color(int rgb, float k) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        if (paint.mode != 0) {
            float l = Math.min(1f, 0.25f + 0.85f * Math.max(r, Math.max(g, b)));
            if (Math.max(r, Math.max(g, b)) < 0.1f) l = 0f;           // black stays black
            float tr = cr, tg = cg, tb = cb;
            if (paint.mode == 2) { int d = paint.c2; tr += (((d >> 16) & 255) / 255f - tr) * k; tg += (((d >> 8) & 255) / 255f - tg) * k; tb += ((d & 255) / 255f - tb) * k; }
            r = tr * l; g = tg * l; b = tb * l;
        }
        C[0] = r; C[1] = g; C[2] = b;
    }

    private static float where(float x, float y, float z) { return Math.min(1f, y * 0.45f + 0.15f * (float) Math.sin(x * 5f + z * 7f) + 0.15f); }

    /** A picture that always faces you. w, h: its full size, rot: turned (radians). */
    static void bill(float x, float y, float z, float w, float h, float rot, int cell, int rgb, float a, boolean add) {
        a *= strength;
        if (a < 0.004f || y > top) return;
        color(rgb, where(x, y, z));
        float c = (float) Math.cos(rot), s = (float) Math.sin(rot);
        for (int i = 0; i < 4; i++) {
            float px = (i == 0 || i == 3 ? -0.5f : 0.5f) * w, py = (i < 2 ? -0.5f : 0.5f) * h, qx = px * c - py * s, qy = px * s + py * c;
            corner(add, x + rx * qx + ux * qy, y + ry * qx + uy * qy, z + rz * qx + uz * qy, cell, i == 0 || i == 3 ? 0f : 1f, i < 2 ? 1f : 0f, C[0], C[1], C[2], a);
        }
    }

    /** A picture that stands on y and only turns left and right to face you. The top can lean (tx, tz). */
    static void stand(float x, float y, float z, float w, float h, float tx, float tz, int cell, int rgb, float a, boolean add) {
        a *= strength;
        if (a < 0.004f || y > top) return;
        h = Math.min(h, Math.max(0.05f, top - y));
        float l = (float) Math.sqrt(rx * rx + rz * rz), sx = l < 1e-4f ? 1f : rx / l, sz = l < 1e-4f ? 0f : rz / l;
        sx *= w * 0.5f; sz *= w * 0.5f;
        color(rgb, 0.1f);
        corner(add, x - sx, y, z - sz, cell, 0, 1, C[0], C[1], C[2], a);
        corner(add, x + sx, y, z + sz, cell, 1, 1, C[0], C[1], C[2], a);
        color(rgb, 1f);
        corner(add, x + tx + sx, y + h, z + tz + sz, cell, 1, 0, C[0], C[1], C[2], a);
        corner(add, x + tx - sx, y + h, z + tz - sz, cell, 0, 0, C[0], C[1], C[2], a);
    }

    /** A picture lying on the ground. r: from the middle to the edge. */
    static void flat(float x, float y, float z, float r, float rot, int cell, int rgb, float a, boolean add) {
        a *= strength;
        if (a < 0.004f) return;
        color(rgb, 0.5f);
        for (int i = 0; i < 4; i++) {
            float e = rot + (float) Math.PI * (0.25f + 0.5f * i), q = r * 1.41421f;
            corner(add, x + q * (float) Math.cos(e), y, z + q * (float) Math.sin(e), cell, i == 0 || i == 3 ? 1f : 0f, i < 2 ? 1f : 0f, C[0], C[1], C[2], a);
        }
    }

    /** A pointed crystal standing on y: two crossed triangles. */
    static void crystal(float x, float y, float z, float w, float h, float tx, float tz, int rgb, float a) {
        a *= strength;
        if (a < 0.004f || y > top) return;
        h = Math.min(h, Math.max(0.05f, top - y));
        color(rgb, 0.3f);
        for (int k = 0; k < 2; k++) {
            float sx = k == 0 ? w * 0.5f : 0f, sz = k == 0 ? 0f : w * 0.5f, d = k == 0 ? 1f : 0.82f;
            corner(false, x - sx, y, z - sz, ICE, 0, 1, C[0] * d, C[1] * d, C[2] * d, a);
            corner(false, x + sx, y, z + sz, ICE, 1, 1, C[0] * d, C[1] * d, C[2] * d, a);
            corner(false, x + tx, y + h, z + tz, ICE, 0.5f, 0, C[0] * d, C[1] * d, C[2] * d, a);
            corner(false, x + tx, y + h, z + tz, ICE, 0.5f, 0, C[0] * d, C[1] * d, C[2] * d, a);
        }
    }

    /** Four corners of your own (x y z each) with a part of a picture. a0: strength at corners 1 and 4, a1: at corners 2 and 3. */
    static void quad(float[] p, int cell, float u0, float v0, float u1, float v1, int rgb, float a0, float a1, float k, boolean add) {
        a0 *= strength; a1 *= strength;
        if (a0 < 0.004f && a1 < 0.004f) return;
        color(rgb, k);
        corner(add, p[0], p[1], p[2], cell, u0, v0, C[0], C[1], C[2], a0);
        corner(add, p[3], p[4], p[5], cell, u1, v0, C[0], C[1], C[2], a1);
        corner(add, p[6], p[7], p[8], cell, u1, v1, C[0], C[1], C[2], a1);
        corner(add, p[9], p[10], p[11], cell, u0, v1, C[0], C[1], C[2], a0);
    }

    /** A line of light between two places, always seen from its wide side. */
    static void line(float x0, float y0, float z0, float x1, float y1, float z1, float w, int cell, int rgb, float a) { line(x0, y0, z0, x1, y1, z1, w, cell, rgb, a, true); }

    private static float ex, ey, ez;
    private static boolean eye = false;
    /** Where your eyes are in this drawing space (after start), so lines that fly away from you keep their width. */
    static void eye(float x, float y, float z) { ex = x; ey = y; ez = z; eye = true; }

    static void line(float x0, float y0, float z0, float x1, float y1, float z1, float w, int cell, int rgb, float a, boolean add) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float fx = ry * uz - rz * uy, fy = rz * ux - rx * uz, fz = rx * uy - ry * ux;           // toward the camera
        if (eye) { fx = x1 - ex; fy = y1 - ey; fz = z1 - ez; }
        float sx = dy * fz - dz * fy, sy = dz * fx - dx * fz, sz = dx * fy - dy * fx, l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (l < 1e-6f) return;
        l = w * 0.5f / l; sx *= l; sy *= l; sz *= l;
        a *= strength;
        if (a < 0.004f || (y0 > top && y1 > top)) return;
        color(rgb, where(x0, y0, z0));
        corner(add, x0 - sx, y0 - sy, z0 - sz, cell, 0, 1, C[0], C[1], C[2], a);
        corner(add, x0 + sx, y0 + sy, z0 + sz, cell, 1, 1, C[0], C[1], C[2], a);
        corner(add, x1 + sx, y1 + sy, z1 + sz, cell, 1, 0, C[0], C[1], C[2], a);
        corner(add, x1 - sx, y1 - sy, z1 - sz, cell, 0, 0, C[0], C[1], C[2], a);
    }

    /** A dragon's head seen from the side, looking along (dx, dy, dz), its horns always up. x, y, z: its neck. */
    static void head(float x, float y, float z, float dx, float dy, float dz, float size, int rgb, float a) {
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        a *= strength;
        if (l < 1e-6f || a < 0.004f || y > top) return;
        dx /= l; dy /= l; dz /= l;
        float right = dx * rx + dy * ry + dz * rz, up = dx * ux + dy * uy + dz * uz, m = (float) Math.sqrt(right * right + up * up);
        if (eye || m < 0.35f) { float k = Math.max(m, 1e-4f); if (m < 0.6f) { right *= 0.6f / k; up *= 0.6f / k; if (m < 1e-3f) right = 0.6f; } }      // it looks right at you: still a bit from the side
        float side = right < 0f ? 1f : -1f, h = size * 0.5f;                       // which way its horns go, so they are up
        m = (float) Math.sqrt(right * right + up * up);
        float px = -up / m * -side, py = right / m * -side, len = size * Math.min(1f, 0.35f + 0.65f * m);
        px *= h; py *= h;
        float nx = right / m * len, ny = up / m * len;
        color(rgb, 0.5f);
        float[] q = {-px, -py, 0, 1, px, py, 1, 1, px + nx, py + ny, 1, 0, -px + nx, -py + ny, 0, 0};
        for (int i = 0; i < 16; i += 4) {
            float sx = q[i] - nx * 0.12f, sy = q[i + 1] - ny * 0.12f;
            corner(false, x + rx * sx + ux * sy, y + ry * sx + uy * sy, z + rz * sx + uz * sy, HEAD, q[i + 2], q[i + 3], C[0], C[1], C[2], a);
        }
    }

    /** Draws everything that was collected. */
    static void draw() {
        if (ns + nl == 0) return;
        CosModel.begin();
        try {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture(paint.mode != 0));
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDepthMask(false);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.004f);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            CosModel.tint(1f, 1f, 1f, paint.alpha);
            run(solid, ns);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            CosModel.tint(1f, 1f, 1f, paint.alpha * Math.min(1f, paint.glow));
            run(light, nl);
            if (paint.glow > 1.01f && Cosmetics.quality() != Cosmetics.LOW) { CosModel.tint(1f, 1f, 1f, paint.alpha * Math.min(1f, paint.glow - 1f)); run(light, nl); }
        } finally {
            CosModel.end();
        }
        ns = nl = 0;
    }

    private static void run(float[] q, int n) {
        if (n == 0) return;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < n; i += 9) {
            GL11.glColor4f(q[i + 5], q[i + 6], q[i + 7], q[i + 8]);
            GL11.glTexCoord2f(q[i + 3], q[i + 4]);
            GL11.glVertex3f(q[i], q[i + 1], q[i + 2]);
        }
        GL11.glEnd();
    }
}
