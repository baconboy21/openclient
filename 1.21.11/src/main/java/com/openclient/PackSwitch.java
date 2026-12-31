package com.openclient;

import com.openclient.compat.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** Pack Switcher: one key goes to the next of the texture packs you ticked. Packs you did not tick stay how they are. */
final class PackSwitch {
    private PackSwitch() {}

    static final String NONE = "*none";

    static Module build() {
        Module m = new Module("packswitch", "Pack Switcher", "Misc", true)
                .key("key", "Next texture pack", 0)
                .action("pick", "Pick which packs to switch between", "Open", new Runnable() {
                    public void run() { Minecraft mc = Minecraft.getMinecraft(); mc.displayGuiScreen(new PackSwitchScreen(mc.currentScreen)); }
                });
        m.note = "Tick two or more packs, set a key, and every press goes to the next one. Minecraft has to load the pack, so the game stops for a moment: do not press it in a fight.";
        return m;
    }

    static List<String> ticked() {
        List<String> out = new ArrayList<String>();
        for (String s : Settings.getStr("ui.packswitch", "").split("\\|")) if (s.length() > 0) out.add(s);
        return out;
    }

    static void tick(String id) {
        List<String> l = ticked();
        if (!l.remove(id)) l.add(id);
        StringBuilder b = new StringBuilder();
        for (String s : l) b.append(b.length() == 0 ? "" : "|").append(s);
        Settings.set("ui.packswitch", b.toString());
    }

    /** Which of the ticked packs is on (NONE when none of them is). */
    static String current(List<String> among) {
        List<String> on = Qol.packsOn();
        for (int i = on.size() - 1; i >= 0; i--) if (among.contains(on.get(i))) return on.get(i);
        return NONE;
    }

    /** Puts this pack on top, instead of the other ones in the list. */
    static void use(String id, List<String> instead) {
        List<String> now = Qol.packsOn();
        now.removeAll(instead);
        now.remove(id);
        if (!id.equals(NONE)) now.add(id);
        Qol.usePacks(now);
    }

    private static long lastAt = 0L;

    static void next() {
        long t = System.currentTimeMillis();
        if (t - lastAt < 1000L) return;
        List<String> all = new ArrayList<String>(), names = new ArrayList<String>();
        List<String[]> there = Qol.packs();
        for (String id : ticked()) {
            if (id.equals(NONE)) { all.add(id); names.add("Default"); continue; }
            for (String[] p : there) if (p[0].equals(id)) { all.add(id); names.add(nice(p[1])); }      // packs you deleted are skipped
        }
        if (all.size() < 2) { Qol.bar("Pack Switcher: tick two or more packs first."); return; }
        int i = (all.indexOf(current(all)) + 1) % all.size();
        use(all.get(i), all);
        lastAt = System.currentTimeMillis();
        Qol.bar("Texture pack: " + names.get(i));
    }

    static String nice(String n) {
        n = n.replaceAll("\u00a7.", "").replaceAll("^[!\\s]+", "").replaceAll("\\s+", " ").trim();       // many packs are named "!     Name" to be on top
        return n.toLowerCase().endsWith(".zip") ? n.substring(0, n.length() - 4) : n;
    }

    static void key() {
        Module m = Registry.packSwitch;
        if (m != null && Keys.pressed("packswitch", m.getI("key")) && m.isOn() && Minecraft.getMinecraft().currentScreen == null && Qol.inWorld()) next();
    }
}
