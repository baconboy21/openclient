package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every setting that can raise FPS, in one place. Normal Minecraft ones always work; the OptiFine ones need OptiFine in the game. */
public final class FpsBoost {
    public static final String[] PAGES = {"Performance", "Details", "Animations"};

    public static final class Opt {
        public final int page;
        public final String label;
        public final int vanilla;        // 0 = OptiFine setting, otherwise a normal Minecraft setting (see get / set)
        public final String of;          // OptiFine field name
        public final String[] names;
        public final int[] vals;
        public final int best;           // index used by "Boost everything", -1 = leave alone
        Opt(int page, String label, int vanilla, String of, String[] names, int[] vals, int best) {
            this.page = page; this.label = label; this.vanilla = vanilla; this.of = of; this.names = names; this.vals = vals; this.best = best;
        }
    }

    private static final String[] OO = {"OFF", "ON"};
    private static final int[] V01 = {0, 1};
    private static final String[] DFO = {"Default", "Fast", "Fancy"};
    public static final List<Opt> OPTS = new ArrayList<Opt>();
    private static final Map<Opt, Integer> before = new HashMap<Opt, Integer>();

    private static void v(int page, String label, int code, String[] n, int[] vals, int best) { OPTS.add(new Opt(page, label, code, null, n, vals, best)); }
    private static void o(int page, String label, String of, String[] n, int[] vals, int best) { OPTS.add(new Opt(page, label, 0, of, n, vals, best)); }

    static {
        // ---- Performance
        v(0, "Max Framerate", 1, new String[]{"60", "120", "144", "240", "Unlimited"}, new int[]{60, 120, 144, 240, 260}, 4);
        v(0, "VSync", 2, OO, V01, 0);
        v(0, "Graphics", 3, new String[]{"Fast", "Fancy"}, V01, 0);
        v(0, "Smooth Lighting", 4, new String[]{"OFF", "Minimum", "Maximum"}, new int[]{0, 1, 2}, 0);
        v(0, "Render Distance", 5, new String[]{"4", "6", "8", "10", "12", "16"}, new int[]{4, 6, 8, 10, 12, 16}, 2);
        v(0, "Particles", 6, new String[]{"All", "Decreased", "Minimal"}, new int[]{0, 1, 2}, 2);
        v(0, "Entity Shadows", 7, OO, V01, 0);
        v(0, "Use VBOs", 8, OO, V01, 1);
        o(0, "Smooth FPS", "ofSmoothFps", OO, V01, 0);
        o(0, "Smooth World", "ofSmoothWorld", OO, V01, 1);
        o(0, "Fast Render", "ofFastRender", OO, V01, 1);
        o(0, "Fast Math", "ofFastMath", OO, V01, 1);
        o(0, "Chunk Updates", "ofChunkUpdates", new String[]{"1", "2", "3", "4", "5"}, new int[]{1, 2, 3, 4, 5}, 0);
        o(0, "Dynamic Updates", "ofChunkUpdatesDynamic", OO, V01, 0);
        o(0, "Render Regions", "ofRenderRegions", OO, V01, 1);
        o(0, "Lazy Chunk Loading", "ofLazyChunkLoading", OO, V01, 1);
        o(0, "Smart Animations", "ofSmartAnimations", OO, V01, 1);
        // ---- Details
        o(1, "Clouds", "ofClouds", new String[]{"Default", "Fast", "Fancy", "OFF"}, new int[]{0, 1, 2, 3}, 3);
        o(1, "Trees", "ofTrees", new String[]{"Default", "Fast", "Fancy", "Smart"}, new int[]{0, 1, 2, 3}, 1);
        o(1, "Rain & Snow", "ofRain", new String[]{"Default", "Fast", "Fancy", "OFF"}, new int[]{0, 1, 2, 3}, 1);
        o(1, "Sky", "ofSky", OO, V01, -1);
        o(1, "Stars", "ofStars", OO, V01, -1);
        o(1, "Sun & Moon", "ofSunMoon", OO, V01, -1);
        o(1, "Show Capes", "ofShowCapes", OO, V01, -1);
        o(1, "Connected Textures (can crash Hypixel)", "ofConnectedTextures", new String[]{"Fast", "Fancy", "OFF"}, new int[]{1, 2, 3}, 2);
        o(1, "Fog", "ofFogType", new String[]{"Fast", "Fancy", "OFF"}, new int[]{1, 2, 3}, 0);
        o(1, "Translucent Blocks", "ofTranslucentBlocks", DFO, new int[]{0, 1, 2}, 1);
        o(1, "Held Item Tooltips", "ofHeldItemTooltips", OO, V01, -1);
        o(1, "Dropped Items", "ofDroppedItems", DFO, new int[]{0, 1, 2}, 1);
        o(1, "Vignette", "ofVignette", new String[]{"Default", "Fast", "Fancy", "OFF"}, new int[]{0, 1, 2, 3}, 3);
        o(1, "Swamp Colors", "ofSwampColors", OO, V01, 0);
        o(1, "Alternate Blocks", "ofAlternateBlocks", OO, V01, 0);
        o(1, "Smooth Biomes", "ofSmoothBiomes", OO, V01, 0);
        // ---- Animations
        o(2, "Water Animation", "ofAnimatedWater", new String[]{"Default", "Fast", "OFF"}, new int[]{0, 1, 2}, 2);
        o(2, "Lava Animation", "ofAnimatedLava", new String[]{"Default", "Fast", "OFF"}, new int[]{0, 1, 2}, 2);
        o(2, "Fire Animation", "ofAnimatedFire", OO, V01, 0);
        o(2, "Portal Animation", "ofAnimatedPortal", OO, V01, 0);
        o(2, "Redstone Animation", "ofAnimatedRedstone", OO, V01, 0);
        o(2, "Explosion Animation", "ofAnimatedExplosion", OO, V01, 0);
        o(2, "Flame Animation", "ofAnimatedFlame", OO, V01, 0);
        o(2, "Smoke Animation", "ofAnimatedSmoke", OO, V01, 0);
        o(2, "Terrain Animation", "ofAnimatedTerrain", OO, V01, 0);
        o(2, "Item Textures Animation", "ofAnimatedTextures", OO, V01, 0);
    }

