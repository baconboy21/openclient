package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Custom Sword: the Sakura Katana (the detailed one, made in Blender).
 *
 * Held with both hands. Clicking plays a smooth combo (diagonal, sideways, rising, overhead, stab) at its own steady
 * pace of about 3 cuts a second: clicking faster does not make it messy, extra clicks just keep the combo going
 * (each cut starts right when the last one ends, like a fighting game). Stop clicking and it glides back to holding
 * the sword. Blocking shows a guard pose (sideways across the screen) and clicking while blocking (block hitting)
 * gives a short tap from the guard. F inspects it: your left hand slides along the blade and a streak of light runs
 * along the metal with it.
 *
 * This is ONLY a picture. It never changes when or how you hit, your reach or anything sent to the server.
 */
public final class Katana {
    private Katana() {}

    // =================================================================== the katana files

    static final class Part {
        String name;
        float r, g, b, env;
        boolean blade, textured;
        ResourceLocation tex;
        float[] verts;
        int list = -1;
    }

    static final class Data {
        Part[] parts;
        float fovy = 45.6f, scale = 0.62f, armPx = 0.026f;
        final Map<String, float[]> poses = new HashMap<String, float[]>();
        String[][] moves;
        float[] gripR, gripL, tip, shoulderR, shoulderL;
        int inspectLen;
        float[] inspFrame;
        String[] inspPose;
        float[][] left;                                  // the inspect: your left hand (frame, x, y, z)
        float[][] streak;                                // the inspect: the light along the blade (frame, where 0..1, strength)
    }

    private static Data data;
    private static boolean failed = false;
    private static final ResourceLocation ENV = new ResourceLocation("openclient", "textures/knives/katana_env.png");
    private static final ResourceLocation STREAK = new ResourceLocation("openclient", "textures/knives/katana_streak.png");
    private static boolean texSet = false;

    static Data data() {
        if (data != null || failed) return data;
        try {
            data = read();
        } catch (Throwable t) {
            failed = true;
            System.out.println("[OpenClient] katana could not be read: " + t);
        }
        return data;
    }

