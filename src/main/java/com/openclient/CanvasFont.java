package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Minecraft's font for the big menus (mod menu, capes, skins). Those menus draw on their own canvas where one
 * "unit" is ppu screen pixels. Each font pixel is drawn as exactly k screen pixels (a whole number), and the text
 * starts on a whole screen pixel, so it is always sharp.
 */
public final class CanvasFont {
    private final Ttf ttf;           // Polyglass: a smooth font instead of Minecraft's
    private final float ppu, ms, s;   // s = canvas units per font pixel

    /** k = screen pixels per font pixel; ms = how much the canvas is scaled from GUI units. */
    public CanvasFont(float ppu, float ms, int k) {
        this.ppu = ppu;
        this.ms = ms;
        this.s = Math.max(1, k) / ppu;
        this.ttf = null;
    }

    /** A smooth font, px screen pixels in size. */
    public CanvasFont(float ppu, float ms, int which, int px, boolean bold) {
        this.ppu = ppu;
        this.ms = ms;
        this.s = 1f / ppu;
        this.ttf = Ttf.get(which, px, bold);
    }

    boolean works() { return ttf != null; }

    private static FontRenderer fr() { return Minecraft.getMinecraft().fontRendererObj; }

    public float w(String t) { return ttf != null ? ttf.width(t) / ppu : fr().getStringWidth(t) * s; }

    /** Height of the letters (for centering). */
    public float h() { return ttf != null ? ttf.capHeight / ppu : 8f * s; }

    private float snap(float v) { return Math.round(v * ppu) / ppu; }

    public void draw(String t, float x, float y, int c, boolean shadow) {
        if ((c >>> 24) == 0) c |= 0xFF000000;
        if (ttf != null) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(snap(x), snap(y), 0f);
            GlStateManager.scale(1f / ppu, 1f / ppu, 1f);
            ttf.draw(t, 0f, 0f, c);
            GlStateManager.popMatrix();
            return;
        }
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.pushMatrix();
        GlStateManager.translate(snap(x), snap(y), 0f);
        GlStateManager.scale(s, s, 1f);
        fr().drawString(t, 0f, 0f, c, shadow);
        GlStateManager.popMatrix();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public void center(String t, float cx, float y, int c) { draw(t, cx - w(t) / 2f, y, c, false); }
    public void right(String t, float rx, float y, int c) { draw(t, rx - w(t), y, c, false); }
    /** Vertically centered inside a box of height bh starting at y. */
    public void mid(String t, float x, float y, float bh, int c) { draw(t, x, y + (bh - h()) / 2f, c, false); }
    public void midCenter(String t, float cx, float y, float bh, int c) { center(t, cx, y + (bh - h()) / 2f, c); }

    /** Cuts the text (adding "..") so it fits in maxW. */
    public String fit(String t, float maxW) {
        if (w(t) <= maxW) return t;
        while (t.length() > 1 && w(t + "..") > maxW) t = t.substring(0, t.length() - 1);
        return t + "..";
    }
}
