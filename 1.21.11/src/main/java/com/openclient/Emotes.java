package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.openclient.compat.Minecraft;
import com.openclient.compat.GlStateManager;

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
    private static final String[] PARTS = {"head", "torso", "rightArm", "leftArm", "rightLeg", "leftLeg"};
    private static final String[] AXES = {"x", "y", "z", "pitch", "yaw", "roll", "bend"};
    private static final int HEAD = 0, TORSO = 1, RARM = 2, LARM = 3, RLEG = 4, LLEG = 5;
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
        final Track[][] tr = new Track[6][7];
        final boolean[] has = new boolean[6];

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
                    if (!po.has(AXES[a])) continue;
                    float v;
                    try {
                        v = po.get(AXES[a]).getAsFloat();
                    } catch (Throwable t) {
                        continue;
                    }
                    if (deg && a >= 3) v = (float) Math.toRadians(v);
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

    public static boolean isActive(UUID id) { return active.containsKey(id); }

    public static void stop(UUID id) { active.remove(id); }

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
        play(mc.thePlayer.getUUID(), name, System.currentTimeMillis());
        net.minecraft.client.Options o = Minecraft.real().options;
        if (o.getCameraType().isFirstPerson()) {
            restorePersp = true;
            savedPersp = 0;
            o.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        }
        myId = name;
        myStart = System.currentTimeMillis();
        myEnd = Long.MAX_VALUE;                 // your emote repeats until you move, click, jump or sneak
    }

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        long now = System.currentTimeMillis();
        // your emote repeats forever, until you hit something: move, jump, sneak, attack, use an item or click
        net.minecraft.client.Options o = Minecraft.real().options;
        if (myId != null && mc.thePlayer != null) {
            boolean gone = !active.containsKey(mc.thePlayer.getUUID());
            boolean hit = now - myStart > 300L && (o.keyAttack.isDown() || o.keyUse.isDown());   // left / right click ends it
            if (!hit && now - myStart > 300L && Registry.emotes != null && Registry.emotes.getB("emotecancel")) {   // "Moving cancels my emote"
                hit = o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown()
                        || o.keyRight.isDown() || o.keyJump.isDown() || o.keyShift.isDown();
            }
            if (hit || gone) {
                active.remove(mc.thePlayer.getUUID());
                myId = null;
                myEnd = now;
            }
        }
        if (restorePersp && now > myEnd) {
            restorePersp = false;
            if (savedPersp == 0) o.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        }
    }

    public static final class Pose {
        public float k, t;
        public final boolean[] has = new boolean[6], hasPitch = new boolean[6], hasYaw = new boolean[6], hasRoll = new boolean[6];
        public final float[] dx = new float[6], dy = new float[6], dz = new float[6], pitch = new float[6], yaw = new float[6], roll = new float[6];
    }

    /** Same timing and maths as apply(), but only fills in numbers. Returns null when this player is not doing an emote. */
    public static Pose poseOf(net.minecraft.world.entity.Entity ent) {
        if (!(ent instanceof net.minecraft.world.entity.player.Player)) return null;
        Object[] a = active.get(ent.getUUID());
        if (a == null) return null;
        Emote em = get((String) a[0]);
        if (em == null) return null;
        float t = (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
        float len = em.seconds();
        boolean loop = ent == Minecraft.real().player && myId != null;
        float k;
        if (loop) {
            k = Math.min(1f, t / 0.2f);
            if (len > 0.05f) t = t % len;
        } else {
            if (t > len) return null;
            k = Math.min(1f, Math.min(t / 0.2f, (len - t) / 0.25f));
        }
        if (k < 0f) k = 0f;
        float tick = em.tickAt(t);
        Pose p = new Pose();
        p.k = k;
        p.t = (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
        for (int i = 0; i < PARTS.length; i++) {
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

    // ------------------------------------------------------------------ the model (1.21.11)

    private static float[] rot(float x, float y, float z, float pitch, float yaw, float roll) {
        // turn a point around the hips: roll (Z), then yaw (Y), then pitch (X), like the 1.8.9 client
        float c, sn, nx, ny, nz;
        c = (float) Math.cos(roll); sn = (float) Math.sin(roll);
        nx = x * c - y * sn; ny = x * sn + y * c; x = nx; y = ny;
        c = (float) Math.cos(yaw); sn = (float) Math.sin(yaw);
        nx = x * c + z * sn; nz = -x * sn + z * c; x = nx; z = nz;
        c = (float) Math.cos(pitch); sn = (float) Math.sin(pitch);
        ny = y * c - z * sn; nz = y * sn + z * c; y = ny; z = nz;
        return new float[]{x, y, z};
    }

    /** Called after Minecraft poses your player: the emote moves head, body, arms and legs. Only your own player. */
    public static void apply(net.minecraft.client.model.player.PlayerModel m, net.minecraft.client.renderer.entity.state.AvatarRenderState st) {
        net.minecraft.client.player.LocalPlayer me = com.openclient.compat.Minecraft.real().player;
        if (me == null || st.id != me.getId()) return;
        Object[] a = active.get(me.getUUID());
        if (a == null) return;
        Emote em = get((String) a[0]);
        if (em == null) { active.remove(me.getUUID()); return; }
        float t = (System.currentTimeMillis() - ((Long) a[1]).longValue()) / 1000f;
        float len = em.seconds();
        boolean loop = myId != null;                     // your own emote repeats until you hit something
        float k;
        if (loop) {
            k = Math.min(1f, t / 0.2f);
            if (len > 0.05f) t = t % len;
        } else {
            if (t > len) { active.remove(me.getUUID()); return; }
            k = Math.min(1f, Math.min(t / 0.2f, (len - t) / 0.25f));
        }
        if (k < 0f) k = 0f;
        float tick = em.tickAt(t);
        net.minecraft.client.model.geom.ModelPart[] parts = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        float tp = 0f, ty = 0f, tr = 0f, tx = 0f, tyy = 0f, tz = 0f;
        boolean torso = false;
        for (int p = 0; p < PARTS.length; p++) {
            if (!em.has[p]) continue;
            Track[] trs = em.tr[p];
            net.minecraft.client.model.geom.ModelPart r = parts[p];
            float dx = trs[0] != null ? (sample(trs[0], tick, POS_DEF[p][0]) - POS_DEF[p][0]) * k : 0f;
            float dy = trs[1] != null ? (sample(trs[1], tick, POS_DEF[p][1]) - POS_DEF[p][1]) * k : 0f;
            float dz = trs[2] != null ? (sample(trs[2], tick, POS_DEF[p][2]) - POS_DEF[p][2]) * k : 0f;
            float bend = trs[6] != null ? sample(trs[6], tick, 0f) * 0.5f : 0f;
            boolean hp = trs[3] != null || trs[6] != null;
            float pitch = hp ? (trs[3] != null ? sample(trs[3], tick, 0f) : 0f) + bend : 0f;
            float yaw = trs[4] != null ? sample(trs[4], tick, 0f) : 0f;
            float roll = trs[5] != null ? sample(trs[5], tick, 0f) : 0f;
            if (p == TORSO) {
                torso = true;
                tx = dx; tyy = dy; tz = dz;
                tp = pitch * TORSO_PITCH_SIGN * k; ty = yaw * k; tr = roll * k;
                continue;
            }
            r.x += dx; r.y += dy; r.z += dz;
            if (hp) r.xRot += (pitch - r.xRot) * k;
            if (trs[4] != null) r.yRot += (yaw - r.yRot) * k;
            if (trs[5] != null) r.zRot += (roll - r.zRot) * k;
        }
        if (torso) {
            // the upper body (head, body, arms) turns together around the hips
            net.minecraft.client.model.geom.ModelPart[] upper = {m.head, m.body, m.rightArm, m.leftArm};
            for (net.minecraft.client.model.geom.ModelPart r : upper) {
                float[] np = rot(r.x, r.y - 12f, r.z, tp, ty, tr);
                r.x = np[0] + tx; r.y = np[1] + 12f + tyy; r.z = np[2] + tz;
                r.xRot += tp; r.yRot += ty; r.zRot += tr;
            }
        }
    }
}
