package com.openclient;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.server.level.ParticleStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Every setting that can raise FPS, in one place (the FPS Boost settings screen). The first kind is Minecraft's own.
 * The second kind is what OptiFine gives you in 1.8.9: that mod does not exist for Fabric, so OpenClient does those itself here.
 */
public final class FpsMore {
    private FpsMore() {}

    public static final String[] PAGES = {"Performance", "Details", "Animations"};

    public static final class Opt {
        final int page, best;               // best = what "Boost everything" picks, -1 = leave alone
        final String label, tip;
        final String[] names;
        final int[] vals;
        final IntSupplier get;
        final IntConsumer set;
        final boolean ours, rebuild;        // ours: OpenClient does it (not a Minecraft setting); rebuild: the world has to be built again
        Opt(int page, String label, String tip, String[] names, int[] vals, int best, IntSupplier get, IntConsumer set, boolean ours, boolean rebuild) {
            this.page = page; this.label = label; this.tip = tip; this.names = names; this.vals = vals; this.best = best; this.get = get; this.set = set; this.ours = ours; this.rebuild = rebuild;
        }
        /** The name that fits what is set now (the closest one, if it is a value we do not list). */
        int index() {
            int v = get.getAsInt(), bi = 0, bd = Integer.MAX_VALUE;
            for (int i = 0; i < vals.length; i++) { int d = Math.abs(vals[i] - v); if (d < bd) { bd = d; bi = i; } }
            return bi;
        }
        void pick(int i) {
            set.accept(vals[Math.max(0, Math.min(vals.length - 1, i))]);
            if (rebuild) dirty = true;
        }
    }

    public static final List<Opt> OPTS = new ArrayList<Opt>();
    private static final Map<Opt, Integer> before = new HashMap<Opt, Integer>();
    private static boolean dirty = false;
    private static final String[] OO = {"OFF", "ON"};
    private static final int[] V01 = {0, 1};

    private static Options o() { return net.minecraft.client.Minecraft.getInstance().options; }

    private static void mc(int page, String label, String tip, String[] n, int[] v, int best, boolean rebuild, IntSupplier g, IntConsumer s) { OPTS.add(new Opt(page, label, tip, n, v, best, g, s, false, rebuild)); }
    private static void on(int page, String label, String tip, int best, boolean rebuild, java.util.function.Supplier<net.minecraft.client.OptionInstance<Boolean>> x) {
        mc(page, label, tip, OO, V01, best, rebuild, () -> x.get().get() ? 1 : 0, v -> x.get().set(v != 0));
    }
    /** One of ours: on unless you turned it off. */
    private static void own(int page, String label, String tip, String key, int best, boolean rebuild) {
        OPTS.add(new Opt(page, label, tip, OO, V01, best, () -> Settings.getBool("fps." + key, true) ? 1 : 0, v -> { Settings.set("fps." + key, v != 0); load(); }, true, rebuild));
    }

