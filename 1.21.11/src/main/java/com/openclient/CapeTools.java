package com.openclient;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;

/** Helpers that make cape pictures: the template download and "turn any picture into a cape". */
public final class CapeTools {
    private CapeTools() {}

    public static boolean isCapeShape(BufferedImage i) {
        return i.getWidth() == i.getHeight() * 2 && i.getWidth() % 64 == 0;
    }

    /**
     * Puts any picture onto the visible part of a cape. unit = pixels per cape-pixel (4 gives 256x128).
     * The picture fills the back of the cape (cropped from the middle if the shape differs).
     */
    public static BufferedImage autoFit(BufferedImage src, int unit) {
        int W = 64 * unit, H = 32 * unit;
        int bw = 10 * unit, bh = 16 * unit;
        // crop the source to the cape-back shape (10:16), from the middle
        double want = 10.0 / 16.0, have = src.getWidth() / (double) src.getHeight();
        int cw = src.getWidth(), ch = src.getHeight();
        if (have > want) cw = (int) Math.round(ch * want); else ch = (int) Math.round(cw / want);
        int cx = (src.getWidth() - cw) / 2, cy = (src.getHeight() - ch) / 2;
        BufferedImage back = new BufferedImage(bw, bh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = back.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src.getSubimage(Math.max(0, cx), Math.max(0, cy), Math.max(1, cw), Math.max(1, ch)), 0, 0, bw, bh, null);
        g.dispose();

        BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        // the two big faces: one is the outside, one the inside; both get the picture (inside mirrored)
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                int p = back.getRGB(x, y);
                out.setRGB(unit + x, unit + y, p);
                out.setRGB(12 * unit + (bw - 1 - x), unit + y, p);
            }
        }
        // edges: copy the nearest picture row / column
        for (int x = 0; x < bw; x++) {
            out.setRGB(unit + x, unit - 1, back.getRGB(x, 0));                   // top (last row of that strip)
            for (int k = 0; k < unit; k++) {
                out.setRGB(unit + x, k, back.getRGB(x, 0));
                out.setRGB(11 * unit + x, k, back.getRGB(x, bh - 1));
            }
        }
        for (int y = 0; y < bh; y++) {
            for (int k = 0; k < unit; k++) {
                out.setRGB(k, unit + y, back.getRGB(0, y));                      // right side
                out.setRGB(11 * unit + k, unit + y, back.getRGB(bw - 1, y));     // left side
            }
        }
        return out;
    }

    /** Scales down if wider than max (keeps the 2:1 shape). */
    public static BufferedImage limit(BufferedImage i, int maxW) {
        if (i.getWidth() <= maxW) return i;
        int w = maxW, h = maxW / 2;
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(i, 0, 0, w, h, null);
        g.dispose();
        return o;
    }

    public static byte[] png(BufferedImage i) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        ImageIO.write(i, "png", bo);
        return bo.toByteArray();
    }

    /** Saves a labelled cape template into Downloads (or Desktop / home) and opens that folder. */
    public static File saveTemplate() throws Exception {
        int u = 8;
        BufferedImage t = new BufferedImage(64 * u, 32 * u, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = t.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(30, 30, 38));
        g.fillRect(0, 0, 64 * u, 32 * u);
        // faces
        face(g, u, 1, 1, 10, 16, new Color(108, 77, 246), "CAPE BACK", "(the main picture,", "this is what people see)");
        face(g, u, 12, 1, 10, 16, new Color(70, 60, 120), "INSIDE", "(under your cape,", "can copy the back)");
        face(g, u, 1, 0, 10, 1, new Color(90, 90, 110), "top", null, null);
        face(g, u, 11, 0, 10, 1, new Color(90, 90, 110), "bottom", null, null);
        face(g, u, 0, 1, 1, 16, new Color(90, 90, 110), null, null, null);
        face(g, u, 11, 1, 1, 16, new Color(90, 90, 110), null, null, null);
        g.setColor(new Color(160, 160, 175));
        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g.drawString("OpenClient cape template (64 x 32 cape pixels).", 24 * u, 6 * u);
        g.drawString("Draw on the purple area. Grey strips are the thin edges.", 24 * u, 9 * u);
        g.drawString("Save as PNG, then Mods > Custom Cape > Cape image.", 24 * u, 12 * u);
        g.drawString("Or use ANY picture and the client fits it for you.", 24 * u, 15 * u);
        g.dispose();

        String home = System.getProperty("user.home");
        File dir = new File(home, "Downloads");
        if (!dir.isDirectory()) dir = new File(home, "Desktop");
        if (!dir.isDirectory()) dir = new File(home);
        File f = new File(dir, "openclient_cape_template.png");
        ImageIO.write(t, "png", f);
        try {
            com.openclient.compat.GuiScreen.openFile(dir);
        } catch (Throwable ignored) {}
        return f;
    }

    private static void face(Graphics2D g, int u, int x, int y, int w, int h, Color c, String a, String b, String d) {
        g.setColor(c);
        g.fillRect(x * u, y * u, w * u, h * u);
        g.setColor(new Color(255, 255, 255, 120));
        g.drawRect(x * u, y * u, w * u - 1, h * u - 1);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        if (a != null && w >= 3) g.drawString(a, x * u + 6, y * u + (h > 3 ? 20 : 12));
        g.setFont(new Font("SansSerif", Font.PLAIN, 11));
        if (b != null) g.drawString(b, x * u + 6, y * u + 38);
        if (d != null) g.drawString(d, x * u + 6, y * u + 52);
    }
}
