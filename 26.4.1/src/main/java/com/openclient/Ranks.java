package com.openclient;

import com.openclient.compat.Minecraft;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ranks: puts a Hypixel-style rank tag in front of YOUR name (name tag and your own chat messages). Only you see it. */
public class Ranks {
    public static final String[] RANKS = {"None", "VIP", "VIP+", "MVP", "MVP+", "MVP++"};
    public static final String[] PLUS_NAMES = {"Red", "Gold", "Green", "Yellow", "Light Purple", "White", "Blue",
            "Dark Green", "Dark Red", "Dark Aqua", "Dark Purple", "Dark Gray", "Black", "Dark Blue"};
    private static final char[] PLUS_CODES = {'c', '6', 'a', 'e', 'd', 'f', '9', '2', '4', '3', '5', '8', '0', '1'};

    /** The tag, like "§b[MVP§c+§b]". Empty when no rank is chosen. */
    public static String tag() {
        Module m = Registry.ranks;
        return m == null || !m.isOn() ? "" : look();
    }

    /** The same, also while the mod is off (for its preview). */
    static String look() {
        Module m = Registry.ranks;
        int r = m.getI("rank");
        char plus = PLUS_CODES[Math.max(0, Math.min(PLUS_CODES.length - 1, m.getI("plus")))];
        switch (r) {
            case 1: return "§a[VIP]";
            case 2: return "§a[VIP§6+§a]";
            case 3: return "§b[MVP]";
            case 4: return "§b[MVP§" + plus + "+§b]";
            case 5: {
                char b = m.getI("bracket") == 1 ? 'b' : '6';
                return "§" + b + "[MVP§" + plus + "++§" + b + "]";
            }
            default: return "";
        }
    }

    /** Color of the name itself, matching Hypixel for that rank. */
    static String nameColor() {
        Module m = Registry.ranks;
        int r = m.getI("rank");
        if (r == 1 || r == 2) return "§a";
        if (r == 3 || r == 4) return "§b";
        return m.getI("bracket") == 1 ? "§b" : "§6";
    }

}
