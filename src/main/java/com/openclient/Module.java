package com.openclient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A feature with an on/off switch and a list of options shown in the menu. */
public class Module {
    /** Decides if an option is shown right now (see Opt.showIf). */
    public interface ShowIf { boolean show(); }

    public static class Opt {
        public static final int BOOL = 0, NUM = 1, CYCLE = 2, TEXT = 3, ACTION = 4, COLOR = 5, KEY = 6;
        public final int type;
        public final String key, label;
        public float min, max, step, defNum;
        public float startNum = Float.NaN;   // what new players and the Reset button get, when that is not defNum
        public boolean defBool;
        public String[] choices;
        int[] order;                 // in which order a click goes through the choices ("Random" always comes last)
        /** The choice that comes after (or before) this one. */
        public int next(int now, int by) {
            int n = order.length, at = 0;
            for (int i = 0; i < n; i++) if (order[i] == now) at = i;
            return order[((at + by) % n + n) % n];
        }
        public String defText = "";
        public int maxLen = 40;
        public String buttonText = "Go";
        public Runnable action;
        public String section = "SETTINGS";
        public boolean hidden = false;   // saved value only, not shown in the menu
        public ShowIf showIf;            // only shown while this says yes (null = always); its value is kept either way
        public boolean shown() { return !hidden && (showIf == null || showIf.show()); }
        public int defColor = 0xFFFFFF;
        public Module owner;         // the mod this option belongs to (a merged mod shows options of the mods inside it)
        String full;                 // "moduleid.key", built once (saves garbage every frame)
        String colRaw;               // last color text we parsed
        int colVal;                  // and what it parsed to

        Opt(int type, String key, String label) {
            this.type = type;
            this.key = key;
            this.label = label;
        }
    }

    public final String id, name;
    public String category;
    public final boolean defaultOn;
    public final List<Opt> opts = new ArrayList<Opt>();
    public String note = "";   // small gray text shown under the options
    public String desc = "";   // one-line description shown on the card
    public Runnable opener;    // when set, clicking the card opens this screen straight away (no options page)
    private String curSection = "SETTINGS";
    /** Merged mods: the mods inside this one (each is a section with its own switch). */
    public final List<Module> children = new ArrayList<Module>();
    /** The merged mod this one lives in (null = it has its own card). Turning the parent off turns this off too. */
    public Module parent;
    /** Heading used for this mod's section inside its parent ("" = its name in capitals). */
    public String sectionName = "";
    private final Map<String, Opt> byKey = new HashMap<String, Opt>();

