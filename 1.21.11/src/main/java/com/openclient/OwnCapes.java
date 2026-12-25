package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** OpenClient's own capes. Each one is a sheet with 24 small pictures (8 x 3) of the back of the cape; the still version uses the first one. */
final class OwnCapes {
    private OwnCapes() {}

    static final String[] NAMES = {"Galaxy", "Fire", "Sakura", "Lightning", "Frost", "Void", "Emerald", "Holy",
            "Blood Moon", "Black Hole", "Aurora", "Ocean"};

    static String id(String name) { return "oc_" + name.toLowerCase(java.util.Locale.ROOT).replace(" ", ""); }
    private static final int COLS = 8, ROWS = 3;

    static boolean own(String file) { return file.startsWith("oc_"); }
    static boolean moving(String file) { return file.startsWith("oc_") && file.endsWith(".moving"); }

    private static BufferedImage sheet(String file) throws Exception {
        InputStream in = OwnCapes.class.getResourceAsStream("/assets/openclient/capes/" + file.substring(0, file.indexOf('.')) + ".jpg");
        if (in == null) return null;
        try { return ImageIO.read(in); } finally { in.close(); }
    }

    /** One picture of the sheet, put where Minecraft wants it on a cape texture. k: size, 1 = 64 x 32. */
    private static BufferedImage cape(BufferedImage s, int i, int k) {
        int w = s.getWidth() / COLS, h = s.getHeight() / ROWS;
        BufferedImage o = new BufferedImage(64 * k, 32 * k, BufferedImage.TYPE_INT_ARGB), back = s.getSubimage(i % COLS * w, i / COLS * h, w, h);
        Color edge = new Color(back.getRGB(w / 2, 3));
        Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(edge.darker());
        g.fillRect(0, k, k, 16 * k); g.fillRect(11 * k, k, k, 16 * k); g.fillRect(k, 0, 20 * k, k);      // the thin sides
        g.drawImage(back, k, k, 10 * k, 16 * k, null);
        g.drawImage(back, 22 * k, k, -10 * k, 16 * k, null);                                             // the inside: the same, darker
        g.setColor(new Color(0, 0, 0, 110));
        g.fillRect(12 * k, k, 10 * k, 16 * k);
        g.dispose();
        return o;
    }

    /** The picture for the gallery. For a moving cape p.frames gets all of them, a bit smaller. */
    static boolean load(CapePresets.Preset p, File dir) {
        try {
            BufferedImage s = sheet(p.file);
            if (s == null) { p.why = "this cape is missing in the jar"; return false; }
            if (moving(p.file)) {
                int[][] f = new int[COLS * ROWS][];
                for (int i = 0; i < f.length; i++) f[i] = cape(s, i, 3).getRGB(0, 0, 192, 96, null, 0, 192);
                p.frames = f;
                p.pending = cape(s, 0, 3);
            } else p.pending = cape(s, 0, 8);
            p.state = 2;
            return true;
        } catch (Throwable t) {
            p.why = "could not read this cape";
            return false;
        }
    }

    /** All the pictures in full size, for wearing it. */
    static List<BufferedImage> frames(String file) throws Exception {
        BufferedImage s = sheet(file);
        List<BufferedImage> l = new ArrayList<BufferedImage>();
        if (s != null) for (int i = 0; i < COLS * ROWS; i++) l.add(cape(s, i, 8));
        return l;
    }

    static void wear(CapePresets.Preset p) {
        try {
            if (moving(p.file)) { Capes.applyOwnCape(p.file); return; }
            File f = new File(CapePresets.dir(), p.file);
            ImageIO.write(cape(sheet(p.file), 0, 8), "png", f);
            OpenClient.applyCapeFile(f);
        } catch (Throwable t) { Registry.cape.note = "Could not load that cape."; }
    }

    static File saved() { return new File(Minecraft.getMinecraft().mcDataDir, "openclient/cape_own.txt"); }
}
