package com.openclient;

import com.openclient.compat.Minecraft;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.Arrays;
import java.util.Locale;

/**
 * Smooth Score: a short test that times every frame and tells you how smooth the game really is.
 *
 * You get your average FPS, your 1% and 0.1% lows (the dips you feel as stutters), the longest freeze, and how many
 * frames were slower than 16.7 ms (under 60 FPS), 33 ms (under 30 FPS) and 50 ms (under 20 FPS). All of that becomes
 * one easy score from 0 to 100, and a picture you can share is saved with your screenshots (no player name, no server).
 *
 * Other code (Auto-Tune) uses {@link #start(int, Callback, boolean)} to measure settings.
 *
 * Tests can run it with no clicks (see team\\done-3.txt):
 *   -Dopenclient.smoothtest=30            measure 30 seconds, then write the numbers to a file
 *   -Dopenclient.smoothtest.out=PATH      where to write them (default: .minecraft/openclient/smoothtest.txt)
 *   -Dopenclient.smoothtest.world=NAME    open (or make) this singleplayer world from the title screen first
 *   -Dopenclient.smoothtest.warmup=15     seconds to wait in the world before measuring (chunks load)
 *   -Dopenclient.smoothtest.turn=true     turn the camera slowly during the test (singleplayer only), so every run sees the same
 *   -Dopenclient.smoothtest.quit=true     close the game when it is done
 * Everything stays on your PC: nothing is sent anywhere.
 */
public final class SmoothScore {
    public SmoothScore() {}

    // =================================================================== the numbers

    public static final class Result {
        public float seconds, avg, low1, low01, longestMs;
        public int frames, over16, over33, over50, score;
        public double raw;                   // the score with decimals, and it goes on under 0 and over 100 (Auto-Tune compares these)
        public String rating = "";
        public float[] frameMs = new float[0];
        public boolean interrupted;          // a menu was open or the window was not in front for part of the test
        public String gpu = "", settings = "";

        /** The numbers as "key=value" lines, for files and tests. */
        public String toText() {
            StringBuilder b = new StringBuilder();
            b.append("score=").append(score).append('\n');
            b.append("rating=").append(rating).append('\n');
            b.append("avg_fps=").append(f1(avg)).append('\n');
            b.append("low1_fps=").append(f1(low1)).append('\n');
            b.append("low01_fps=").append(f1(low01)).append('\n');
            b.append("longest_freeze_ms=").append(f1(longestMs)).append('\n');
            b.append("frames_over_16_7ms=").append(over16).append('\n');
            b.append("frames_over_33ms=").append(over33).append('\n');
            b.append("frames_over_50ms=").append(over50).append('\n');
            b.append("frames=").append(frames).append('\n');
            b.append("seconds=").append(f1(seconds)).append('\n');
            b.append("interrupted=").append(interrupted).append('\n');
            b.append("gpu=").append(gpu).append('\n');
            b.append("settings=").append(settings).append('\n');
            return b.toString();
        }

        public String shortText() {
            return String.format(Locale.US, "Smooth Score %d (%s): average %d FPS, 1%% low %d, 0.1%% low %d, longest freeze %d ms.",
                    score, rating, Math.round(avg), Math.round(low1), Math.round(low01), Math.round(longestMs));
        }
    }

    private static String f1(float v) { return String.format(Locale.US, "%.1f", v); }

    /** Works out every number from a list of frame times (milliseconds). */
    public static Result compute(float[] ms, int n) {
        Result r = new Result();
        if (n <= 0) return r;
        float[] f = Arrays.copyOf(ms, n);
        double total = 0;
        float longest = 0f;
        int o16 = 0, o33 = 0, o50 = 0;
        double slowTime = 0;                                 // time spent in frames over 33 ms
        for (float v : f) {
            total += v;
            if (v > longest) longest = v;
            if (v > 16.7f) o16++;
            if (v > 33.3f) { o33++; slowTime += v; }
            if (v > 50f) o50++;
        }
        float[] s = f.clone();
        Arrays.sort(s);                                      // fastest first, slowest last
        r.frames = n;
        r.seconds = (float) (total / 1000.0);
        r.avg = (float) (n * 1000.0 / Math.max(1e-3, total));
        r.low1 = 1000f / slowestMean(s, Math.max(1, (int) Math.ceil(n * 0.01)));
        r.low01 = 1000f / slowestMean(s, Math.max(1, (int) Math.ceil(n * 0.001)));
        r.longestMs = longest;
        r.over16 = o16; r.over33 = o33; r.over50 = o50;
        r.frameMs = f;
        float slowShare = (float) (slowTime / Math.max(1e-3, total));
        r.raw = rawScore(r.avg, r.low1, slowShare, longest, false);
        r.score = score(r.avg, r.low1, slowShare, longest);
        r.rating = rating(r.score);
        return r;
    }

