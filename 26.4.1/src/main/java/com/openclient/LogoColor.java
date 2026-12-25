package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.compat.ScaledResolution;

import java.awt.Color;

/**
 * The color of "CLIENT" in the OPENCLIENT logo. It takes the main color of whatever is behind it (a sky, your own picture
 * or GIF, your own colors) and then makes it lighter or darker until you can read it easily.
 * It looks at the screen a few times after the background changed, not every frame, so it costs nothing.
 */
final class LogoColor {
    private LogoColor() {}

    /** OPEN in the mod menu, capes, skins and pause menu: a strong version of your menu color. */
    static int open() {
        if (!Theme.dark && !Theme.glass) return Ui.ACCENT;
        return 0xFF000000 | Color.HSBtoRGB(Ui.hue(), 0.62f, 1f);
    }

    /** A color that is looked up a few times after its background changed. */
    private static final class Look { String key = ""; int looks, color; long next; }
    private static final Look MENU = new Look(), SMALL = new Look();

    private static int look(Look l, String key, Minecraft mc, float[] area, float[] box, float k, float least) {
        long now = System.currentTimeMillis();
        if (!key.equals(l.key)) { l.key = key; l.looks = 0; l.next = now; if (l.color == 0) l.color = open(); }
        if (l.looks < 6 && now >= l.next) {
            l.looks++;
            l.next = now + (l.looks < 4 ? 250 : 1200);
            boolean o = outline;
            float w = mc.displayWidth / k, h = mc.displayHeight / k;
            final boolean fo = o;
            ask(new float[]{area[0] / w, area[1] / h, area[2] / w, area[3] / h}, box[0] / w, box[1] / h, box[2] / w, box[3] / h, least, c -> { l.color = c; outline = fo; });
        }
        return l.color;
    }

    static boolean matches(Minecraft mc, boolean picture) { return picture || Theme.glass && mc.theWorld == null && Registry.menuSky != null && Registry.menuSky.isOn(); }

    /** The same, but it takes the color of your own picture (or of the title screen behind the glass). Boxes in menu units, k = screen pixels per unit. */
    static int open(Minecraft mc, float[] area, float[] box, float k, boolean picture) {
        if (!matches(mc, picture)) { MENU.key = ""; return open(); }
        return look(MENU, picture + "|" + Registry.menuPic.getS("file") + "|" + Registry.menuPic.getF("cover") + "|" + Theme.mode() + "|" + Registry.menuSky.getI("theme") + "|" + Registry.menuSky.getS("file"), mc, area, box, k, 0.6f);
    }

    /** For the small picture of the title screen in the settings. */
    static int small(Minecraft mc, float[] area, float[] box, float k) {
        Module m = Registry.menuSky;
        if (m.opt("logomatch") != null && !m.getB("logomatch")) return NORMAL;
        return look(SMALL, m.getI("theme") + "|" + m.getI("layout") + "|" + m.getS("file") + "|" + m.color("c0") + m.color("c1") + m.color("c2") + m.color("tint"), mc, area, box, k, 0.4f);
    }

    /** For the little preview of the loading screen: use this color and do not look at the screen. */
    static int fixed = 0;

    static final int NORMAL = 0xFF9DB8FF;
    private static String key = "";
    private static int looks = 0, target = NORMAL;
    private static long next = 0, last = 0;
    private static float r = 157, g = 184, b = 255;
    private static boolean first = true;

