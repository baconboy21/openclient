package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.compat.FontRenderer;
import com.openclient.compat.Gui;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.GL11;

/**
 * Two bigger looks for the pause menu (PauseScreen does the clicking and the settings):
 *  - Slant: a slanted panel on the left with a big PAUSED. The button you point at lights up; everything stays inside the panel.
 *  - Showcase: you in the middle with everything you wear, buttons on both sides, the game blurry behind.
 */
final class PauseStyles {
    static final int SLANT = 2, SHOWCASE = 3;
    /** The smallest space both looks need; in a smaller window everything is drawn smaller. */
    static final int MINW = 540, MINH = 340;

    /** What each button does (the numbers PauseScreen uses), in the order they are shown. */
    static final int[] ACT = {0, 1, 2, 7, 4, 3, 5, 6};
    private static final String[] NAME = {"Back to game", "Mods", "Edit HUD", "Cosmetics", "Profiles", "Screenshots", "Options", ""};
    private static final String[] ICON = {"play", "sliders", "move", "shirt", "user", "camera", "gear", "back"};
    private static final String[] SUB = {"", "Turn things on and off", "Move things around", "Hats, wings, auras", "Save your setup", "See your pictures", "Minecraft settings", ""};
    private static final int RED = 0xFFFF6B7D, WHITE = 0xFFFFFFFF;

    /** What the menu shows besides the buttons. */
    static final class Info {
        String name, where, ping, time, leave;
        int pingColor;
        boolean chips, preview, glass;
        float dim;
    }

    private final float[] hov = new float[8];                // how much each button is lit up (0 to 1)
    private final long born = System.nanoTime();
    private long last = born;
    private float yaw = 14f;

    private static boolean still() { return Registry.reduceMotion != null && Registry.reduceMotion.isOn(); }

    /** The opening move: 0 = just opened, 1 = done. late = seconds this piece waits. */
    private float in(float late, Info i) {
        if (i.preview || still()) return 1f;
        float t = Math.max(0f, Math.min(1f, ((System.nanoTime() - born) / 1e9f - late) / 0.22f));
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    private void step(int style, int w, int h, int mx, int my) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        int hot = at(style, w, h, mx, my);
        for (int i = 0; i < 8; i++) {
            float to = i == hot ? 1f : 0f;
            hov[i] = still() ? to : hov[i] + (to - hov[i]) * (1f - (float) Math.exp(-dt * 18f));
        }
        float ty = mx < -500 ? 14f : Math.max(-38f, Math.min(38f, (mx - w / 2f) * 0.14f));   // you look toward the mouse
        yaw = still() ? 14f : yaw + (ty - yaw) * (1f - (float) Math.exp(-dt * 9f));
    }

    /** Which button is under the mouse (its place in the list), or -1. */
    static int at(int style, int w, int h, int mx, int my) {
        for (int i = 0; i < 8; i++) {
            float[] b = box(style, w, h, i);
            float s = style == SLANT ? LEAN * (b[1] + b[3] - my) : 0f, e = style == SLANT ? LEAN * (my - b[1]) : 0f;    // slanted sides
            if (mx >= b[0] + s && mx < b[0] + b[2] - e && my >= b[1] && my < b[1] + b[3]) return i;
        }
        return -1;
    }

    static float[] box(int style, int w, int h, int i) { return style == SLANT ? slantBox(w, h, i) : showBox(w, h, i); }

    // ---------------------------------------------------------------- Slant
    private static final float LEAN = 0.289f;                // how far the slanted lines move sideways for every pixel down
    private static final int LEFT = 34;

    private static float edge(int w, float y) { return Math.min(392f, Math.max(310f, w * 0.60f)) - LEAN * y; }
    private static int slantStep(int h) { return Math.max(27, Math.min(36, (h - 104) / 8)); }
    private static float slantTop(int h) { return Math.max(12f, (h - (62 + 8 * slantStep(h))) / 2f); }

    private static float[] slantBox(int w, int h, int i) {
        int st = slantStep(h), bh = st - (st > 30 ? 8 : 5);
        float y = slantTop(h) + 62 + i * st;
        return new float[]{LEFT, y, edge(w, y) - 24 - LEFT, bh};
    }