    public static List<Opt> page(int p) {
        List<Opt> l = new ArrayList<Opt>();
        for (Opt o : OPTS) if (o.page == p) l.add(o);
        return l;
    }

    private static Field field(String name) {
        try {
            Field f = GameSettings.class.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean optiFine() { return field("ofFastRender") != null; }

    /** The official OptiFine download page (OptiFine is free, but it is not allowed to come inside other mods). */
    public static final String OPTIFINE_URL = "https://optifine.net/downloads";

    /** Opens the official OptiFine page in your web browser. */
    public static void openOptiFinePage() {
        try { java.awt.Desktop.getDesktop().browse(new java.net.URI(OPTIFINE_URL)); } catch (Throwable ignored) {}
    }

    public static boolean available(Opt o) { return o.vanilla != 0 || field(o.of) != null; }

    /** The current value of a setting, or -1 when it is not there. */
    public static int value(Opt o) {
        GameSettings gs = Minecraft.getMinecraft().gameSettings;
        switch (o.vanilla) {
            case 1: return gs.limitFramerate;
            case 2: return gs.enableVsync ? 1 : 0;
            case 3: return gs.fancyGraphics ? 1 : 0;
            case 4: return gs.ambientOcclusion;
            case 5: return gs.renderDistanceChunks;
            case 6: return gs.particleSetting;
            case 7: return gs.entityShadows ? 1 : 0;
            case 8: return gs.useVbo ? 1 : 0;
            default: break;
        }
        Field f = field(o.of);
        if (f == null) return -1;
        try {
            Object v = f.get(gs);
            if (v instanceof Boolean) return ((Boolean) v).booleanValue() ? 1 : 0;
            if (v instanceof Number) return ((Number) v).intValue();
        } catch (Throwable ignored) {}
        return -1;
    }

    /** Index into o.names that matches the current value (closest one if it is a value we do not list). */
    public static int index(Opt o) {
        int v = value(o);
        int bi = 0, bd = Integer.MAX_VALUE;
        for (int i = 0; i < o.vals.length; i++) {
            int d = Math.abs(o.vals[i] - v);
            if (d < bd) { bd = d; bi = i; }
        }
        return bi;
    }

    public static void set(Opt o, int idx) { setValue(o, o.vals[Math.max(0, Math.min(o.vals.length - 1, idx))]); }

    /** Sets a setting to this exact value, also one that is not in our list (render distance 7, a 165 FPS limit...). */
    public static void setValue(Opt o, int v) {
        Minecraft mc = Minecraft.getMinecraft();
        GameSettings gs = mc.gameSettings;
        switch (o.vanilla) {
            case 1: gs.limitFramerate = v; break;
            case 2: gs.enableVsync = v != 0; try { org.lwjgl.opengl.Display.setVSyncEnabled(gs.enableVsync); } catch (Throwable ignored) {} break;
            case 3: gs.fancyGraphics = v != 0; break;
            case 4: gs.ambientOcclusion = v; break;
            case 5: gs.renderDistanceChunks = v; break;
            case 6: gs.particleSetting = v; break;
            case 7: gs.entityShadows = v != 0; break;
            case 8: gs.useVbo = v != 0; break;
            default: {
                Field f = field(o.of);
                if (f == null) return;
                try {
                    if (f.getType() == boolean.class) f.setBoolean(gs, v != 0);
                    else if (f.getType() == int.class) f.setInt(gs, v);
                } catch (Throwable ignored) {}
                tellOptiFine(o.of, v);
            }
        }
        dirty = true;
    }

    /** Two OptiFine settings only do something after OptiFine is told, or after a restart. */
    private static void tellOptiFine(String name, int v) {
        try {
            if (name.equals("ofFastMath")) {
                Field m = net.minecraft.util.MathHelper.class.getDeclaredField("fastMath");
                m.setAccessible(true);
                m.setBoolean(null, v != 0);
            } else if (name.equals("ofFastRender")) {
                Class.forName("Config").getMethod("updateFramebufferSize").invoke(null);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean dirty = false;

    /** Saves the options and rebuilds the world picture once, when you leave the screen. */
    public static void finish() {
        Minecraft mc = Minecraft.getMinecraft();
        try { mc.gameSettings.saveOptions(); } catch (Throwable ignored) {}
        if (dirty && mc.theWorld != null && mc.renderGlobal != null) {
            try { mc.renderGlobal.loadRenderers(); } catch (Throwable ignored) {}
        }
        dirty = false;
    }

    /** Puts every setting on its fastest value (except the ones that only change how it looks). Returns how many changed. */
    public static int boostAll() {
        int n = 0;
        for (Opt o : OPTS) {
            if (o.best < 0 || !available(o)) continue;
            int cur = index(o);
            if (!before.containsKey(o)) before.put(o, Integer.valueOf(cur));
            if (cur != o.best) { set(o, o.best); n++; }
        }
        return n;
    }

    private static boolean guarded = false;

    /** OptiFine HD U M5 crashes the game (ArrayIndexOutOfBounds in the chunk cache) when Connected Textures is on and a glass pane sits next to stairs,
     *  which Hypixel Bedwars has everywhere. Once per start we turn Connected Textures OFF. */
    public static void crashGuard() {
        if (guarded) return;
        guarded = true;
        try {
            Field f = field("ofConnectedTextures");
            if (f == null || f.getType() != int.class) return;
            GameSettings gs = Minecraft.getMinecraft().gameSettings;
            if (f.getInt(gs) != 3) {
                f.setInt(gs, 3);
                gs.saveOptions();
                System.out.println("[OpenClient] OptiFine Connected Textures turned off (it crashes on Hypixel).");
            }
        } catch (Throwable t) {
            System.out.println("[OpenClient] crash guard: " + t);
        }
    }

    /**
     * Puts the game's settings on the fastest values once, by itself, so players get the FPS without doing anything:
     * on the very first start for everyone (Minecraft's own settings, plus OptiFine's when it is there), and later once
     * more when OptiFine is added. You can change anything after, and your render distance is left alone.
     */
    private static boolean autoChecked = false;

    public static void autoBoostOnce() {
        if (autoChecked) return;
        autoChecked = true;                                 // look once per start
        boolean first = Settings.getBool("ui.freshboost", false), of = optiFine();
        if (!first && (!of || Settings.getBool("ui.fpsautoboost", false))) return;
        Settings.remove("ui.freshboost");
        if (of) Settings.set("ui.fpsautoboost", true);
        int n = 0;
        try {
            for (Opt o : OPTS) {
                if (o.best < 0 || o.vanilla == 5 || !available(o)) continue;
                if (index(o) != o.best) { set(o, o.best); n++; }
            }
            finish();
        } catch (Throwable t) {
            System.out.println("[OpenClient] auto FPS boost: " + t);
        }
        Settings.save();
        System.out.println("[OpenClient] FPS boost" + (of ? " (with OptiFine)" : "") + ": " + n + " settings set for more FPS.");
    }

    public static boolean canUndo() { return !before.isEmpty(); }

    public static void undo() {
        for (Map.Entry<Opt, Integer> e : before.entrySet()) set(e.getKey(), e.getValue().intValue());
        before.clear();
    }
}