    /** Call this right after the background is drawn. x, y, w, h: where the logo goes, in the same units as width and height. */
    static int get(Minecraft mc, float x, float y, float w, float h, float width, float height) {
        if (fixed != 0) { outline = true; return fixed; }
        Module m = Registry.menuSky;
        if (m == null || m.opt("logomatch") != null && !m.getB("logomatch")) { outline = false; return NORMAL; }
        long now = System.currentTimeMillis();
        String k = m.isOn() + "|" + m.getI("theme") + "|" + m.getI("layout") + "|" + m.getS("file") + "|" + m.color("c0") + "|" + m.color("c1") + "|" + m.color("c2") + "|" + m.color("tint") + "|" + m.getF("bright");
        if (!k.equals(key)) { key = k; looks = 0; next = now + (first ? 0 : 60); }
        if (looks < 7 && now >= next) {                         // the picture may still be loading, so look again a few times
            looks++;
            next = now + (looks < 5 ? 250 : 1500);
            ask(new float[]{0, 0, 1, 1}, x / width, y / height, w / width, h / height, 0.4f, c -> { target = c; if (first) { first = false; r = target >> 16 & 255; g = target >> 8 & 255; b = target & 255; } });
        }
        float f = Math.min(1f, Math.max(0, now - last) / 180f);
        last = now;
        r += ((target >> 16 & 255) - r) * f; g += ((target >> 8 & 255) - g) * f; b += ((target & 255) - b) * f;
        return 0xFF000000 | Math.round(r) << 16 | Math.round(g) << 8 | Math.round(b);
    }

    private static float lin(float c) { return c <= 0.04045f ? c / 12.92f : (float) Math.pow((c + 0.055f) / 1.055f, 2.4); }
    static float lum(int c) { return 0.2126f * lin((c >> 16 & 255) / 255f) + 0.7152f * lin((c >> 8 & 255) / 255f) + 0.0722f * lin((c & 255) / 255f); }
    static float contrast(float a, float b) { return (Math.max(a, b) + 0.05f) / (Math.min(a, b) + 0.05f); }

    /** One thing to find a color for, as soon as the picture on the screen is finished. */
    private record Ask(float[] area, float fx, float fy, float fw, float fh, float least, java.util.function.IntConsumer then) {}
    private static final java.util.List<Ask> asks = new java.util.ArrayList<Ask>();

    private static void ask(float[] area, float fx, float fy, float fw, float fh, float least, java.util.function.IntConsumer then) {
        if (asks.size() < 8) asks.add(new Ask(area, fx, fy, fw, fh, least, then));
    }

    /** Before a new picture starts: the last one is finished, so it can be looked at. */
    static void tick() {
        if (asks.isEmpty()) return;
        final java.util.List<Ask> now = new java.util.ArrayList<Ask>(asks);
        asks.clear();
        try {
            net.minecraft.client.Screenshot.takeScreenshot(Minecraft.real().gameRenderer.mainRenderTarget(), img -> {
                try { for (Ask a : now) a.then.accept(pick(img, a.area, a.fx, a.fy, a.fw, a.fh, a.least)); }
                catch (Throwable t) { Knives.logOnce("logo color", t); }
                finally { img.close(); }
            });
        } catch (Throwable t) { Knives.logOnce("logo color", t); }
    }