    void slant(int w, int h, int mx, int my, Info n) {
        step(SLANT, w, h, mx, my);
        FontRenderer f = Minecraft.getMinecraft().fontRendererObj;
        boolean dark = Theme.dark || n.glass;
        Gui.drawRect(0, 0, w, h, Theme.alpha(0x04060E, Math.round(255 * n.dim * 0.4f)));
        float off = -(1f - in(0f, n)) * 90f;
        GlStateManager.pushMatrix();
        GlStateManager.translate(off, 0f, 0f);

        // the panel, a colored line and a thin one next to it
        float a = edge(w, 0), b = edge(w, h), l = n.preview ? 0f : -100f;      // it slides in from outside the screen
        if (n.glass) {
            if (!n.preview) Glass.capture(Theme.blur());
            Glass.slab(l, a, b, 0, h, Theme.alpha(Registry.polyglass == null ? 0x1A2440 : Registry.polyglass.color("tint"), 105), 0.80f);
        } else slab(l, l, a, b, 0, h, dark ? 0xFF090C18 : 0xFFF3F6FD, dark ? 0xFF101630 : 0xFFE3EAFB, 0.6f);
        slab(a, b, a + 4, b + 4, 0, h, Ui.ACCENT, Ui.ACCENT, 0.6f);
        slab(a + 4, b + 4, a + 16, b + 16, 0, h, Ui.accentA(70), Ui.accentA(0), 0.1f);
        slab(a + 11, b + 11, a + 12.2f, b + 12.2f, 0, h, 0xC0FFFFFF, 0xC0FFFFFF, 0.6f);

        float y = slantTop(h);
        int title = dark ? WHITE : 0xFF101A38;
        big("PAUSED", LEFT + 5, y, 4f, title, dark);
        float sx = LEFT + 7, sy = y + 39;
        if (n.chips) {
            sx += small(f, "OPENCLIENT", sx, sy, tone(dark, n.glass)) + 9;
            sx += small(f, f.trimStringToWidth(n.where, 100), sx, sy, soft(dark, n.glass)) + 9;
            if (n.ping != null) { Ui.round(sx, sy + 1, 4, 4, 2, n.pingColor); sx += 7; sx += small(f, n.ping, sx, sy, soft(dark, n.glass)) + 9; }
            sx += small(f, n.time, sx, sy, soft(dark, n.glass)) + 9;
        } else sx += small(f, "OPENCLIENT", sx, sy, tone(dark, n.glass)) + 9;

        for (int i = 0; i < 8; i++) {
            float[] r = slantBox(w, h, i);
            float k = hov[i], x = r[0] - (1f - in(0.03f + 0.022f * i, n)) * 60f, s = LEAN * r[3], e = r[0] + r[2] + 9f * k, yy = r[1], bh = r[3];
            boolean quit = i == 7;
            int base = quit ? (dark ? 0x30FF5A6E : 0x38E5485C) : i == 0 ? Ui.accentA(dark ? 0x66 : 0x40) : dark ? 0x12FFFFFF : 0x12102050;
            int hl = quit ? 0xFFE5485C : Ui.ACCENT, hr = quit ? 0xFFFF7D8C : Theme.mix(Ui.ACCENT, WHITE, 0.30f);
            slab(x + s, x, e, e - s, yy, bh, base, i == 0 && !quit ? Ui.accentA(dark ? 0x40 : 0x26) : base, 0.6f);
            if (k > 0.01f) {
                int ka = Math.round(255 * k);
                slab(x + s, x, e, e - s, yy - 1, bh + 2, Theme.alpha(hl, ka / 3), Theme.alpha(hl, ka / 3), 9f);          // the glow around it
                slab(x + s, x, e, e - s, yy, bh, Theme.alpha(hl, ka), Theme.alpha(hr, ka), 0.6f);
            }
            int bar = Theme.mix(quit ? RED : Theme.mix(Ui.ACCENT, WHITE, 0.15f), WHITE, k);
            slab(x + s, x, x + s + 3, x + 3, yy, bh, bar, bar, 0.6f);
            int txt = Theme.mix(quit ? (dark ? 0xFFFF8B9A : 0xFFC42F45) : dark ? WHITE : 0xFF1B2440, WHITE, k);
            int ic = Theme.mix(quit ? txt : i == 0 && dark ? WHITE : tone(dark, n.glass), WHITE, k), sl = Math.round(4 * k);
            icon(ICON[i], x + 21 + sl, yy + bh / 2f - 7, 14, ic, dark ? 0xFF161B2C : 0xFFE6ECFA);
            text(f, quit ? n.leave : NAME[i], x + 44 + sl, yy + (bh - 8) / 2f + 0.5f, txt, dark || k > 0.5f);
        }
        GlStateManager.popMatrix();
    }

