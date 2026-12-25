package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

import java.util.HashMap;
import java.util.Map;

/**
 * Text for OpenClient's own screens. It is always Minecraft's own font, drawn at a whole-number size
 * (every font pixel is exactly 1, 2, 3... screen pixels), so it is sharp and never blurry.
 */
public class UIFont {
    private static final Map<String, UIFont> CACHE = new HashMap<String, UIFont>();

    /** GUI units per font pixel. */
    private final float s;
    /** Screen pixels per GUI unit when this font was made (used to line text up with real pixels). */
    private final float r;

    /** guiSize is the text height in GUI pixels (9 is about the size of normal Minecraft text). */
    private static int sfCache = 0, sfW = -1, sfH = -1, sfScale = -1;

    /** GUI scale factor, only recomputed when the window or GUI scale changes (it used to be rebuilt on every call). */
    public static int scaleFactor() {
        Minecraft mc = Minecraft.getMinecraft();
        if (sfCache == 0 || mc.displayWidth != sfW || mc.displayHeight != sfH || mc.gameSettings.guiScale != sfScale) {
            sfCache = new ScaledResolution(mc).getScaleFactor();
            sfW = mc.displayWidth;
            sfH = mc.displayHeight;
            sfScale = mc.gameSettings.guiScale;
        }
        return sfCache;
    }

    /** The title screen draws everything shrunk by this (1 = normal), so text has to be made at that size too. */
    public static volatile float menuK = 1f;

    /** Text that is about guiSize GUI pixels tall (9 = normal Minecraft text). */
    public static UIFont get(int guiSize) { return getPx(Math.round(guiSize * scaleFactor() * menuK), false); }

    public static UIFont get(int guiSize, boolean bold) { return get(guiSize); }

    /** Text that is about px screen pixels tall. */
    public static UIFont getPx(int px, boolean bold) { return getPx(px, bold, ""); }

    public static UIFont getPx(int px, boolean bold, String unused) {
        float r = scaleFactor() * menuK;
        int k = Math.max(1, Math.round(px / 9f));          // screen pixels per font pixel: always a whole number
        String key = k + "@" + r;
        UIFont f = CACHE.get(key);
        if (f == null) {
            f = new UIFont(k / r, r);
            CACHE.put(key, f);
        }
        return f;
    }

    private UIFont(float s, float r) {
        this.s = s;
        this.r = r;
    }

    private static FontRenderer fr() { return Minecraft.getMinecraft().fontRendererObj; }

    /** Height of the letters (good for centering text in a box). */
    public float height() { return 8f * s; }
    public float baseline() { return 7f * s; }

    public float width(String text) { return fr().getStringWidth(text) * s; }

    private float snap(float v) { return Math.round(v * r) / r; }

    public float draw(String text, float x, float y, int argb, boolean shadow) {
        if ((argb >>> 24) == 0) argb |= 0xFF000000;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.pushMatrix();
        GlStateManager.translate(snap(x), snap(y), 0f);
        GlStateManager.scale(s, s, 1f);
        fr().drawString(text, 0f, 0f, argb, shadow);
        GlStateManager.popMatrix();
        GlStateManager.color(1f, 1f, 1f, 1f);
        return width(text);
    }

    public float drawCentered(String text, float cx, float y, int argb, boolean shadow) {
        return draw(text, cx - width(text) / 2f, y, argb, shadow);
    }

    /**
     * Sizes for text that has to be exactly w wide: {screen pixels per font pixel, extra pixels to share between the letters}.
     * font = how many font pixels wide the text is, without the empty column behind the last letter.
     */
    static int[] fit(int font, float w, float r) {
        int px = Math.round(w * r), k = Math.max(1, px / Math.max(1, font));
        return new int[]{k, Math.max(0, px - k * font)};
    }

    private static float rNow() { return scaleFactor() * menuK; }

    /** How tall fitted text will be (see drawFit). */
    public static float fitHeight(String text, float w) {
        return 7f * fit(fr().getStringWidth(text) - 1, w, rNow())[0] / rNow();
    }

    /** Draws text that starts at x and is exactly w wide, like the buttons under it. The letters stay sharp. */
    public static void drawFit(String text, float x, float y, float w, int argb, boolean shadow) { drawFit(text, x, y, w, argb, text.length(), argb, shadow); }

    /** The same with a second color from letter number split on. */
    public static void drawFit(String text, float x, float y, float w, int first, int split, int second, boolean shadow) {
        float r = rNow();
        int[] f = fit(fr().getStringWidth(text) - 1, w, r);
        UIFont font = new UIFont(f[0] / r, r);
        int pen = Math.round(x * r), gaps = Math.max(1, text.length() - 1);
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            int extra = f[1] * i / gaps;                   // what is left over is shared out between the letters
            font.draw(ch, (pen + extra) / r, y, i < split ? first : second, shadow);
            pen += fr().getStringWidth(ch) * f[0];
        }
    }

    /** Letter-spaced text. */
    public float widthSpaced(String text, float spacing) {
        return width(text) + spacing * Math.max(0, text.length() - 1);
    }

    public void drawSpaced(String text, float x, float y, int argb, float spacing) {
        float pen = x;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            draw(ch, pen, y, argb, false);
            pen += width(ch) + spacing;
        }
    }

    public void drawSpacedCentered(String text, float cx, float y, int argb, float spacing) {
        drawSpaced(text, cx - widthSpaced(text, spacing) / 2f, y, argb, spacing);
    }
}
