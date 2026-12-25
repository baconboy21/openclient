package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Little drawing helpers so every screen looks the same. */
public final class Ui {
    public static final int DEFAULT_ACCENT = 0xFF3D5AFE;   // OpenClient blue
    public static final float DEFAULT_HUE;
    private static final float ACC_S, ACC_B;
    static {
        float[] hsb = java.awt.Color.RGBtoHSB((DEFAULT_ACCENT >> 16) & 255, (DEFAULT_ACCENT >> 8) & 255, DEFAULT_ACCENT & 255, null);
        DEFAULT_HUE = hsb[0];
        ACC_S = hsb[1];
        ACC_B = hsb[2];
    }
    public static int ACCENT = DEFAULT_ACCENT;   // main highlight color (changes with the menu hue)
    private static float hue = DEFAULT_HUE;

    /** Reads the saved menu color (Client Info) and updates the highlight color everywhere. */
    public static void refreshAccent() {
        setHue(Settings.getFloat("ui.hue", DEFAULT_HUE));
    }

    public static void setHue(float h) {
        h = Math.max(0f, Math.min(1f, h));
        hue = h;
        ACCENT = Math.abs(h - DEFAULT_HUE) < 0.002f ? DEFAULT_ACCENT : (0xFF000000 | (java.awt.Color.HSBtoRGB(h, ACC_S, ACC_B) & 0xFFFFFF));
    }

    public static float hue() { return hue; }

    /** The highlight color with your own see-through amount (0-255). */
    public static int accentA(int a) { return (a << 24) | (ACCENT & 0xFFFFFF); }

    /** A lighter highlight, for hovering. */
    public static int accentHot() {
        return Math.abs(hue - DEFAULT_HUE) < 0.002f ? 0xFF5C76FF : (0xFF000000 | (java.awt.Color.HSBtoRGB(hue, Math.max(0f, ACC_S - 0.12f), Math.min(1f, ACC_B + 0.03f)) & 0xFFFFFF));
    }

    /** Color for small headings: a light tint on the dark theme, a deeper one on the light theme. */
    public static int accentText() {
        if (Theme.glass) return Theme.mix(ACCENT, 0xFFFFFFFF, 0.72f);
        if (!Theme.dark) return Math.abs(hue - DEFAULT_HUE) < 0.002f ? 0xFF2D47D8 : (0xFF000000 | (java.awt.Color.HSBtoRGB(hue, Math.min(1f, ACC_S + 0.05f), 0.78f) & 0xFFFFFF));
        return Math.abs(hue - DEFAULT_HUE) < 0.002f ? 0xFF93A4FF : (0xFF000000 | (java.awt.Color.HSBtoRGB(hue, 0.42f, 1f) & 0xFFFFFF));
    }

