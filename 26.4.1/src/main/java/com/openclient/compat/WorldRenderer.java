package com.openclient.compat;

/**
 * Collects the points of a shape (pos(...).color(...).endVertex()) and, on draw, turns them into triangles for
 * 1.21.11. Works for triangle fans, strips, triangles, four-corner shapes and lines.
 */
public class WorldRenderer {
    private int mode, n;
    private float[] xy = new float[256];
    private int[] col = new int[128];
    private float cx, cy;
    private int cc = 0xFFFFFFFF;
    private boolean hasColor, textured;
    private float[] uv = new float[256];
    private float cu, cv;

    public void begin(int glMode, int format) {
        mode = glMode;
        n = 0;
        hasColor = textured = false;
        cu = cv = 0f;
    }

    public WorldRenderer pos(double x, double y, double z) {
        cx = (float) x;
        cy = (float) y;
        cc = Gfx.tintColor();
        return this;
    }

    public WorldRenderer color(int r, int g, int b, int a) {
        cc = ((a & 255) << 24) | ((r & 255) << 16) | ((g & 255) << 8) | (b & 255);
        hasColor = true;
        return this;
    }

    public WorldRenderer color(float r, float g, float b, float a) {
        return color((int) (r * 255f), (int) (g * 255f), (int) (b * 255f), (int) (a * 255f));
    }

    public WorldRenderer tex(double u, double v) { cu = (float) u; cv = (float) v; textured = true; return this; }
    public WorldRenderer normal(float x, float y, float z) { return this; }
    public WorldRenderer lightmap(int a, int b) { return this; }

    public void endVertex() {
        if (n * 2 + 2 > xy.length) {
            xy = java.util.Arrays.copyOf(xy, xy.length * 2);
            col = java.util.Arrays.copyOf(col, col.length * 2);
            uv = java.util.Arrays.copyOf(uv, xy.length);
        }
        xy[n * 2] = cx;
        xy[n * 2 + 1] = cy;
        col[n] = cc;
        uv[n * 2] = cu;
        uv[n * 2 + 1] = cv;
        n++;
    }

    void finish() {
        if (n < 2) return;
        if (textured) { pictures(); return; }
        int tris;
        float[] t;
        int[] tc;
        switch (mode) {
            case GL11.GL_TRIANGLE_FAN:
            case GL11.GL_POLYGON: {
                tris = n - 2;
                if (tris <= 0) return;
                t = new float[tris * 6]; tc = new int[tris * 3];
                for (int i = 0; i < tris; i++) put(t, tc, i, 0, i + 1, i + 2);
                break;
            }
            case GL11.GL_TRIANGLE_STRIP:
            case GL11.GL_QUAD_STRIP: {
                tris = n - 2;
                if (tris <= 0) return;
                t = new float[tris * 6]; tc = new int[tris * 3];
                for (int i = 0; i < tris; i++) put(t, tc, i, i, i + 1, i + 2);
                break;
            }
            case GL11.GL_TRIANGLES: {
                tris = n / 3;
                t = new float[tris * 6]; tc = new int[tris * 3];
                for (int i = 0; i < tris; i++) put(t, tc, i, i * 3, i * 3 + 1, i * 3 + 2);
                break;
            }
            case GL11.GL_QUADS: {
                int q = n / 4;
                tris = q * 2;
                t = new float[tris * 6]; tc = new int[tris * 3];
                for (int i = 0; i < q; i++) {
                    put(t, tc, i * 2, i * 4, i * 4 + 1, i * 4 + 2);
                    put(t, tc, i * 2 + 1, i * 4, i * 4 + 2, i * 4 + 3);
                }
                break;
            }
            default: {   // lines: each one becomes a thin box
                lines(mode);
                return;
            }
        }
        Gfx.triangles(t, tc);
    }

    /** Shapes with a picture on them: everything becomes four-corner shapes. */
    private void pictures() {
        int[] ix;
        int k = 0;
        if (mode == GL11.GL_QUADS) { ix = new int[n / 4 * 4]; for (int i = 0; i < ix.length; i++) ix[k++] = i; }
        else if (mode == GL11.GL_TRIANGLES) { ix = new int[n / 3 * 4]; for (int i = 0; i + 2 < n; i += 3) { ix[k++] = i; ix[k++] = i + 1; ix[k++] = i + 2; ix[k++] = i + 2; } }
        else if (n >= 3 && (mode == GL11.GL_TRIANGLE_FAN || mode == GL11.GL_POLYGON)) { ix = new int[(n - 2) * 4]; for (int i = 1; i + 1 < n; i++) { ix[k++] = 0; ix[k++] = i; ix[k++] = i + 1; ix[k++] = i + 1; } }
        else if (n >= 3 && (mode == GL11.GL_TRIANGLE_STRIP || mode == GL11.GL_QUAD_STRIP)) { ix = new int[(n - 2) * 4]; for (int i = 0; i + 2 < n; i++) { ix[k++] = i; ix[k++] = i + 1; ix[k++] = i + 2; ix[k++] = i + 2; } }
        else return;
        float[] p = new float[k * 2], q = new float[k * 2];
        int[] c = new int[k];
        for (int i = 0; i < k; i++) { int j = ix[i]; p[i * 2] = xy[j * 2]; p[i * 2 + 1] = xy[j * 2 + 1]; q[i * 2] = uv[j * 2]; q[i * 2 + 1] = uv[j * 2 + 1]; c[i] = col[j]; }
        Gfx.pictures(p, q, c);
    }

    private void put(float[] t, int[] tc, int tri, int a, int b, int c) {
        int[] idx = {a, b, c};
        for (int k = 0; k < 3; k++) {
            t[tri * 6 + k * 2] = xy[idx[k] * 2];
            t[tri * 6 + k * 2 + 1] = xy[idx[k] * 2 + 1];
            tc[tri * 3 + k] = col[idx[k]];
        }
    }

    /** Lines get drawn as boxes LineWidth.px wide. */
    private void lines(int m) {
        int segs = m == GL11.GL_LINES ? n / 2 : (m == GL11.GL_LINE_LOOP ? n : n - 1);
        float half = Math.max(0.25f, GL11.lineWidth / 2f / Math.max(1, Minecraft.guiScale()));
        for (int i = 0; i < segs; i++) {
            int a = m == GL11.GL_LINES ? i * 2 : i;
            int b = m == GL11.GL_LINES ? i * 2 + 1 : (i + 1) % n;
            line(xy[a * 2], xy[a * 2 + 1], xy[b * 2], xy[b * 2 + 1], half, col[a], col[b]);
        }
    }

    static void line(float x0, float y0, float x1, float y1, float half, int c0, int c1) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float nx = -dy / len * half, ny = dx / len * half;
        Gfx.quad(x0 + nx, y0 + ny, c0, x0 - nx, y0 - ny, c0, x1 - nx, y1 - ny, c1, x1 + nx, y1 + ny, c1);
    }
}
