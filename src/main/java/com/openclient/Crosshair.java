package com.openclient;

import net.minecraft.client.renderer.GlStateManager;

/** Crosshair styles. Every preset is a 15 x 15 pixel picture; "Custom" is the one you draw yourself. */
public final class Crosshair {
    public static final int N = 15, C = 7;
    public static final String[] NAMES = {"Classic (adjustable)", "Dot", "Plus", "Plus with gap", "Small plus", "Cross (X)",
            "Circle", "Circle + dot", "Target", "Dashed circle", "Square", "Diamond", "Triangle", "Arrow", "Chevron",
            "T shape", "Star", "Heart", "Custom (yours)"};
    public static final int CUSTOM = NAMES.length - 1;

    private Crosshair() {}

    private static void set(boolean[][] g, int x, int y) {
        if (x >= 0 && y >= 0 && x < N && y < N) g[y][x] = true;
    }

    private static void line(boolean[][] g, int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx - dy;
        while (true) {
            set(g, x0, y0);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x0 += sx; }
            if (e2 < dx) { err += dx; y0 += sy; }
        }
    }

    private static void ring(boolean[][] g, double r, boolean dashed) {
        for (int y = 0; y < N; y++) {
            for (int x = 0; x < N; x++) {
                double dx = x - C, dy = y - C, d = Math.sqrt(dx * dx + dy * dy);
                if (Math.abs(d - r) > 0.55) continue;
                if (dashed) {
                    double a = Math.atan2(dy, dx) + Math.PI;
                    if (((int) (a / (Math.PI / 6))) % 2 == 1) continue;
                }
                set(g, x, y);
            }
        }
    }

    /** The picture for a preset style (not used for Classic or Custom). */
    public static boolean[][] preset(int style) {
        boolean[][] g = new boolean[N][N];
        switch (style) {
            case 1: set(g, C, C); break;
            case 2: line(g, C - 6, C, C + 6, C); line(g, C, C - 6, C, C + 6); break;
            case 3: line(g, C - 6, C, C - 3, C); line(g, C + 3, C, C + 6, C); line(g, C, C - 6, C, C - 3); line(g, C, C + 3, C, C + 6); break;
            case 4: line(g, C - 3, C, C + 3, C); line(g, C, C - 3, C, C + 3); break;
            case 5: line(g, C - 5, C - 5, C + 5, C + 5); line(g, C - 5, C + 5, C + 5, C - 5); break;
            case 6: ring(g, 5.5, false); break;
            case 7: ring(g, 5.5, false); set(g, C, C); break;
            case 8: ring(g, 5.5, false); ring(g, 2.5, false); set(g, C, C); break;
            case 9: ring(g, 5.5, true); break;
            case 10:
                line(g, C - 5, C - 5, C + 5, C - 5); line(g, C - 5, C + 5, C + 5, C + 5);
                line(g, C - 5, C - 5, C - 5, C + 5); line(g, C + 5, C - 5, C + 5, C + 5);
                break;
            case 11: line(g, C, C - 6, C + 6, C); line(g, C + 6, C, C, C + 6); line(g, C, C + 6, C - 6, C); line(g, C - 6, C, C, C - 6); break;
            case 12: line(g, C, C - 6, C - 6, C + 5); line(g, C, C - 6, C + 6, C + 5); line(g, C - 6, C + 5, C + 6, C + 5); break;
            case 13: line(g, C, C + 6, C, C - 6); line(g, C, C - 6, C - 4, C - 2); line(g, C, C - 6, C + 4, C - 2); break;
            case 14: line(g, C - 6, C + 3, C, C - 3); line(g, C, C - 3, C + 6, C + 3); break;
            case 15: line(g, C - 6, C - 3, C + 6, C - 3); line(g, C, C - 3, C, C + 6); break;
            case 16:
                line(g, C - 6, C, C + 6, C); line(g, C, C - 6, C, C + 6);
                line(g, C - 4, C - 4, C + 4, C + 4); line(g, C - 4, C + 4, C + 4, C - 4);
                break;
            case 17: {
                String[] h = {".XX...XX.", "XXXX.XXXX", "XXXXXXXXX", "XXXXXXXXX", ".XXXXXXX.", "..XXXXX..", "...XXX...", "....X...."};
                for (int y = 0; y < h.length; y++) for (int x = 0; x < h[y].length(); x++) if (h[y].charAt(x) == 'X') set(g, x + 3, y + 3);
                break;
            }
            default: break;
        }
        return g;
    }

    public static boolean[][] parse(String s) {
        boolean[][] g = new boolean[N][N];
        if (s != null) for (int i = 0; i < N * N && i < s.length(); i++) g[i / N][i % N] = s.charAt(i) == '1';
        return g;
    }

    public static String toString(boolean[][] g) {
        StringBuilder sb = new StringBuilder();
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) sb.append(g[y][x] ? '1' : '0');
        return sb.toString();
    }

    private static void rect(float x0, float y0, float x1, float y1, int argb) {
        Ui.round(x0, y0, x1 - x0, y1 - y0, 0f, argb);
    }

    /** Draws the crosshair exactly centered on (cx, cy). Everything is measured from the middle so both sides match. */
    public static void draw(Module m, float cx, float cy) {
        int style = m.getI("style");
        int col = m.color("color") | 0xFF000000;
        boolean outline = m.getB("outline");
        float sc = m.opt("scale") == null ? 1f : m.getF("scale");
        GlStateManager.pushMatrix();
        GlStateManager.translate(cx, cy, 0f);
        GlStateManager.scale(sc, sc, 1f);
        if (style == 0) {
            float size = m.getF("size"), gap = m.getF("gap"), t = m.getF("thick"), h = t / 2f;
            float[][] r = {{-gap - size, -h, -gap, h}, {gap, -h, gap + size, h}, {-h, -gap - size, h, -gap}, {-h, gap, h, gap + size}};
            if (outline) for (float[] a : r) rect(a[0] - 1, a[1] - 1, a[2] + 1, a[3] + 1, 0xFF000000);
            if (m.getB("dot") && outline) rect(-h - 1, -h - 1, h + 1, h + 1, 0xFF000000);
            for (float[] a : r) rect(a[0], a[1], a[2], a[3], col);
            if (m.getB("dot")) rect(-h, -h, h, h, col);
        } else {
            boolean[][] g = style == CUSTOM ? parse(m.getS("grid")) : preset(style);
            float ps = Math.max(1f, m.getF("pixel"));
            float o = -(C + 0.5f) * ps;
            if (outline) {
                for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) if (g[y][x])
                    rect(o + x * ps - 1, o + y * ps - 1, o + x * ps + ps + 1, o + y * ps + ps + 1, 0xFF000000);
            }
            for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) if (g[y][x])
                rect(o + x * ps, o + y * ps, o + x * ps + ps, o + y * ps + ps, col);
        }
        GlStateManager.popMatrix();
    }

    private static int[][] append(int[][] a, int[] b) {
        int[][] r = new int[a.length + 1][];
        System.arraycopy(a, 0, r, 0, a.length);
        r[a.length] = b;
        return r;
    }
}
