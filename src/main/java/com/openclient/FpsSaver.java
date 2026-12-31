package com.openclient;

/**
 * FPS Saver: when your FPS stays low, the effects go down first, then every cosmetic is hidden. When it is fine again they come back.
 * If hiding them did not help, they come back right away, because then something else is slow.
 */
final class FpsSaver {
    private FpsSaver() {}

    /** 0 = nothing, 1 = effects on Low, 2 = cosmetics hidden. */
    static int level = 0;
    private static int bad = 0, good = 0, wait = 15, since = 999, off = 0, before = 0;

    static Module build() {
        Module m = new Module("fpssaver", "FPS Saver", "Misc", false)
                .num("low", "Help when my FPS is under", 30f, 240f, 10f, 60f)
                .bool("hide", "Hide all cosmetics if it is still low", true)
                .bool("say", "Tell me when it does something", true);
        m.note = "When your FPS stays under your number for 3 seconds, effects go to Low. If that is not enough, your cosmetics are hidden. They come back by themselves when your FPS is fine again. "
                + "If hiding them did not help, they come back too, because then your cosmetics are not what is slow.";
        return m;
    }

    static boolean on() { return Registry.fpsSaver != null && Registry.fpsSaver.isOn(); }

    static void reset() { level = bad = good = off = 0; wait = 15; since = 999; }

    /** Once a second while you play. cap: the most FPS your settings allow (0 = no limit). */
    static void second(int fps, int cap) {
        if (AutoTune.running()) return;                                  // it would change the numbers Auto-Tune compares
        if (!on()) { if (level != 0) reset(); return; }
        Module m = Registry.fpsSaver;
        if (since < 999) since++;
        if (off > 0) { off--; return; }
        float low = m.getF("low"), fine = low * 1.25f;
        if (cap > 0) { low = Math.min(low, cap * 0.75f); fine = Math.min(fine, cap * 0.9f); }
        int most = m.getB("hide") ? 2 : 1;
        if (level > most) level = most;
        if (level == 2 && since == 5 && fps < before * 1.08f) {          // hiding everything gave (almost) nothing
            level = 0; bad = good = 0; off = 120;
            say("Your cosmetics are not what is slow, so they are back.");
            return;
        }
        if (fps < low) { bad++; good = 0; }
        else { bad = 0; good = fps >= fine ? good + 1 : 0; }
        if (bad >= 3 && level < most) {
            if (since < 30) wait = Math.min(300, wait * 2);
            level++;
            bad = 0;
            before = fps;
            since = 0;
            say(level == 1 ? "FPS Saver: effects turned down." : "FPS Saver: cosmetics hidden for now.");
        } else if (good >= wait && level > 0) {
            level--;
            good = 0;
            since = 0;
            if (level == 0) say("FPS Saver: everything is back.");
        }
    }

    private static void say(String s) { if (Registry.fpsSaver.getB("say")) Qol.bar(s); }
}
