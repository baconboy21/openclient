package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/** Matching sets, your saved outfits (with favorites and a key to switch) and the random outfit. */
public class Outfits {
    /** Everything that belongs to an outfit. Effects (kill, hit, bed, win) are saved in outfits too, but sets leave them alone. */
    static final String[] WEAR = {"wings", "hats", "masks", "pets", "auras", "trails", "customsword"}, FX = {"killfx", "hitfx", "bedfx", "winfx", "spawnfx"};

    static final class Outfit {
        String name = "Outfit";
        boolean fav = false;
        Map<String, String> v = new TreeMap<String, String>();
    }

    // =================================================================== the 8 matching sets

    static final List<Outfit> SETS = new ArrayList<Outfit>();
    private static final String[] KNIVES = {"Butterfly", "Bayonet", "Katana", "Karambit", "Scythe", "Saber"};

    private static int at(String[] names, String n) {
        int i = Arrays.asList(names).indexOf(n);
        if (i < 0) System.out.println("[OpenClient] missing outfit piece: " + n);
        return Math.max(0, i);
    }

    private static void set(String name, String wings, String hat, String mask, String knife, String skin, String aura) {
        Outfit o = new Outfit();
        o.name = name;
        for (String w : WEAR) if (!w.equals("pets") && !w.equals("trails")) o.v.put(w + ".on", "false");
        put(o, "wings", "wing", at(Wings.STYLES, wings));
        o.v.put("wings.auto", "true");
        o.v.put("wings.rainbow", "false");
        if (hat != null) put(o, "hats", "hat", at(Wear.HATS, hat));
        if (mask != null) put(o, "masks", "mask", at(Wear.MASKS, mask));
        put(o, "customsword", "knife", at(KNIVES, knife));
        String[] skins = knife.equals("Katana") ? KnifeSkins.KATANA : knife.equals("Scythe") ? Scythe.SKIN_NAMES : KnifeSkins.SABER;
        put(o, "customsword", knife.toLowerCase() + "skin", at(skins, skin));
        put(o, "auras", "aura", at(Auras.AURAS, aura));
        for (String w : new String[]{"hats", "masks", "auras"}) o.v.put(w + ".cmode", "0");          // the set's own colors
        SETS.add(o);
    }

    private static void put(Outfit o, String id, String key, int i) { o.v.put(id + ".on", "true"); o.v.put(id + "." + key, String.valueOf(i)); }

    static {
        set("Sakura", "Sakura Butterfly", null, "Fox", "Katana", "Sakura", "Sakura");
        set("Inferno", "Inferno", null, "Oni", "Scythe", "Inferno", "Inferno");
        set("Void", "Void Dragon", "Void Crown", null, "Scythe", "Soul", "Void");
        set("Frost", "Ice Crystal", "Ice Crown", null, "Katana", "Frost", "Frost");
        set("Cyber", "Cyber Mech", null, "LED", "Saber", "Neon", "Lightning");
        set("Reaper", "Skeleton", "Reaper Hood", null, "Scythe", "Black and White", "Void");
        set("Emerald", "Saber Blades", "Emerald Helmet", null, "Saber", "Green", "Emerald Runes");
        set("Holy", "Seraph", "Halo", null, "Katana", "Golden", "Holy");
    }

    // =================================================================== putting outfits on

    private static boolean belongs(String k) {
        int d = k.indexOf('.');
        if (d < 0 || k.endsWith(".key") || k.equals("customsword.fp")) return false;                    // your keys stay yours
        String id = k.substring(0, d);
        for (String s : WEAR) if (s.equals(id)) return true;
        for (String s : FX) if (s.equals(id)) return true;
        return false;
    }

    /** What you have on right now. */
    static Outfit now(String name) {
        Outfit o = new Outfit();
        o.name = name;
        for (Map.Entry<String, String> e : Settings.all().entrySet()) if (belongs(e.getKey())) o.v.put(e.getKey(), e.getValue());
        return o;
    }

    static void wear(Outfit o, boolean set) {
        if (!set) for (String k : Settings.all().keySet()) if (belongs(k)) Settings.remove(k);          // a saved outfit replaces everything
        for (Map.Entry<String, String> e : o.v.entrySet()) if (belongs(e.getKey())) Settings.set(e.getKey(), e.getValue());
    }

    static boolean wearing(Outfit o) {
        for (Map.Entry<String, String> e : o.v.entrySet()) if (!e.getValue().equals(Settings.getStr(e.getKey(), e.getKey().endsWith(".on") ? "false" : e.getKey().equals("wings.auto") ? "true" : e.getKey().equals("wings.rainbow") ? "false" : "0"))) return false;
        return true;
    }

    /** For small pictures: draw as if this outfit was on, without changing anything. */
    static void pretend(Outfit o) {
        if (o == null) { Settings.pretend = null; return; }
        Map<String, String> m = new TreeMap<String, String>();
        for (String w : WEAR) m.put(w + ".on", "false");
        for (Map.Entry<String, String> e : o.v.entrySet()) m.put(e.getKey(), e.getValue());
        Settings.pretend = m;
    }

