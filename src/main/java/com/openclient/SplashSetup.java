package com.openclient;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * Runs very early (from the coremod) to give the game's loading screen the OpenClient look:
 * just a soft blue and white gradient. No logos and no loading bars (SplashHook paints over them).
 * It only writes one blank picture and config/splash.properties.
 * To go back to the normal Forge look, put  openclient=off  in that file.
 */
public final class SplashSetup {
    /** The background color. SplashHook watches for exactly this color to know when to paint the gradient. */
    public static final int BG = 0x3D5AFD;
    /** The painted picture to show while the game starts, or null for the plain gradient. */
    static volatile String picture = null;
    private SplashSetup() {}

    /** Reads your settings by hand: this runs long before the mod itself. */
    private static void look(File mcDir) {
        File f = new File(mcDir, "config/openclient.properties");
        if (!f.isFile()) return;
        Properties s = new Properties();
        try {
            InputStream in = new FileInputStream(f);
            try { s.load(in); } finally { in.close(); }
            if (!"true".equals(s.getProperty("loadscreen.on", "false")) || !"true".equals(s.getProperty("menusky.on", "true"))) return;
            String n = "st" + Integer.parseInt(s.getProperty("menusky.theme", "13").trim());
            if (SplashSetup.class.getResource("/assets/openclient/textures/sky/" + n + ".jpg") != null) picture = n;
        } catch (Throwable ignored) {}
    }

    static void run(File mcDir) {
        try {
            File cfg = new File(mcDir, "config/splash.properties");
            Properties p = new Properties();
            if (cfg.isFile()) {
                InputStream in = new FileInputStream(cfg);
                try { p.load(in); } finally { in.close(); }
            }
            if ("off".equalsIgnoreCase(p.getProperty("openclient", "on"))) return;

            look(mcDir);

            File dir = new File(mcDir, "resources/assets/minecraft/textures/gui");
            dir.mkdirs();
            File blank = new File(dir, "openclient_blank.png");
            if (!blank.isFile()) {
                javax.imageio.ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), "png", blank);
            }
            if (!blank.isFile()) return;

            p.setProperty("openclient", "on");
            p.setProperty("enabled", "true");
            p.setProperty("rotate", "false");
            p.setProperty("showMemory", "false");
            p.setProperty("background", String.format("0x%06X", BG));
            p.setProperty("font", "0xFFFFFF");
            p.setProperty("barBackground", "0xFFFFFF");
            p.setProperty("barBorder", "0xFFFFFE");
            p.setProperty("bar", "0xFFFFFD");
            p.setProperty("logoTexture", "textures/gui/openclient_blank.png");
            p.setProperty("forgeTexture", "textures/gui/openclient_blank.png");
            p.setProperty("resourcePackPath", "resources");
            cfg.getParentFile().mkdirs();
            OutputStream out = new FileOutputStream(cfg);
            try { p.store(out, "OpenClient loading screen. Put openclient=off to get the normal Forge look back."); } finally { out.close(); }
        } catch (Throwable t) {
            System.out.println("[OpenClient] loading screen setup skipped: " + t);
        }
    }
}
