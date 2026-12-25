package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.GL11;
import com.openclient.gl.GL12;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/** Smooth fonts for the Polyglass menu (Poppins, Rubik, Inter): every letter is painted once at exactly the size it is shown. */
final class Ttf {
    static final String[] NAMES = {"Poppins", "Rubik", "Inter", "Minecraft"};
    private static final Map<String, Ttf> CACHE = new HashMap<String, Ttf>();
    private static final Map<String, Font> FILES = new HashMap<String, Font>();
    private static final String EXTRA = "\u00b7\u2026\u2013\u2014\u2018\u2019\u201c\u201d\u2022\u272b";

    private final float[] adv = new float[256 + 16];
    private final int[] gx = new int[256 + 16], gy = new int[256 + 16], gw = new int[256 + 16];
    private final int cell, W = 1024, H, pad = 2, tex;
    final float ascent, xHeight, capHeight;

    /** The font (0 to 2) with letters that are px screen pixels in size, bold for titles. Null when it cannot be used. */
    static Ttf get(int which, int px, boolean bold) {
        if (which < 0 || which > 2) return null;
        String key = which + "@" + px + (bold ? "b" : "");
        if (CACHE.containsKey(key)) return CACHE.get(key);
        Ttf t = null;
        try { t = new Ttf(NAMES[which].toLowerCase(), px, bold); }
        catch (Throwable e) { System.out.println("[OpenClient] font " + key + ": " + e); }
        CACHE.put(key, t);
        return t;
    }

    private static int slot(char c) {
        if (c < 256) return c;
        int i = EXTRA.indexOf(c);
        return i < 0 ? -1 : 256 + i;
    }

    private Ttf(String name, int px, boolean bold) throws Exception {
        String file = name + (bold ? "_600" : "_500");
        Font base = FILES.get(file);
        if (base == null) {
            InputStream in = Ttf.class.getResourceAsStream("/assets/openclient/fonts/" + file + ".ttf");
            try { base = Font.createFont(Font.TRUETYPE_FONT, in); } finally { if (in != null) in.close(); }
            FILES.put(file, base);
        }
        Font f = base.deriveFont((float) px);
        FontRenderContext frc = new FontRenderContext(null, true, true);
        ascent = f.getLineMetrics("Hg", frc).getAscent();
        capHeight = (float) f.createGlyphVector(frc, "H").getVisualBounds().getHeight();
        xHeight = (float) f.createGlyphVector(frc, "x").getVisualBounds().getHeight();
        cell = (int) Math.ceil(px * 1.55f) + pad * 2;
        int x = 0, y = 0;
        for (int i = 32; i < 256 + EXTRA.length(); i++) {
            char c = i < 256 ? (char) i : EXTRA.charAt(i - 256);
            adv[i] = (float) f.getStringBounds(String.valueOf(c), frc).getWidth();
            gw[i] = (int) Math.ceil(adv[i]) + pad * 2 + px / 5;
            if (x + gw[i] > W) { x = 0; y += cell; }
            gx[i] = x; gy[i] = y;
            x += gw[i];
        }
        int h = 64;
        while (h < y + cell) h *= 2;
        H = h;
        BufferedImage im = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(f);
        g.setColor(Color.WHITE);
        for (int i = 32; i < 256 + EXTRA.length(); i++) {
            char c = i < 256 ? (char) i : EXTRA.charAt(i - 256);
            if (f.canDisplay(c)) g.drawString(String.valueOf(c), gx[i] + pad, gy[i] + pad + ascent);
        }
        g.dispose();
        int[] p = im.getRGB(0, 0, W, H, null, 0, W);
        ByteBuffer b = ByteBuffer.allocateDirect(W * H * 4);
        for (int c : p) b.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) (c >>> 24));
        ((java.nio.Buffer) b).flip();
        tex = GL11.glGenTextures();
        GlStateManager.bindTexture(tex);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, W, H, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
    }

    float width(String s) {
        float w = 0f;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7') { i++; continue; }
            int k = slot(c);
            w += k < 0 ? adv['n'] : adv[k];
        }
        return w;
    }

    private static final int[] MC = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    /** Draws with the drawing space in screen pixels; (x, y) is the top left of a capital letter. */
    void draw(String s, float x, float y, int argb) {
        float a = (argb >>> 24) / 255f;
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableAlpha();
        GlStateManager.bindTexture(tex);
        GlStateManager.color(1f, 1f, 1f, 1f);
        color(argb, a);
        float top = y - (ascent - capHeight) - pad;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7' && i + 1 < s.length()) {                       // Minecraft's color codes
                int k = "0123456789abcdef".indexOf(Character.toLowerCase(s.charAt(++i)));
                color(k < 0 ? argb : MC[k], a);
                continue;
            }
            int k = slot(c);
            if (k < 32) { x += adv['n']; continue; }
            if (c != ' ') {
                float l = x - pad, r = l + gw[k], b = top + cell;
                float u0 = gx[k] / (float) W, u1 = (gx[k] + gw[k]) / (float) W, v0 = gy[k] / (float) H, v1 = (gy[k] + cell) / (float) H;
                GL11.glTexCoord2f(u0, v1); GL11.glVertex2f(l, b);
                GL11.glTexCoord2f(u1, v1); GL11.glVertex2f(r, b);
                GL11.glTexCoord2f(u1, v0); GL11.glVertex2f(r, top);
                GL11.glTexCoord2f(u0, v0); GL11.glVertex2f(l, top);
            }
            x += adv[k];
        }
        GL11.glEnd();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.enableAlpha();
    }

    private static void color(int c, float a) { GL11.glColor4f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, a); }
}
