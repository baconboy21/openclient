package com.openclient;

import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Kill Effects: a little show where the player you killed was (made in Blender).
 *
 * killfx.kfx holds the shapes and, for 30 moments a second, where every piece of every effect is. The player in the
 * effect wears the real skin of the player you killed. Kills come from the kill messages in chat (GameEvents), the place
 * is where your game last saw that player.
 *
 * This is ONLY a picture on your screen. Nothing is sent to the server and nobody else sees it.
 */
public class KillFx {
    static final String[] NAMES = {"Sakura", "Lightning", "Reaper", "Fire Tornado", "Black Hole", "Heaven", "Meteor", "Dust Snap", "Sword Rain",
            "Soul Rip", "Kraken", "Domain", "One Slash", "Supernova", "Orbital Laser", "Midas", "UFO", "Random",
            "Ghost Train", "Shadow Clones", "Giant Hand", "Arcade K.O.", "Time Stop", "Dragon Bite"};
    static final String[] WHICH = {"All kills", "Final kills only"};
    private static final int SKIN = 0, LIT = 1, GLOW = 2, SOFT = 3, SCYTHE = 4, HOLO = 5;
    private static final ResourceLocation TEX = new ResourceLocation("openclient", "textures/killfx/fx.png");
    private static final ResourceLocation TEX2 = new ResourceLocation("openclient", "textures/killfx/fx2.png");
    private static final ResourceLocation TEX3 = new ResourceLocation("openclient", "textures/killfx/fx3.png");      // for the files that end with 3
    private static final ResourceLocation SCY = new ResourceLocation("openclient", "textures/knives/scythe.png");
    private static final ResourceLocation SCY_GLOW = new ResourceLocation("openclient", "textures/knives/scythe_glow.png");

    /** One shape made of 4-corner faces: 3 numbers for the way it faces, then x y z u v for each corner. */
    static final class Mesh { float[] q; }

    /** One piece of an effect: a shape and its path (12 columns: place, turn, size, see-through, tint strength). */
    static final class Piece {
        Mesh mesh;
        int layer;
        float r, g, b;                                   // its color
        boolean bill, fin, main, solid, key;                  // always faces you / only on final kills / takes your color / hides what is behind it / one of the two biggest glows
        float[] lo = new float[12], span = new float[12];
        short[][] v = new short[12][];
        float at(int c, int i, float k) {
            short[] a = v[c];
            if (a == null) return lo[c];
            float x = a[i] & 0xFFFF, y = a[Math.min(i + 1, a.length - 1)] & 0xFFFF;
            return lo[c] + span[c] * (x + (y - x) * k) / 65535f;
        }
    }

    static final class Effect { String name; float fps; int n; Piece[] pieces; ResourceLocation tex = TEX; }

    /** An effect that is playing right now. */
    static final class Show {
        Effect e;
        double x, y, z;
        float yaw, light = 1f, size = 1f, speed = 1f, strength = 1f;
        int col = 0xFFFFFF;
        boolean extra;                                   // a hit, bed or win effect (its own settings), not a kill effect
        long start;
        boolean fin, slim;
        boolean always;                                  // a preview: the effect shows you until the end
        boolean me;                                      // a spawn effect: it is you, and it turns with you
        int real = Integer.MAX_VALUE;                    // spawn effects: at this picture you have arrived
        long fadeAt = 0L;                                // spawn effects: the lights fade away since then
        ResourceLocation skin;
    }

    static Effect[] effects;
    private static boolean loading = false;
    private static final List<Show> shows = new ArrayList<Show>();
    private static final Random RND = new Random();
    private static int lastRandom = -1;

    // =================================================================== reading killfx.kfx

