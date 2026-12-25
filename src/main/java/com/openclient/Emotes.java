package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emotes. They are Emotecraft-style .json files (the ones from the Emotecraft emote collection):
 * keyframes for head / torso / arms / legs. The ones that come with the client are in the jar,
 * and any .json you drop in .minecraft/openclient/emotes/ is added too.
 * You and other OpenClient users can see them.
 */
public final class Emotes {
    // parts and axes of the emote files
    private static final String[] PARTS = {"head", "torso", "rightArm", "leftArm", "rightLeg", "leftLeg", "body", "prop"};
    private static final String[] AXES = {"x", "y", "z", "pitch", "yaw", "roll", "bend"};
    private static final int HEAD = 0, TORSO = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;
    /** "body" moves the whole player (Sit, sways), "prop" is the cash fan of Money Spread. */
    private static final int BODY = 6, PROP = 7, LIMBS = 6;
    /** The resting positions that emote files count from (arms / legs are stored as absolute positions). */
    private static final float[][] POS_DEF = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9f, 12, 0.1f}, {1.9f, 12, 0.1f}};
    /** Emotecraft leans the torso the other way round than the vanilla model does. */
    private static final float TORSO_PITCH_SIGN = -1f;
    private static final float LOOP_MAX = 20f;

    static final class Track {
        int[] tick;
        float[] val;
        int[] ease;
    }

    static final class Emote {
        String id, title;
        boolean loop;
        int begin, end, ret;
        final Track[][] tr = new Track[8][7];
        final boolean[] has = new boolean[8];

        float seconds() {
            if (loop) return LOOP_MAX;
            return Math.max(0.5f, (end - begin) / 20f) + 0.25f;
        }

        float tickAt(float t) {
            float tick = begin + t * 20f;
            if (loop && end > ret && tick > end) {
                float span = end - ret;
                tick = ret + ((tick - ret) % span);
            }
            return tick;
        }
    }

    private static final Map<String, Emote> bundled = new LinkedHashMap<String, Emote>();
    private static final Map<String, Emote> user = new LinkedHashMap<String, Emote>();
    private static volatile List<Emote> list = new ArrayList<Emote>();
    private static boolean loaded = false;

    private static final Map<UUID, Object[]> active = new ConcurrentHashMap<UUID, Object[]>();   // {id, startMillis}
    private static boolean restorePersp = false;
    private static int savedPersp = 0;
    private static long myEnd = 0;
    private static long myStart = 0;
    private static String myId = null;
    private static boolean dirtyPivots = false;

    private Emotes() {}

    // ------------------------------------------------------------------ loading

    public static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try {
            InputStream idx = Emotes.class.getResourceAsStream("/assets/openclient/emotes/index.txt");
            if (idx != null) {
                BufferedReader br = new BufferedReader(new InputStreamReader(idx, "UTF-8"));
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    InputStream in = Emotes.class.getResourceAsStream("/assets/openclient/emotes/" + line);
                    if (in == null) continue;
                    try {
                        Emote e = parse(idOf(line), new InputStreamReader(in, "UTF-8"));
                        if (e != null) bundled.put(e.id, e);
                    } catch (Throwable t) {
                        System.out.println("[OpenClient] emote " + line + " could not be read: " + t);
                    } finally {
                        try { in.close(); } catch (Throwable ignored) {}
                    }
                }
                br.close();
            }
        } catch (Throwable t) {
            System.out.println("[OpenClient] emote list could not be read: " + t);
        }
        reloadUser();
    }

    /** Reads the .json files in .minecraft/openclient/emotes again (called when the wheel opens). */
    public static synchronized void reloadUser() {
        ensureLoadedQuiet();
        user.clear();
        try {
            File dir = new File(Minecraft.getMinecraft().mcDataDir, "openclient/emotes");
            if (!dir.isDirectory()) dir.mkdirs();
            File[] fs = dir.listFiles();
            if (fs != null) {
                for (File f : fs) {
                    if (!f.isFile() || !f.getName().toLowerCase(Locale.ROOT).endsWith(".json")) continue;
                    try {
                        InputStream in = new FileInputStream(f);
                        try {
                            Emote e = parse(idOf(f.getName()), new InputStreamReader(in, "UTF-8"));
                            if (e != null) user.put(e.id, e);
                        } finally {
                            in.close();
                        }
                    } catch (Throwable t) {
                        System.out.println("[OpenClient] emote " + f.getName() + " could not be read: " + t);
                    }
                }
            }
        } catch (Throwable t) {
            System.out.println("[OpenClient] emote folder could not be read: " + t);
        }
        rebuild();
    }

    private static void ensureLoadedQuiet() {
        // called from inside ensureLoaded / reloadUser; bundled is filled by ensureLoaded
    }

    private static void rebuild() {
        Map<String, Emote> all = new LinkedHashMap<String, Emote>(bundled);
        all.putAll(user);
        List<Emote> l = new ArrayList<Emote>(all.values());
        Collections.sort(l, new Comparator<Emote>() {
            public int compare(Emote a, Emote b) { return a.title.compareToIgnoreCase(b.title); }
        });
        list = l;
    }

    private static String idOf(String file) {
        String s = file.toLowerCase(Locale.ROOT);
        int dot = s.lastIndexOf('.');
        if (dot > 0) s = s.substring(0, dot);
        s = s.replaceAll("[^a-z0-9_]", "_");
        if (s.length() > 20) s = s.substring(0, 20);
        return s;
    }

    private static boolean bool(JsonObject o, String k) {
        try {
            return o.has(k) && o.get(k).getAsBoolean();
        } catch (Throwable t) {
            return false;
        }
    }

    private static int intv(JsonObject o, String k, int d) {
        try {
            return o.has(k) ? (int) Math.round(o.get(k).getAsDouble()) : d;
        } catch (Throwable t) {
            return d;
        }
    }

    static Emote parse(String id, java.io.Reader r) {
        JsonObject root = new JsonParser().parse(r).getAsJsonObject();
        JsonObject em = root.getAsJsonObject("emote");
        if (em == null) return null;
        Emote e = new Emote();
        e.id = id;
        e.title = root.has("name") ? root.get("name").getAsString() : id;
        e.loop = bool(em, "isLoop");
        e.begin = intv(em, "beginTick", 0);
        e.end = intv(em, "endTick", 0);
        e.ret = intv(em, "returnTick", 0);
        boolean deg = bool(em, "degrees");
        JsonArray moves = em.getAsJsonArray("moves");
        if (moves == null) return null;

        Map<Integer, List<float[]>> keys = new HashMap<Integer, List<float[]>>();
        int lastTick = 0;
        for (JsonElement me : moves) {
            if (!me.isJsonObject()) continue;
            JsonObject m = me.getAsJsonObject();
            if (!m.has("tick")) continue;
            int tick = (int) Math.round(m.get("tick").getAsDouble());
            int ease = easeCode(m.has("easing") ? m.get("easing").getAsString() : null);
            for (int p = 0; p < PARTS.length; p++) {
                if (!m.has(PARTS[p]) || !m.get(PARTS[p]).isJsonObject()) continue;
                JsonObject po = m.getAsJsonObject(PARTS[p]);
                for (int a = 0; a < AXES.length; a++) {
                    String ax = AXES[a];
                    if (p == PROP && a == 0) ax = "spread";      // the prop keeps its fan width and size in the x / y slots
                    if (p == PROP && a == 1) ax = "scale";
                    if (!po.has(ax)) continue;
                    float v;
                    try {
                        v = po.get(ax).getAsFloat();
                    } catch (Throwable t) {
                        continue;
                    }
                    if (deg && (a >= 3 || (p == PROP && a == 0))) v = (float) Math.toRadians(v);
                    int key = p * 8 + a;
                    List<float[]> l = keys.get(Integer.valueOf(key));
                    if (l == null) {
                        l = new ArrayList<float[]>();
                        keys.put(Integer.valueOf(key), l);
                    }
                    l.add(new float[]{tick, v, ease});
                    if (tick > lastTick) lastTick = tick;
                }
            }
        }
        if (e.end <= 0) e.end = lastTick;
        for (Map.Entry<Integer, List<float[]>> en : keys.entrySet()) {
            int key = en.getKey().intValue();
            List<float[]> l = en.getValue();
            Collections.sort(l, new Comparator<float[]>() {
                public int compare(float[] a, float[] b) { return Float.compare(a[0], b[0]); }
            });
            // same tick twice: the later one wins
            List<float[]> u = new ArrayList<float[]>();
            for (float[] k : l) {
                if (!u.isEmpty() && u.get(u.size() - 1)[0] == k[0]) u.set(u.size() - 1, k);
                else u.add(k);
            }
            Track t = new Track();
            int n = u.size();
            t.tick = new int[n];
            t.val = new float[n];
            t.ease = new int[n];
            for (int i = 0; i < n; i++) {
                t.tick[i] = (int) u.get(i)[0];
                t.val[i] = u.get(i)[1];
                t.ease[i] = (int) u.get(i)[2];
            }
            e.tr[key / 8][key % 8] = t;
            e.has[key / 8] = true;
        }
        return e;
    }

    // ------------------------------------------------------------------ easing and sampling

    private static int easeCode(String s) {
        if (s == null) return 0;
        s = s.toLowerCase(Locale.ROOT).replace("_", "").replace("ease", "");
        if (s.startsWith("const") || s.equals("step")) return 32;
        int mode;
        String base;
        if (s.startsWith("inout")) { mode = 2; base = s.substring(5); }
        else if (s.startsWith("in")) { mode = 0; base = s.substring(2); }
        else if (s.startsWith("out")) { mode = 1; base = s.substring(3); }
        else { mode = 0; base = s; }
        int b = 0;
        if (base.equals("sine")) b = 1;
        else if (base.equals("quad")) b = 2;
        else if (base.equals("cubic")) b = 3;
        else if (base.equals("quart")) b = 4;
        else if (base.equals("quint")) b = 5;
        else if (base.equals("expo")) b = 6;
        else if (base.equals("circ")) b = 7;
        return b * 4 + (b == 0 ? 0 : mode);
    }

    private static float easeIn(int b, float k) {
        switch (b) {
            case 1: return 1f - (float) Math.cos(k * Math.PI / 2.0);
            case 2: return k * k;
            case 3: return k * k * k;
            case 4: return k * k * k * k;
            case 5: return k * k * k * k * k;
            case 6: return k <= 0f ? 0f : (float) Math.pow(2.0, 10.0 * k - 10.0);
            case 7: return 1f - (float) Math.sqrt(Math.max(0f, 1f - k * k));
            default: return k;
        }
    }

    private static float ease(int code, float k) {
        if (k <= 0f) return 0f;
        if (k >= 1f) return 1f;
        if (code == 32) return 0f;
        int b = code >> 2, mode = code & 3;
        if (b == 0) return k;
        if (mode == 0) return easeIn(b, k);
        if (mode == 1) return 1f - easeIn(b, 1f - k);
        return k < 0.5f ? easeIn(b, k * 2f) / 2f : 1f - easeIn(b, (1f - k) * 2f) / 2f;
    }

    private static float sample(Track t, float tick, float def) {
        int n = t.tick.length;
        if (tick <= t.tick[0]) {
            if (t.tick[0] <= 0) return t.val[0];
            float k = Math.max(0f, tick) / t.tick[0];
            return def + (t.val[0] - def) * ease(t.ease[0], k);
        }
        if (tick >= t.tick[n - 1]) return t.val[n - 1];
        int i = 1;
        while (i < n - 1 && t.tick[i] < tick) i++;
        float a = t.tick[i - 1], b = t.tick[i];
        float k = (tick - a) / (b - a);
        return t.val[i - 1] + (t.val[i] - t.val[i - 1]) * ease(t.ease[i], k);
    }

    // ------------------------------------------------------------------ public API

    public static List<Emote> all() {
        ensureLoaded();
        return list;
    }

    public static int count() { return all().size(); }

    public static String idAt(int i) { return all().get(i).id; }

    public static String titleAt(int i) { return all().get(i).title; }

    // ---- the emote wheel: WHEELS wheels with SLOTS emotes each; you choose what goes in each slot (Emote Wheel tab)
    public static final int WHEELS = 4, SLOTS = 5;

    /** The emote id in a slot, or "" when the slot is empty. Slots you never changed start with the first emotes in the list. */
    public static String slotId(int wheel, int slot) {
        String v = Settings.getStr("emotewheel." + wheel + "." + slot, null);
        if (v == null) {
            int i = wheel * SLOTS + slot;
            return i < count() ? idAt(i) : "";
        }
        return v.length() > 0 && titleOfId(v) == null ? "" : v;      // an emote that was removed counts as empty
    }

    public static void setSlot(int wheel, int slot, String id) {
        Settings.set("emotewheel." + wheel + "." + slot, id == null ? "" : id);
    }

    /** The name of an emote by id, or null if it does not exist. */
    public static String titleOfId(String id) {
        for (Emote em : all()) if (em.id.equals(id)) return em.title;
        return null;
    }

    /** Finds an emote by its id or its title (for the /emote command). */
    public static String find(String s) {
        if (s == null) return null;
        String key = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        for (Emote e : all()) {
            if (e.id.replace("_", "").equals(key) || e.title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "").equals(key)) return e.id;
        }
        return null;
    }

    public static String names() {
        StringBuilder sb = new StringBuilder();
        for (Emote e : all()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.id);
        }
        return sb.toString();
    }

    private static Emote get(String id) {
        ensureLoaded();
        for (Emote e : list) if (e.id.equals(id)) return e;
        return null;
    }

    /** Seconds since this player's emote started, or 0. */
    static float time(UUID id) {
        Object[] a = active.get(id);
        return a == null ? 0f : (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
    }

    /** You are doing an emote and see yourself from the front (Skip Front View waits until it is over). */
    static boolean showsFront() { return myId != null || restorePersp; }

    /** "Hide my cosmetics while I do an emote" is on and this is you doing one. */
    static boolean bare(Entity p) {
        return p != null && p == Minecraft.getMinecraft().thePlayer && isActive(p.getUniqueID()) && Registry.emotes != null && Registry.emotes.getB("nocosmetics");
    }

    public static boolean isActive(UUID id) { return active.containsKey(id); }

    /** {emote, tick, fade} for a player doing an emote right now, or null. "mine" = your own (it repeats). */
    private static Object[] timing(UUID id, boolean mine) {
        if (id == null) return null;
        Object[] a = active.get(id);
        if (a == null) return null;
        Emote em = get((String) a[0]);
        if (em == null) return null;
        float t = (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
        float len = em.seconds();
        float k;
        if (mine && myId != null) {
            k = Math.min(1f, t / 0.2f);
            if (len > 0.05f && !em.loop) t = t % len;
        } else {
            if (t > len) return null;
            k = Math.min(1f, Math.min(t / 0.2f, (len - t) / 0.25f));
        }
        return new Object[]{em, Float.valueOf(em.tickAt(t)), Float.valueOf(Math.max(0f, k))};
    }

    /**
     * How the whole player moves right now: {x, y, z} in blocks (up is +y) and {pitch, yaw, roll} in radians,
     * the way Emotecraft "body" moves are meant. Null when the emote doesn't move the whole body.
     */
    public static float[] bodyNow(UUID id, boolean mine) {
        Object[] w = timing(id, mine);
        if (w == null) return null;
        Emote em = (Emote) w[0];
        if (!em.has[BODY]) return null;
        float tick = ((Float) w[1]).floatValue(), k = ((Float) w[2]).floatValue();
        Track[] trs = em.tr[BODY];
        float[] out = new float[6];
        for (int a = 0; a < 6; a++) {
            float v = trs[a] != null ? sample(trs[a], tick, 0f) : 0f;
            if (a >= 3) v = turn(v);   // after a full flip or spin he fades out from where he is, not by spinning back
            out[a] = v * k;
        }
        return out;
    }

    /** The Money Spread cash fan right now: {pitch, yaw, roll, spread, size}, or null when there is none. */
    public static float[] propNow(UUID id, boolean mine) {
        Object[] w = timing(id, mine);
        if (w == null) return null;
        Emote em = (Emote) w[0];
        if (!em.has[PROP]) return null;
        float tick = ((Float) w[1]).floatValue(), k = ((Float) w[2]).floatValue();
        Track[] trs = em.tr[PROP];
        float size = (trs[1] != null ? sample(trs[1], tick, 1f) : 1f) * k;
        if (size < 0.02f) return null;
        return new float[]{trs[3] != null ? sample(trs[3], tick, 0f) : 0f, trs[4] != null ? sample(trs[4], tick, 0f) : 0f,
                trs[5] != null ? sample(trs[5], tick, 0f) : 0f, trs[0] != null ? sample(trs[0], tick, 1.2f) : 1.2f, size};
    }

    public static void stop(UUID id) { active.remove(id); }

    /** For the wheel: this player does another emote only while the little picture is drawn. Gives back what they were doing (null = nothing). */
    static Object[] lend(UUID id, String name, long start) {
        Object[] was = active.get(id);
        play(id, name, start);
        return was;
    }

    static void giveBack(UUID id, Object[] was) {
        if (was == null) active.remove(id); else active.put(id, was);
    }

    public static float length(String n) {
        Emote e = get(n);
        return e == null ? 3.5f : e.seconds();
    }

    public static void play(UUID id, String name, long start) {
        if (id == null || name == null) return;
        if (get(name) == null) return;       // someone has an emote we do not have
        active.put(id, new Object[]{name, Long.valueOf(start)});
    }

    /** You started an emote. */
    public static void playMine(String name) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || get(name) == null) return;
        play(mc.thePlayer.getUniqueID(), name, System.currentTimeMillis());
        if (!restorePersp) savedPersp = mc.gameSettings.thirdPersonView;       // one emote after another: still back to where you started
        restorePersp = true;
        mc.gameSettings.thirdPersonView = shown = view();                      // so you see it
        myId = name;
        myStart = System.currentTimeMillis();
        myEnd = Long.MAX_VALUE;                 // your emote repeats until you move, click, jump or sneak
    }

    /** Your emote is on and the mouse moves the camera around you instead of turning you ("Move the camera while I emote"). */
    static boolean camera() {
        return myId != null && Registry.emotes != null && Registry.emotes.getB("cam") && Minecraft.getMinecraft().gameSettings.thirdPersonView != 0;
    }

    /** "Emote view": 2 = you see your face, 1 = you see your back (Minecraft's own numbers for F5). */
    private static int view() { return Registry.emotes != null && Registry.emotes.getI("view") == 1 ? 1 : 2; }
    private static int shown = 2;

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.currentTimeMillis();
        // your emote repeats forever, until you hit something: move, jump, sneak, attack, use an item or click
        if (myId != null && mc.thePlayer != null) {
            boolean gone = !active.containsKey(mc.thePlayer.getUniqueID());
            boolean hit = now - myStart > 300L && (mc.gameSettings.keyBindAttack.isKeyDown() || mc.gameSettings.keyBindUseItem.isKeyDown());   // left / right click ends it
            if (!hit && now - myStart > 300L && Registry.emotes != null && Registry.emotes.getB("emotecancel")) {   // "Moving cancels my emote"
                hit = mc.gameSettings.keyBindForward.isKeyDown() || mc.gameSettings.keyBindBack.isKeyDown() || mc.gameSettings.keyBindLeft.isKeyDown()
                        || mc.gameSettings.keyBindRight.isKeyDown() || mc.gameSettings.keyBindJump.isKeyDown() || mc.gameSettings.keyBindSneak.isKeyDown();
            }
            if (hit || gone) {
                active.remove(mc.thePlayer.getUniqueID());
                myId = null;
                myEnd = now;
            }
        }
        if (restorePersp && now > myEnd) {
            restorePersp = false;
            if (mc.gameSettings.thirdPersonView == shown) mc.gameSettings.thirdPersonView = savedPersp;      // you pressed F5 yourself: that stays
        }
    }

    // ------------------------------------------------------------------ the model

    /** True while this player does an emote that moves the torso (the model then draws the upper body as one piece). */
    static boolean torsoActive(Entity e) {
        if (!(e instanceof EntityPlayer)) return false;
        Object[] a = active.get(e.getUniqueID());
        if (a == null) return false;
        Emote em = get((String) a[0]);
        return em != null && em.has[TORSO];
    }

    private static ModelRenderer part(Model m, int p) {
        switch (p) {
            case HEAD: return m.bipedHead;
            case TORSO: return m.bipedBody;
            case RARM: return m.bipedRightArm;
            case LARM: return m.bipedLeftArm;
            case RLEG: return m.bipedRightLeg;
            default: return m.bipedLeftLeg;
        }
    }

    /** Called by our model after the normal animation, so we can overwrite the angles. */
    public static void apply(Model m, Entity ent) {
        m.torsoOn = false;
        m.buff = 0f;
        java.util.Arrays.fill(m.bend, 0f);
        if (!(ent instanceof EntityPlayer)) return;
        Object[] a = active.get(ent.getUniqueID());
        if (a == null) return;
        Emote em = get((String) a[0]);
        if (em == null) { active.remove(ent.getUniqueID()); return; }
        float t = (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
        float len = em.seconds();
        boolean loop = ent == Minecraft.getMinecraft().thePlayer && myId != null;     // your own emote repeats until you hit something
        float k;
        if (loop) {
            k = Math.min(1f, t / 0.2f);
            if (len > 0.05f && !em.loop) t = t % len;
        } else {
            if (t > len) { active.remove(ent.getUniqueID()); return; }
            k = Math.min(1f, Math.min(t / 0.2f, (len - t) / 0.25f));
        }
        if (k < 0f) k = 0f;
        float tick = em.tickAt(t);

        for (int p = 0; p < LIMBS; p++) {
            if (!em.has[p]) continue;
            Track[] trs = em.tr[p];
            ModelRenderer r = part(m, p);
            // position (arms / legs are absolute in the file, so only the change from the resting spot counts)
            float dx = trs[0] != null ? (sample(trs[0], tick, POS_DEF[p][0]) - POS_DEF[p][0]) * k : 0f;
            float dy = trs[1] != null ? (sample(trs[1], tick, POS_DEF[p][1]) - POS_DEF[p][1]) * k : 0f;
            float dz = trs[2] != null ? (sample(trs[2], tick, POS_DEF[p][2]) - POS_DEF[p][2]) * k : 0f;
            // elbows and knees really bend (see BendLimb)
            float bend = trs[6] != null ? sample(trs[6], tick, 0f) : 0f;
            boolean hp = trs[3] != null;
            float pitch = hp ? sample(trs[3], tick, 0f) : 0f;
            float yaw = trs[4] != null ? sample(trs[4], tick, 0f) : 0f;
            float roll = trs[5] != null ? sample(trs[5], tick, 0f) : 0f;
            if (p >= RARM) m.bend[p] = bend * k;
            if (p >= RARM && k < 1f && hp && trs[4] != null && trs[5] != null) {      // fading in or out: take the shortest way
                float[] q = shortest(pitch, yaw, roll);
                pitch = q[0]; yaw = q[1]; roll = q[2];
            }

            if (p == TORSO) {
                m.torsoOn = true;
                m.buff = Math.max(0f, bend * k);      // Muscle Flex: the torso's "bend" is how big the muscles are
                m.tx = dx; m.ty = dy; m.tz = dz;
                m.tpitch = pitch * TORSO_PITCH_SIGN * k;
                m.tyaw = yaw * k;
                m.troll = roll * k;
                r.rotateAngleX = 0f; r.rotateAngleY = 0f; r.rotateAngleZ = 0f;
                continue;
            }
            r.rotationPointX += dx;
            r.rotationPointY += dy;
            r.rotationPointZ += dz;
            if (hp) r.rotateAngleX += (pitch - r.rotateAngleX) * k;
            if (trs[4] != null) r.rotateAngleY += (yaw - r.rotateAngleY) * k;
            if (trs[5] != null) r.rotateAngleZ += (roll - r.rotateAngleZ) * k;
        }
        dirtyPivots = true;
        // the second skin layer follows
        sync(m.bipedHead, m.bipedHeadwear);
        sync(m.bipedBody, m.bipedBodyWear);
        sync(m.bipedRightArm, m.bipedRightArmwear);
        sync(m.bipedLeftArm, m.bipedLeftArmwear);
        sync(m.bipedRightLeg, m.bipedRightLegwear);
        sync(m.bipedLeftLeg, m.bipedLeftLegwear);
    }

    /** The same turn can be written in several ways. Gives the one with the smallest angles, so a fade doesn't swing the arm around. */
    private static float[] shortest(float x, float y, float z) {
        float pi = (float) Math.PI;
        float[] a = {turn(x), turn(y), turn(z)}, b = {turn(x + pi), turn(pi - y), turn(z + pi)};
        return Math.abs(a[0]) + Math.abs(a[1]) + Math.abs(a[2]) <= Math.abs(b[0]) + Math.abs(b[1]) + Math.abs(b[2]) ? a : b;
    }

    private static float turn(float v) { return v - (float) (2d * Math.PI * Math.rint(v / (2d * Math.PI))); }

    /** The pose of an emote at this moment, for models that are not the vanilla player (custom 3D models). */
    public static final class Pose {
        public float k, t;
        public final boolean[] has = new boolean[6], hasPitch = new boolean[6], hasYaw = new boolean[6], hasRoll = new boolean[6];
        public final float[] dx = new float[6], dy = new float[6], dz = new float[6], pitch = new float[6], yaw = new float[6], roll = new float[6];
    }

    /** Same timing and maths as apply(), but only fills in numbers. Returns null when this player is not doing an emote. */
    public static Pose poseOf(Entity ent) {
        if (!(ent instanceof EntityPlayer)) return null;
        Object[] a = active.get(ent.getUniqueID());
        if (a == null) return null;
        Emote em = get((String) a[0]);
        if (em == null) return null;
        float t = (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
        float len = em.seconds();
        boolean loop = ent == Minecraft.getMinecraft().thePlayer && myId != null;
        float k;
        if (loop) {
            k = Math.min(1f, t / 0.2f);
            if (len > 0.05f && !em.loop) t = t % len;
        } else {
            if (t > len) return null;
            k = Math.min(1f, Math.min(t / 0.2f, (len - t) / 0.25f));
        }
        if (k < 0f) k = 0f;
        float tick = em.tickAt(t);
        Pose p = new Pose();
        p.k = k;
        p.t = (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
        for (int i = 0; i < LIMBS; i++) {
            if (!em.has[i]) continue;
            Track[] trs = em.tr[i];
            p.has[i] = true;
            p.dx[i] = trs[0] != null ? (sample(trs[0], tick, POS_DEF[i][0]) - POS_DEF[i][0]) * k : 0f;
            p.dy[i] = trs[1] != null ? (sample(trs[1], tick, POS_DEF[i][1]) - POS_DEF[i][1]) * k : 0f;
            p.dz[i] = trs[2] != null ? (sample(trs[2], tick, POS_DEF[i][2]) - POS_DEF[i][2]) * k : 0f;
            float bend = trs[6] != null ? sample(trs[6], tick, 0f) * 0.5f : 0f;
            p.hasPitch[i] = trs[3] != null || trs[6] != null;
            p.pitch[i] = p.hasPitch[i] ? (trs[3] != null ? sample(trs[3], tick, 0f) : 0f) + bend : 0f;
            p.hasYaw[i] = trs[4] != null;
            p.yaw[i] = p.hasYaw[i] ? sample(trs[4], tick, 0f) : 0f;
            p.hasRoll[i] = trs[5] != null;
            p.roll[i] = p.hasRoll[i] ? sample(trs[5], tick, 0f) : 0f;
        }
        return p;
    }

    private static void sync(ModelRenderer from, ModelRenderer to) {
        ModelBase.copyModelAngles(from, to);
        to.rotationPointX = from.rotationPointX;
        to.rotationPointY = from.rotationPointY;
        to.rotationPointZ = from.rotationPointZ;
    }

    /** The player model that plays emotes. */
    public static class Model extends ModelPlayer {
        private final ModelRenderer[] all;
        private final float[][] home;
        boolean torsoOn = false;
        float tx, ty, tz, tpitch, tyaw, troll;
        float buff = 0f;                             // Muscle Flex: 0 = normal, 1 = huge
        final float[] bend = new float[6];           // how far each elbow / knee is bent (radians)
        private final boolean slim;

        public Model(float size, boolean smallArms) {
            super(size, smallArms);
            slim = smallArms;
            all = new ModelRenderer[]{bipedHead, bipedBody, bipedRightArm, bipedLeftArm, bipedRightLeg, bipedLeftLeg,
                    bipedHeadwear, bipedBodyWear, bipedRightArmwear, bipedLeftArmwear, bipedRightLegwear, bipedLeftLegwear};
            home = new float[all.length][3];
            for (int i = 0; i < all.length; i++) {
                home[i][0] = all[i].rotationPointX;
                home[i][1] = all[i].rotationPointY;
                home[i][2] = all[i].rotationPointZ;
            }
        }

        @Override
        public void setRotationAngles(float a, float b, float c, float d, float e, float f, Entity entity) {
            if (dirtyPivots) {
                // an emote moved the body parts: put them back before the next player is drawn
                for (int i = 0; i < all.length; i++) all[i].setRotationPoint(home[i][0], home[i][1], home[i][2]);
                dirtyPivots = false;
            }
            // vanilla does not reset these, so an emote would leave legs / head tilted afterwards
            bipedRightLeg.rotateAngleZ = 0f;
            bipedLeftLeg.rotateAngleZ = 0f;
            bipedHead.rotateAngleZ = 0f;
            super.setRotationAngles(a, b, c, d, e, f, entity);
            apply(this, entity);
            if (Registry.headless != null && Registry.headless.isOn() && entity == Minecraft.getMinecraft().thePlayer) {
                bipedHead.showModel = false;       // headless
                bipedHeadwear.showModel = false;
            }
        }

        void upperBodyTransform(float scale) {
            GlStateManager.translate(tx * scale, ty * scale, tz * scale);
            GlStateManager.translate(0f, 12f * scale, 0f);          // turn around the hips
            if (troll != 0f) GlStateManager.rotate((float) Math.toDegrees(troll), 0f, 0f, 1f);
            if (tyaw != 0f) GlStateManager.rotate((float) Math.toDegrees(tyaw), 0f, 1f, 0f);
            if (tpitch != 0f) GlStateManager.rotate((float) Math.toDegrees(tpitch), 1f, 0f, 0f);
            GlStateManager.translate(0f, -12f * scale, 0f);
        }

        @Override
        public void render(Entity entity, float a, float b, float c, float d, float e, float scale) {
            if (isChild || !isActive(entity.getUniqueID())) {
                super.render(entity, a, b, c, d, e, scale);
                return;
            }
            setRotationAngles(a, b, c, d, e, scale, entity);
            GlStateManager.pushMatrix();
            if (entity.isSneaking()) GlStateManager.translate(0f, 0.2f, 0f);
            if (torsoOn) {
                GlStateManager.pushMatrix();
                upperBodyTransform(scale);
            }
            bipedHead.render(scale);
            if (buff > 0.01f) BendLimb.drawBuffBody(16, 16, 0f, buff, scale); else bipedBody.render(scale);
            limb(bipedRightArm, RARM, 40, 16, 0f, scale);
            limb(bipedLeftArm, LARM, 32, 48, 0f, scale);
            bipedHeadwear.render(scale);
            if (buff <= 0.01f) bipedBodyWear.render(scale); else if (bipedBodyWear.showModel) BendLimb.drawBuffBody(16, 32, 0.25f, buff, scale);
            limb(bipedRightArmwear, RARM, 40, 32, 0.25f, scale);
            limb(bipedLeftArmwear, LARM, 48, 48, 0.25f, scale);
            if (torsoOn) GlStateManager.popMatrix();
            limb(bipedRightLeg, RLEG, 0, 16, 0f, scale);
            limb(bipedLeftLeg, LLEG, 16, 48, 0f, scale);
            limb(bipedRightLegwear, RLEG, 0, 32, 0.25f, scale);
            limb(bipedLeftLegwear, LLEG, 0, 48, 0.25f, scale);
            GlStateManager.popMatrix();
        }

        /** Where the held item is drawn: it has to follow the upper body too. */
        public void postRenderArm(float scale) {
            if (torsoOn) upperBodyTransform(scale);
            if (buff > 0.01f) GlStateManager.translate(-8.2f * buff * scale, 0.6f * buff * scale, -1.0f * buff * scale);
            bipedRightArm.postRender(scale);
            elbow(RARM, scale);
        }

        /** After an arm's postRender: moves on to below the elbow, so things stay in the hand. */
        void elbow(int p, float scale) {
            if (Math.abs(bend[p]) < 0.01f) return;
            GlStateManager.translate(0f, 4f * scale, 0f);
            GlStateManager.rotate((float) Math.toDegrees(bend[p]), 1f, 0f, 0f);
            GlStateManager.translate(0f, -4f * scale, 0f);
        }

        void leftHand(float scale) {
            if (torsoOn) upperBodyTransform(scale);
            if (buff > 0.01f) GlStateManager.translate(8.2f * buff * scale, 0.6f * buff * scale, -1.0f * buff * scale);
            bipedLeftArm.postRender(scale);
            elbow(LARM, scale);
        }

        /** One arm or leg, bent at the elbow / knee. Straight ones are drawn by Minecraft itself. */
        private void limb(ModelRenderer r, int p, int u, int v, float grow, float scale) {
            boolean arm = p == RARM || p == LARM, huge = arm && buff > 0.01f;
            if (Math.abs(bend[p]) < 0.02f && !huge) { r.render(scale); return; }
            if (r.isHidden || !r.showModel) return;
            float w = arm && slim ? 3f : 4f, x0 = !arm ? -2f : p == RARM ? (slim ? -2f : -3f) : -1f, y0 = arm ? -2f : 0f;
            GlStateManager.pushMatrix();
            if (huge) GlStateManager.translate((p == RARM ? -8.2f : 8.2f) * buff * scale, 0.6f * buff * scale, -1.0f * buff * scale);   // wider shoulders
            r.postRender(scale);
            if (huge) BendLimb.drawBuff(x0, y0, w, u, v, grow, bend[p], buff, scale);
            else BendLimb.draw(x0, y0, w, u, v, grow, bend[p], scale);
            GlStateManager.popMatrix();
        }
    }
}
