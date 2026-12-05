package com.openclient;

import com.openclient.compat.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bedwars Upgrades & Traps: lists your team's upgrades and queued traps (read from chat), like Lunar. */
public class TrapHud extends HudElement {
    // id, shown name, highest level
    private static final String[][] UP = {
            {"sharp", "Sharpened Swords", "1"}, {"armor", "Reinforced Armor", "4"}, {"miner", "Maniac Miner", "2"},
            {"forge", "Forge", "4"}, {"heal", "Heal Pool", "1"}, {"boots", "Cushioned Boots", "2"}, {"dead", "DeadShot", "1"}};
    // diamond cost of each next level
    private static final int[][] COST_SMALL = {{4}, {2, 4, 8, 16}, {2, 4}, {2, 4, 6, 8}, {1}, {1, 2}, {}};      // solo / doubles
    private static final int[][] COST_BIG = {{8}, {5, 10, 20, 30}, {4, 6}, {4, 8, 12, 16}, {3}, {2, 4}, {}};    // 3v3v3v3 / 4v4v4v4
    private static final String[] ROMAN = {"", "I", "II", "III", "IV"};
    private static final int[] TRAP_COST = {1, 2, 4};

    private static final int[] level = new int[UP.length];
    private static final List<String> traps = new ArrayList<String>();
    private static Object lastWorld;
    private static final Pattern ROM = Pattern.compile("\\b(IV|III|II|I)\\b");

    public TrapHud() {
        super("traphud", "BedWars Upgrades & Traps", false, 0.01f, 0.5f);
        cat("Visual");
        bool("hide", "Hide when no upgrades", true);
        bool("showup", "Display upgrades", true);
        bool("showtrap", "Display traps", true);
        bool("showcost", "Display upgrade cost", false);
        cycle("mode", "Cost table (game mode)", new String[]{"Solo / Doubles", "3v3v3v3 / 4v4v4v4"}, 1);
        section("COLOR");
        col("hcolor", "Header color (Upgrades: / Traps:)", 0x55FFFF);
        section("GENERAL");
        bool("rainbow", "Rainbow text", false);
        section("SETTINGS");
        textOptions();
        bgOptions();
        section("DISPLAYED UPGRADES");
        for (String[] u : UP) bool("up_" + u[0], u[1], true);
        note = "Reads your team chat, so it shows what your team bought this game and clears when you change worlds. Costs are in diamonds for the NEXT level.";
    }

    private static int find(String low) {
        if (low.contains("sharpened")) return 0;
        if (low.contains("reinforced")) return 1;
        if (low.contains("maniac")) return 2;
        if (low.contains("forge")) return 3;
        if (low.contains("heal pool")) return 4;
        if (low.contains("cushioned")) return 5;
        if (low.contains("deadshot") || low.contains("dead shot")) return 6;
        return -1;
    }

    /** Called from NewMods for every chat line (plain text, no colors). */
    public static void onChat(String plain) {
        if (plain == null || plain.indexOf(':') >= 0) return;          // player chat is not a purchase notice
        String low = plain.toLowerCase();
        int pi = low.indexOf("purchased ");
        if (pi >= 0) {
            String what = plain.substring(pi + 10).trim();
            String wl = what.toLowerCase();
            if (wl.contains("trap")) {
                String t = wl.contains("counter") ? "Counter-Offensive Trap" : wl.contains("alarm") ? "Alarm Trap"
                        : wl.contains("miner") ? "Miner Fatigue Trap" : "Blindness Trap";
                if (traps.size() < 3) traps.add(t);
                return;
            }
            int k = find(wl);
            if (k < 0) return;
            int max = Integer.parseInt(UP[k][2]);
            int lv;
            if (k == 3) lv = wl.contains("molten") ? 4 : wl.contains("emerald") ? 3 : (wl.contains("golden") || wl.contains("gold")) ? 2 : 1;
            else {
                Matcher m = ROM.matcher(what);
                int r = 0;
                while (m.find()) r = m.group(1).equals("IV") ? 4 : m.group(1).equals("III") ? 3 : m.group(1).equals("II") ? 2 : 1;
                lv = r > 0 ? r : level[k] + 1;
            }
            level[k] = Math.min(max, Math.max(level[k], lv));
        } else if (low.contains("trap") && (low.contains("set off") || low.contains("triggered"))) {
            if (!traps.isEmpty()) traps.remove(0);
        }
    }