    static void nothing() {
        for (String w : WEAR) Settings.set(w + ".on", false);
    }

    private static final Random R = new Random();

    /** A surprise: wings and an aura always, then a hat or a mask, a sword, and sometimes a pet and a trail. */
    static void random() {
        nothing();
        pick("wings", "wing", Wings.STYLES.length);
        pick("auras", "aura", Auras.AURAS.length);
        if (R.nextInt(3) > 0) pick("hats", "hat", Wear.HATS.length); else pick("masks", "mask", Wear.MASKS.length);
        pick("customsword", "knife", KNIVES.length);
        String[] sk = {"katanaskin", "karambitskin", "scytheskin", "saberskin"};
        for (String s : sk) Settings.set("customsword." + s, R.nextInt(8));
        if (R.nextInt(2) == 0) pick("pets", "pet", Wear.PETS.length);
        if (R.nextInt(2) == 0) pick("trails", "trail", Auras.TRAILS.length);
    }

    private static void pick(String id, String key, int n) { Settings.set(id + ".on", true); Settings.set(id + "." + key, R.nextInt(n)); }

    // =================================================================== saved outfits (in the settings, so they are in profiles and profile codes too)

    private static final char SEP = '\u001f';
    private static List<Outfit> cache;
    private static String cacheOf = "";

    static List<Outfit> saved() {
        int n = (int) Settings.getFloat("outfits.count", 0f);
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < n; i++) all.append(Settings.getStr("outfits." + i, "")).append('\n');
        String now = all.toString();
        if (cache != null && now.equals(cacheOf)) return cache;
        List<Outfit> out = new ArrayList<Outfit>();
        for (int i = 0; i < n; i++) {
            String[] p = Settings.getStr("outfits." + i, "").split(String.valueOf(SEP));
            if (p.length < 2) continue;
            Outfit o = new Outfit();
            o.name = p[0];
            o.fav = p[1].equals("1");
            for (int k = 2; k < p.length; k++) { int e = p[k].indexOf('='); if (e > 0) o.v.put(p[k].substring(0, e), p[k].substring(e + 1)); }
            Wings.update(o.v);
            out.add(o);
        }
        cacheOf = now;
        return cache = out;
    }

    static void store(List<Outfit> l) {
        int was = (int) Settings.getFloat("outfits.count", 0f);
        for (int i = l.size(); i < was; i++) Settings.remove("outfits." + i);
        for (int i = 0; i < l.size(); i++) {
            Outfit o = l.get(i);
            StringBuilder s = new StringBuilder(o.name).append(SEP).append(o.fav ? '1' : '0');
            for (Map.Entry<String, String> e : o.v.entrySet()) s.append(SEP).append(e.getKey()).append('=').append(e.getValue());
            Settings.set("outfits." + i, s.toString());
        }
        Settings.set("outfits.count", l.size());
        cache = null;
    }

    // =================================================================== the key

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || Registry.outfits == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!Keys.pressed("nextoutfit", Registry.outfits.getI("key")) || mc.currentScreen != null || mc.thePlayer == null) return;
        List<Outfit> all = saved(), l = new ArrayList<Outfit>();
        for (Outfit o : all) if (o.fav) l.add(o);
        if (l.isEmpty()) l = all;
        if (l.isEmpty()) { mc.ingameGUI.setRecordPlaying("No saved outfits yet. Save one in the Dressing Room.", false); return; }
        int at = -1;
        String last = Settings.getStr("outfits.last", "");
        for (int i = 0; i < l.size(); i++) if (l.get(i).name.equals(last)) at = i;
        Outfit o = l.get((at + 1) % l.size());
        wear(o, false);
        Settings.set("outfits.last", o.name);
        mc.ingameGUI.setRecordPlaying("Outfit: " + o.name, false);
    }

    /** One line per piece for the "Pieces" list: name, module, option, choices. */
    static Object[][] pieces() {
        Module s = Registry.customSword;
        String[] keys = {null, null, "katanaskin", "karambitskin", "scytheskin", "saberskin"};
        String k = keys[s.getI("knife")];
        return new Object[][]{{"Wings", Registry.wings, "wing"}, {"Hat", Registry.hats, "hat"}, {"Mask", Registry.masks, "mask"}, {"Pet", Registry.pets, "pet"},
                {"Aura", Registry.auras, "aura"}, {"Trail", Registry.trails, "trail"}, {"Sword", s, "knife"}, {"Sword skin", s, k},
                {"Kill effect", Registry.killFx, first(Registry.killFx)}, {"Hit effect", Registry.hitFx, first(Registry.hitFx)}, {"Bed effect", Registry.bedFx, first(Registry.bedFx)}, {"Win effect", Registry.winFx, first(Registry.winFx)}};
    }

    private static String first(Module m) {
        for (Module.Opt o : m.opts) if (o.type == Module.Opt.CYCLE) return o.key;
        return null;
    }
}