    static {
        mc(0, "Max Framerate", "Unlimited gives you the most FPS.", new String[]{"60", "120", "144", "240", "Unlimited"}, new int[]{60, 120, 144, 240, 260}, 4, false, () -> o().framerateLimit().get(), v -> o().framerateLimit().set(v));
        on(0, "VSync", "On holds your FPS at your monitor's speed and adds input lag.", 0, false, () -> o().enableVsync());
        on(0, "Smooth Lighting", "Soft shadows in corners.", 0, true, () -> o().ambientOcclusion());
        mc(0, "Render Distance", "How many chunks you see. The biggest one for FPS.", new String[]{"4", "6", "8", "10", "12", "16"}, new int[]{4, 6, 8, 10, 12, 16}, 2, false, () -> o().renderDistance().get(), v -> o().renderDistance().set(v));
        mc(0, "Simulation Distance", "How far things move and grow (singleplayer).", new String[]{"5", "6", "8", "10", "12"}, new int[]{5, 6, 8, 10, 12}, 0, false, () -> o().simulationDistance().get(), v -> o().simulationDistance().set(v));
        mc(0, "Entity Distance", "How far away you see mobs, players and items.", new String[]{"50%", "75%", "100%", "150%"}, new int[]{50, 75, 100, 150}, 1, false, () -> (int) Math.round(o().entityDistanceScaling().get() * 100), v -> o().entityDistanceScaling().set(v / 100.0));
        mc(0, "Particles", "Minimal is the fastest.", new String[]{"All", "Decreased", "Minimal"}, new int[]{0, 1, 2}, 2, false, () -> o().particles().get().ordinal(), v -> o().particles().set(ParticleStatus.values()[v]));
        on(0, "Entity Shadows", "The round shadow under players and mobs.", 0, false, () -> o().entityShadows());
        mc(0, "Chunk Updates", "Threaded is the fastest: chunks are built next to your game, not in the way of it.", new String[]{"Threaded", "Semi", "Fully"}, new int[]{0, 1, 2}, 0, false, () -> o().prioritizeChunkUpdates().get().ordinal(), v -> o().prioritizeChunkUpdates().set(PrioritizeChunkUpdates.values()[v]));

        mc(1, "Clouds", "OFF is the fastest.", new String[]{"OFF", "Fast", "Fancy"}, new int[]{0, 1, 2}, 0, false, () -> { CloudStatus c = o().cloudStatus().get(); return c == CloudStatus.OFF ? 0 : c == CloudStatus.FAST ? 1 : 2; },
                v -> o().cloudStatus().set(v == 0 ? CloudStatus.OFF : v == 1 ? CloudStatus.FAST : CloudStatus.FANCY));
        mc(1, "Trees", "Fast leaves are not see-through.", new String[]{"Fast", "Fancy"}, V01, 0, true, () -> o().cutoutLeaves().get() ? 1 : 0, v -> o().cutoutLeaves().set(v != 0));
        OPTS.add(new Opt(1, "Rain & Snow", "How much rain and snow you see. OFF hides it (it still rains).", new String[]{"OFF", "Fast", "Fancy"}, new int[]{0, 1, 2}, 1,
                () -> !Settings.getBool("fps.rain", true) ? 0 : o().weatherRadius().get() <= 5 ? 1 : 2,
                v -> { Settings.set("fps.rain", v != 0); if (v != 0) o().weatherRadius().set(v == 1 ? 3 : 10); load(); }, true, false));
        own(1, "Sky", "The sky color (Game Sky goes away with it too).", "sky", -1, false);
        own(1, "Stars", "The stars at night.", "stars", -1, false);
        own(1, "Sun & Moon", "The sun and the moon.", "sunmoon", -1, false);
        own(1, "Show Capes", "Capes on you and everyone else.", "capes", -1, false);
        own(1, "Fog", "The haze far away. Water, lava and Blindness keep theirs.", "fog", -1, false);
        mc(1, "Translucent Blocks", "Fancy draws water, glass and particles in the right order, but costs FPS.", new String[]{"Fast", "Fancy"}, V01, 0, true, () -> o().improvedTransparency().get() ? 1 : 0, v -> o().improvedTransparency().set(v != 0));
        own(1, "Held Item Tooltips", "The item's name above your hotbar when you switch.", "heldname", -1, false);
        OPTS.add(new Opt(1, "Dropped Items", "Fast draws a stack on the ground as one item.", new String[]{"Fast", "Fancy"}, V01, 0, () -> Settings.getBool("fps.itemstacks", true) ? 1 : 0, v -> { Settings.set("fps.itemstacks", v != 0); load(); }, true, false));
        on(1, "Vignette", "The dark edges of your screen.", 0, false, () -> o().vignette());
        own(1, "Swamp Colors", "The special dark grass in swamps.", "swamp", 0, true);
        own(1, "Alternate Blocks", "Grass, sand and stone turned in random ways, so they do not look like tiles.", "alternate", 0, true);
        mc(1, "Smooth Biomes", "Soft color changes between biomes.", OO, new int[]{0, 2}, 0, true, () -> o().biomeBlendRadius().get(), v -> o().biomeBlendRadius().set(v));

        own(2, "Water Animation", "Moving water.", "water", 0, false);
        own(2, "Lava Animation", "Moving lava.", "lava", 0, false);
        own(2, "Fire Animation", "Moving fire.", "fire", 0, false);
        own(2, "Portal Animation", "Moving nether portals and their sparkles.", "portal", 0, false);
        own(2, "Redstone Animation", "Red dust from redstone.", "redstone", 0, false);
        own(2, "Explosion Animation", "The clouds of an explosion.", "explosion", 0, false);
        own(2, "Flame Animation", "Little flames on torches, furnaces and spawners.", "flame", 0, false);
        own(2, "Smoke Animation", "Smoke from torches, fires and TNT.", "smoke", 0, false);
        own(2, "Terrain Animation", "Every other moving block, like sea lanterns and prismarine.", "terrain", 0, false);
        own(2, "Item Textures Animation", "Moving pictures of items, like the compass and clock from texture packs.", "itemtex", 0, false);
    }