    /** A five-point star. filled = solid, otherwise only the outline. */
    public static void star(float cx, float cy, float r, boolean filled, int argb) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(((argb >> 16) & 255) / 255f, ((argb >> 8) & 255) / 255f, (argb & 255) / 255f, ((argb >>> 24) & 255) / 255f);
        GL11.glBegin(filled ? GL11.GL_TRIANGLE_FAN : GL11.GL_LINE_LOOP);
        if (filled) GL11.glVertex2f(cx, cy);
        int n = filled ? 11 : 10;
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + (i % 10) * Math.PI / 5;
            float rr = (i % 2 == 0) ? r : r * 0.42f;
            GL11.glVertex2f(cx + (float) Math.cos(a) * rr, cy + (float) Math.sin(a) * rr);
        }
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private Ui() {}

    public static void rect(int x, int y, int w, int h, int c) {
        Gui.drawRect(x, y, x + w, y + h, c);
    }

    public static void outline(int x, int y, int w, int h, int c) {
        rect(x, y, w, 1, c);
        rect(x, y + h - 1, w, 1, c);
        rect(x, y, 1, h, c);
        rect(x + w - 1, y, 1, h, c);
    }

    public static void tex(ResourceLocation r, int x, int y, int w, int h) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(r);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x, y, 0f, 0f, 256, 256, w, h, 256f, 256f);
    }

    /** Only draw inside this box (GUI pixels) until endClip(). */
    public static void clip(int x, int y, int w, int h) {
        Minecraft mc = Minecraft.getMinecraft();
        int sf = UIFont.scaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * sf, mc.displayHeight - (y + h) * sf, Math.max(0, w * sf), Math.max(0, h * sf));
    }

    public static void endClip() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void solidOn() {
        GlStateManager.disableCull();        // our shapes are drawn in the other direction; the world leaves culling on
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** Smooth rounded rectangle (one draw call). */
    public static void round(float x, float y, float w, float h, float r, int argb) {
        r = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
        int a = (argb >>> 24) & 255, rr = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        solidOn();
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x + w / 2f, y + h / 2f, 0).color(rr, g, b, a).endVertex();
        int seg = r < 1.2f ? 1 : 6;
        float[][] c = {{x + r, y + r, 180}, {x + w - r, y + r, 270}, {x + w - r, y + h - r, 0}, {x + r, y + h - r, 90}};
        for (int k = 0; k < 4; k++) {
            for (int i = 0; i <= seg; i++) {
                double ang = Math.toRadians(c[k][2] + 90.0 * i / seg);
                wr.pos(c[k][0] + Math.cos(ang) * r, c[k][1] + Math.sin(ang) * r, 0).color(rr, g, b, a).endVertex();
            }
        }
        double ang0 = Math.toRadians(180);
        wr.pos(c[0][0] + Math.cos(ang0) * r, c[0][1] + Math.sin(ang0) * r, 0).color(rr, g, b, a).endVertex();
        t.draw();
        GlStateManager.enableTexture2D();
    }

    /** A box that is only rounded at the bottom. */
    public static void roundBottom(float x, float y, float w, float h, float r, int argb) {
        r = Math.max(0f, Math.min(r, Math.min(w / 2f, h)));
        int a = (argb >>> 24) & 255, rr = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        solidOn();
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x, y, 0).color(rr, g, b, a).endVertex();
        wr.pos(x + w, y, 0).color(rr, g, b, a).endVertex();
        for (int i = 0; i <= 6; i++) { double q = Math.toRadians(15 * i); wr.pos(x + w - r + Math.cos(q) * r, y + h - r + Math.sin(q) * r, 0).color(rr, g, b, a).endVertex(); }
        for (int i = 0; i <= 6; i++) { double q = Math.toRadians(90 + 15 * i); wr.pos(x + r + Math.cos(q) * r, y + h - r + Math.sin(q) * r, 0).color(rr, g, b, a).endVertex(); }
        t.draw();
        GlStateManager.enableTexture2D();
    }

    /** A gradient from top to bottom. */
    public static void gradV(float x, float y, float w, float h, int top, int bottom) {
        solidOn();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x, y + h, 0).color((bottom >> 16) & 255, (bottom >> 8) & 255, bottom & 255, 255).endVertex();
        wr.pos(x + w, y + h, 0).color((bottom >> 16) & 255, (bottom >> 8) & 255, bottom & 255, 255).endVertex();
        wr.pos(x + w, y, 0).color((top >> 16) & 255, (top >> 8) & 255, top & 255, 255).endVertex();
        wr.pos(x, y, 0).color((top >> 16) & 255, (top >> 8) & 255, top & 255, 255).endVertex();
        t.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();
    }

    /** A see-through gradient from top to bottom (colors with alpha). */
    public static void fadeV(float x, float y, float w, float h, int top, int bottom) {
        solidOn();
        GlStateManager.disableAlpha();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x, y + h, 0).color((bottom >> 16) & 255, (bottom >> 8) & 255, bottom & 255, bottom >>> 24).endVertex();
        wr.pos(x + w, y + h, 0).color((bottom >> 16) & 255, (bottom >> 8) & 255, bottom & 255, bottom >>> 24).endVertex();
        wr.pos(x + w, y, 0).color((top >> 16) & 255, (top >> 8) & 255, top & 255, top >>> 24).endVertex();
        wr.pos(x, y, 0).color((top >> 16) & 255, (top >> 8) & 255, top & 255, top >>> 24).endVertex();
        t.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }

    /** What is behind a menu that was opened from the title screen: the title screen's background instead of black. In a world this does nothing. */
    public static void backdrop(int w, int h) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) return;
        boolean ok = false;
        try { ok = SkyShader.draw(mc, w, h); } catch (Throwable ignored) {}
        if (!ok) gradH(0, 0, w, h, 0x2D5BFF, 0xB9CCFF);
        GlStateManager.enableBlend();
    }

    /** The window every big OpenClient menu sits in: a side bar and a body. */
    public static void window(float x0, float y0, float pw, float ph, float side, float r) {
        if (Theme.glass) {
            Theme.panel(x0, y0, side - 4, ph, 16);
            Theme.panel(x0 + side + 4, y0, pw - side - 4, ph, 16);
            return;
        }
        for (int i = 5; i >= 1; i--) round(x0 - i * 1.6f, y0 - i * 1.6f + 2, pw + i * 3.2f, ph + i * 3.2f, r + i * 1.6f, 0x0A000000);
        round(x0 - 1, y0 - 1, pw + 2, ph + 2, r + 1, Theme.dark ? 0x40FFFFFF : 0x30000000);
        round(x0, y0, pw, ph, r, Theme.BG);
        round(x0, y0, side, ph, r, Theme.SIDE);
        Gui.drawRect((int) (x0 + side - 12), (int) y0, (int) (x0 + side), (int) (y0 + ph), Theme.SIDE);
        Gui.drawRect((int) (x0 + side), (int) y0, (int) (x0 + side + 1), (int) (y0 + ph), Theme.LINE);
    }

    /** A slice of a ring (angles in degrees, 0 = right, going clockwise on screen). */
    public static void wedge(float cx, float cy, float r0, float r1, float a0, float a1, int argb) {
        int a = (argb >>> 24) & 255, rr = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        solidOn();
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
        int n = Math.max(2, (int) ((a1 - a0) / 3f));
        for (int i = 0; i <= n; i++) {
            double ang = Math.toRadians(a0 + (a1 - a0) * i / n);
            double c = Math.cos(ang), s = Math.sin(ang);
            wr.pos(cx + c * r1, cy + s * r1, 0).color(rr, g, b, a).endVertex();
            wr.pos(cx + c * r0, cy + s * r0, 0).color(rr, g, b, a).endVertex();
        }
        t.draw();
        GlStateManager.enableTexture2D();
    }

    /** Left-to-right color fade. */
    public static void gradH(float x, float y, float w, float h, int left, int right) {
        solidOn();
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        wr.pos(x, y + h, 0).color((left >> 16) & 255, (left >> 8) & 255, left & 255, 255).endVertex();
        wr.pos(x + w, y + h, 0).color((right >> 16) & 255, (right >> 8) & 255, right & 255, 255).endVertex();
        wr.pos(x + w, y, 0).color((right >> 16) & 255, (right >> 8) & 255, right & 255, 255).endVertex();
        wr.pos(x, y, 0).color((left >> 16) & 255, (left >> 8) & 255, left & 255, 255).endVertex();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        t.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture2D();
    }

    /** Hue wheel: angle = hue, distance from the middle = how strong the color is. v = brightness 0..1. */
    public static void wheel(float cx, float cy, float rad, float v) {
        solidOn();
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION_COLOR);
        int vc = (int) (v * 255);
        wr.pos(cx, cy, 0).color(vc, vc, vc, 255).endVertex();
        int n = 90;
        for (int i = 0; i <= n; i++) {
            double ang = Math.PI * 2 * i / n;
            int rgb = java.awt.Color.HSBtoRGB(i / (float) n, 1f, v);
            wr.pos(cx + Math.cos(ang) * rad, cy + Math.sin(ang) * rad, 0)
                    .color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 255).endVertex();
        }
        t.draw();
        GlStateManager.enableTexture2D();
    }

    /** Pill-shaped on/off switch. */
    public static void pill(float x, float y, float w, float h, boolean on) {
        round(x, y, w, h, h / 2f, on ? ACCENT : Theme.PILL_OFF);
        float k = h - 4f;
        round(on ? x + w - k - 2 : x + 2, y + 2, k, k, k / 2f, 0xFFFFFFFF);
    }

    /** A small on/off switch, 24 x 12. */
    public static void toggle(int x, int y, boolean on) {
        pill(x, y, 24, 12, on);
    }
}
