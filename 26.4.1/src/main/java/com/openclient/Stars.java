package com.openclient;

import com.openclient.compat.Minecraft;
import com.openclient.compat.EnumChatFormatting;

/** "Change Hypixel Stars": shows a Bedwars star of your choice in front of YOUR name (name tag, chat, tab list). Only you see it. */
public class Stars {
    public static final int MAX = 5000;                 // Hypixel's last prestige
    private String warned = null;

    /** Star number typed in the module: -1 when empty or not a number, -2 when above the maximum. */
    public static int count() {
        Module m = Registry.stars;
        if (m == null) return -1;
        String s = m.getS("count").trim();
        if (s.length() == 0 || s.length() > 6) return s.length() > 6 ? -2 : -1;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') return -1;
        int n = Integer.parseInt(s);
        return n > MAX ? -2 : n;
    }

    /** The colored "[123✫]" text, or "" when the module is off or the number is not usable. */
    public static String text() {
        Module m = Registry.stars;
        return m == null || !m.isOn() ? "" : look();
    }

    /** The same, also while the mod is off (for its preview). */
    static String look() {
        Module m = Registry.stars;
        int c = count();
        if (c < 0) return "";
        return style(Bedwars.format(c), m);
    }

    /** Same as text() but "" when the tab list option is off. */
    public static String textTab() {
        Module m = Registry.stars;
        if (m == null || !m.getB("tab")) return "";
        return text();
    }

    private static String style(String f, Module m) {
        if (!m.getB("rainbow")) return f;
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(f);
        String codes = "c6eabd5";
        int off = (int) ((System.currentTimeMillis() / 110L) % codes.length());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < plain.length(); i++) sb.append('\u00a7').append(codes.charAt((i + off) % codes.length())).append(plain.charAt(i));
        return sb.append("\u00a7r").toString();
    }

    /** The scoreboard "Level: 12\u272b" line with your star in it. */
    public static String scoreboard(String line) {
        Module m = Registry.stars;
        if (m == null || !m.isOn() || !m.getB("board") || line == null) return line;
        int c = count();
        int i = line.indexOf("Level:");
        if (c < 0 || i < 0) return line;
        return line.substring(0, i + 6) + " " + style(Bedwars.format(c, false), m);
    }

    private int savedLevel = -1;

    /** The green number above the hotbar shows your star while the overlay draws (put back right after). */


}
