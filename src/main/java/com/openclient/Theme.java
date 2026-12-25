package com.openclient;

/**
 * The two looks of every OpenClient screen: Light (white + blue, the default) and Dark (navy + blue).
 * The highlight color itself is Ui.ACCENT (Themes page > Accent color).
 */
public final class Theme {
    public static boolean dark = false;
    /** The Polyglass look: frosted see-through panels (it counts as dark for picking text colors). */
    public static boolean glass = false;

    /** Panel, sidebar, cards, input boxes. */
    public static int BG, SIDE, CARD, CARD_HOT, FIELD, FIELD_HOT, LINE;
    /** Text: normal, headings, gray hints. */
    public static int TEXT, TITLE, MUTED, ICON;
    /** Mod card name band when the mod is off, and its text. */
    public static int BAND_OFF, BAND_OFF_TEXT;
    /** The off switch, the dim layer behind the menu, tooltips. */
    public static int PILL_OFF, DIM, TIP, TIP_TEXT;

    static { apply(false); }

    private Theme() {}

    /** Reads the saved choice (Themes page) and updates every color. */
    public static void refresh() {
        String m = Settings.getStr("theme.mode", "light");
        glass = m.equalsIgnoreCase("glass");
        apply(glass || m.equalsIgnoreCase("dark"));
        if (glass) glassColors();
    }

    public static void set(boolean d) { mode(d ? 1 : 0); }

    /** 0 = Light, 1 = Dark, 2 = Polyglass. */
    public static void mode(int i) {
        Settings.set("theme.mode", i == 2 ? "glass" : i == 1 ? "dark" : "light");
        refresh();
    }

    public static int mode() { return glass ? 2 : dark ? 1 : 0; }

    private static void glassColors() {
        BG = 0x00FFFFFF; SIDE = 0x00FFFFFF; CARD = 0x20FFFFFF; CARD_HOT = 0x38FFFFFF;
        FIELD = 0x26FFFFFF; FIELD_HOT = 0x42FFFFFF; LINE = 0x33FFFFFF;
        TEXT = 0xF4FFFFFF; TITLE = 0xFFFFFFFF; MUTED = 0xC4FFFFFF; ICON = 0xFFFFFFFF;
        BAND_OFF = 0x24FFFFFF; BAND_OFF_TEXT = 0xE8FFFFFF;
        PILL_OFF = 0x4CFFFFFF; DIM = 0x1C000000; TIP = 0xE6101626; TIP_TEXT = 0xFFFFFFFF;
    }

    /** One big glass panel with the Polyglass settings (blur, tint, how see-through, round corners). */
    public static void panel(float x, float y, float w, float h, float r) {
        Module m = Registry.polyglass;
        float see = m == null ? 0.7f : m.getF("see") / 100f, round = m == null ? 1f : m.getF("corners") / 100f;
        int t = m == null ? 0x1A2440 : m.color("tint") & 0xFFFFFF;
        Glass.panel(x, y, w, h, r * round, alpha(t, Math.round(255 * (1f - see) * 0.85f)), 0.55f + 0.35f * see, 0.9f);
    }

    public static float blur() { return Registry.polyglass == null ? 0.7f : Registry.polyglass.getF("blur") / 100f; }

    private static void apply(boolean d) {
        dark = d;
        if (d) {
            BG = 0xF2121621; SIDE = 0xF70D1018; CARD = 0xFF1F2536; CARD_HOT = 0xFF283049;
            FIELD = 0xFF1A2030; FIELD_HOT = 0xFF242C42; LINE = 0xFF2B3349;
            TEXT = 0xFFE7EBF5; TITLE = 0xFFFFFFFF; MUTED = 0xFF8A94AD; ICON = 0xFFE4E9F5;
            BAND_OFF = 0xFF323A52; BAND_OFF_TEXT = 0xFFC4CBDC;
            PILL_OFF = 0xFF3A4258; DIM = 0x55000000; TIP = 0xF0000000; TIP_TEXT = 0xFFFFFFFF;
        } else {
            BG = 0xF7EEF2FB; SIDE = 0xFBFFFFFF; CARD = 0xFFFFFFFF; CARD_HOT = 0xFFF4F7FF;
            FIELD = 0xFFE4EAF6; FIELD_HOT = 0xFFD7E0F3; LINE = 0xFFD9E0EE;
            TEXT = 0xFF1A2440; TITLE = 0xFF0C1430; MUTED = 0xFF6A7792; ICON = 0xFF2A3A60;
            BAND_OFF = 0xFFCBD4E6; BAND_OFF_TEXT = 0xFF33405E;
            PILL_OFF = 0xFFC3CCDE; DIM = 0x33000000; TIP = 0xF20C1430; TIP_TEXT = 0xFFFFFFFF;
        }
    }

    /** Mixes two colors (t = 0 gives a, 1 gives b). Alpha is mixed too. */
    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** Same color with a new see-through amount (0-255). */
    public static int alpha(int argb, int a) { return (a << 24) | (argb & 0xFFFFFF); }
}