    private static byte[] readAll(String path) throws Exception {
        InputStream in = Katana.class.getResourceAsStream(path);
        if (in == null) throw new IllegalStateException("missing " + path);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static float[] floats(JsonArray a) {
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
        return f;
    }

    private static Data read() throws Exception {
        Data d = new Data();
        // the shape: "KTN2", how many parts, then for each part: name, color, shine, flags, corners (x y z u v nx ny nz)
        ByteBuffer bb = ByteBuffer.wrap(readAll("/assets/openclient/knives/katana_hd.ktn")).order(ByteOrder.LITTLE_ENDIAN);
        byte[] magic = new byte[4];
        bb.get(magic);
        if (!"KTN2".equals(new String(magic, "US-ASCII"))) throw new IllegalStateException("not a katana file");
        d.parts = new Part[bb.getInt()];
        for (int i = 0; i < d.parts.length; i++) {
            Part p = new Part();
            byte[] nm = new byte[bb.getInt()];
            bb.get(nm);
            p.name = new String(nm, "UTF-8");
            p.r = bb.getFloat(); p.g = bb.getFloat(); p.b = bb.getFloat();
            p.env = bb.getFloat();
            int flags = bb.getInt();
            p.blade = (flags & 1) != 0;
            p.textured = (flags & 2) != 0;
            p.tex = new ResourceLocation("openclient", "textures/knives/katana_" + p.name + ".png");
            int corners = bb.getInt();
            p.verts = new float[corners * 8];
            for (int c = 0; c < p.verts.length; c++) p.verts[c] = bb.getFloat();
            d.parts[i] = p;
        }
        // the moves
        InputStream in = Katana.class.getResourceAsStream("/assets/openclient/knives/katana.json");
        if (in == null) throw new IllegalStateException("missing katana.json");
        JsonObject j;
        try {
            j = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonObject();
        } finally {
            in.close();
        }
        d.fovy = j.get("fovy").getAsFloat();
        d.scale = j.get("modelScale").getAsFloat();
        d.armPx = j.get("armPx").getAsFloat();
        for (Map.Entry<String, com.google.gson.JsonElement> e : j.getAsJsonObject("poses").entrySet())
            d.poses.put(e.getKey(), floats(e.getValue().getAsJsonArray()));
        JsonArray mv = j.getAsJsonArray("moves");
        d.moves = new String[mv.size()][3];
        for (int i = 0; i < mv.size(); i++) for (int c = 0; c < 3; c++) d.moves[i][c] = mv.get(i).getAsJsonArray().get(c).getAsString();
        d.gripR = floats(j.getAsJsonArray("gripR"));
        d.gripL = floats(j.getAsJsonArray("gripL"));
        d.tip = floats(j.getAsJsonArray("tip"));
        d.shoulderR = floats(j.getAsJsonArray("shoulderR"));
        d.shoulderL = floats(j.getAsJsonArray("shoulderL"));
        JsonObject ins = j.getAsJsonObject("inspect");
        d.inspectLen = ins.get("length").getAsInt();
        JsonArray r = ins.getAsJsonArray("root");
        d.inspFrame = new float[r.size()];
        d.inspPose = new String[r.size()];
        for (int i = 0; i < r.size(); i++) {
            d.inspFrame[i] = r.get(i).getAsJsonArray().get(0).getAsFloat();
            d.inspPose[i] = r.get(i).getAsJsonArray().get(1).getAsString();
        }
        JsonArray l = ins.getAsJsonArray("left");
        d.left = new float[l.size()][];
        for (int i = 0; i < l.size(); i++) d.left[i] = floats(l.get(i).getAsJsonArray());
        JsonArray s = ins.getAsJsonArray("streak");
        d.streak = new float[s.size()][];
        for (int i = 0; i < s.size(); i++) d.streak[i] = floats(s.get(i).getAsJsonArray());
        return d;
    }

    /** Sends a part to the graphics card once (a display list); after that it is drawn with one call. */
    private static void build(Part p) {
        p.list = GLAllocation.generateDisplayLists(1);
        GL11.glNewList(p.list, GL11.GL_COMPILE);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_NORMAL);
        float[] v = p.verts;
        for (int i = 0; i + 7 < v.length; i += 8) {
            w.pos(v[i], v[i + 1], v[i + 2]).tex(v[i + 3], v[i + 4]).normal(v[i + 5], v[i + 6], v[i + 7]).endVertex();
        }
        t.draw();
        GL11.glEndList();
        p.verts = null;
    }

    // =================================================================== pose maths ({x, y, z, qx, qy, qz, qw})

    private static float[] lerp(float[] a, float[] b, float k) {
        float[] o = new float[7];
        for (int c = 0; c < 3; c++) o[c] = a[c] + (b[c] - a[c]) * k;
        float dot = a[3] * b[3] + a[4] * b[4] + a[5] * b[5] + a[6] * b[6];
        float s = dot < 0 ? -1f : 1f;
        for (int c = 3; c < 7; c++) o[c] = a[c] + (b[c] * s - a[c]) * k;
        return norm(o);
    }

    private static float[] norm(float[] o) {
        float len = (float) Math.sqrt(o[3] * o[3] + o[4] * o[4] + o[5] * o[5] + o[6] * o[6]);
        if (len > 1e-6f) for (int c = 3; c < 7; c++) o[c] /= len;
        return o;
    }

    /** A smooth curve through four poses (Catmull-Rom): moves from p1 to p2 without stopping at the poses. */
    private static float[] curve(float[] p0, float[] p1, float[] p2, float[] p3, float t) {
        float[] a = align(p1, p0), c = align(p1, p2), e = align(c, p3);
        float t2 = t * t, t3 = t2 * t, o[] = new float[7];
        for (int i = 0; i < 7; i++) {
            float x0 = a[i], x1 = p1[i], x2 = c[i], x3 = e[i];
            o[i] = 0.5f * ((2 * x1) + (-x0 + x2) * t + (2 * x0 - 5 * x1 + 4 * x2 - x3) * t2 + (-x0 + 3 * x1 - 3 * x2 + x3) * t3);
        }
        return norm(o);
    }

    /** The same turn as b, flipped if needed so it is on the same side as a (stops curves from spinning the long way). */
    private static float[] align(float[] a, float[] b) {
        float dot = a[3] * b[3] + a[4] * b[4] + a[5] * b[5] + a[6] * b[6];
        if (dot >= 0) return b;
        return new float[]{b[0], b[1], b[2], -b[3], -b[4], -b[5], -b[6]};
    }

