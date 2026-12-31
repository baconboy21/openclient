package com.openclient;

import com.openclient.compat.Minecraft;

import java.util.List;
import java.util.Locale;

/**
 * Auto Profile: uses a different profile for every game. What you change while a profile is in use is saved back into it,
 * and your normal setup is kept in its own profile ("My normal setup"), so nothing you set up gets lost.
 */
final class AutoProfile {
    private AutoProfile() {}

    static final String BASE = "My normal setup";
    static final String[] IDS = {"bedwars", "skywars", "duels", "skyblock", "hypixel", "server", "single"};
    static final String[] NAMES = {"Bed Wars", "SkyWars", "Duels", "SkyBlock", "Everything else on Hypixel", "Other servers", "Singleplayer"};

    static Module build() {
        Module m = new Module("autoprofile", "Auto Profile", "Misc", false)
                .action("pick", "Pick a profile for every game", "Open", new Runnable() {
                    public void run() { Minecraft mc = Minecraft.getMinecraft(); mc.displayGuiScreen(new AutoProfileScreen(mc.currentScreen)); }
                })
                .bool("say", "Tell me when it switches", true);
        m.note = "First save a profile or two on the Profiles page, then pick which one to use in which game. Games you do not pick a profile for use your normal setup. "
                + "Whatever you change while a profile is in use is saved in that profile. Turn this off and your normal setup is back.";
        return m;
    }

    static String picked(int game) { return Settings.getStr("ui.autoprofile." + IDS[game], ""); }
    static void pick(int game, String name) { Settings.set("ui.autoprofile." + IDS[game], name); same = 0; }

    /** The profile in use right now ("" = Auto Profile did not do anything yet). */
    static String now() { return Settings.getStr("ui.autoprofile.now", ""); }
    private static void now(String n) { Settings.set("ui.autoprofile.now", n); }

    /** You pressed Load on the Profiles page. */
    static void loadedByHand(String name) {
        String n = now();
        if (n.length() > 0 && !n.equals(BASE)) now(name);        // so the profile you were in is not overwritten with this one
    }

    private static int last = -1, same = 0, ticks = 0;

    /** Which game are you in? -1 = not sure yet (loading, no scoreboard). */
    static int game() {
        if (!Qol.inWorld()) return -1;
        if (Qol.single()) return 6;
        if (!Qol.hypixel()) return 5;
        List<String> side = StatsOverlay.sidebarLines(Minecraft.getMinecraft());
        return gameOf(side.isEmpty() ? null : side.get(0));
    }

    /** From the title of the scoreboard. */
    static int gameOf(String title) {
        if (title == null) return -1;
        String t = title.toUpperCase(Locale.ROOT).replace(" ", "");
        if (t.length() == 0) return -1;
        if (t.contains("BEDWARS")) return 0;
        if (t.contains("SKYWARS")) return 1;
        if (t.contains("DUELS")) return 2;
        if (t.contains("SKYBLOCK")) return 3;
        return 4;
    }

    static void tick() {
        if (++ticks % 10 != 0) return;
        Module m = Registry.autoProfile;
        if (m == null) return;
        if (!m.isOn()) {
            String n = now();
            if (n.length() == 0) return;
            if (!n.equals(BASE)) go(BASE);
            now("");
            return;
        }
        if (!Qol.playing()) { same = 0; return; }                 // never under your hands while a menu is open
        int g = game();
        if (g != last) { last = g; same = 0; return; }
        if (g < 0 || ++same != 3) return;                         // the same game for a second and a half
        go(target(g));
    }

    static String target(int g) {
        String p = picked(g);
        return p.length() > 0 && PresetStore.list().contains(p) ? p : BASE;
    }

    /** Saves the profile you are in and loads the other one. */
    static void go(String to) {
        String from = now();
        if (from.length() == 0) { from = BASE; now(BASE); }
        if (from.equals(to) || !to.equals(BASE) && !PresetStore.list().contains(to)) return;
        if (to.equals(BASE) && !PresetStore.list().contains(BASE)) return;
        if (!PresetStore.save(from)) return;                       // could not save: change nothing
        if (!PresetStore.load(to)) return;
        now(to);
        Theme.refresh();
        Ui.refreshAccent();
        Settings.save();
        if (Registry.autoProfile.getB("say")) Qol.bar("Profile: " + to);
    }
}
