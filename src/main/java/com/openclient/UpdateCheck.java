package com.openclient;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;

/**
 * Update Checker: once per game start it reads OpenClient's public release list on GitHub. When there is a newer file for
 * YOUR Minecraft version, the title screen shows a small note with a button that opens the download page in your browser.
 * It downloads and installs nothing by itself, and it sends nothing about you.
 */
final class UpdateCheck {
    private UpdateCheck() {}

    static final String PAGE = "https://github.com/baconboy21/openclient/releases/latest";
    static String api = "https://api.github.com/repos/baconboy21/openclient/releases/latest";
    /** The name of the file for this Minecraft version, like the launcher looks for it. */
    private static final Pattern FILE = Pattern.compile("openclient-(\\d+(?:\\.\\d+)*)\\.jar");

    private static boolean asked = false;
    private static volatile String newer = null;

    /** Asks GitHub once, in the background. */
    private static void ask() {
        if (asked) return;
        asked = true;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(api).openConnection();
                    c.setConnectTimeout(6000);
                    c.setReadTimeout(8000);
                    c.setRequestProperty("User-Agent", "OpenClient");
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    if (c.getResponseCode() != 200) return;
                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = r.readLine()) != null && sb.length() < 2000000) sb.append(line);
                    r.close();
                    JsonObject o = new JsonParser().parse(sb.toString()).getAsJsonObject();
                    for (JsonElement a : o.getAsJsonArray("assets")) {
                        Matcher m = FILE.matcher(a.getAsJsonObject().get("name").getAsString());
                        if (m.matches() && compare(m.group(1), OpenClient.VERSION) > 0) newer = m.group(1);
                    }
                } catch (Throwable ignored) {}                  // no internet: just no note
            }
        }, "OpenClient-UpdateCheck");
        t.setDaemon(true);
        t.start();
    }

    /** 3.10 is newer than 3.9, and 3.1.1 is newer than 3.1. */
    static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static boolean showing() {
        if (Registry.updateCheck == null || !Registry.updateCheck.isOn()) return false;
        ask();
        return newer != null && !newer.equals(Settings.getStr("ui.skipupdate", "")) && !CrashReports.showing();
    }

    private static int[] box(int w) { return new int[]{w / 2 - 105, 6, 210, 21}; }
    private static int[] getBtn(int w) { int[] b = box(w); return new int[]{b[0] + b[2] - 74, b[1] + 4, 54, 13}; }
    private static int[] closeBtn(int w) { int[] b = box(w); return new int[]{b[0] + b[2] - 16, b[1] + 4, 12, 13}; }

    /** The little note at the top of the title screen. */
    static void draw(int mx, int my, int w) {
        if (!showing()) return;
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        int[] b = box(w), g = getBtn(w), x = closeBtn(w);
        Ui.round(b[0], b[1], b[2], b[3], 7, 0xEE10162A);
        fr.drawString("OpenClient " + newer + " is out!", b[0] + 9, b[1] + 7, 0xFFE7EBF5);
        boolean hg = Ui.in(mx, my, g[0], g[1], g[2], g[3]), hx = Ui.in(mx, my, x[0], x[1], x[2], x[3]);
        Ui.round(g[0], g[1], g[2], g[3], 4, hg ? Ui.accentHot() : Ui.ACCENT);
        fr.drawString("Get it", g[0] + (g[2] - fr.getStringWidth("Get it")) / 2, g[1] + 3, 0xFFFFFFFF);
        fr.drawString("x", x[0] + 3, x[1] + 2, hx ? 0xFFFFFFFF : 0xFF8A94AD);
    }

    /** true when the click was on the note. */
    static boolean click(int mx, int my, int w) {
        if (!showing()) return false;
        int[] b = box(w), g = getBtn(w), x = closeBtn(w);
        if (Ui.in(mx, my, x[0], x[1], x[2], x[3])) { Settings.set("ui.skipupdate", newer); Settings.save(); return true; }      // quiet until the next version
        if (Ui.in(mx, my, g[0], g[1], g[2], g[3])) { open(); return true; }
        return Ui.in(mx, my, b[0], b[1], b[2], b[3]);
    }

    /** The download page, in your browser. */
    static void open() {
        try { java.awt.Desktop.getDesktop().browse(new java.net.URI(PAGE)); } catch (Throwable t) { GuiScreen.setClipboardString(PAGE); }
    }
}
