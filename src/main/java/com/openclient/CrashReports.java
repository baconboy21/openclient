package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Crash Reports: when the game crashed, Minecraft saves a crash report in .minecraft/crash-reports. Next time you open
 * the game, the title screen tells you and lets you copy it, so you can paste it in the OpenClient Discord if you want help.
 * Nothing is ever sent anywhere: the report stays on your computer unless YOU paste it somewhere.
 */
public final class CrashReports {
    private CrashReports() {}

    private static File folder() { return new File(Minecraft.getMinecraft().mcDataDir, "crash-reports"); }

    /** The newest crash report, or null. */
    public static File newest() {
        File[] fs = folder().listFiles();
        File best = null;
        if (fs == null) return null;
        for (File f : fs) {
            if (!f.isFile() || !f.getName().startsWith("crash-") || !f.getName().endsWith(".txt")) continue;
            if (best == null || f.lastModified() > best.lastModified()) best = f;
        }
        return best;
    }

    /** Copies the newest crash report. Returns a short message to show. */
    public static String copyNewest() {
        File f = newest();
        if (f == null) return "No crash reports. The game has not crashed.";
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            GuiScreen.setClipboardString(text);
            seen(f);
            return "Crash report copied! Paste it in the OpenClient Discord (Discord turns long text into a file).";
        } catch (Throwable t) {
            return "Couldn't read the crash report. Open the folder and send the newest file instead.";
        }
    }

    private static String baseNote;

    /** Shows a short message under the Crash Reports settings (and in chat when you are in a world). */
    public static void tell(String s) {
        Module m = Registry.crashReports;
        if (m != null) {
            if (baseNote == null) baseNote = m.note;
            m.note = baseNote + "  " + s;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("\u00a7b[OpenClient] \u00a7f" + s));
    }

    public static void openFolder() {
        File d = folder();
        d.mkdirs();
        try { java.awt.Desktop.getDesktop().open(d); } catch (Throwable t) {
            GuiScreen.setClipboardString(d.getAbsolutePath());
        }
    }

    private static void seen(File f) { Settings.set("ui.lastcrash", String.valueOf(f.lastModified())); }

    private static File pendingFile;
    private static boolean checked = false;

    /** A crash report you have not seen yet (only looked for once per start). */
    private static File pending() {
        if (Registry.crashReports == null || !Registry.crashReports.isOn()) return null;
        if (!checked) {
            checked = true;
            File f = newest();
            long last = 0L;
            try { last = Long.parseLong(Settings.getStr("ui.lastcrash", "0")); } catch (NumberFormatException ignored) {}
            if (f != null && f.lastModified() > last) {
                if (last == 0L && System.currentTimeMillis() - f.lastModified() > 3L * 24 * 3600 * 1000) seen(f);   // an old one from before OpenClient: skip
                else pendingFile = f;
            }
        }
        return pendingFile;
    }

    /** The note is on the title screen right now. */
    static boolean showing() { return pending() != null || (msg != null && System.currentTimeMillis() - msgAt < 5000L); }

    private static String msg = null;
    private static long msgAt = 0L;

    private static int[] box(int w) { return new int[]{w / 2 - 150, 6, 300, 36}; }
    private static int[] copyBtn(int w) { int[] b = box(w); return new int[]{b[0] + 8, b[1] + 18, 120, 13}; }
    private static int[] folderBtn(int w) { int[] b = box(w); return new int[]{b[0] + 132, b[1] + 18, 80, 13}; }
    private static int[] closeBtn(int w) { int[] b = box(w); return new int[]{b[0] + b[2] - 16, b[1] + 4, 12, 12}; }

    /** The little note at the top of the title screen after a crash. */
    public static void drawBanner(int mx, int my, int w) {
        if (msg != null && System.currentTimeMillis() - msgAt < 5000L) {
            FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
            int tw = fr.getStringWidth(msg) + 16;
            Ui.round(w / 2f - tw / 2f, 6, tw, 16, 5, 0xEE10162A);
            fr.drawString(msg, w / 2 - tw / 2 + 8, 10, 0xFFFFFFFF);
            return;
        }
        if (pending() == null) return;
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        int[] b = box(w);
        Ui.round(b[0], b[1], b[2], b[3], 7, 0xEE10162A);
        fr.drawString("The game crashed last time. Want help? Copy the report.", b[0] + 8, b[1] + 6, 0xFFE7EBF5);
        int[] c = copyBtn(w), f = folderBtn(w), x = closeBtn(w);
        boolean hc = Ui.in(mx, my, c[0], c[1], c[2], c[3]), hf = Ui.in(mx, my, f[0], f[1], f[2], f[3]), hx = Ui.in(mx, my, x[0], x[1], x[2], x[3]);
        Ui.round(c[0], c[1], c[2], c[3], 4, hc ? Ui.accentHot() : Ui.ACCENT);
        fr.drawString("Copy crash report", c[0] + (c[2] - fr.getStringWidth("Copy crash report")) / 2, c[1] + 3, 0xFFFFFFFF);
        Ui.round(f[0], f[1], f[2], f[3], 4, hf ? 0x44FFFFFF : 0x22FFFFFF);
        fr.drawString("Open folder", f[0] + (f[2] - fr.getStringWidth("Open folder")) / 2, f[1] + 3, 0xFFE7EBF5);
        fr.drawString("x", x[0] + 3, x[1] + 2, hx ? 0xFFFFFFFF : 0xFF8A94AD);
    }

    /** true when the click was on the note. */
    public static boolean click(int mx, int my, int w) {
        if (pending() == null) return false;
        int[] c = copyBtn(w), f = folderBtn(w), x = closeBtn(w), b = box(w);
        if (Ui.in(mx, my, c[0], c[1], c[2], c[3])) { msg = copyNewest(); msgAt = System.currentTimeMillis(); pendingFile = null; return true; }
        if (Ui.in(mx, my, f[0], f[1], f[2], f[3])) { openFolder(); return true; }
        if (Ui.in(mx, my, x[0], x[1], x[2], x[3])) { seen(pendingFile); pendingFile = null; return true; }
        return Ui.in(mx, my, b[0], b[1], b[2], b[3]);
    }
}