    /** A point given in the katana's own space, moved to where the katana is. */
    private static float[] point(float[] t, float[] p) {
        float x = t[3], y = t[4], z = t[5], w = t[6];
        float cx = y * p[2] - z * p[1] + w * p[0], cy = z * p[0] - x * p[2] + w * p[1], cz = x * p[1] - y * p[0] + w * p[2];
        return new float[]{
                p[0] + 2 * (y * cz - z * cy) + t[0],
                p[1] + 2 * (z * cx - x * cz) + t[1],
                p[2] + 2 * (x * cy - y * cx) + t[2]};
    }

    private static final FloatBuffer MAT = GLAllocation.createDirectFloatBuffer(16);

    private static void apply(float[] t) {
        float x = t[3], y = t[4], z = t[5], w = t[6];
        ((java.nio.Buffer) MAT).clear();              // (cast: the game runs on Java 8)
        MAT.put(1 - 2 * (y * y + z * z)).put(2 * (x * y + z * w)).put(2 * (x * z - y * w)).put(0f);
        MAT.put(2 * (x * y - z * w)).put(1 - 2 * (x * x + z * z)).put(2 * (y * z + x * w)).put(0f);
        MAT.put(2 * (x * z + y * w)).put(2 * (y * z - x * w)).put(1 - 2 * (x * x + y * y)).put(0f);
        MAT.put(t[0]).put(t[1]).put(t[2]).put(1f);
        ((java.nio.Buffer) MAT).flip();
        GL11.glMultMatrix(MAT);
    }

    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }
    private static float smooth(float k) { k = clamp(k, 0f, 1f); return k * k * (3f - 2f * k); }

    // =================================================================== what you are doing with it

    private static final int IDLE = 0, EQUIP = 1, INSPECT = 2, CUT = 3, HOLD = 4, RECOVER = 5, SETTLE = 6;
    private static int mode = IDLE;
    private static long start = 0L;
    private static float[] from;                          // where the katana was when this move started
    private static float dur = 0.33f, lead = 0.3f;        // this cut: seconds, and the part that gets into position
    private static int move = 0, combo = 0;
    private static boolean queued = false;                // clicked during a cut: ONE next cut plays after this one (never more, never faster)
    private static long lastEnd = 0L;
    private static final float CUT_S = 0.42f, FIRST_S = 0.52f, SETTLE_S = 0.08f, HOLD_S = 0.18f, RECOVER_S = 0.5f, EQUIP_S = 0.45f, CHAIN_S = 0.6f;

    // blocking: how far into the guard pose (0..1), and the block-hit tap
    private static float guard = 0f;
    private static long lastFrame = 0L, tapStart = 0L;
    private static boolean blocking = false;

    private static float speed() {
        Module m = Registry.customSword;
        return m == null ? 1f : Math.max(0.1f, m.getF("speed"));
    }

    private static int comboLen() {
        Module m = Registry.customSword;
        return m == null ? 5 : 3 + m.getI("combo");
    }

    /** True when the katana is picked and you hold a sword with no menu open. */
    static boolean active() {
        Minecraft mc = Minecraft.getMinecraft();
        return Knives.isKatana() && mc.currentScreen == null && Knives.firstPerson(mc.thePlayer);
    }

    static void equip() {
        if (mode == CUT) return;
        mode = EQUIP;
        start = System.currentTimeMillis();
    }

    static void inspect() {
        if (mode == CUT || blocking) return;
        mode = INSPECT;
        start = System.currentTimeMillis();
    }

    /** Every game tick while you hold the katana: F inspects it. */
    static void tick(Module m) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen == null && Keys.pressed("katana_inspect", m.getI("key"))) inspect();
    }

    /** Every left click (straight from the mouse, so no click is missed). */
    public static void onClick() {
        if (!active()) return;
        click();
    }

    /** A click: a block-hit tap while blocking, else the next cut (or remember it if a cut is still going). */
    static void click() {
        Data d = data();
        if (d == null) return;
        long now = System.currentTimeMillis();
        if (blocking) { tapStart = now; return; }
        if (mode == CUT || mode == SETTLE) { queued = true; return; }   // spam clicking: one cut at a time, never rushed
        startCut(d, now, false);
    }

    private static void startCut(Data d, long now, boolean chained) {
        boolean keepCombo = chained || (now - lastEnd) / 1000f < CHAIN_S && (mode == HOLD || mode == RECOVER || mode == SETTLE);
        combo = keepCombo ? (combo + 1) % comboLen() : 0;
        move = combo % d.moves.length;
        from = shown != null ? shown : d.poses.get("ready");
        boolean first = !keepCombo;
        dur = (first ? FIRST_S : CUT_S) / speed();
        lead = first ? 0.42f : 0.36f;
        queued = false;
        mode = CUT;
        start = now;
        lastSample = now;
    }

    /** Where the katana is during a cut, u = 0..1: a smooth curve through "get ready", "middle of the cut" and "end". */
    private static float[] cutPose(Data d, float u) {
        String[] mv = d.moves[move];
        float[] s = d.poses.get(mv[0]), m = d.poses.get(mv[1]), e = d.poses.get(mv[2]);
        u = u * 0.5f + smooth(u) * 0.5f;                  // a soft start and a soft finish
        float mid = lead + (1f - lead) * 0.42f;
        if (u < lead) return curve(from, from, s, m, u / lead);
        if (u < mid) return curve(from, s, m, e, (u - lead) / (mid - lead));
        return curve(s, m, e, e, (u - mid) / (1f - mid));
    }

    /** Where the katana is right now (without blocking). Also moves on to the next step when one has finished. */
    private static float[] basePose(Data d, long now) {
        float[] ready = d.poses.get("ready");
        float t = (now - start) / 1000f;
        switch (mode) {
            case EQUIP:
                if (t * speed() >= EQUIP_S) { mode = IDLE; return ready; }
                return lerp(d.poses.get("equip"), ready, smooth(t * speed() / EQUIP_S));
            case INSPECT: {
                float f = t * 30f * speed();
                if (f >= d.inspectLen) { mode = IDLE; return ready; }
                int i = 0;
                while (i + 1 < d.inspFrame.length - 1 && f >= d.inspFrame[i + 1]) i++;
                float k = (f - d.inspFrame[i]) / Math.max(1f, d.inspFrame[i + 1] - d.inspFrame[i]);
                return lerp(d.poses.get(d.inspPose[i]), d.poses.get(d.inspPose[i + 1]), smooth(k));
            }
            case CUT: {
                float u = t / dur;
                if (u < 1f) return cutPose(d, u);
                long end = start + (long) (dur * 1000f);
                lastEnd = end;
                mode = queued ? SETTLE : HOLD;             // clicked during the cut: a tiny settle, then the next cut
                start = end;
                return d.poses.get(d.moves[move][2]);
            }
            case SETTLE: {
                float[] end = d.poses.get(d.moves[move][2]);
                if (t < SETTLE_S) return end;
                startCut(d, start + (long) (SETTLE_S * 1000f), true);
                return cutPose(d, clamp((now - start) / 1000f / dur, 0f, 1f));
            }
            case HOLD:
                if (t < HOLD_S) return d.poses.get(d.moves[move][2]);
                mode = RECOVER;                            // nobody clicked again: glide back to holding it
                from = d.poses.get(d.moves[move][2]);
                start = now;
                return from;
            case RECOVER:
                if (t >= RECOVER_S) { mode = IDLE; return ready; }
                return lerp(from, ready, smooth(t / RECOVER_S));
            default:
                return ready;
        }
    }

    private static float[] shown;                         // what is on screen (follows the target a tiny bit softly)

    private static float[] pose(Data d, long now) {
        float[] p = rawPose(d, now);
        float dt = lastPose == 0L ? 1f : Math.min(0.1f, (now - lastPose) / 1000f);
        lastPose = now;
        if (shown == null || dt >= 1f) shown = p;
        else shown = lerp(shown, p, 1f - (float) Math.exp(-dt * 22f));
        return shown;
    }

    private static long lastPose = 0L;

    private static float[] rawPose(Data d, long now) {
        float[] p = basePose(d, now);
        if (guard <= 0.001f) return p;
        float[] g = d.poses.get("guard").clone();
        float tap = (now - tapStart) / 1000f;
        if (tap < 0.18f) {                                 // block hit: a short push forward from the guard
            float push = (float) Math.sin(Math.PI * tap / 0.18f) * 0.07f;
            g[1] += push * 0.3f;
            g[2] -= push;
        }
        return lerp(p, g, smooth(guard));
    }

    /** Your left hand: on the handle, or sliding along the blade during the inspect (smoothly, never jumping). */
    private static float[] leftHand(Data d, long now) {
        if (mode != INSPECT) return d.gripL;
        float f = (now - start) / 1000f * 30f * speed();
        float[][] L = d.left;
        if (f <= L[0][0]) return new float[]{L[0][1], L[0][2], L[0][3]};
        for (int i = 0; i + 1 < L.length; i++) {
            if (f < L[i + 1][0]) {
                float k = (f - L[i][0]) / (L[i + 1][0] - L[i][0]);
                float[] a = L[Math.max(0, i - 1)], b = L[i], c = L[i + 1], e = L[Math.min(L.length - 1, i + 2)];
                float[] o = new float[3];
                for (int n = 0; n < 3; n++) {
                    float x0 = a[n + 1], x1 = b[n + 1], x2 = c[n + 1], x3 = e[n + 1];
                    o[n] = 0.5f * ((2 * x1) + (-x0 + x2) * k + (2 * x0 - 5 * x1 + 4 * x2 - x3) * k * k + (-x0 + 3 * x1 - 3 * x2 + x3) * k * k * k);
                }
                return o;
            }
        }
        return d.gripL;
    }

    /** The light streak along the blade during the inspect: {where along the blade 0..1, how bright}. */
    private static float[] streak(Data d, long now) {
        if (mode != INSPECT) return null;
        float f = (now - start) / 1000f * 30f * speed();
        float[][] S = d.streak;
        if (f < S[0][0] || f >= S[S.length - 1][0]) return null;
        int i = 0;
        while (i + 2 < S.length && f >= S[i + 1][0]) i++;
        float k = clamp((f - S[i][0]) / Math.max(1f, S[i + 1][0] - S[i][0]), 0f, 1f);
        return new float[]{S[i][1] + (S[i + 1][1] - S[i][1]) * k, S[i][2] + (S[i + 1][2] - S[i][2]) * k};
    }

    // =================================================================== the swoosh trail

    private static final int TRAIL_MAX = 256;
    private static float[][] trail = new float[TRAIL_MAX][];
    private static long[] trailT = new long[TRAIL_MAX];
    private static int trailN = 0;
    private static long lastSample = 0L;

    private static void addTrail(float[] p, long time) {
        if (trailN == TRAIL_MAX) {
            System.arraycopy(trail, 1, trail, 0, TRAIL_MAX - 1);
            System.arraycopy(trailT, 1, trailT, 0, TRAIL_MAX - 1);
            trailN--;
        }
        trail[trailN] = p;
        trailT[trailN] = time;
        trailN++;
    }

    /** Remembers where the tip went since the last picture, in small steps, so the trail is smooth. */
    private static void sampleTrail(Data d, float[] root, long now) {
        float u = (now - start) / 1000f / dur;
        if (mode == CUT && guard < 0.5f && u >= lead) addTrail(point(root, d.tip), now);
        lastSample = now;
    }

    private static void drawTrail(long now) {
        float life = 260f;
        int first = 0;
        while (first < trailN && now - trailT[first] > life) first++;
        if (trailN - first < 2) return;
        int col = Knives.bladeColor();                     // the trail follows your color too
        float cr = 1f, cg = 0.42f, cb = 0.68f;
        if (col == 0xFFFFFF && KnifeSkins.pick("katana") > 0) col = KnifeSkins.trail(KnifeSkins.pick("katana"));
        if (col != 0xFFFFFF) { cr = ((col >> 16) & 255) / 255f; cg = ((col >> 8) & 255) / 255f; cb = (col & 255) / 255f; }
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        for (int side = -1; side <= 1; side += 2) {
            w.begin(GL11.GL_TRIANGLE_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int i = first; i < trailN; i++) {
                float[] p = trail[i];
                float[] a = trail[Math.max(first, i - 1)], b = trail[Math.min(trailN - 1, i + 1)];
                float tx = b[0] - a[0], ty = b[1] - a[1], tz = b[2] - a[2];
                float dist = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
                float vx = p[0] / dist, vy = p[1] / dist, vz = p[2] / dist;
                float bx = ty * vz - tz * vy, by = tz * vx - tx * vz, bz = tx * vy - ty * vx;
                float bl = (float) Math.sqrt(bx * bx + by * by + bz * bz);
                if (bl < 1e-6f) continue;
                float fresh = 1f - (now - trailT[i]) / life;
                float wd = 0.05f * dist * (0.3f + 0.7f * fresh) * side / bl;
                float al = clamp(fresh, 0f, 1f) * 0.75f;
                w.pos(p[0], p[1], p[2]).color(cr, cg, cb, al).endVertex();
                w.pos(p[0] + bx * wd, p[1] + by * wd, p[2] + bz * wd).color(cr, cg, cb, 0f).endVertex();
            }
            t.draw();
        }
    }

    // =================================================================== drawing

    private static void textures(Data d) {
        if (texSet) return;
        Minecraft mc = Minecraft.getMinecraft();
        java.util.List<ResourceLocation> all = new java.util.ArrayList<ResourceLocation>();
        all.add(ENV); all.add(STREAK);
        for (Part p : d.parts) if (p.textured) all.add(p.tex);
        for (ResourceLocation r : all) {
            mc.getTextureManager().bindTexture(r);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            if (r == STREAK) {                             // the streak must not repeat along the blade
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            }
        }
        texSet = true;
    }

    /** What color the shine on each part is (gold shines gold, the pink blade a little pink). */
    private static float[] shineTint(String part) {
        if ("gold".equals(part)) return new float[]{1f, 0.82f, 0.5f};
        if ("blade".equals(part)) return new float[]{1f, 0.84f, 0.9f};
        if ("enamel".equals(part)) return new float[]{1f, 0.85f, 0.92f};
        if ("silk".equals(part)) return new float[]{1f, 0.75f, 0.85f};
        return new float[]{0.85f, 0.85f, 0.92f};
    }

    /** The blade without its pink, for when you pick your own color. */
    private static final ResourceLocation BLADE_TINT = new ResourceLocation("openclient", "textures/knives/katana_blade_tint.png");
    private static boolean tintSet = false;

    /** The katana: its colors, then the metal shine on top (a reflection that moves as the sword turns). */
    private static void drawModel(Data d, float[] streak) {
        Minecraft mc = Minecraft.getMinecraft();
        textures(d);
        for (Part p : d.parts) if (p.list < 0) build(p);
        GlStateManager.pushMatrix();
        GlStateManager.scale(d.scale, d.scale, d.scale);
        GlStateManager.disableCull();
        int col = Knives.bladeColor();
        boolean own = col != 0xFFFFFF;                     // you picked a color: only the blade changes
        float cr = ((col >> 16) & 255) / 255f, cg = ((col >> 8) & 255) / 255f, cb = (col & 255) / 255f;
        int skin = KnifeSkins.pick("katana");
        // 1) the colors: every part has its picture from Blender (with the soft shadows baked in)
        for (Part p : d.parts) {
            if (p.textured) {
                GlStateManager.enableTexture2D();
                boolean tint = own && "blade".equals(p.name);
                if (skin > 0 && !tint && KnifeSkins.katanaPart(skin, p.name)) { GL11.glCallList(p.list); continue; }
                mc.getTextureManager().bindTexture(tint ? BLADE_TINT : p.tex);
                if (tint && !tintSet) {
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                    tintSet = true;
                }
                if (tint) GlStateManager.color(cr, cg, cb, 1f);
                else GlStateManager.color(1f, 1f, 1f, 1f);
            } else {
                GlStateManager.disableTexture2D();
                GlStateManager.color(p.r, p.g, p.b, 1f);
            }
            GL11.glCallList(p.list);
        }
        GlStateManager.enableTexture2D();
        // 2) the shine: the same shapes again with a studio reflection added on top
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        mc.getTextureManager().bindTexture(ENV);
        GL11.glTexGeni(GL11.GL_S, GL11.GL_TEXTURE_GEN_MODE, GL11.GL_SPHERE_MAP);
        GL11.glTexGeni(GL11.GL_T, GL11.GL_TEXTURE_GEN_MODE, GL11.GL_SPHERE_MAP);
        GL11.glEnable(GL11.GL_TEXTURE_GEN_S);
        GL11.glEnable(GL11.GL_TEXTURE_GEN_T);
        for (Part p : d.parts) {
            if (p.env <= 0f) continue;
            float[] tint = own && "blade".equals(p.name) ? new float[]{0.35f + 0.65f * cr, 0.35f + 0.65f * cg, 0.35f + 0.65f * cb} : KnifeSkins.katanaShine(skin, p.name) != null ? KnifeSkins.katanaShine(skin, p.name) : shineTint(p.name);
            GlStateManager.color(p.env * tint[0], p.env * tint[1], p.env * tint[2], 1f);
            GL11.glCallList(p.list);
        }
        GL11.glDisable(GL11.GL_TEXTURE_GEN_S);
        GL11.glDisable(GL11.GL_TEXTURE_GEN_T);
        if (skin > 0 && !own) for (Part p : d.parts) if ("blade".equals(p.name)) KnifeSkins.glow("katana", skin, p.list);
        // 3) the inspect: a streak of light running along the blade's metal
        if (streak != null && streak[1] > 0.01f) {
            mc.getTextureManager().bindTexture(STREAK);
            GlStateManager.matrixMode(GL11.GL_TEXTURE);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.translate(0f, 0.5f - streak[0], 0f);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            float s = Math.min(1f, streak[1]);
            GlStateManager.color(s, s * 0.92f, s * 0.96f, 1f);
            for (Part p : d.parts) if (p.blade) {
                GL11.glCallList(p.list);
                if (streak[1] > 1f) GL11.glCallList(p.list);   // the flash at the tip: twice as bright
            }
            GlStateManager.matrixMode(GL11.GL_TEXTURE);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        }
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.enableCull();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    /** One normal-sized Minecraft arm from your skin, its hand on the handle, coming in from the bottom of the screen. */
    private static void drawArm(Data d, AbstractClientPlayer p, boolean right, float[] hand, float[] shoulder) {
        if (p == null || p.isInvisible()) return;
        Render<?> r = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(p);
        if (!(r instanceof RenderPlayer)) return;
        ModelPlayer m = ((RenderPlayer) r).getMainModel();
        ModelRenderer arm = right ? m.bipedRightArm : m.bipedLeftArm, wear = right ? m.bipedRightArmwear : m.bipedLeftArmwear;
        float[][] keep = new float[2][6];
        ModelRenderer[] both = {arm, wear};
        for (int i = 0; i < 2; i++) {
            ModelRenderer a = both[i];
            keep[i] = new float[]{a.rotationPointX, a.rotationPointY, a.rotationPointZ, a.rotateAngleX, a.rotateAngleY, a.rotateAngleZ};
            a.rotationPointX = 0; a.rotationPointY = 0; a.rotationPointZ = 0;
            a.rotateAngleX = 0; a.rotateAngleY = 0; a.rotateAngleZ = 0;
        }
        // the arm's "up" (-y) points from the hand toward the shoulder
        float dx = hand[0] - shoulder[0], dy = hand[1] - shoulder[1], dz = hand[2] - shoulder[2];
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float yx = dx / len, yy = dy / len, yz = dz / len;
        float xx = yy, xy = -yx;
        float xl = (float) Math.sqrt(xx * xx + xy * xy);
        if (xl < 1e-4f) { xx = 1f; xy = 0f; xl = 1f; }
        xx /= xl; xy /= xl;
        float xz = 0f;
        float zx = xy * yz - xz * yy, zy = xz * yx - xx * yz, zz = xx * yy - xy * yx;
        ((java.nio.Buffer) MAT).clear();
        MAT.put(xx).put(xy).put(xz).put(0f).put(yx).put(yy).put(yz).put(0f).put(zx).put(zy).put(zz).put(0f)
                .put(hand[0]).put(hand[1]).put(hand[2]).put(1f);
        ((java.nio.Buffer) MAT).flip();
        Minecraft.getMinecraft().getTextureManager().bindTexture(p.getLocationSkin());
        boolean slim = "slim".equals(p.getSkinType());
        GlStateManager.pushMatrix();
        GL11.glMultMatrix(MAT);
        float s = d.armPx / 0.0625f;
        // normal Minecraft arm; only if the shoulder is far, it gets a little longer (at most a third) to reach off screen
        float longer = clamp(len / (12f * d.armPx), 1f, 1.33f);
        GlStateManager.scale(s, s * longer, s);
        float side = right ? (slim ? 0.5f : 1f) : -(slim ? 0.5f : 1f);
        GlStateManager.translate(side * 0.0625f, -10f * 0.0625f, 0f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        arm.render(0.0625f);
        wear.render(0.0625f);
        GlStateManager.popMatrix();
        for (int i = 0; i < 2; i++) {
            ModelRenderer a = both[i];
            a.rotationPointX = keep[i][0]; a.rotationPointY = keep[i][1]; a.rotationPointZ = keep[i][2];
            a.rotateAngleX = keep[i][3]; a.rotateAngleY = keep[i][4]; a.rotateAngleZ = keep[i][5];
        }
    }

    private static final FloatBuffer PROJ = GLAllocation.createDirectFloatBuffer(16);

    /** First person: arms, katana and trail. Called by Knives.drawFirstPerson (hand camera already set up). */
    static void drawFirstPerson(AbstractClientPlayer p) {
        Data d = data();
        if (d == null) return;
        blocking = p instanceof EntityPlayerSP && ((EntityPlayerSP) p).isBlocking();
        drawScene(d, p);
    }

    /** The whole scene in front of the camera. Also used by the preview screen. */
    static void drawScene(Data d, AbstractClientPlayer p) {
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0L ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        guard = clamp(guard + (blocking ? dt : -dt) / 0.16f, 0f, 1f);    // into / out of the guard in about 0.16 s
        if (blocking && mode == INSPECT) mode = IDLE;
        float[] root = pose(d, now);
        Module m = Registry.customSword;
        float size = m == null ? 1f : m.getF("size");

        // Framed for a 45.6 degree view: zoom the hand picture to match the game's FOV so it always looks the same.
        ((java.nio.Buffer) PROJ).clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJ);
        float cur = Math.abs(PROJ.get(5));
        float want = (float) (1.0 / Math.tan(Math.toRadians(d.fovy / 2f))) * size;
        float k = cur > 1e-4f ? want / cur : 1f;
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.scale(k, k, 1f);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        try {
            RenderHelper.enableStandardItemLighting();
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableDepth();
            if (p != null && (m == null || m.getB("arm"))) {
                drawArm(d, p, true, point(root, d.gripR), d.shoulderR);
                drawArm(d, p, false, point(root, guard > 0.5f ? d.gripL : leftHand(d, now)), d.shoulderL);
            }
            GlStateManager.pushMatrix();
            apply(root);
            drawModel(d, streak(d, now));
            GlStateManager.popMatrix();
            GlStateManager.disableRescaleNormal();
            RenderHelper.disableStandardItemLighting();

            sampleTrail(d, root, now);
            if (m == null || m.getB("trail")) {
                GlStateManager.disableLighting();
                GlStateManager.disableTexture2D();
                GlStateManager.disableCull();
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                GlStateManager.depthMask(false);
                GlStateManager.shadeModel(GL11.GL_SMOOTH);
                drawTrail(now);
                GlStateManager.shadeModel(GL11.GL_FLAT);
                GlStateManager.depthMask(true);
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GlStateManager.disableBlend();
                GlStateManager.enableCull();
                GlStateManager.enableTexture2D();
                GlStateManager.color(1f, 1f, 1f, 1f);
            }
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        }
    }

    /** The katana in your hand in F5, pointing forward like a sword (no animation). */
    static void drawThirdPerson() {
        Data d = data();
        if (d == null) return;
        Module m = Registry.customSword;
        float size = m == null ? 1f : m.getF("size");
        float s = 0.75f * size / d.scale;                // the shape is stored at hand-picture size
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-90f, 1f, 0f, 0f);         // the blade points forward
        GlStateManager.scale(s, s, s);
        GlStateManager.translate(-d.gripR[0], -d.gripR[1], -d.gripR[2]);   // your hand on the handle
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        drawModel(d, null);
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
    }
}