    static List<Opt> page(int p) {
        List<Opt> l = new ArrayList<Opt>();
        for (Opt x : OPTS) if (x.page == p) l.add(x);
        return l;
    }

    // =================================================================== our own switches, ready to read fast

    public static volatile boolean rain = true, sky = true, stars = true, sunMoon = true, capes = true, fog = true, heldName = true, itemStacks = true, swamp = true, alternate = true;
    private static volatile boolean water = true, lava = true, fire = true, portal = true, redstone = true, explosion = true, flame = true, smoke = true, terrain = true, itemTex = true;

    private static boolean b(String k) { return Settings.getBool("fps." + k, true); }

    /** Reads the switches (every tick too, because a profile can change them). */
    static void load() {
        rain = b("rain"); sky = b("sky"); stars = b("stars"); sunMoon = b("sunmoon"); capes = b("capes"); fog = b("fog"); heldName = b("heldname"); itemStacks = b("itemstacks");
        water = b("water"); lava = b("lava"); fire = b("fire"); portal = b("portal"); redstone = b("redstone"); explosion = b("explosion"); flame = b("flame"); smoke = b("smoke");
        terrain = b("terrain"); itemTex = b("itemtex");
        boolean s = b("swamp"), a = b("alternate");
        if (s != swamp || a != alternate) { swamp = s; alternate = a; dirty = true; }
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        noFog = false;
        if (!fog && mc.level != null && mc.player != null) {
            noFog = mc.gameRenderer.mainCamera().getFogType() != net.minecraft.world.level.material.FogType.WATER && mc.gameRenderer.mainCamera().getFogType() != net.minecraft.world.level.material.FogType.LAVA
                    && !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS) && !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS);
        }
        if (dirty && !(mc.gui.screen() instanceof FpsScreen)) rebuild();
    }
    public static volatile boolean noFog = false;

    /** Should this moving picture stand still? name = like "block/water_still". */
    public static boolean still(String name) {
        if (name == null) return false;
        if (name.contains("water_")) return !water;
        if (name.contains("lava_")) return !lava;
        if (name.contains("fire")) return !fire;
        if (name.contains("portal")) return !portal;
        if (name.startsWith("item/")) return !itemTex;
        return name.startsWith("block/") && !terrain;
    }

    /** Should this kind of particle not be made at all? */
    public static boolean noParticle(net.minecraft.core.particles.ParticleOptions p) {
        if (redstone && explosion && flame && smoke && portal) return false;
        net.minecraft.core.particles.ParticleType<?> t = p.getType();
        if (!redstone && t == net.minecraft.core.particles.ParticleTypes.DUST) return true;
        if (!explosion && (t == net.minecraft.core.particles.ParticleTypes.EXPLOSION || t == net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER)) return true;
        if (!flame && (t == net.minecraft.core.particles.ParticleTypes.FLAME || t == net.minecraft.core.particles.ParticleTypes.SMALL_FLAME || t == net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME)) return true;
        if (!smoke && (t == net.minecraft.core.particles.ParticleTypes.SMOKE || t == net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE)) return true;
        return !portal && t == net.minecraft.core.particles.ParticleTypes.PORTAL;
    }

    // =================================================================== the buttons at the bottom

    /** Saves the options and builds the world again once, when you leave the screen. */
    static void finish() {
        try { o().save(); } catch (Throwable ignored) {}
        Settings.save();
        if (dirty) rebuild();
    }

    private static void rebuild() {
        dirty = false;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level != null) try { mc.levelExtractor.allChanged(); } catch (Throwable ignored) {}
    }

    /** Puts every setting on its fastest value (except the ones that only change how it looks). Returns how many changed. */
    static int boostAll() {
        int n = 0;
        for (Opt x : OPTS) {
            if (x.best < 0) continue;
            int cur = x.index();
            if (!before.containsKey(x)) before.put(x, cur);
            if (cur != x.best) { x.pick(x.best); n++; }
        }
        return n;
    }

    static boolean canUndo() { return !before.isEmpty(); }

    static void undo() {
        for (Map.Entry<Opt, Integer> e : before.entrySet()) e.getKey().pick(e.getValue());
        before.clear();
    }

    /** The very first start: Minecraft's own settings go on their fastest values once. Your render distance stays the same. */
    static void firstBoost() {
        int n = 0;
        for (Opt x : OPTS) {
            if (x.best < 0 || x.ours || x.label.endsWith("Distance")) continue;
            if (x.index() != x.best) { x.pick(x.best); n++; }
        }
        finish();
        System.out.println("[OpenClient] FPS boost: " + n + " settings set for more FPS.");
    }
}