    private static int pick(com.mojang.blaze3d.platform.NativeImage img, float[] area, float fx, float fy, float fw, float fh, float least) {
        int W = img.getWidth(), H = img.getHeight();
        float[] hist = new float[36], sx = new float[36], sy = new float[36];
        float[] hsv = new float[3];
        double satAll = 0;
        int n = 0;
        java.util.List<Float> near = new java.util.ArrayList<Float>();
        for (int i = 0; i < 40; i++) {
            boolean logo = i >= 28;                                       // 28 lines over the whole screen, 12 behind the logo
            // the lines behind the logo are right above and below it, because the logo itself is in this picture too
            float v = logo ? (i % 2 == 0 ? fy - fh * (0.15f + 0.05f * (i - 28)) : fy + fh * (1.15f + 0.05f * (i - 28))) : area[1] + area[3] * (i + 0.5f) / 28f;
            int yy = Math.max(0, Math.min(H - 1, (int) (v * H)));
            int from = logo ? (int) ((fx + fw * 0.4f) * W) : (int) (area[0] * W), to = logo ? (int) ((fx + fw) * W) : (int) ((area[0] + area[2]) * W), step = Math.max(1, (to - from) / 90);
            for (int q = Math.max(0, from); q < Math.min(W, to); q += step) {
                int px = img.getPixel(q, yy), cr = px >> 16 & 255, cg = px >> 8 & 255, cb = px & 255;
                if (logo) near.add(lum(cr << 16 | cg << 8 | cb));
                Color.RGBtoHSB(cr, cg, cb, hsv);
                float p = hsv[1] * hsv[1] * hsv[2] * (logo ? 1.5f : 1f);
                satAll += hsv[1] * hsv[2]; n++;
                int bin = Math.min(35, (int) (hsv[0] * 36));
                hist[bin] += p;
                sx[bin] += p * (float) Math.cos(hsv[0] * 2 * Math.PI); sy[bin] += p * (float) Math.sin(hsv[0] * 2 * Math.PI);
            }
        }
        java.util.Collections.sort(near);
        float lo = near.get(near.size() / 8), hi = near.get(near.size() * 7 / 8), mid = near.get(near.size() / 2);
        int best = 0;
        float bv = -1;
        for (int i = 0; i < 36; i++) {
            float v = hist[i] + 0.7f * (hist[(i + 1) % 36] + hist[(i + 35) % 36]);
            if (v > bv) { bv = v; best = i; }
        }
        float cx = 0, cy = 0;
        for (int d = -1; d <= 1; d++) { cx += sx[(best + d + 36) % 36]; cy += sy[(best + d + 36) % 36]; }
        float hue = (float) (Math.atan2(cy, cx) / (2 * Math.PI));
        if (hue < 0) hue += 1f;
        boolean gray = satAll / Math.max(1, n) < 0.05;                      // a black and white picture has no color to take
        int win = NORMAL;
        float score = -99, clear = 0;
        for (int s = gray ? 0 : Math.round(least * 10); s <= 10; s++) for (int v = 7; v <= 10; v++) {       // the strongest version of that color that is still easy to read
            float S = gray ? s * 0.02f : s / 10f, V = v / 10f;
            int c = Color.HSBtoRGB(hue, S, V);
            float L = lum(c), con = Math.min(contrast(L, mid), Math.min(contrast(L, lo), contrast(L, hi)) * 1.25f), white = contrast(L, 1f);
            float q = Math.min(con, 4f) * 1.0f + Math.min(white, 1.7f) * 2.6f + S * V * 3f;
            if (L < 0.17f) continue;                                         // a dark logo looks dull: then rather a bright one with an outline
            if (con >= 2.6f && q > score) { score = q; win = c; clear = con; }
        }
        outline = clear == 0 || contrast(1f, mid) < 2.4f;                  // white letters (OPEN) need it too on a bright picture
        if (outline) {                                                      // nothing is clear enough: a strong bright color, and a dark outline around it
            for (int s = gray ? 1 : 10; s >= 0; s--) {
                win = Color.HSBtoRGB(hue, gray ? s * 0.05f : s / 10f, 1f);
                if (lum(win) >= 0.27f) break;
            }
        }
        return 0xFF000000 | win;
    }

    private static boolean outline = false;

    static int dark(int c) {
        float[] q = Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
        return 0xFF000000 | Color.HSBtoRGB(q[0], Math.min(0.75f, q[1]), 0.16f);
    }

    /** Draws the logo. When the background is too close to the color, the letters get a dark outline, so you can always read it. */
    static void draw(float x, float y, float w, int color) {
        float[] q = java.awt.Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, null);
        if (outline) {
            int dark = 0xFF000000 | Color.HSBtoRGB(q[0], Math.min(0.75f, q[1]), 0.16f);
            float p = UIFont.fitHeight("OPENCLIENT", w) / 7f;                 // one pixel of a letter
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 2; j++)
                if (i != 0 || j != 0) UIFont.drawFit("OPENCLIENT", x + i * p, y + j * p, w, dark, false);
        }
        UIFont.drawFit("OPENCLIENT", x, y, w, 0xFFFFFFFF, 4, color, !outline);
    }
}