    // ---------------------------------------------------------------- Showcase
    private static float showY(int h) { return h / 2f - 22; }

    private static float[] showBox(int w, int h, int i) {
        float cx = w / 2f, cy = showY(h);
        if (i == 0) return new float[]{cx - 92, cy + 158, 118, 26};
        if (i == 7) return new float[]{cx + 32, cy + 158, 60, 26};
        int r = (i - 1) % 3;
        return new float[]{i <= 3 ? cx - 100 - 150 : cx + 100, cy - 72 + r * 50, 150, 40};
    }

    void showcase(int w, int h, int mx, int my, Info n) {
        step(SHOWCASE, w, h, mx, my);
        FontRenderer f = Minecraft.getMinecraft().fontRendererObj;
        boolean dark = Theme.dark || n.glass;
        float cx = w / 2f, cy = showY(h), o = in(0f, n);
        // the game, blurry and darker (just darker when the blur is off)
        boolean blur = false;
        if (!n.preview) {
            Glass.capture(0.75f);
            blur = Glass.live();
            if (blur) Glass.panel(-2, -2, w + 4, h + 4, 0, 0, 1f, 0f);
        }
        float veil = Math.min(0.9f, (blur ? 0.38f : 0.55f) + n.dim * 0.65f) * (n.glass ? 0.8f : 1f) * o;
        Gui.drawRect(0, 0, w, h, Theme.alpha(dark ? 0x080B1A : 0xE9EFFC, Math.round(255 * veil)));

        // a glow behind you and a glowing circle to stand on
        float fy = cy + 106;
        glow(cx, cy - 4, 170, 170, Ui.accentA(Math.round((dark ? 120 : 90) * o)));
        disc(cx, fy, 86, 16, Ui.accentA(Math.round(78 * o)));
        ring(cx, fy, 86, 16, 1f, Theme.alpha(Theme.mix(Ui.ACCENT, WHITE, 0.4f), Math.round(200 * o)));
        ring(cx, fy, 69, 12.6f, 0.8f, Theme.alpha(Theme.mix(Ui.ACCENT, WHITE, 0.4f), Math.round(140 * o)));
        GlStateManager.color(1f, 1f, 1f, 1f);
        float s = 102f * (0.92f + 0.08f * o);
        try { OpenMainMenu.preview(cx, fy + 3, s, yaw, null); } catch (Throwable t) { Knives.logOnce("pause menu character", t); }
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1f, 1f, 1f, 1f);

        // your name and where you are, under your feet (above your head there is room for hats)
        int title = dark ? WHITE : 0xFF101A38;
        float nw = f.getStringWidth(n.name) * 2f - 2f;
        float top = cy + 124;
        big(n.name, Math.round(cx - nw / 2f), top, 2f, title, dark);
        if (n.chips) {
            String wh = f.trimStringToWidth(n.where, 150);
            float t = sw(f, wh) + 9 + (n.ping != null ? 7 + sw(f, n.ping) + 9 : 0) + sw(f, n.time), x = cx - t / 2f, y = top + 19.5f;
            x += small(f, wh, x, y, soft(dark, n.glass)) + 9;
            if (n.ping != null) { Ui.round(x, y + 1, 4, 4, 2, n.pingColor); x += 7; x += small(f, n.ping, x, y, soft(dark, n.glass)) + 9; }
            small(f, n.time, x, y, soft(dark, n.glass));
        }

