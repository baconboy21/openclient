package com.openclient;

public final class Palette {
    public static final String[] NAMES = {"White", "Red", "Green", "Blue", "Yellow", "Aqua", "Pink", "Orange", "Gray", "Black"};
    public static final int[] VALUES = {
        0xFFFFFFFF, 0xFFFF5555, 0xFF55FF55, 0xFF5577FF, 0xFFFFFF55,
        0xFF55FFFF, 0xFFFF77DD, 0xFFFFAA33, 0xFFAAAAAA, 0xFF000000
    };

    private Palette() {}

    // ---- good / okay / bad colors. Colorblind Mode swaps red and green for colors that are easy to tell apart
    // (aqua = good, yellow = okay, orange = not great, pink = bad).

    public static boolean colorblind() { return Registry.colorblind != null && Registry.colorblind.isOn(); }

    public static int good() { return colorblind() ? 0xFF55FFFF : 0xFF55FF55; }
    public static int okay() { return 0xFFFFFF55; }
    public static int meh()  { return 0xFFFFAA00; }
    public static int bad()  { return colorblind() ? 0xFFFF55FF : 0xFFFF5555; }

    public static String goodCode() { return colorblind() ? "§b" : "§a"; }
    public static String okayCode() { return "§e"; }
    public static String mehCode()  { return "§6"; }
    public static String badCode()  { return colorblind() ? "§d" : "§c"; }

    /** Ping: green under 75, yellow under 150, orange under 250, red above (or the colorblind colors). */
    public static int ping(int ms) { return ms < 75 ? good() : ms < 150 ? okay() : ms < 250 ? meh() : bad(); }
    public static String pingCode(int ms) { return ms < 75 ? goodCode() : ms < 150 ? okayCode() : ms < 250 ? mehCode() : badCode(); }
}