    private static void reset() {
        for (int i = 0; i < level.length; i++) level[i] = 0;
        traps.clear();
    }

    public void draw(Minecraft mc, boolean preview) {
        int[] lv;
        List<String> tr;
        if (preview || mc.thePlayer == null) {
            lv = new int[UP.length];
            lv[0] = 1; lv[1] = 3; lv[4] = 1;
            tr = new ArrayList<String>();
            tr.add("Counter-Offensive Trap"); tr.add("Blindness Trap");
        } else {
            if (mc.theWorld != lastWorld) { reset(); lastWorld = mc.theWorld; }
            lv = level;
            tr = traps;
        }
        boolean up = getB("showup"), tp = getB("showtrap"), cost = getB("showcost");
        int[][] ct = getI("mode") == 0 ? COST_SMALL : COST_BIG;
        boolean any = false;
        for (int i = 0; i < UP.length; i++) if (up && lv[i] > 0 && getB("up_" + UP[i][0])) any = true;
        boolean anyTrap = tp && !tr.isEmpty();
        if (!preview && getB("hide") && !any && !anyTrap) { w = 0; h = 0; return; }

        HF f = font();
        boolean sh = getB("shadow");
        int tc = color();
        boolean rb = getB("rainbow") || tuRainbow();
        int hc = rb ? tc : (0xFF000000 | color("hcolor"));
        int gray = rb ? tc : 0xFFAAAAAA;
        float fh = f.height();
        int lh = (int) Math.ceil(fh) + 2;

        List<String[]> rows = new ArrayList<String[]>();   // {kind, name, cost}
        if (up) {
            rows.add(new String[]{"h", "Upgrades:", ""});
            if (!any) rows.add(new String[]{"g", "none yet", ""});
            for (int i = 0; i < UP.length; i++) {
                if (lv[i] <= 0 || !getB("up_" + UP[i][0])) continue;
                int max = Integer.parseInt(UP[i][2]);
                String n = UP[i][1] + (max > 1 ? " " + ROMAN[lv[i]] : "");
                String c = "";
                if (cost && lv[i] < max && lv[i] < ct[i].length) c = " (" + ct[i][lv[i]] + ")";
                rows.add(new String[]{"i", n, c});
            }
        }
        if (tp) {
            if (up) rows.add(new String[]{"s", "", ""});
            rows.add(new String[]{"h", "Traps:", ""});
            if (tr.isEmpty()) rows.add(new String[]{"g", "none yet", ""});
            for (String t : tr) rows.add(new String[]{"i", t, ""});
            if (cost && tr.size() < 3) rows.add(new String[]{"g", "next trap: " + TRAP_COST[tr.size()] + " dia", ""});
        }
        float mw = 0;
        for (String[] r : rows) mw = Math.max(mw, f.width(r[1] + r[2]));
        w = (int) mw + 12;
        h = 5;
        for (String[] r : rows) h += r[0].equals("s") ? 4 : lh;
        h += 2;
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        int y = 5;
        for (String[] r : rows) {
            if (r[0].equals("s")) { y += 4; continue; }
            int col = r[0].equals("h") ? hc : r[0].equals("g") ? gray : tc;
            f.draw(r[1], 6, y, col, sh);
            if (r[2].length() > 0) f.draw(r[2], 6 + f.width(r[1]), y, gray, sh);
            y += lh;
        }
    }
}