    /** The average of the slowest k frames (the list is sorted fastest first). */
    private static float slowestMean(float[] sorted, int k) {
        double t = 0;
        for (int i = sorted.length - k; i < sorted.length; i++) t += sorted[i];
        return (float) Math.max(0.01, t / k);
    }

    /**
     * The score, 0 to 100:
     *   35 points for speed  (average FPS: 30 or less = 0, 240 or more = all of them)
     *   35 points for lows   (1% low FPS: 15 or less = 0, 144 or more = all of them)
     *   30 points for steady (time spent in frames slower than 33 ms: 10% or more = 0, and the longest freeze)
     */
    public static int score(float avg, float low1, float slowShare, float longestMs) {
        return (int) Math.round(rawScore(avg, low1, slowShare, longestMs, true));
    }

    /** full: 0 to 100. Without it the points for speed and lows go on under 0 and over their most, so two very slow or two very fast results can still be compared. */
    public static double rawScore(float avg, float low1, float slowShare, float longestMs, boolean full) {
        double a = Math.log(Math.max(1, avg) / 30.0) / Math.log(240.0 / 30.0);
        double l = Math.log(Math.max(1, low1) / 15.0) / Math.log(144.0 / 15.0);
        double speed = 35 * (full ? clamp(a) : a);
        double lows = 35 * (full ? clamp(l) : l);
        double steady = 30 * (1 - clamp(slowShare / 0.10)) * (1 - 0.5 * clamp((longestMs - 50) / 450.0));
        return speed + lows + steady;
    }

    public static String rating(int score) {
        if (score >= 90) return "Buttery smooth";
        if (score >= 75) return "Smooth";
        if (score >= 55) return "Good";
        if (score >= 35) return "Choppy";
        return "Laggy";
    }

    private static double clamp(double v) { return v < 0 ? 0 : v > 1 ? 1 : v; }

    // =================================================================== running a test

    public interface Callback { void done(Result r); }

    private static boolean running = false, hud = true;
    private static long startMs = 0L, lastNs = 0L, badMs = 0L, lastBadCheck = 0L;
    private static int seconds = 30, count = 0;
    private static float[] frames = new float[8192];
    private static Callback callback;
    /** The last finished test (the result screen shows it). */
    static Result last;
    static File lastPicture;

    public static boolean running() { return running; }

    /** Seconds left in the running test (0 when none). */
    public static int left() {
        if (!running) return 0;
        return Math.max(0, seconds - (int) (Math.max(0L, System.currentTimeMillis() - startMs) / 1000L));
    }