    /** Reads the file on its own thread, so the game does not stutter. */
    private static void load() {
        if (effects != null || loading) return;
        loading = true;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try { effects = read(); }
                catch (Throwable e) { System.out.println("[OpenClient] kill effects could not be read: " + e); }
            }
        }, "OpenClient kill effects");
        t.setDaemon(true);
        t.start();
    }

    private static String text(ByteBuffer b) throws Exception {
        byte[] s = new byte[b.get() & 255];
        b.get(s);
        return new String(s, "UTF-8");
    }

    static Effect[] read() throws Exception {
        Effect[] a = read("killfx.kfx"), b = read("kill3.kfx");              // Dust Snap is the 8th one (where Glitch used to be), the rest comes at the end
        return join(java.util.Arrays.copyOfRange(a, 0, 7), java.util.Arrays.copyOfRange(b, 0, 1), java.util.Arrays.copyOfRange(a, 7, a.length), java.util.Arrays.copyOfRange(b, 1, b.length));
    }

    private static Effect[] join(Effect[]... parts) {
        int n = 0;
        for (Effect[] p : parts) n += p.length;
        Effect[] all = new Effect[n];
        n = 0;
        for (Effect[] p : parts) { System.arraycopy(p, 0, all, n, p.length); n += p.length; }
        return all;
    }

    // The names have the first effects, then "Random", then the ones that came later (so a saved number still means the same effect).

    private static int randomAt(String[] names) { return java.util.Arrays.asList(names).indexOf("Random"); }

    /** Which effect belongs to a choice in the menu, -1 = Random. */
    static int slot(String[] names, int choice) {
        int r = randomAt(names);
        choice = Math.max(0, Math.min(names.length - 1, choice));
        return choice == r ? -1 : choice < r ? choice : choice - 1;
    }

    /** The name of an effect. */
    static String name(String[] names, int slot) { return names[slot < randomAt(names) ? slot : slot + 1]; }

    /** The effect to play now. Random: never the same one twice in a row. */
    static int pick(Module m, String[] names, int last) {
        int k = slot(names, m.getI("effect")), n = names.length - 1;
        if (k >= 0) return k;
        do { k = RND.nextInt(n); } while (k == last);
        return k;
    }

    static Effect[] read(String file) throws Exception {
        InputStream in = KillFx.class.getResourceAsStream("/assets/openclient/killfx/" + file);
        if (in == null) throw new IllegalStateException("missing " + file);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally { in.close(); }
        ByteBuffer b = ByteBuffer.wrap(out.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt() != 0x3158464B) throw new IllegalStateException("not a kill effects file");   // "KFX1"
        Mesh[] meshes = new Mesh[b.getShort()];
        for (int i = 0; i < meshes.length; i++) {
            Mesh m = meshes[i] = new Mesh();
            m.q = new float[(b.getShort() & 0xFFFF) * 23];
            for (int k = 0; k < m.q.length; k++) m.q[k] = b.getFloat();
        }
        Effect[] all = new Effect[b.get()];
        for (int i = 0; i < all.length; i++) {
            Effect e = all[i] = new Effect();
            e.name = text(b);
            if (file.equals("more.kfx")) e.tex = TEX2;
            if (file.endsWith("3.kfx")) e.tex = TEX3;
            e.fps = b.getFloat();
            e.n = b.getShort();
            e.pieces = new Piece[b.getShort()];
            for (int k = 0; k < e.pieces.length; k++) {
                Piece p = e.pieces[k] = new Piece();
                int mesh = b.getShort();
                p.mesh = mesh < 0 ? null : meshes[mesh];
                p.layer = b.get();
                p.r = b.getFloat(); p.g = b.getFloat(); p.b = b.getFloat();
                int f = b.get();
                p.bill = (f & 1) != 0; p.fin = (f & 2) != 0; p.main = (f & 4) != 0;
                for (int c = 0; c < 12; c++) {
                    p.lo[c] = b.getFloat();
                    p.span[c] = b.getFloat() - p.lo[c];
                    if (p.span[c] <= 1e-6f) continue;
                    p.v[c] = new short[e.n];
                    for (int j = 0; j < e.n; j++) p.v[c][j] = b.getShort();
                }
                p.solid = p.layer == SOFT && !p.bill && p.lo[10] + p.span[10] >= 0.9f;
            }
            for (int two = 0; two < 2; two++) {                          // the two biggest glows are the heart of the effect: they always stay
                Piece best = null;
                float area = 0f;
                for (Piece p : e.pieces) {
                    float a = (p.lo[7] + p.span[7]) * (p.lo[8] + p.span[8]);
                    if (p.bill && !p.key && a > area) { best = p; area = a; }
                }
                if (best != null) best.key = true;
            }
        }
        return all;
    }

    // =================================================================== where was that player?

    /** Where your game saw a player during the last 3 seconds. */
    private static final class Track {
        final ArrayDeque<double[]> seen = new ArrayDeque<double[]>();
        ResourceLocation skin;
        boolean slim;
        long last;
    }

    private static final Map<String, Track> tracks = new HashMap<String, Track>();
    private static Object world = null;
    private static boolean wasOn = false;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        Module m = Registry.killFx;
        Minecraft mc = Minecraft.getMinecraft();
        boolean on = m != null && m.isOn();
        if (mc.theWorld != world || (wasOn && !on)) { world = mc.theWorld; tracks.clear(); shows.clear(); }
        wasOn = on;
        if (!on || mc.theWorld == null || mc.thePlayer == null) return;
        load();
        long now = System.currentTimeMillis();
        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == mc.thePlayer || !(p instanceof AbstractClientPlayer) || p.isDead) continue;
            String name = p.getName().toLowerCase();
            Track t = tracks.get(name);
            if (t == null) tracks.put(name, t = new Track());
            t.seen.addLast(new double[]{p.posX, p.posY, p.posZ});
            if (t.seen.size() > 60) t.seen.removeFirst();
            t.last = now;
            t.skin = ((AbstractClientPlayer) p).getLocationSkin();
            t.slim = "slim".equals(((AbstractClientPlayer) p).getSkinType());
        }
        for (Iterator<Track> it = tracks.values().iterator(); it.hasNext(); ) if (now - it.next().last > 15000L) it.remove();
    }

    /**
     * The best place for the effect: the newest one, but from before the server moved the dead player away (a big jump),
     * and not deep in the void (then the last place near your own height, so you can see it).
     */
    static double[] place(double[][] seen, double myY) {
        if (seen.length == 0) return null;
        int i = seen.length - 1;
        for (int k = seen.length - 1; k > 0 && k > seen.length - 21; k--) {      // a jump during the last second
            double dx = seen[k][0] - seen[k - 1][0], dy = seen[k][1] - seen[k - 1][1], dz = seen[k][2] - seen[k - 1][2];
            if (dx * dx + dz * dz > 25.0 || Math.abs(dy) > 6.0) { i = k - 1; break; }
        }
        for (int k = i; k >= 0; k--) if (seen[k][1] >= myY - 4.0) return seen[k];
        return new double[]{seen[i][0], myY - 1.0, seen[i][2]};
    }

    /** You killed someone (called by GameEvents for every kill message with your name as the killer). */
    static void onKill(String victim, boolean fin) {
        try {
            Module m = Registry.killFx;
            Minecraft mc = Minecraft.getMinecraft();
            if (m == null || !m.isOn() || mc.thePlayer == null) return;
            if (!fin && m.getI("which") == 1) return;
            Track t = tracks.get(victim.toLowerCase());
            if (t == null) return;
            double[] p = place(t.seen.toArray(new double[0][]), mc.thePlayer.posY);
            if (p == null || mc.thePlayer.getDistanceSq(p[0], p[1], p[2]) > 96.0 * 96.0) return;
            play(m, p[0], p[1], p[2], t.skin, t.slim, fin && m.getB("bigfinal"));
        } catch (Throwable e) {
            Knives.logOnce("kill effect", e);
        }
    }

    /** The Test buttons: closes the menu and plays the effect in front of you, with your own skin. */
    static void test(boolean fin) {
        Module m = Registry.killFx;
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || mc.thePlayer == null || mc.theWorld == null) return;
        if (effects == null) {
            try { effects = read(); } catch (Throwable e) { Knives.logOnce("kill effect test", e); return; }
        }
        mc.displayGuiScreen(null);
        double yaw = Math.toRadians(mc.thePlayer.rotationYaw), x = mc.thePlayer.posX - Math.sin(yaw) * 4.5, z = mc.thePlayer.posZ + Math.cos(yaw) * 4.5;
        int y = MathHelper.floor_double(mc.thePlayer.posY + 0.01);
        for (int k = 0; k < 4 && full(mc, x, y, z); k++) y++;            // up a hill
        for (int k = 0; k < 4 && !full(mc, x, y - 1, z); k++) y--;       // or down
        if (!full(mc, x, y - 1, z)) y = MathHelper.floor_double(mc.thePlayer.posY + 0.01);
        play(m, x, y, z, mc.thePlayer.getLocationSkin(), "slim".equals(mc.thePlayer.getSkinType()), fin);
    }

    private static boolean full(Minecraft mc, double x, int y, double z) {
        Material mat = mc.theWorld.getBlockState(new BlockPos(MathHelper.floor_double(x), y, MathHelper.floor_double(z))).getBlock().getMaterial();
        return mat.blocksMovement();
    }

    private static void play(Module m, double x, double y, double z, ResourceLocation skin, boolean slim, boolean fin) {
        Effect[] all = effects;
        if (all == null || skin == null) return;
        int pick = lastRandom = pick(m, NAMES, lastRandom);
        Minecraft mc = Minecraft.getMinecraft();
        Show s = new Show();
        s.e = all[pick];
        s.x = x; s.y = y; s.z = z;
        s.yaw = (float) Math.atan2(mc.thePlayer.posX - x, mc.thePlayer.posZ - z);     // faces you
        s.light = Math.max(0.4f, mc.theWorld.getLightBrightness(new BlockPos(x, y + 1.0, z)));
        s.start = System.currentTimeMillis();
        s.skin = skin; s.slim = slim; s.fin = fin;
        while (shows.size() >= 10) shows.remove(0);
        shows.add(s);
    }

    // =================================================================== hit and win effects (more.kfx)

    /** Where each kind starts: 12 hits, 8 wins (the older ones from more.kfx, then the newer ones from more3.kfx). */
    static final int HITS = 0, WINS = 12;
    private static Effect[] more;
    private static boolean moreLoading = false;

    /** Reads more.kfx on its own thread the first time one of these mods is on. */
    static void loadMore() {
        if (more != null || moreLoading) return;
        moreLoading = true;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    Effect[] a = read("more.kfx"), b = read("more3.kfx");
                    more = join(java.util.Arrays.copyOfRange(a, 0, 8), java.util.Arrays.copyOfRange(b, 0, 4), java.util.Arrays.copyOfRange(a, 8, 14), java.util.Arrays.copyOfRange(b, 4, 6));
                }
                catch (Throwable e) { System.out.println("[OpenClient] effects could not be read: " + e); }
            }
        }, "OpenClient effects");
        t.setDaemon(true);
        t.start();
    }

    /** Plays one of them. m: whose size, speed, strength and color to use. */
    static void playMore(Module m, int index, double x, double y, double z, float yaw) {
        Minecraft mc = Minecraft.getMinecraft();
        if (more == null) { loadMore(); return; }
        if (index < 0 || index >= more.length || mc.theWorld == null) return;
        Show s = new Show();
        s.e = more[index]; s.extra = true;
        s.x = x; s.y = y; s.z = z; s.yaw = yaw;
        s.size = m.getF("size"); s.speed = Math.max(0.1f, m.getF("speed")); s.strength = m.getF("strength") / 100f; s.col = m.color("color") & 0xFFFFFF;
        s.light = Math.max(0.55f, mc.theWorld.getLightBrightness(new BlockPos(x, y + 1.0, z)));
        s.start = System.currentTimeMillis();
        s.skin = mc.thePlayer == null ? TEX2 : mc.thePlayer.getLocationSkin();
        while (shows.size() >= 10) shows.remove(0);
        shows.add(s);
    }

    // =================================================================== spawn effects (spawn.kfx, see SpawnFx)

    private static volatile Effect[] spawn;
    private static boolean spawnLoading = false;

    /** Reads spawn.kfx on its own thread the first time Spawn Effects is on. */
    static void loadSpawn() {
        if (spawn != null || spawnLoading) return;
        spawnLoading = true;
        Thread t = new Thread(new Runnable() { public void run() { readSpawn(); } }, "OpenClient spawn effects");
        t.setDaemon(true);
        t.start();
    }

    static void readSpawn() {
        if (spawn != null) return;
        try { spawn = join(read("spawn.kfx"), read("spawn3.kfx")); }
        catch (Throwable e) { System.out.println("[OpenClient] spawn effects could not be read: " + e); }
    }

    private static boolean warmed = false;

    /** In the menus: loads the big picture for the effects, so the first effect does not stutter. */
    static void warm() {
        if (warmed || spawn == null) return;
        warmed = true;
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEX);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEX3);
    }

    private static int lastSpawn = -1;

    /** Plays the chosen spawn effect where you stand. null = it could not play. */
    static Show playSpawn(Module m, net.minecraft.client.entity.EntityPlayerSP p) {
        Effect[] all = spawn;
        if (all == null) return null;
        int pick = lastSpawn = pick(m, SpawnFx.NAMES, lastSpawn);
        Show s = new Show();
        s.e = all[pick]; s.extra = true; s.me = true; s.real = SpawnFx.REAL[pick];
        s.x = p.posX; s.y = p.posY; s.z = p.posZ; s.yaw = (float) Math.toRadians(-p.rotationYaw);
        s.speed = Math.max(0.1f, m.getF("speed")); s.strength = m.getF("strength") / 100f; s.col = m.color("color") & 0xFFFFFF;
        s.light = Math.max(0.55f, Minecraft.getMinecraft().theWorld.getLightBrightness(new BlockPos(s.x, s.y + 1.0, s.z)));
        s.start = System.currentTimeMillis();
        dress(s, p);
        while (shows.size() >= 10) shows.remove(0);
        shows.add(s);
        return s;
    }

    /**
     * Your own skin for a spawn effect. Right after joining, the game has not loaded your skin for this world yet (you would be
     * Steve or Alex), so until then it is the one the title screen already loaded.
     */
    static void dress(Show s, net.minecraft.client.entity.EntityPlayerSP p) {
        net.minecraft.client.network.NetHandlerPlayClient net = Minecraft.getMinecraft().getNetHandler();
        net.minecraft.client.network.NetworkPlayerInfo info = net == null ? null : net.getPlayerInfo(p.getUniqueID());
        ResourceLocation now = p.getLocationSkin();                      // asking also makes the game load it
        boolean mine = Skins.current() != null || OpenMainMenu.skinCame && (info == null || !info.hasLocationSkin());
        s.skin = mine || now == null ? OpenMainMenu.mySkin() : now;
        s.slim = mine || now == null ? OpenMainMenu.mySlim() : "slim".equals(p.getSkinType());
    }

    /** How long a spawn effect takes in seconds at your speed, 0 = not loaded yet. */
    static float spawnSeconds(int pick, float speed) {
        Effect[] all = spawn;
        return all == null || pick < 0 || pick >= all.length ? 0f : all[pick].n / all[pick].fps / Math.max(0.1f, speed);
    }

    /** One moment of a spawn effect in the drawing space that is set up right now (y up, 1 = one block, you look toward z). cam: right and up of the viewer. */
    static void previewSpawn(Module m, int pick, float seconds, ResourceLocation skin, float[] cam) {
        Effect[] all = spawn;
        if (all == null || skin == null) return;
        Show s = new Show();
        s.e = all[pick]; s.me = s.always = true; s.skin = skin; s.slim = OpenMainMenu.mySlim(); s.strength = m.getF("strength") / 100f;
        float f = Math.max(0f, Math.min(s.e.n - 1.01f, seconds * Math.max(0.1f, m.getF("speed")) * s.e.fps));
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        try { draw(Minecraft.getMinecraft(), s, f / s.e.fps, 1f, cam, m.color("color") & 0xFFFFFF); }
        finally {
            strength = 1f;
            GlStateManager.depthMask(true);
            GlStateManager.disableDepth();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.enableCull();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    /** The effect at this place in its file, for the previews. null = still loading. kind: 0 kill, 1 hit, 3 win. */
    static Effect forPreview(int kind, int pick) {
        load();                                                          // the person in the previews comes from this file too
        if (kind != 0) loadMore();
        Effect[] all = kind == 0 ? effects : more;
        int i = pick + (kind == 1 ? HITS : kind == 3 ? WINS : 0);
        return all == null || effects == null || i < 0 || i >= all.length ? null : all[i];
    }

    private static final Map<Effect, float[]> REACH = new HashMap<Effect, float[]>();

    /** How far an effect reaches: to the side and up, in blocks (a few stray sparks do not count). */
    static float[] reach(Effect e) {
        float[] r = REACH.get(e);
        if (r != null) return r;
        float[] xs = new float[40000], ys = new float[40000];
        int n = 0;
        float was = strength;
        strength = 1f;
        float[] cam = {1f, 0f, 0f, 0f, 1f, 0f};
        for (int k = 1; k < 10; k++) {
            float f = (e.n - 2) * k / 10f;
            for (Piece p : e.pieces) {
                if (p.mesh == null || p.layer == SCYTHE || p.fin || p.at(10, (int) f, 0f) < 0.2f) continue;
                count = 0;
                collect(p, f, 0f, 1f, cam, 0xFFFFFF, 1f, false);
                int step = 9 * Math.max(1, count / 9 / 12);
                for (int i = 0; i < count && n < xs.length; i += step) { xs[n] = Math.abs(buf[i]); ys[n++] = buf[i + 1]; }
            }
        }
        count = 0;
        strength = was;
        if (n == 0) return new float[]{1f, 2f};
        java.util.Arrays.sort(xs, 0, n);
        java.util.Arrays.sort(ys, 0, n);
        r = new float[]{Math.max(0.8f, xs[(int) (n * 0.96f)]), Math.max(1f, ys[(int) (n * 0.96f)])};
        REACH.put(e, r);
        return r;
    }

    /**
     * One moment of an effect in the drawing space that is set up right now (y up, 1 = one block, you look toward z).
     * first: what stands there before the effect. seconds below 0 = only that. cam: right and up of the viewer.
     */
    static void preview(Module m, Effect e, float seconds, boolean fin, float yaw, float size, ResourceLocation skin, float[] cam, float[] at, Runnable first) {
        Show s = new Show();
        s.e = e; s.fin = fin; s.yaw = yaw; s.skin = skin; s.slim = OpenMainMenu.mySlim();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        try {
            if (first != null) first.run();
            if (seconds >= 0f) {
                strength = m.opt("strength") == null ? 1f : m.getF("strength") / 100f;
                GlStateManager.translate(at[0], at[1], at[2]);
                draw(Minecraft.getMinecraft(), s, Math.min(seconds * e.fps, e.n - 1.01f) / e.fps, size, cam, m.color("color") & 0xFFFFFF);
            }
        } finally {
            strength = 1f;
            GlStateManager.depthMask(true);
            GlStateManager.disableDepth();
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.enableCull();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    /** A person who just stands there, with this skin (the first picture of a kill effect). */
    static void person(float yaw, ResourceLocation skin, float[] cam) {
        Effect e = effects[0];
        boolean slim = OpenMainMenu.mySlim();
        count = 0;
        strength = 1f;
        for (Piece p : e.pieces) {
            if (p.layer != SKIN || p.fin) continue;
            collect(p, 0f, yaw, 1f, cam, 0xFFFFFF, 1f, slim);
            outer = true;
            try { collect(p, 0f, yaw, 1f, cam, 0xFFFFFF, 1f, slim); } finally { outer = false; }
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(skin);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
        Tessellator te = Tessellator.getInstance();
        WorldRenderer w = te.getWorldRenderer();
        w.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (int i = 0; i < count; i += 9) w.pos(buf[i], buf[i + 1], buf[i + 2]).tex(buf[i + 3], buf[i + 4]).color(buf[i + 5], buf[i + 6], buf[i + 7], buf[i + 8]).endVertex();
        te.draw();
        count = 0;
    }

    /** Which picture of the effect we are at. */
    static float frame(Show s) { return (System.currentTimeMillis() - s.start) / 1000f * s.speed * s.e.fps; }

    static boolean alive(Show s) { return shows.contains(s) && frame(s) < s.e.n - 1; }

    static void end(Show s) { shows.remove(s); }

    /** Lets the lights of a spawn effect fade away in a moment. */
    static void fade(Show s) { s.fadeAt = System.currentTimeMillis(); }

    // =================================================================== drawing

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent ev) {
        if (shows.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.killFx;
        Entity v = mc.getRenderViewEntity();
        if (m == null || v == null || mc.theWorld == null || Cosmetics.hideNow()) { shows.clear(); return; }
        float pt = ev.partialTicks, speed = Math.max(0.1f, m.getF("speed")), size = m.getF("size");
        double vx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt, vy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt, vz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
        // which way is right and up on your screen (for the pieces that always face you)
        float[] cam = {-ActiveRenderInfo.getRotationX(), 0f, -ActiveRenderInfo.getRotationZ(), ActiveRenderInfo.getRotationYZ(), ActiveRenderInfo.getRotationXZ(), ActiveRenderInfo.getRotationXY()};
        int col = m.color("color") & 0xFFFFFF;
        long now = System.currentTimeMillis();
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        GlStateManager.pushMatrix();
        mc.entityRenderer.disableLightmap();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        try {
            for (Iterator<Show> it = shows.iterator(); it.hasNext(); ) {
                Show s = it.next();
                float t = (now - s.start) / 1000f * (s.extra ? s.speed : speed);
                if (t * s.e.fps >= s.e.n - 1 || s.fadeAt != 0L && now - s.fadeAt >= 300L) { it.remove(); continue; }
                if (s.me && SpawnFx.follows(s) && mc.thePlayer != null) { s.x = lerp(mc.thePlayer.lastTickPosX, mc.thePlayer.posX, pt); s.y = lerp(mc.thePlayer.lastTickPosY, mc.thePlayer.posY, pt); s.z = lerp(mc.thePlayer.lastTickPosZ, mc.thePlayer.posZ, pt); }
                GlStateManager.pushMatrix();
                GlStateManager.translate(s.x - vx, s.y - vy, s.z - vz);
                if (s.me && mc.thePlayer != null) dress(s, mc.thePlayer);
                if (s.me && mc.thePlayer != null) s.yaw = (float) Math.toRadians(-(mc.thePlayer.prevRotationYaw + (mc.thePlayer.rotationYaw - mc.thePlayer.prevRotationYaw) * pt));
                strength = s.strength;
                draw(mc, s, t, s.extra ? s.size : size, cam, s.extra ? s.col : col);
                strength = 1f;
                GlStateManager.popMatrix();
            }
        } catch (Throwable e) {
            shows.clear();
            Knives.logOnce("kill effect drawing", e);
        } finally {
            GlStateManager.depthMask(true);
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.disableBlend();
            GlStateManager.shadeModel(GL11.GL_FLAT);
            GlStateManager.enableCull();
            if (fog) GlStateManager.enableFog();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.popMatrix();
        }
    }

    private static double lerp(double a, double b, float k) { return a + (b - a) * k; }

    /** Draw order: solid things first, then see-through ones, then everything that glows. */
    private static final int[][] PASSES = {{SKIN, 0}, {LIT, 0}, {SOFT, 1}, {SOFT, 0}, {HOLO, 0}, {GLOW, 0}};

    private static void draw(Minecraft mc, Show s, float t, float size, float[] cam, int col) {
        for (Piece p : s.e.pieces) if (p.layer == SCYTHE && (s.fin || !p.fin)) drawScythe(mc, s, p, t, size);
        int q = Cosmetics.quality();
        for (int[] pass : PASSES) {
            count = 0;
            if (s.me) {
                if (pass[0] == SKIN && !s.always && !SpawnFx.hidden()) continue;                  // the real you is back
                float gone = s.fadeAt == 0L ? 1f : clamp(1f - (System.currentTimeMillis() - s.fadeAt) / 300f);
                strength = pass[0] == SKIN || pass[0] == LIT ? gone : s.strength * gone;      // only the lights get weaker
            }
            for (int n = 0; n < s.e.pieces.length; n++) {
                Piece p = s.e.pieces[n];
                if (skip(p, n, q)) continue;
                if (p.layer != pass[0] || p.solid != (pass[1] == 1) || (p.fin && !s.fin)) continue;
                collect(p, t * s.e.fps, s.yaw, size, cam, col, s.light, s.slim);
                if (pass[0] != SKIN) continue;
                outer = true;                                            // hair, hats, jackets: the second layer of the skin, a bit bigger
                try { collect(p, t * s.e.fps, s.yaw, size, cam, col, s.light, s.slim); } finally { outer = false; }
            }
            if (count == 0) continue;
            boolean glow = pass[0] == GLOW || pass[0] == HOLO, solid = pass[0] == SKIN || pass[0] == LIT || pass[1] == 1;
            mc.getTextureManager().bindTexture(pass[0] == SKIN || pass[0] == HOLO ? s.skin : s.e.tex);
            if (pass[0] != SKIN && pass[0] != HOLO) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            }
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, glow ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.alphaFunc(GL11.GL_GREATER, solid ? 0.1f : 0.004f);
            GlStateManager.depthMask(solid);
            Tessellator te = Tessellator.getInstance();
            WorldRenderer w = te.getWorldRenderer();
            w.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (int i = 0; i < count; i += 9)
                w.pos(buf[i], buf[i + 1], buf[i + 2]).tex(buf[i + 3], buf[i + 4]).color(buf[i + 5], buf[i + 6], buf[i + 7], buf[i + 8]).endVertex();
            te.draw();
        }
    }

    /** Effects quality: Low leaves out most of the loose glowing bits, Medium some of them. The shapes themselves always stay. */
    static boolean skip(Piece p, int n, int q) {
        if (q == Cosmetics.HIGH || !p.bill || p.key || p.solid || p.layer == SKIN) return false;
        return q == Cosmetics.LOW ? n % 5 > 1 : n % 4 == 3;
    }

    /** collect() makes the second layer of the skin right now. */
    private static boolean outer = false;
    /** One pixel of a skin, in blocks. */
    private static final float PIX = 1.8f / 32f;

    /** Corners waiting to be drawn: x y z u v r g b a. */
    private static float strength = 1f;
    static float[] buf = new float[9 * 4 * 1024];
    static int count = 0;
    private static final float[] R = new float[9];

    /** Blender mixes colors in "linear" light, the game does not: this turns one into the other. */
    private static float srgb(float c) { return c <= 0f ? 0f : (float) Math.pow(c, 1.0 / 2.2); }

    private static float rich(float c) { return c <= 0f ? 0f : (float) Math.pow(c, 1.0 / 1.15); }

    private static float clamp(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }

    /** Puts one piece at moment f (in frames) into buf. */
    static void collect(Piece p, float f, float yaw, float size, float[] cam, int col, float light, boolean slim) {
        int i = (int) f;
        float k = f - i, al = p.at(10, i, k);
        al *= strength;
        if (al <= 0.004f) return;
        float sx = p.at(7, i, k) * size, sy = p.at(8, i, k) * size, sz = p.at(9, i, k) * size;
        if (Math.max(Math.abs(sx), Math.max(Math.abs(sy), Math.abs(sz))) < 0.002f) return;
        float cy = (float) Math.cos(yaw), sn = (float) Math.sin(yaw);
        float x = p.at(0, i, k) * size, y = p.at(1, i, k) * size, z = p.at(2, i, k) * size;
        float ox = x * cy + z * sn, oz = -x * sn + z * cy;
        // the three directions of the piece (right, up, front) after turning
        if (p.bill) {
            float a = p.at(3, i, k), c = (float) Math.cos(a), s = (float) Math.sin(a);
            for (int n = 0; n < 3; n++) { R[n * 3] = cam[n] * c - cam[n + 3] * s; R[n * 3 + 1] = cam[n] * s + cam[n + 3] * c; }
            R[2] = R[5] = R[8] = 0f;
        } else {
            float qw = p.at(3, i, k), qx = p.at(4, i, k), qy = p.at(5, i, k), qz = p.at(6, i, k);
            float l = (float) Math.sqrt(qw * qw + qx * qx + qy * qy + qz * qz);
            if (l < 1e-6f) { qw = 1f; l = 1f; }
            qw /= l; qx /= l; qy /= l; qz /= l;
            float[] m = {1 - 2 * (qy * qy + qz * qz), 2 * (qx * qy - qz * qw), 2 * (qx * qz + qy * qw),
                    2 * (qx * qy + qz * qw), 1 - 2 * (qx * qx + qz * qz), 2 * (qy * qz - qx * qw),
                    2 * (qx * qz - qy * qw), 2 * (qy * qz + qx * qw), 1 - 2 * (qx * qx + qy * qy)};
            for (int n = 0; n < 3; n++) { R[n] = m[n] * cy + m[6 + n] * sn; R[3 + n] = m[3 + n]; R[6 + n] = -m[n] * sn + m[6 + n] * cy; }
        }
        // its color
        float r = p.r, g = p.g, b = p.b;
        if (p.layer == SKIN) { float t = p.at(11, i, k); r = 1f - (1f - r) * t; g = 1f - (1f - g) * t; b = 1f - (1f - b) * t; }
        boolean glow = p.layer == GLOW || p.layer == HOLO;
        if (glow) { r = rich(r); g = rich(g); b = rich(b); }             // adding light washes colors out, so glows stay stronger
        else { r = srgb(r); g = srgb(g); b = srgb(b); }
        if (p.main && col != 0xFFFFFF) {                                 // your own color; pale pieces stay pale
            float w = Math.min(r, Math.min(g, b)) * 0.8f;
            r = ((col >> 16) & 255) / 255f * (1f - w) + w; g = ((col >> 8) & 255) / 255f * (1f - w) + w; b = (col & 255) / 255f * (1f - w) + w;
        }
        al = clamp(al);
        float[] q = p.mesh.q;
        if (count + q.length / 23 * 36 > buf.length) buf = java.util.Arrays.copyOf(buf, Math.max(buf.length * 2, count + q.length / 23 * 36));
        for (int n = 0; n < q.length; n += 23) {
            float sh = 1f;
            if (!glow) {
                if (!p.bill) {                                           // light from above and a bit from the front
                    float nx = R[0] * q[n] + R[1] * q[n + 1] + R[2] * q[n + 2], ny = R[3] * q[n] + R[4] * q[n + 1] + R[5] * q[n + 2], nz = R[6] * q[n] + R[7] * q[n + 1] + R[8] * q[n + 2];
                    float d = nx * 0.30f + ny * 0.85f + nz * 0.43f;
                    sh = p.layer == SOFT ? 0.86f + 0.14f * d : 0.78f + 0.22f * d;
                }
                sh *= light;
            }
            float du = 0f, dv = 0f, grow = 0f, thin = 1f, in = 0f;
            if (p.layer == SKIN || p.layer == HOLO) {
                float mu = (q[n + 6] + q[n + 11] + q[n + 16] + q[n + 21]) * 16f, mv = (q[n + 7] + q[n + 12] + q[n + 17] + q[n + 22]) * 16f;      // the middle of this face on the skin
                boolean right = mv > 16f && mv < 32f && mu > 40f && mu < 56f, left = mv > 48f && mu > 32f && mu < 48f;
                if (slim && (right || left)) { thin = 0.75f; in = (right ? 0.5f : -0.5f) * PIX; }              // arms 3 pixels wide, still touching the body
                if (outer) {
                    if (mv < 16f && mu < 32f) du = 0.5f;                                                      // the hat
                    else if (mv > 16f && mv < 32f && mu < 56f) dv = 0.25f;                                    // jacket, right sleeve, right pants leg
                    else if (mv > 48f && mu > 16f && mu < 32f) du = -0.25f;                                   // left pants leg
                    else if (left) du = 0.25f;                                                                // left sleeve
                    else continue;
                    grow = (mv < 16f ? 0.4f : 0.25f) * PIX;
                }
            }
            for (int c = n + 3; c < n + 23; c += 5) {
                float px = (q[c] * thin + in + Math.signum(q[c]) * grow) * sx, py = (q[c + 1] + Math.signum(q[c + 1]) * grow) * sy, pz = (q[c + 2] + Math.signum(q[c + 2]) * grow) * sz;
                buf[count++] = ox + R[0] * px + R[1] * py + R[2] * pz;
                buf[count++] = y + R[3] * px + R[4] * py + R[5] * pz;
                buf[count++] = oz + R[6] * px + R[7] * py + R[8] * pz;
                buf[count++] = (slim && (p.layer == SKIN || p.layer == HOLO) ? slimU(q[c + 3], q[c + 4]) : q[c + 3]) + du;
                buf[count++] = q[c + 4] + dv;
                buf[count++] = clamp(r * sh); buf[count++] = clamp(g * sh); buf[count++] = clamp(b * sh); buf[count++] = al;
            }
        }
    }

    /** Skins with thin arms keep the arm picture 1 pixel narrower: look at the right spot. */
    static float slimU(float u, float v) {
        float x = u * 64f, y = v * 64f, o;
        if (x > 40f && x < 56f && y > 16f && y < 32f) o = 40f;            // right arm
        else if (x > 32f && x < 48f && y > 48f) o = 32f;                  // left arm
        else return u;
        x -= o;
        x = x <= 4f ? x : x <= 8f ? 4f + (x - 4f) * 0.75f : x <= 12f ? 7f + (x - 8f) : 11f + (x - 12f) * 0.75f;
        return (o + x) / 64f;
    }

    /** The reaper swings your Scythe (the blue one). */
    private static void drawScythe(Minecraft mc, Show s, Piece p, float t, float size) {
        Scythe.Data d = Scythe.data();
        int i = (int) (t * s.e.fps);
        float k = t * s.e.fps - i, z = p.at(7, i, k) * size;
        if (d == null || z < 0.01f || p.at(10, i, k) < 0.02f) return;
        Scythe.Shape o = d.reaper;
        if (o.metalList < 0) { o.metalList = Scythe.build(o.metal); o.metal = null; }
        if (o.gripList < 0) { o.gripList = Scythe.build(o.grip); o.grip = null; }
        float qw = p.at(3, i, k), qx = p.at(4, i, k), qy = p.at(5, i, k), qz = p.at(6, i, k), l = (float) Math.sqrt(qw * qw + qx * qx + qy * qy + qz * qz);
        if (l < 1e-6f) return;
        qw = Math.max(-1f, Math.min(1f, qw / l));
        float sn = (float) Math.sqrt(Math.max(0f, 1f - qw * qw));
        GlStateManager.pushMatrix();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate((float) Math.toDegrees(s.yaw), 0f, 1f, 0f);
        GlStateManager.translate(p.at(0, i, k) * size, p.at(1, i, k) * size, p.at(2, i, k) * size);
        if (sn > 1e-4f) GlStateManager.rotate((float) Math.toDegrees(2.0 * Math.acos(qw)), qx / l / sn, qy / l / sn, qz / l / sn);
        GlStateManager.scale(z, z, z);
        GlStateManager.enableRescaleNormal();
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        mc.getTextureManager().bindTexture(SCY);
        GlStateManager.color(s.light, s.light, s.light, 1f);
        GL11.glCallList(o.gripList);
        GL11.glCallList(o.metalList);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        mc.getTextureManager().bindTexture(SCY_GLOW);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GL11.glCallList(o.metalList);
        GL11.glCallList(o.gripList);
        GlStateManager.depthMask(true);
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }
}
