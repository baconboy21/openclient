package com.openclient;

import com.openclient.compat.Gfx;
import com.openclient.compat.Minecraft;

/**
 * Title screen and menu backgrounds for 1.21.11. The 1.8.9 version used its own OpenGL shaders; here the Gradient
 * is worked out on the CPU on a small grid, and 1.21.11 blends the colors smoothly between the grid points.
 * Your picture / GIF works too. Swirl, Nebula, Space, Ocean and Midnight are drawn on the graphics card (see MenuShader).
 */
public final class SkyShader {
    private SkyShader() {}

    private static final long T0 = System.nanoTime();

    /** Sky status text for the Game Sky options page. */
    public static String status() { return SkyHook.status(); }

    public static boolean draw(Minecraft mc, int w, int h) { return draw(mc, w, h, null); }

    /** dst = {x, y, width, height}: draw it shrunk into that box (the preview). null = fill the screen. */
    public static boolean draw(Minecraft mc, int w, int h, float[] dst) { return draw(mc, w, h, dst, Registry.menuSky); }

    /** The Game Sky's flat styles in a small box (its preview). */
    static boolean small(Minecraft mc, float[] dst, Module m) { return draw(mc, 960, 540, dst, m); }

    static boolean draw(Minecraft mc, int w, int h, float[] dst, Module m) {
        boolean game = m == Registry.gameSky;
        if (!game && m != null && m.opt("theme") != null && m.getI("theme") >= SkyPic.MENU_SCENE && (dst != null || m.isOn())) return SkyPic.menu(m, w, h, dst);
        if (m == null || (dst == null && !m.isOn())) return false;
        float x0 = dst == null ? 0 : dst[0], y0 = dst == null ? 0 : dst[1];
        float dw = dst == null ? w : dst[2], dh = dst == null ? h : dst[3];
        if (m.opt("theme") != null && m.getI("theme") == 2) {
            com.openclient.compat.ResourceLocation cr = CustomBg.tex(game ? CustomBg.GAME : CustomBg.MENU, m);
            if (cr != null) {
                com.openclient.compat.GlStateManager.pushMatrix();
                if (dst != null) { com.openclient.compat.GlStateManager.translate(dst[0], dst[1], 0f); com.openclient.compat.GlStateManager.scale(dst[2] / w, dst[3] / h, 1f); }
                CustomBg.drawFlat(game ? CustomBg.GAME : CustomBg.MENU, cr, w, h, m.getF("bright"));
                com.openclient.compat.GlStateManager.popMatrix();
                return true;
            }
        }
        int th = m.opt("theme") != null ? m.getI("theme") : 3;
        if ((th == 0 || th == 1 || th >= 4 && !game) && MenuShader.draw(m, th >= 6 ? 7 : th >= 4 ? th : 0, x0, y0, dw, dh)) return true;
        gradient(m, x0, y0, dw, dh);
        return true;
    }

    // ---- the Gradient style (same math as the 1.8.9 shader)
    private static float fract(float v) { return v - (float) Math.floor(v); }

    private static float hash(float x, float y) {
        x = fract(x * 0.1031f); y = fract(y * 0.1030f);
        float d = x * (y + 33.33f) + y * (x + 33.33f);
        x += d; y += d;
        return fract((x + y) * x);
    }

    private static float noise(float x, float y) {
        float ix = (float) Math.floor(x), iy = (float) Math.floor(y), fx = x - ix, fy = y - iy;
        fx = fx * fx * (3f - 2f * fx); fy = fy * fy * (3f - 2f * fy);
        float a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
    }

    private static float fbm3(float x, float y) {
        float v = 0f, a = 0.5f;
        for (int i = 0; i < 3; i++) { v += a * noise(x, y); x = x * 2.03f + 1.7f; y = y * 2.03f + 9.2f; a *= 0.5f; }
        return v * 1.14f;
    }

