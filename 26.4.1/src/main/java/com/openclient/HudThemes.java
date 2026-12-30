package com.openclient;

import com.openclient.compat.Old;
import java.util.HashMap;
import java.util.Map;

/** One click gives every HUD piece the same look: text, background, border and highlight colors. */
final class HudThemes {
    private HudThemes() {}

    static final class Look { String name; int text, bg, border, accent; float alpha; Look(String n, int t, int b, float a, int o, int c) { name = n; text = t; bg = b; alpha = a; border = o; accent = c; } }

    static final Look[] ALL = {
            new Look("Sakura", 0xFFE3F0, 0x3A1428, 0.62f, 0xFF8FC0, 0xFF6FB0), new Look("Inferno", 0xFFE9C9, 0x2A0D05, 0.66f, 0xFF7A1F, 0xFFB02E),
            new Look("Void", 0xE9DBFF, 0x140A28, 0.68f, 0x8A4BFF, 0xB070FF), new Look("Frost", 0xE8F8FF, 0x0B2233, 0.60f, 0x7FD4FF, 0xBFEAFF),
            new Look("Cyber", 0xD9FBFF, 0x07131F, 0.68f, 0x00E5FF, 0xFF4BDD), new Look("Reaper", 0xF2F2F2, 0x0B0B0D, 0.70f, 0x8A8A92, 0xFF5A5F),
            new Look("Emerald", 0xDDFFEE, 0x06231A, 0.64f, 0x2EE6A0, 0x5CFFC0), new Look("Holy", 0xFFF6DC, 0x2B220C, 0.60f, 0xFFD060, 0xFFE8A8),
            new Look("Blood Moon", 0xFFE0DC, 0x2A0608, 0.66f, 0xFF3B30, 0xFF7A5C)};
    private static final int[] BY_WINGS = {7, 2, 1, 0, 3, 6, 0, 4, 5, 4, 8}, BY_AURA = {1, 4, 0, 6, 2, 3, 7, 2, 3, 6};
    private static Map<String, String> before = null;

    private static boolean known(String k) { return k.equals("bg") || k.equals("tcolor") || k.equals("bgcol") || k.equals("bgalpha") || k.equals("rounded") || k.equals("border") || k.equals("bordercol") || k.equals("accentbar") || k.equals("accentcol") || k.equals("rainbow"); }

    private static void remember() {
        Map<String, String> m = new HashMap<String, String>();
        for (HudElement e : Registry.HUDS) for (Module.Opt o : e.opts) if (known(o.key) || o.type == Module.Opt.COLOR) m.put(e.id + "." + o.key, Settings.getStr(e.id + "." + o.key, ""));
        m.put("hudborders.on", Settings.getStr("hudborders.on", ""));
        m.put("hudthemes.look", Settings.getStr("hudthemes.look", ""));
        before = m;
    }

    static boolean canUndo() { return before != null; }

    static void undo() {
        if (before == null) return;
        for (Map.Entry<String, String> e : before.entrySet()) if (e.getValue().isEmpty()) Settings.remove(e.getKey()); else Settings.set(e.getKey(), e.getValue());
        before = null;
        Settings.save();
    }

    /** Gives every HUD piece this look (also the ones that are off now, so they match when you turn them on). */
    static void use(Look l, boolean keep) {
        if (keep) remember();
        for (HudElement e : Registry.HUDS) for (Module.Opt o : e.opts) {
            String k = o.key;
            if (o.type == Module.Opt.COLOR) e.setColor(o, k.equals("tcolor") ? l.text : k.equals("bgcol") || k.equals("pressedtext") ? l.bg : k.equals("bordercol") || k.equals("ocolor") ? l.border : l.accent);
            else if (k.equals("bg") || k.equals("rounded") || k.equals("border")) e.setOpt(o, true);
            else if (k.equals("bgalpha")) e.setOpt(o, l.alpha);
            else if (k.equals("rainbow") || k.equals("accentbar")) e.setOpt(o, false);
        }
        Registry.hudBorders.setOn(true);
        Settings.set("hudthemes.look", l.name);
        Settings.save();
    }

    /** Back to how the HUD looks for a new player. Places, sizes and what is on stay the same. */
    static void normal() {
        remember();
        for (HudElement e : Registry.HUDS) for (Module.Opt o : e.opts) if (known(o.key) || o.type == Module.Opt.COLOR) Settings.remove(e.id + "." + o.key);
        Settings.remove("hudthemes.look");
        Settings.save();
    }

    static String current() { return Settings.getStr("hudthemes.look", ""); }

    /** The look that goes with your wings, or with your aura when you wear no wings. Null = you wear neither. */
    static Look outfit() {
        if (Registry.wings.isOn()) return ALL[BY_WINGS[Math.max(0, Math.min(BY_WINGS.length - 1, Registry.wings.getI("wing")))]];
        if (Registry.auras.isOn()) return ALL[BY_AURA[Math.max(0, Math.min(BY_AURA.length - 1, Registry.auras.getI("aura")))]];
        return null;
    }

    /** Once a second: when "Always match my outfit" is on and you changed clothes, the HUD changes too. */
    static void tick() {
        if (Registry.hudThemes == null || !Registry.hudThemes.getB("follow")) return;
        Look l = outfit();
        if (l != null && !l.name.equals(current())) use(l, false);
    }
}