    public Module(String id, String name, String category, boolean defaultOn) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.defaultOn = defaultOn;
    }

    /** Always on: its switch can't turn it off (like the title screen's server button). */
    public boolean lockedOn = false;

    /** Only settings: no Enabled switch on its page. */
    public boolean noSwitch = false;

    /** Something you wear or an effect: the "hide every cosmetic" key takes it away (see Cosmetics). */
    public boolean cosmetic = false;

    private String onKey;
    public boolean isOn() {
        if (cosmetic && Cosmetics.hideNow()) return false;
        if (lockedOn) return parent == null || parent.isOn();
        if (onKey == null) onKey = id + ".on";
        return Settings.getBool(onKey, defaultOn) && (parent == null || parent.isOn());
    }

    /** Only this mod's own switch (ignores the merged mod it lives in). */
    public boolean isOnSelf() {
        if (lockedOn) return true;
        if (onKey == null) onKey = id + ".on";
        return Settings.getBool(onKey, defaultOn);
    }

    /** Puts mods inside this one: their cards go away and they show up here as sections. Their settings stay the same. */
    public Module holds(Module... kids) {
        for (Module k : kids) {
            if (k == null) continue;
            k.parent = this;
            children.add(k);
        }
        return this;
    }

    public boolean isGroup() { return !children.isEmpty(); }

    /** The heading for this mod inside a merged mod. */
    public String sectionTitle() { return sectionName.length() > 0 ? sectionName : name.toUpperCase(java.util.Locale.US); }
    public void setOn(boolean b) { if (lockedOn) b = true; Settings.set(id + ".on", b); }

    /** Clicking the card runs this (opens a screen) instead of showing an options page. The switch still turns the module on/off. */
    public Module opens(Runnable r) { opener = r; return this; }

    /** Options added after this call go under this heading in the menu. */
    public Module section(String s) { curSection = s; return this; }

    public Opt opt(String key) { return byKey.get(key); }

    private Module add(Opt o) {
        o.section = curSection;
        o.owner = this;
        o.full = id + "." + o.key;
        opts.add(o);
        byKey.put(o.key, o);
        return this;
    }

    public Module bool(String key, String label, boolean def) {
        Opt o = new Opt(Opt.BOOL, key, label);
        o.defBool = def;
        return add(o);
    }

    public Module num(String key, String label, float min, float max, float step, float def) {
        Opt o = new Opt(Opt.NUM, key, label);
        o.min = min; o.max = max; o.step = step; o.defNum = def;
        return add(o);
    }

    public Module textLen(String key, String label, String def, int maxLen) {
        Opt o = new Opt(Opt.TEXT, key, label);
        o.defText = def;
        o.maxLen = maxLen;
        return add(o);
    }

    /** Newer choices are added after "Random", so a saved number keeps its meaning. On screen "Random" is still the last one. */
    static int[] order(String[] choices) {
        int[] o = new int[choices.length];
        int n = 0, r = -1;
        for (int i = 0; i < choices.length; i++) if (choices[i].equals("Random")) r = i; else o[n++] = i;
        if (r >= 0) o[n] = r;
        return o;
    }

    public Module cycle(String key, String label, String[] choices, int def) {
        Opt o = new Opt(Opt.CYCLE, key, label);
        o.choices = choices; o.defNum = def;
        o.order = order(choices);
        return add(o);
    }

    public Module text(String key, String label, String def) {
        Opt o = new Opt(Opt.TEXT, key, label);
        o.defText = def;
        return add(o);
    }

    public Module action(String key, String label, String buttonText, Runnable r) {
        Opt o = new Opt(Opt.ACTION, key, label);
        o.buttonText = buttonText;
        o.action = r;
        return add(o);
    }

    /** A key (or mouse button) you can pick in the menu. 0 = none. */
    public Module key(String key, String label, int def) {
        Opt o = new Opt(Opt.KEY, key, label);
        o.defNum = def;
        return add(o);
    }

    public Module col(String key, String label, int rgb) {
        Opt o = new Opt(Opt.COLOR, key, label);
        o.defColor = rgb & 0xFFFFFF;
        return add(o);
    }

    /** Any color the player picked, as 0xFFRRGGBB. */
    public int color(String key) {
        Opt o = byKey.get(key);
        int d = o == null ? 0xFFFFFF : o.defColor;
        String s = Settings.getStr(o == null ? id + "." + key : o.full, "");
        if (o != null && s.equals(o.colRaw)) return o.colVal;        // same text as last time: no parsing
        int out = 0xFF000000 | d;
        if (s.length() == 7 && s.charAt(0) == '#') {
            try { out = 0xFF000000 | Integer.parseInt(s.substring(1), 16); } catch (NumberFormatException e) { /* use default */ }
        }
        if (o != null) { o.colRaw = s; o.colVal = out; }
        return out;
    }

    public void setColor(Opt o, int rgb) {
        Settings.set(id + "." + o.key, String.format("#%06X", rgb & 0xFFFFFF));
    }

    /** Put every option back to how it started. */
    public void resetOptions() {
        for (Module c : children) c.resetOptions();
        for (Opt o : opts) {
            if (o.type == Opt.BOOL) setOpt(o, o.defBool);
            else if (o.type == Opt.NUM) setOpt(o, Float.isNaN(o.startNum) ? o.defNum : o.startNum);
            else if (o.type == Opt.CYCLE) setOpt(o, (int) o.defNum);
            else if (o.type == Opt.TEXT) setOpt(o, o.defText);
            else if (o.type == Opt.COLOR) setOpt(o, String.format("#%06X", o.defColor));
        }
    }

    public boolean getB(String key) {
        Opt o = byKey.get(key);
        return Settings.getBool(o == null ? id + "." + key : o.full, o != null && o.defBool);
    }

    public float getF(String key) {
        Opt o = byKey.get(key);
        return Settings.getFloat(o == null ? id + "." + key : o.full, o == null ? 0f : o.defNum);
    }

    public int getI(String key) {
        Opt o = byKey.get(key);
        int i = (int) getF(key);
        if (o != null && o.choices != null) {
            if (i < 0 || i >= o.choices.length) i = 0;
        }
        return i;
    }

    public String getS(String key) {
        Opt o = byKey.get(key);
        return Settings.getStr(o == null ? id + "." + key : o.full, o == null ? "" : o.defText);
    }

    public void setOpt(Opt o, Object v) { Settings.set(id + "." + o.key, v); }
}