    private static float smooth(float e0, float e1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3f - 2f * t);
    }

    private static int mix(int a, int b, float t) { return Theme.mix(a, b, t); }

    private static void gradient(Module m, float x0, float y0, float w, float h) {
        if (Gfx.g == null) return;
        boolean still = Registry.reduceMotion != null && Registry.reduceMotion.isOn();
        float time = still ? 30f : (System.nanoTime() - T0) / 1e9f * Math.max(0.05f, m.getF("speed"));
        float t = time * 0.05f;
        int c0 = skyColor(m, "c0"), c1 = skyColor(m, "c1"), c2 = skyColor(m, "c2");
        float amt = Math.max(0.2f, m.getF("bright"));
        float aspect = w / Math.max(1f, h);
        int cols = 48, rows = 27;
        int[] col = new int[(cols + 1) * (rows + 1)];
        for (int j = 0; j <= rows; j++) {
            for (int i = 0; i <= cols; i++) {
                float gx = i / (float) cols, gy = 1f - j / (float) rows;      // like gl_FragCoord: y goes up
                float px = (gx - 0.5f) * aspect, py = gy - 0.5f;
                float k = Math.max(0f, Math.min(1f, gx * 0.55f + (1f - gy) * 0.45f));
                k += 0.07f * (float) Math.sin(gx * 3.1f + gy * 2.3f + t * 6f);
                k += 0.10f * (fbm3(px * 1.4f + t, py * 1.4f - t * 0.7f) - 0.5f);
                k = Math.max(0f, Math.min(1f, k));
                int c = mix(c0, c1, smooth(0f, 0.55f, k));
                c = mix(c, c2, smooth(0.45f, 1f, k));
                int r = Math.min(255, (int) (((c >> 16) & 255) * amt)), g = Math.min(255, (int) (((c >> 8) & 255) * amt)), b = Math.min(255, (int) ((c & 255) * amt));
                col[j * (cols + 1) + i] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        float cw = w / cols, ch = h / rows;
        float[] xy = new float[cols * rows * 8];
        int[] qc = new int[cols * rows * 4];
        int n = 0;
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < cols; i++, n++) {
                float ax = x0 + i * cw, ay = y0 + j * ch;
                float[] p = {ax, ay, ax, ay + ch, ax + cw, ay + ch, ax + cw, ay};
                System.arraycopy(p, 0, xy, n * 8, 8);
                qc[n * 4] = col[j * (cols + 1) + i];
                qc[n * 4 + 1] = col[(j + 1) * (cols + 1) + i];
                qc[n * 4 + 2] = col[(j + 1) * (cols + 1) + i + 1];
                qc[n * 4 + 3] = col[j * (cols + 1) + i + 1];
            }
        }
        Gfx.quads(xy, qc);
    }

    /** One of the sky's three colors ("c0", "c1" or "c2"). */
    public static int skyColor(Module m, String key) {
        if (m == Registry.gameSky && SkyPic.gameSky(m) >= 0) return 0xFF000000 | SkyPic.FOG[SkyPic.gameSky(m)];
        if (m == Registry.gameSky && SkyPic.gameSky(m) >= 0) return 0xFF000000 | SkyPic.FOG[SkyPic.gameSky(m)];
        if (m == Registry.menuSky && m.opt("theme") != null && m.getI("theme") >= 4) {      // the built-in animated themes: colors for the little preview
            int th = m.getI("theme");
            int[] c = th == 4 ? new int[]{0x05040F, 0x4A1270, 0x1A3A90} : th == 5 ? new int[]{0xFF9E66, 0x2A4794, 0x082142} : new int[]{0x05060F, 0x070A1A, 0x0B0D20};
            return 0xFF000000 | c[key.equals("c0") ? 0 : key.equals("c1") ? 1 : 2];
        }
        if (m == Registry.gameSky && m.opt("solid") != null && m.getI("theme") == 4) {      // One color: the top a bit darker
            int c = m.color("solid") & 0xFFFFFF;
            float k = key.equals("c0") ? 0.55f : key.equals("c1") ? 0.8f : 1f;
            int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), b = (int) ((c & 255) * k);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        if (m.opt("theme") != null && m.getI("theme") == 1 && m.opt("tint") != null) {
            int c = m.color("tint") & 0xFFFFFF;
            float k = key.equals("c0") ? 0.08f : key.equals("c1") ? 0.4f : 1f;
            int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), b = (int) ((c & 255) * k);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        return m.color(key);
    }

}