        for (int i = 1; i <= 6; i++) {
            float[] r = showBox(w, h, i);
            boolean l = i <= 3;
            float k = hov[i], x = r[0] + (l ? -1 : 1) * ((1f - in(0.04f + 0.03f * ((i - 1) % 3), n)) * 40f - 5f * k), y = r[1];
            if (k > 0.01f) for (int g = 3; g >= 1; g--) Ui.round(x - g * 1.5f, y - g * 1.5f, r[2] + g * 3, r[3] + g * 3, 9 + g * 1.5f, Ui.accentA(Math.round(34 * k)));
            int card = n.glass ? 0x1CFFFFFF : dark ? 0xE0101528 : 0xF2FFFFFF, line = Theme.mix(dark ? 0x24FFFFFF : 0x2A203060, 0xA0FFFFFF, k);
            Ui.round(x, y, r[2], r[3], 9, line);
            Ui.round(x + 0.75f, y + 0.75f, r[2] - 1.5f, r[3] - 1.5f, 8.3f, n.glass ? 0x78101830 : card | 0xFF000000);
            if (n.glass) Ui.round(x, y, r[2], r[3], 9, card);
            if (k > 0.01f) Ui.round(x + 0.75f, y + 0.75f, r[2] - 1.5f, r[3] - 1.5f, 8.3f, Ui.accentA(Math.round(255 * k)));
            int txt = Theme.mix(dark ? WHITE : 0xFF1B2440, WHITE, k), sub = Theme.mix(n.glass ? 0xE0FFFFFF : dark ? 0xFF8E99BC : 0xFF66708E, 0xFFE3E8FF, k), ic = Theme.mix(tone(dark, n.glass), WHITE, k);
            int behind = Theme.mix(dark ? 0xFF101528 : WHITE, Ui.ACCENT, k);
            icon(ICON[i], l ? x + r[2] - 31 : x + 13, y + 11, 18, ic, behind);
            text(f, NAME[i], l ? x + r[2] - 40 - f.getStringWidth(NAME[i]) + 1 : x + 40, y + 10, txt, dark || k > 0.5f);
            small(f, SUB[i], l ? x + r[2] - 40 - sw(f, SUB[i]) + 1 : x + 40, y + 23, sub);
        }
        float up = (1f - in(0.10f, n)) * 26f;
        for (int i = 0; i <= 7; i += 7) {
            float[] r = showBox(w, h, i);
            float k = hov[i], y = r[1] + up;
            boolean quit = i == 7;
            if (quit) Ui.round(r[0], y, r[2], r[3], 8, Theme.mix(dark ? 0x60FF5A6E : 0x50E5485C, 0xFFE5485C, k));
            else {
                Ui.round(r[0] - 1.5f, y - 1.5f, r[2] + 3, r[3] + 3, 9.5f, Ui.accentA(Math.round(40 + 60 * k)));
                Ui.round(r[0], y, r[2], r[3], 8, Theme.mix(Ui.ACCENT, Ui.accentHot(), k));
            }
            String t = quit ? "Leave" : NAME[0];
            float tw = f.getStringWidth(t) - 1 + (quit ? 0 : 15), tx = r[0] + (r[2] - tw) / 2f;
            if (!quit) { icon("play", Math.round(tx), y + 8, 10, WHITE, 0); tx += 15; }
            text(f, t, Math.round(tx), y + 9.5f, quit ? Theme.mix(dark ? 0xFFFFA9B4 : 0xFFC42F45, WHITE, k) : WHITE, dark || !quit || k > 0.5f);
        }
    }

    // ---------------------------------------------------------------- little helpers
    /** The light blue for icons and small headings. */
    private static int tone(boolean dark, boolean glass) { return glass ? Theme.mix(Ui.ACCENT, WHITE, 0.82f) : dark ? Theme.mix(Ui.ACCENT, WHITE, 0.45f) : Ui.ACCENT; }
    private static int soft(boolean dark, boolean glass) { return glass ? 0xF0FFFFFF : dark ? 0xFFB3BFE6 : 0xFF56617F; }

    private static void text(FontRenderer f, String s, float x, float y, int c, boolean shadow) {
        GlStateManager.enableBlend();
        f.drawString(s, x, y, c, shadow);
    }

    private static float sw(FontRenderer f, String s) { return (f.getStringWidth(s) - 1) * 0.75f; }

    /** Small gray text. Returns how wide it is. */
    private static float small(FontRenderer f, String s, float x, float y, int c) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        GlStateManager.scale(0.75f, 0.75f, 1f);
        f.drawString(s, 0, 0, c, false);
        GlStateManager.popMatrix();
        return sw(f, s);
    }

    private static void big(String s, float x, float y, float k, int c, boolean shadow) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        GlStateManager.scale(k, k, 1f);
        FontRenderer f = Minecraft.getMinecraft().fontRendererObj;
        if (shadow) f.drawString(s, 1, 1, 0x70000000, false);
        f.drawString(s, 0, 0, c, false);
        GlStateManager.popMatrix();
    }

    private static void icon(String n, float x, float y, int size, int c, int behind) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        if (n.equals("camera")) {
            float k = size / 12.5f;
            GlStateManager.scale(k, k, 1f);
            PauseScreen.camera(0.75f, 0.6f, c, behind);
        } else Icons.draw(Icons.named(n), 0, 0, size, c);
        GlStateManager.popMatrix();
    }

    private static void shapes() {
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
    }

    private static void shapesDone() {
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }

    private static void v(float x, float y, int c, float k) {
        GL11.glColor4f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f * k);
        GL11.glVertex2f(x, y);
    }

    /** A slanted box: left and right side at the top (lt, rt) and at the bottom (lb, rb), fading from one color to the other. soft = how wide its edges fade out, so they look smooth. */
    private static void slab(float lt, float lb, float rt, float rb, float y, float h, int left, int right, float soft) {
        shapes();
        float[] t = {lt - soft / 2, lt + soft / 2, rt - soft / 2, rt + soft / 2}, b = {lb - soft / 2, lb + soft / 2, rb - soft / 2, rb + soft / 2};
        int[] c = {left, left, right, right};
        float[] k = {0f, 1f, 1f, 0f};
        boolean wide = soft > 2f;                            // a glow fades at the top and bottom too
        float[] ys = wide ? new float[]{y - soft / 2, y + soft / 2, y + h - soft / 2, y + h + soft / 2} : new float[]{y, y + h};
        for (int q = 0; q + 1 < ys.length; q++) {
            float u0 = (ys[q] - y) / h, u1 = (ys[q + 1] - y) / h, a0 = wide && q == 0 ? 0f : 1f, a1 = wide && q == 2 ? 0f : 1f;
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i < 4; i++) {
                v(t[i] + (b[i] - t[i]) * u0, ys[q], c[i], k[i] * a0);
                v(t[i] + (b[i] - t[i]) * u1, ys[q + 1], c[i], k[i] * a1);
            }
            GL11.glEnd();
        }
        shapesDone();
    }

    /** A soft round light. */
    private static void glow(float cx, float cy, float rx, float ry, int c) {
        shapes();
        float[] r = {0f, 0.25f, 0.5f, 0.75f, 1f}, a = {1f, 0.80f, 0.42f, 0.13f, 0f};
        for (int q = 0; q < 4; q++) {
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= 48; i++) {
                double g = Math.PI * 2 * i / 48;
                float x = (float) Math.cos(g), y = (float) Math.sin(g);
                v(cx + x * rx * r[q], cy + y * ry * r[q], c, a[q]);
                v(cx + x * rx * r[q + 1], cy + y * ry * r[q + 1], c, a[q + 1]);
            }
            GL11.glEnd();
        }
        shapesDone();
    }

    private static void disc(float cx, float cy, float rx, float ry, int c) {
        shapes();
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        v(cx, cy, c, 1f);
        for (int i = 0; i <= 64; i++) { double g = Math.PI * 2 * i / 64; v(cx + (float) Math.cos(g) * rx, cy + (float) Math.sin(g) * ry, c, 1f); }
        GL11.glEnd();
        shapesDone();
    }

    /** A thin smooth circle line. */
    private static void ring(float cx, float cy, float rx, float ry, float th, int c) {
        shapes();
        float[] o = {-th, -th / 3, th / 3, th}, k = {0f, 1f, 1f, 0f};
        for (int q = 0; q < 3; q++) {
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= 64; i++) {
                double g = Math.PI * 2 * i / 64;
                float x = (float) Math.cos(g), y = (float) Math.sin(g);
                v(cx + x * (rx + o[q]), cy + y * (ry + o[q]), c, k[q]);
                v(cx + x * (rx + o[q + 1]), cy + y * (ry + o[q + 1]), c, k[q + 1]);
            }
            GL11.glEnd();
        }
        shapesDone();
    }
}
