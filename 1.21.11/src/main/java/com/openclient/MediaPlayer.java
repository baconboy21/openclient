package com.openclient;

import java.awt.image.BufferedImage;
import com.openclient.compat.Minecraft;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;

/**
 * Reads "what is playing" from Windows (Spotify, browsers and most players report to it) and sends
 * play / pause / next / previous back. Uses a small hidden PowerShell that stays open while the media HUD is on.
 * Windows only.
 */
public final class MediaPlayer {
    public static volatile String title = "", artist = "", app = "";
    public static volatile boolean playing = false, active = false;
    public static volatile double pos = 0, dur = 0;
    public static volatile long posAt = 0;
    private static double lastReal = -1;
    private static long lastRealAt = 0;
    public static volatile BufferedImage newArt = null;     // handed to the render thread
    public static volatile boolean artCleared = false;

    private static Process proc;
    private static Thread reader;
    private static volatile long lastWanted = 0;

    private MediaPlayer() {}

    public static volatile String status = "not started";

    /** The helper's own folder: .minecraft/openclient/helper (not Windows' shared TEMP folder, where other programs could swap files). */
    private static File work() {
        File d = new File(new File(Minecraft.getMinecraft().mcDataDir, "openclient"), "helper");
        d.mkdirs();
        return d;
    }

    private static String script() throws Exception {
        java.io.InputStream in = MediaPlayer.class.getResourceAsStream("/assets/openclient/media.ps1");
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[4096];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        return bo.toString("UTF-8");
    }

    private static void log(String line) {
        try {
            File d = new File(Minecraft.getMinecraft().mcDataDir, "openclient");
            d.mkdirs();
            java.io.FileWriter w = new java.io.FileWriter(new File(d, "media.log"), true);
            w.write(line + "\n");
            w.close();
        } catch (Exception ignored) {}
    }

    /** Called every frame while the media HUD is shown, keeps the helper running. */
    public static synchronized void want() {
        lastWanted = System.currentTimeMillis();
        if (proc != null && proc.isAlive()) return;
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) return;
        if (System.currentTimeMillis() < retryAt) return;
        try {
            File sf = new File(work(), "media.ps1");
            java.nio.file.Files.write(sf.toPath(), script().getBytes("UTF-8"));
            new File(work(), "media_cmd.txt").delete();
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive",
                    "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass", "-File", sf.getAbsolutePath());
            pb.environment().put("OC_DIR", work().getAbsolutePath());     // the helper keeps its files in our folder, not in TEMP
            pb.redirectErrorStream(true);
            proc = pb.start();
            status = "helper started, waiting for Windows to answer...";
            log("--- " + new java.util.Date() + " helper started");
            final Process p = proc;
            reader = new Thread(new Runnable() {
                public void run() { readLoop(p); }
            }, "OpenClient-Media");
            reader.setDaemon(true);
            reader.start();
        } catch (Throwable t) {
            status = "could not start PowerShell: " + t;
            log(status);
            retryAt = System.currentTimeMillis() + 30000L;
            proc = null;
        }
    }

    private static volatile long retryAt = 0;
    private static int junk = 0;

    private static String dec(String b) {
        try { return new String(java.util.Base64.getDecoder().decode(b), "UTF-8"); } catch (Exception e) { return ""; }
    }

    private static void readLoop(Process p) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                if (System.currentTimeMillis() - lastWanted > 15000L) break;     // HUD off for a while: stop
                if (line.startsWith("E|")) { String m = line.substring(2); if (!m.equals(status)) log(line); status = m; continue; }
                if (line.equals("N")) { active = false; playing = false; status = "running, nothing playing"; continue; }
                if (line.trim().length() == 0) continue;
                if (!line.startsWith("S|")) {              // anything unexpected (PowerShell errors) gets saved so we can see it
                    if (junk++ < 12) { log("helper: " + line); status = "helper said: " + line; }
                    continue;
                }
                String[] a = line.split("\\|", -1);
                if (a.length < 8) continue;
                boolean newSong = !dec(a[1]).equals(title);
                title = dec(a[1]);
                artist = dec(a[2]);
                boolean said = a[3].trim().equals("4");
                double np = -1, nd = dur;
                try { np = Double.parseDouble(a[4]); nd = Double.parseDouble(a[5]); } catch (Exception ignored) {}
                long now = System.currentTimeMillis();
                // the song moved forward since the last real change: it is playing, even if the app is slow to say so
                if (np >= 0 && !newSong && np > lastReal + 0.4 && now - lastRealAt < 4000L) said = true;
                if (np >= 0 && Math.abs(np - lastReal) > 0.05) { lastReal = np; lastRealAt = now; }
                double guess = position();
                // keep the smooth clock unless the app's time is clearly different (a skip, a pause or a new song)
                if (np >= 0 && (newSong || said != playing || Math.abs(np - guess) > 1.5 || !said)) { pos = np; posAt = now; }
                playing = said;
                dur = nd;
                app = dec(a[7]);
                active = true;
                status = "playing: " + title;
                if (a[6].equals("1")) {
                    try {
                        newArt = javax.imageio.ImageIO.read(new File(work(), "media_art.img"));
                        artCleared = false;
                    } catch (Throwable ignored) {}
                } else if (a[6].equals("2")) {
                    newArt = null;
                    artCleared = true;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (System.currentTimeMillis() - lastWanted <= 15000L) {
                    int code = p.waitFor();
                    status = "helper stopped (exit " + code + "), retrying - see .minecraft/openclient/media.log";
                    log(status);
                }
            } catch (Throwable ignored) {}
            active = false;
            try { p.destroy(); } catch (Throwable ignored) {}
            synchronized (MediaPlayer.class) { if (proc == p) proc = null; }
            retryAt = System.currentTimeMillis() + 5000L;
        }
    }

    public static synchronized void send(String cmd) {
        try {
            if (proc == null || !proc.isAlive()) return;
            File f = new File(work(), "media_cmd.txt");
            java.nio.file.Files.write(f.toPath(), cmd.getBytes("UTF-8"));
            if (cmd.equals("toggle")) playing = !playing;
        } catch (Throwable ignored) {}
    }

    /** Where the song is right now (the helper only reports twice a second). */
    public static double position() {
        double p = pos;
        if (playing && posAt > 0) p += (System.currentTimeMillis() - posAt) / 1000.0;
        return dur > 0 ? Math.min(p, dur) : p;
    }
}