    /**
     * Starts measuring. secs: how long. cb: told the result on the game thread (null = the normal Smooth Score:
     * chat message, picture, result screen). showHud: the small countdown at the top of the screen.
     */
    public static boolean start(int secs, Callback cb, boolean showHud) {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.level == null || mc.player == null) return false;
        seconds = Math.max(3, secs);
        callback = cb;
        hud = showHud;
        count = 0;
        badMs = 0L;
        lastNs = 0L;
        lastBadCheck = System.currentTimeMillis();
        startMs = System.currentTimeMillis();
        running = true;
        return true;
    }

    public static void cancel() { running = false; callback = null; }

    /** The Start button of the Smooth Score mod. */
    public static void startFromMenu() {
        Minecraft mc = Minecraft.getMinecraft();
        if (AutoTune.running()) { chat("Auto-Tune is running. Wait for it to finish."); return; }
        if (Minecraft.real().level == null) {
            Registry.benchmark.note = baseNote + " Join a world first, then press Start.";
            return;
        }
        if (!start(lengthSetting(), null, true)) return;
        startMs += 1500L;                                    // closing the menu can make one slow frame: that is not your game
        mc.displayGuiScreen(null);
        chat("Smooth Score test started: play or look around normally for " + seconds + " seconds. Try not to open menus.");
    }

    static int lengthSetting() {
        int i = Registry.benchmark == null ? 1 : Registry.benchmark.getI("len");
        return i == 0 ? 15 : i == 2 ? 60 : 30;
    }

    public static String baseNote = "";

    /** Every frame, right when it starts (Minecraft.runTick, see FrameMixin). */
    public static void frame() {
        long now = System.nanoTime();
        if (running) {
            net.minecraft.client.Minecraft mc = Minecraft.real();
            if (mc.level == null) { running = false; callback = null; return; }     // left the world: no result
            mc.getFramerateLimitTracker().onInputReceived();     // standing still must not count as AFK (Minecraft would drop to 30 FPS after a minute)
            if (System.currentTimeMillis() < startMs) { lastNs = 0L; lastBadCheck = System.currentTimeMillis(); return; }     // about to start
            if (lastNs != 0L) {
                if (count == frames.length) frames = Arrays.copyOf(frames, frames.length * 2);
                frames[count++] = (now - lastNs) / 1e6f;
            }
            long ms = System.currentTimeMillis();
            boolean bad = (mc.gui.screen() != null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) || !mc.isWindowActive();
            if (bad) badMs += ms - lastBadCheck;
            lastBadCheck = ms;
            if (autoTurn) turn(mc);
            if (ms - startMs >= seconds * 1000L) finish();
        }
        lastNs = now;
    }

    private static void finish() {
        running = false;
        Result r = compute(frames, count);
        r.interrupted = badMs > 1500L;
        r.gpu = gpu();
        r.settings = settingsText();
        Callback cb = callback;
        callback = null;
        if (cb != null) { cb.done(r); return; }
        last = r;
        chat(r.shortText() + (r.interrupted ? " (A menu was open or the game was not in front for part of it, so it may be off.)" : ""));
        if (Registry.benchmark != null) Registry.benchmark.note = baseNote + " Last test: " + r.shortText();
        boolean pic = Registry.benchmark == null || Registry.benchmark.getB("pic");
        if (pic) savePictureLater(r);
        if (Registry.benchmark == null || Registry.benchmark.getB("screen")) {
            Minecraft.getMinecraft().displayGuiScreen(new SmoothScoreScreen(r));
        }
    }

    /** The countdown at the top while a test runs (tiny, so it does not change the result). Drawn by the HUD layer. */
    public static void overlay() {
        if (!running || !hud) return;
        Minecraft mc = Minecraft.getMinecraft();
        com.openclient.compat.ScaledResolution sr = new com.openclient.compat.ScaledResolution(mc);
        String t = "Smooth Score test: " + left() + "s";
        int w = mc.fontRendererObj.getStringWidth(t) + 12, x = sr.getScaledWidth() / 2 - w / 2, y = 4;
        Ui.rect(x, y, w, 14, 0xA0101418);
        float p = Math.max(0f, Math.min(1f, (System.currentTimeMillis() - startMs) / (seconds * 1000f)));
        Ui.rect(x, y + 13, (int) (w * p), 1, 0xFF4C9BFF);
        mc.fontRendererObj.drawStringWithShadow(t, x + 6, y + 3, 0xFFFFFFFF);
    }

    // =================================================================== no-click test runs (-Dopenclient.smoothtest=...)

    private static final int AUTO_SECS = intProp("openclient.smoothtest", 0);
    private static boolean autoTurn = false, autoWorldAsked = false, autoStarted = false;
    private static long autoInWorldSince = 0L;

    private static int intProp(String k, int d) {
        try { String v = System.getProperty(k); return v == null ? d : Integer.parseInt(v.trim()); } catch (Throwable t) { return d; }
    }

    private static boolean boolProp(String k) { return "true".equalsIgnoreCase(System.getProperty(k, "")); }

    private static File autoOut() {
        String p = System.getProperty("openclient.smoothtest.out", "");
        if (p.length() > 0) return new File(p);
        return new File(new File(Minecraft.real().gameDirectory, "openclient"), "smoothtest.txt");
    }

    /** Every game tick, also outside a world (OpenClient.onTick). Only does something in no-click test runs. */
    public static void tick() {
        if (AUTO_SECS <= 0 || autoStarted) return;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        String world = System.getProperty("openclient.smoothtest.world", "").trim();
        if (mc.level == null) {
            autoInWorldSince = 0L;
            if (world.length() > 0 && !autoWorldAsked && (mc.gui.screen() instanceof OpenMainMenu || mc.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen)) {
                autoWorldAsked = true;
                writeAuto("status=opening_world\n");
                try {
                    if (mc.getLevelSource().levelExists(world)) {
                        mc.createWorldOpenFlows().openWorld(world, () -> writeAuto("status=error\nerror=could not open world\n"));
                    } else {
                        // a fixed seed, so every run looks at the same land
                        net.minecraft.world.level.LevelSettings ls = new net.minecraft.world.level.LevelSettings(world, net.minecraft.world.level.GameType.CREATIVE,
                                new net.minecraft.world.level.LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false), true,
                                net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
                        mc.createWorldOpenFlows().createFreshLevel(world, ls, new net.minecraft.world.level.levelgen.WorldOptions(20251229L, false, false),
                                net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, mc.gui.screen());
                    }
                } catch (Throwable t) {
                    writeAuto("status=error\nerror=could not open world: " + t + "\n");
                }
            }
            return;
        }
        if (mc.player == null) return;
        if (autoInWorldSince == 0L) { autoInWorldSince = System.currentTimeMillis(); writeAuto("status=warming_up\n"); }
        if (System.currentTimeMillis() - autoInWorldSince < intProp("openclient.smoothtest.warmup", 15) * 1000L) return;
        if (mc.gui.screen() != null) return;                       // wait until the world is really showing
        autoStarted = true;
        autoTurn = boolProp("openclient.smoothtest.turn") && mc.hasSingleplayerServer();      // never on a server
        writeAuto("status=measuring\n");
        start(AUTO_SECS, new Callback() {
            public void done(Result r) {
                autoTurn = false;
                writeAuto("status=done\n" + r.toText());
                System.out.println("[OpenClient] Smooth Score test: " + r.shortText());
                if (boolProp("openclient.smoothtest.quit")) Minecraft.real().stop();
            }
        }, false);
    }

    private static void writeAuto(String text) {
        File f = autoOut();
        try {
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            Writer w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8");
            try { w.write(text); } finally { w.close(); }
        } catch (Throwable t) {
            System.out.println("[OpenClient] Smooth Score could not write " + f + ": " + t);
        }
    }

    /** Test runs only, singleplayer only: turns the camera one full circle during the test. */
    private static void turn(net.minecraft.client.Minecraft mc) {
        if (mc.player == null || !mc.hasSingleplayerServer()) return;
        float p = (System.currentTimeMillis() - startMs) / (seconds * 1000f);
        look(mc.player, p * 360f, 8f);
    }

    /** Points the player this way (this frame and the one before, so nothing smooths it). */
    static void look(net.minecraft.world.entity.player.Player p, float yaw, float pitch) {
        p.setYRot(yaw); p.yRotO = yaw;
        p.setXRot(pitch); p.xRotO = pitch;
    }

    // =================================================================== info for the picture

    private static String gpu() {
        try {
            String s = com.mojang.blaze3d.systems.RenderSystem.getDevice().getDeviceInfo().name();
            if (s == null) return "";
            int cut = s.indexOf('/');
            return (cut > 0 ? s.substring(0, cut) : s).trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String settingsText() {
        try {
            net.minecraft.client.Minecraft mc = Minecraft.real();
            return "Render distance " + mc.options.renderDistance().get()
                    + " \u00b7 " + com.mojang.blaze3d.systems.RenderSystem.getDevice().getDeviceInfo().backendName()
                    + " \u00b7 " + (FpsBoost.sodium() ? "Sodium" : "No Sodium")
                    + " \u00b7 " + preset(mc)
                    + " \u00b7 " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String preset(net.minecraft.client.Minecraft mc) {
        String n = mc.options.graphicsPreset().get().name();
        return n.charAt(0) + n.substring(1).toLowerCase(Locale.ROOT);
    }

    // =================================================================== the picture to share

    private static void savePictureLater(final Result r) {
        final File dir = new File(Minecraft.real().gameDirectory, "screenshots");
        new Thread(new Runnable() {
            public void run() {
                try {
                    BufferedImage img = picture(r, new java.text.SimpleDateFormat("MMM d, yyyy").format(new java.util.Date()));
                    dir.mkdirs();
                    File f = new File(dir, "openclient-smooth-score_" + new java.text.SimpleDateFormat("yyyy-MM-dd_HH.mm.ss").format(new java.util.Date()) + ".png");
                    javax.imageio.ImageIO.write(img, "png", f);
                    lastPicture = f;
                    final String name = f.getName();
                    Minecraft.real().execute(() -> chat("Picture saved with your screenshots: " + name));
                } catch (Throwable t) {
                    System.out.println("[OpenClient] Smooth Score picture: " + t);
                }
            }
        }, "OpenClient smooth score picture").start();
    }

    private static Font font(String file, float size) {
        try {
            InputStream in = SmoothScore.class.getResourceAsStream("/assets/openclient/fonts/" + file + ".ttf");
            if (in != null) {
                try { return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(size); } finally { in.close(); }
            }
        } catch (Throwable ignored) {}
        return new Font("SansSerif", file.endsWith("600") ? Font.BOLD : Font.PLAIN, Math.round(size));
    }

    /** Color for a score: green when smooth, yellow, orange, red when laggy. */
    static int scoreColor(int s) {
        if (s >= 90) return 0x3DDC84;
        if (s >= 75) return 0x7BD94A;
        if (s >= 55) return 0xF2C230;
        if (s >= 35) return 0xF08A2C;
        return 0xE5483B;
    }

    /** The shareable picture (1280 x 720). Only numbers, the graphics card and the settings: no name, no server. */
    public static BufferedImage picture(Result r, String date) {
        int W = 1280, H = 720;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setPaint(new GradientPaint(0, 0, new Color(0x0E1726), W, H, new Color(0x16345E)));
        g.fillRect(0, 0, W, H);
        Font big = font("poppins_600", 130f), h1 = font("poppins_600", 40f), h2 = font("poppins_600", 30f), body = font("poppins_500", 22f), small = font("poppins_500", 18f);
        int sc = scoreColor(r.score);

        // header
        g.setColor(Color.WHITE);
        g.setFont(h1);
        g.drawString("OpenClient", 60, 82);
        int ow = g.getFontMetrics().stringWidth("OpenClient ");
        g.setColor(new Color(0x4C9BFF));
        g.drawString("Smooth Score", 60 + ow, 82);
        g.setColor(new Color(0x9FB3CC));
        g.setFont(small);
        g.drawString(Math.round(r.seconds) + " second test \u00b7 Minecraft " + MC + " \u00b7 " + date, 60, 112);

        // the score ring
        int cx = 230, cy = 330, rad = 140;
        g.setStroke(new BasicStroke(22f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 255, 255, 28));
        g.draw(new Arc2D.Double(cx - rad, cy - rad, rad * 2, rad * 2, 0, 360, Arc2D.OPEN));
        g.setColor(new Color(sc));
        g.draw(new Arc2D.Double(cx - rad, cy - rad, rad * 2, rad * 2, 90, -360.0 * r.score / 100.0, Arc2D.OPEN));
        g.setColor(Color.WHITE);
        g.setFont(big);
        String s = String.valueOf(r.score);
        g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, cy + 44);
        g.setColor(new Color(0x9FB3CC));
        g.setFont(small);
        center(g, "out of 100", cx, cy + 82);
        g.setColor(new Color(sc));
        g.setFont(h2);
        center(g, r.rating, cx, cy + rad + 66);

        // the numbers
        String[][] tiles = {
                {"Average FPS", String.valueOf(Math.round(r.avg))},
                {"1% low", String.valueOf(Math.round(r.low1))},
                {"0.1% low", String.valueOf(Math.round(r.low01))},
                {"Longest freeze", Math.round(r.longestMs) + " ms"},
                {"Over 16.7 ms", String.valueOf(r.over16)},
                {"Over 33 ms", String.valueOf(r.over33)},
                {"Over 50 ms", String.valueOf(r.over50)},
                {"Frames timed", String.valueOf(r.frames)}};
        int tx = 470, ty = 150, tw = 182, th = 112, gap = 14;
        g.setColor(new Color(0x7F93AC));
        g.setFont(font("poppins_500", 15f));
        g.drawString("Slow frames: how many took longer than", tx + 2, ty + th + 24);
        for (int i = 0; i < tiles.length; i++) {
            int x = tx + (i % 4) * (tw + gap), y = ty + (i / 4) * (th + 34);
            g.setColor(new Color(255, 255, 255, 18));
            g.fill(new RoundRectangle2D.Double(x, y, tw, th, 22, 22));
            g.setColor(new Color(0x9FB3CC));
            g.setFont(small);
            g.drawString(tiles[i][0], x + 18, y + 36);
            g.setColor(i >= 4 && i <= 6 && !"0".equals(tiles[i][1]) ? new Color(i == 4 ? 0xF2C230 : i == 5 ? 0xF08A2C : 0xE5483B) : Color.WHITE);
            g.setFont(h1);
            g.drawString(tiles[i][1], x + 18, y + 88);
        }

        // frame time graph (each column shows its slowest frame, so freezes stand out)
        int gx = 470, gy = 440, gw = 4 * tw + 3 * gap, gh = 176;
        g.setColor(new Color(255, 255, 255, 18));
        g.fill(new RoundRectangle2D.Double(gx, gy, gw, gh, 22, 22));
        g.setColor(new Color(0x9FB3CC));
        g.setFont(small);
        g.drawString("Frame times", gx + 18, gy + 32);
        int px = gx + 18, py = gy + 48, pw = gw - 36, ph = gh - 66;
        // the scale: big freezes just touch the top, so normal frames stay readable
        float top = 60f;
        if (r.frameMs.length > 0) {
            float[] srt = r.frameMs.clone();
            Arrays.sort(srt);
            top = Math.max(60f, Math.min(150f, srt[Math.min(srt.length - 1, (int) (srt.length * 0.995f))] * 1.6f));
        }
        float[] lines = {16.7f, 33.3f, 50f};
        String[] names = {"60 FPS", "30 FPS", "20 FPS"};
        int lastLabel = 9999;
        for (int i = 0; i < 3; i++) {
            if (lines[i] > top) continue;
            int ly = py + ph - Math.round(ph * lines[i] / top);
            g.setColor(new Color(255, 255, 255, 40));
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{6f, 6f}, 0f));
            g.drawLine(px, ly, px + pw, ly);
            g.setColor(new Color(0x7F93AC));
            g.setFont(font("poppins_500", 14f));
            if (lastLabel - ly >= 16) { g.drawString(names[i], px + pw - g.getFontMetrics().stringWidth(names[i]), ly - 4); lastLabel = ly; }
        }
        int n = r.frameMs.length;
        if (n > 1) {
            Path2D.Double path = new Path2D.Double();
            for (int c = 0; c < pw; c++) {
                int a = (int) ((long) c * n / pw), b = Math.max(a + 1, (int) ((long) (c + 1) * n / pw));
                float m = 0f;
                for (int k = a; k < b && k < n; k++) m = Math.max(m, r.frameMs[k]);
                double y = py + ph - Math.min(ph, ph * m / top);
                if (c == 0) path.moveTo(px + c, y); else path.lineTo(px + c, y);
            }
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0x4C9BFF));
            g.draw(path);
        }

        // footer: the PC, never the player
        g.setColor(new Color(0x7F93AC));
        g.setFont(small);
        String foot = (r.gpu.length() > 0 ? r.gpu + " \u00b7 " : "") + r.settings;
        g.drawString(foot, 60, H - 40);
        g.setColor(new Color(0x9FB3CC));
        String brand = "Free and open source \u00b7 OpenClient";
        g.drawString(brand, W - 60 - g.getFontMetrics().stringWidth(brand), H - 40);
        if (r.interrupted) {
            g.setColor(new Color(0xF2C230));
            g.drawString("A menu was open or the game was not in front for part of this test, so it may be off.", 60, H - 70);
        }
        g.dispose();
        return img;
    }

    private static void center(Graphics2D g, String t, int cx, int y) { g.drawString(t, cx - g.getFontMetrics().stringWidth(t) / 2, y); }

    /** The Minecraft version on the picture. */
    static final String MC = OpenClient.MC;

    static void chat(String s) {
        try { Minecraft.getMinecraft().addChat("\u00a7b[OpenClient] \u00a7f" + s); } catch (Throwable ignored) {}
    }
}
