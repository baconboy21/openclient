package com.openclient;

import com.openclient.compat.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Auto-Tune: tries video settings one at a time on YOUR PC, measures each with Smooth Score, and keeps only the
 * ones that really make the game smoother. Your settings are saved first, and Undo Auto-Tune puts them all back.
 *
 * This Minecraft has no OptiFine, so the list is made of the settings that really are in this version (Minecraft's own,
 * and a few of OpenClient's). With Sodium (or Iris) in the game it skips the ones Sodium does its own way.
 *
 * It never touches your render distance or how fights look (particles, shadows, dropped items, entity distance...) unless
 * you tick those boxes before it starts. It never moves you: on a server you just stand still. In singleplayer it turns
 * the camera slowly so every try sees the same land.
 *
 * Every setting it could touch is saved as its exact value before it starts, and comes back exactly after Undo, Esc,
 * leaving the world, or when the game was closed or crashed in the middle (then at the next start).
 */
public final class AutoTune {
    private AutoTune() {}

    private static final String BACKUP = "autotune.backup", RUN = "autotune.run";     // RUN: how it was before the run that is going on now
    private static final int TRY_SECS = 8;

    // =================================================================== the settings it knows

    /** One setting: a Minecraft option, or an OpenClient switch ("fps.x" in our settings). */
    static final class Knob {
        final String key, label;
        final Supplier<OptionInstance<?>> opt;
        final String own;
        final boolean rebuild, fight, distance, sodiumOwn;
        Knob(String key, String label, Supplier<OptionInstance<?>> opt, String own, boolean rebuild, boolean fight, boolean distance, boolean sodiumOwn) {
            this.key = key; this.label = label; this.opt = opt; this.own = own; this.rebuild = rebuild; this.fight = fight; this.distance = distance; this.sodiumOwn = sodiumOwn;
        }

        /** The exact value now, as text ("b:true", "i:12", "d:0.75", "e:FANCY"). */
        String get() {
            if (own != null) return "b:" + Settings.getBool(own, true);
            return enc(opt.get().get());
        }

        /** Sets an exact value (also one that is not in our list, like render distance 7). */
        @SuppressWarnings({"unchecked", "rawtypes"})
        void set(String v) {
            if (v == null || v.equals(get())) return;
            if (own != null) {
                Settings.set(own, "b:true".equals(v));
                FpsMore.load();
            } else {
                OptionInstance o = opt.get();
                Object val = dec(v, o.get());
                if (val != null) o.set(val);
            }
            if (rebuild) dirty = true;
        }
    }

    static String enc(Object v) {
        if (v instanceof Boolean) return "b:" + v;
        if (v instanceof Integer) return "i:" + v;
        if (v instanceof Double) return "d:" + v;
        if (v instanceof Enum) return "e:" + ((Enum<?>) v).name();
        return "?:" + v;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object dec(String s, Object like) {
        try {
            String v = s.substring(2);
            switch (s.charAt(0)) {
                case 'b': return Boolean.parseBoolean(v);
                case 'i': return Integer.parseInt(v);
                case 'd': return Double.parseDouble(v);
                case 'e': return like instanceof Enum ? Enum.valueOf(((Enum) like).getDeclaringClass(), v) : null;
                default: return null;
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static Options o() { return net.minecraft.client.Minecraft.getInstance().options; }

    static final List<Knob> KNOBS = new ArrayList<Knob>();
    private static Knob k(String key, String label, Supplier<OptionInstance<?>> opt, boolean rebuild, boolean fight, boolean distance, boolean sodiumOwn) {
        Knob n = new Knob(key, label, opt, null, rebuild, fight, distance, sodiumOwn);
        KNOBS.add(n);
        return n;
    }
    private static Knob own(String key, String label, String setting, boolean fight) {
        Knob n = new Knob(key, label, null, setting, false, fight, false, false);
        KNOBS.add(n);
        return n;
    }

    static {
        k("vsync", "VSync", () -> o().enableVsync(), false, false, false, false);
        k("chunks", "Chunk Updates", () -> o().prioritizeChunkUpdates(), false, false, false, true);
        k("translucent", "Translucent Blocks", () -> o().improvedTransparency(), true, false, false, false);
        k("light", "Smooth Lighting", () -> o().ambientOcclusion(), true, false, false, false);
        k("trees", "Trees", () -> o().cutoutLeaves(), true, false, false, true);
        k("clouds", "Clouds", () -> o().cloudStatus(), false, false, false, false);
        k("biomes", "Smooth Biomes", () -> o().biomeBlendRadius(), true, false, false, false);
        k("fade", "Chunk Fade-In", () -> o().chunkSectionFadeInTime(), false, false, false, true);
        k("particles", "Particles", () -> o().particles(), false, true, false, false);
        k("shadows", "Entity Shadows", () -> o().entityShadows(), false, true, false, false);
        k("entdist", "Entity Distance", () -> o().entityDistanceScaling(), false, true, false, false);
        own("items", "Dropped Items", "fps.itemstacks", true);
        own("explosion", "Explosion Animation", "fps.explosion", true);
        own("smoke", "Smoke Animation", "fps.smoke", true);
        k("rd", "Render Distance", () -> o().renderDistance(), false, false, true, false);
        k("preset", "Graphics", () -> o().graphicsPreset(), false, false, false, false);     // never tried: only put back (it turns into "Custom" when one setting changes)
    }

    static Knob knob(String key) {
        for (Knob n : KNOBS) if (n.key.equals(key)) return n;
        return null;
    }

    /** Is Sodium (or a mod built on it) in the game? Then Sodium does chunk building, leaves and fading its own way. */
    static boolean fpsMod() {
        try {
            net.fabricmc.loader.api.FabricLoader l = net.fabricmc.loader.api.FabricLoader.getInstance();
            return l.isModLoaded("sodium") || l.isModLoaded("embeddium") || l.isModLoaded("iris");
        } catch (Throwable t) {
            return false;
        }
    }

    // =================================================================== one thing to try

    private static final class Try {
        final Knob knob;
        final String value, name;
        Try(Knob knob, String value, String name) { this.knob = knob; this.value = value; this.name = name; }
        String text() { return knob.label + " " + name; }
    }

    private enum Step { IDLE, SETTLE, MEASURE }

    private static Step step = Step.IDLE;
    private static final List<Try> tries = new ArrayList<Try>();
    private static int at = -1;                  // < 0 = measuring your settings, tries.size() = final check
    private static long settleUntil = 0L;
    private static double best = 0, first = 0, margin = 1.5, base1 = 0;
    private static Try current;
    private static final Map<Knob, String> kept = new LinkedHashMap<Knob, String>();    // what we keep, as exact values
    private static final Map<Knob, String> start = new LinkedHashMap<Knob, String>();   // how it was, as exact values
    private static float lookYaw, lookPitch;
    private static boolean newBackup = false;
    private static int starts = 0;               // how often the settings you have now were measured
    private static double hit = 0;               // a try that looked better: now the old setting is measured once more to be sure
    private static boolean checking = false;
    private static SmoothScore.Result firstResult;
    private static boolean turning = false;
    private static long measureStart = 0L;
    private static boolean dirty = false;

    public static boolean running() { return step != Step.IDLE; }

    /** Adds "try this value" for a setting, unless it is the value it has now. */
    private static void add(String key, Object value, String name) {
        Knob n = knob(key);
        if (n == null) return;
        if (n.sodiumOwn && fpsMod()) return;                // Sodium does this its own way: the setting does nothing there
        String v = enc(value);
        try { if (v.equals(n.get())) return; } catch (Throwable t) { return; }
        tries.add(new Try(n, v, name));
    }

    // =================================================================== start / stop

    /** Starts Auto-Tune. renderDistance / fights: you said it may try those too. Returns an error text, or null. */
    public static String begin(boolean renderDistance, boolean fights) {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.level == null || mc.player == null) return "Join a world first (singleplayer is best).";
        if (running() || SmoothScore.running()) return "A test is already running.";
        backup();
        tries.clear();
        // the ones that help the most on most PCs first
        add("vsync", false, "OFF");
        add("chunks", net.minecraft.client.PrioritizeChunkUpdates.NONE, "Threaded");
        add("translucent", false, "Fast");
        add("clouds", net.minecraft.client.CloudStatus.OFF, "OFF");
        add("clouds", net.minecraft.client.CloudStatus.FAST, "Fast");
        add("light", false, "OFF");
        add("trees", false, "Fast");
        add("biomes", 0, "OFF");
        add("fade", 0.0, "OFF");
        if (fights) {
            add("particles", net.minecraft.server.level.ParticleStatus.DECREASED, "Decreased");
            add("particles", net.minecraft.server.level.ParticleStatus.MINIMAL, "Minimal");
            add("shadows", false, "OFF");
            add("items", false, "Fast");
            add("explosion", false, "OFF");
            add("smoke", false, "OFF");
            double ed = o().entityDistanceScaling().get();
            if (ed > 0.76) add("entdist", 0.75, "75%");
        }
        if (renderDistance) {
            int rd = o().renderDistance().get();
            if (rd - 2 >= 2) add("rd", rd - 2, String.valueOf(rd - 2));
            if (rd - 4 >= 2) add("rd", rd - 4, String.valueOf(rd - 4));
        }
        // never try a fight setting or the render distance without the boxes ticked (double check)
        for (int i = tries.size() - 1; i >= 0; i--) {
            Try t = tries.get(i);
            if ((!fights && t.knob.fight) || (!renderDistance && t.knob.distance) || t.knob.key.equals("preset")) tries.remove(i);
        }
        kept.clear();
        start.clear();
        for (Knob n : KNOBS) { try { String v = n.get(); kept.put(n, v); start.put(n, v); } catch (Throwable ignored) {} }
        Settings.set(RUN, text(start));
        Settings.save();
        lookYaw = mc.player.getYRot();
        lookPitch = mc.player.getXRot();
        turning = mc.hasSingleplayerServer();                // never move on a server
        at = -2;
        starts = 0;
        checking = false;
        current = null;
        dirty = false;
        Minecraft.getMinecraft().displayGuiScreen(null);
        settle(2500L);
        SmoothScore.chat("Auto-Tune started: about " + minutes() + " minutes. Stand still and don't open menus. Press Esc to stop (your old settings come back).");
        return null;
    }

    private static int minutes() { return Math.max(1, Math.round((tries.size() + 7) * (TRY_SECS + 4) / 60f)); }

    private static void settle(long ms) { step = Step.SETTLE; settleUntil = System.currentTimeMillis() + ms; }

    /** Stops early: everything goes back to how it was before Auto-Tune. */
    public static void stop(String why) {
        if (!running()) return;
        SmoothScore.cancel();
        step = Step.IDLE;
        putBack(start);
        done();
        ended(false);
        SmoothScore.chat("Auto-Tune stopped" + (why.length() > 0 ? " (" + why + ")" : "") + ". Your old settings are back.");
    }

    /** Sets every setting in the list that is different now. Graphics comes last and is set as it was, without changing the others. */
    private static int putBack(Map<Knob, String> how) {
        int n = 0;
        String preset = null;
        for (Map.Entry<Knob, String> e : how.entrySet()) {
            if (e.getKey().key.equals("preset")) { preset = e.getValue(); continue; }
            try { if (!e.getValue().equals(e.getKey().get())) { e.getKey().set(e.getValue()); n++; } } catch (Throwable ignored) {}
        }
        if (preset != null) {
            Knob p = knob("preset");
            try {
                if (!preset.equals(p.get())) {
                    Object v = dec(preset, p.opt.get().get());
                    if (v != null) ((com.openclient.mixin.OptionInstanceAccess) (Object) p.opt.get()).oc$setValue(v);     // only the word, the settings under it are already right
                    n++;
                }
            } catch (Throwable ignored) {}
        }
        return n;
    }

    /** Saves the options. If a setting needs the world built again, that happens once you are back in the game
     *  (never while a world is closing: leaving would then wait for chunks that never get built). */
    private static void done() {
        try { o().save(); } catch (Throwable ignored) {}
        Settings.save();
        if (dirty) reloadLater = true;
        dirty = false;
    }

    private static boolean reloadLater = false;

    /** The run is over. changed: some settings are different now, so Undo has something to do. */
    private static void ended(boolean changed) {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (turning && mc.player != null) SmoothScore.look(mc.player, lookYaw, lookPitch);
        Settings.remove(RUN);
        if (!changed && newBackup) Settings.remove(BACKUP);
        Settings.save();
    }

    private static boolean looked = false;

    /** The game was closed in the middle of a run: put the settings back at the next start. */
    private static void afterRestart() {
        looked = true;
        String s = Settings.getStr(RUN, "");
        if (s.length() == 0) return;
        int n = putBack(read(s));
        done();
        Settings.remove(RUN);
        if (s.equals(Settings.getStr(BACKUP, ""))) Settings.remove(BACKUP);        // nothing left to undo
        Settings.save();
        System.out.println("[OpenClient] Auto-Tune was cut off last time: " + n + " settings put back.");
    }

    // =================================================================== the steps

    /** Every game tick, also outside a world (OpenClient.onTick). */
    public static void tick() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (!looked && mc.gui.screen() != null) afterRestart();
        if (reloadLater && mc.level != null && mc.player != null && mc.gui.screen() == null) { reloadLater = false; reload(); }
        if (step == Step.IDLE) return;
        if (mc.level == null || mc.player == null) { stop("you left the world"); return; }
        if (mc.gui.screen() != null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)) { stop("a menu was opened"); return; }
        if (step == Step.SETTLE && System.currentTimeMillis() >= settleUntil) {
            step = Step.MEASURE;
            measureStart = System.currentTimeMillis();
            SmoothScore.start(TRY_SECS, AutoTune::measured, false);
        }
    }

    /** Every frame: turns the camera slowly while it measures (singleplayer only). */
    public static void frame() {
        if (step == Step.IDLE) return;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        mc.getFramerateLimitTracker().onInputReceived();     // you stand still on purpose: that must not count as AFK (30 FPS after a minute)
        if (step != Step.MEASURE || !turning) return;
        if (mc.player == null || !mc.hasSingleplayerServer()) return;
        float p = (System.currentTimeMillis() - measureStart) / (TRY_SECS * 1000f);
        SmoothScore.look(mc.player, p * 360f, 8f);
    }

    private static void measured(SmoothScore.Result r) {
        if (step == Step.IDLE) return;
        double v = r.raw;
        System.out.println(String.format(Locale.US, "[OpenClient] Auto-Tune: %s -> raw %.2f (avg %.0f FPS, 1%% low %.0f, longest %.0f ms), best %.2f, margin %.2f",
                at < 0 ? "your settings" : current == null ? "all kept together" : (checking ? "old setting again for " : "") + current.text(), v, r.avg, r.low1, r.longestMs, best, margin));
        if (at < 0) {                                        // your settings, until two measurements agree (at most 5 times)
            starts++;
            if (starts == 1 || (Math.abs(base1 - v) > 2.0 && starts < 5)) {
                base1 = v;
                at = -1;
                settle(1000L);
                return;
            }
            // how much the numbers jump by themselves
            first = best = (base1 + v) / 2;
            firstResult = r;
            margin = Math.max(1.5, Math.min(5, Math.abs(base1 - v) * 1.5));
        } else if (at < tries.size() && current != null) {
            if (checking) {                                  // that was the old setting again
                checking = false;
                if (hit > v + margin) {                      // really better, measured twice: keep it
                    best = hit;
                    current.knob.set(current.value);
                    kept.put(current.knob, current.knob.get());
                } else {
                    best = v;                                // the whole game just runs better now than before
                }
            } else if (v > best + margin) {                  // looks better: measure the old setting once more
                hit = v;
                checking = true;
                current.knob.set(kept.get(current.knob));
                apply();
                settle(4000L);
                return;
            } else {                                         // not better: put back what we keep
                String k = kept.get(current.knob);
                if (k != null) current.knob.set(k);
            }
        } else if (at == tries.size()) {                     // the final check
            finish(r);
            return;
        }
        at++;
        if (at < tries.size()) {
            current = tries.get(at);
            current.knob.set(current.value);
            apply();
            settle(4000L);
        } else {
            current = null;
            apply();
            settle(4000L);                                   // measure everything we kept together
        }
    }

    /** A setting that needs the world built again: do it now, so the next measurement sees the new setting. */
    private static void apply() {
        if (dirty) reload();
        dirty = false;
    }

    private static void reload() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        try { if (mc.level != null && mc.levelExtractor != null) mc.levelExtractor.allChanged(); } catch (Throwable ignored) {}
    }

    private static void finish(SmoothScore.Result end) {
        step = Step.IDLE;
        List<String> changed = new ArrayList<String>();
        for (Map.Entry<Knob, String> e : kept.entrySet()) {
            String was = start.get(e.getKey());
            if (was != null && !was.equals(e.getValue())) changed.add(e.getKey().label + " " + nice(e.getKey(), e.getValue()));
        }
        if (changed.isEmpty() || end.raw < first - margin) {
            putBack(start);
            done();
            ended(false);
            SmoothScore.chat("Auto-Tune done: your settings were already the smoothest for this PC (Smooth Score " + firstResult.score + "). Nothing changed.");
            return;
        }
        done();
        ended(true);
        String list = String.join(", ", changed);
        SmoothScore.chat(String.format(Locale.US, "Auto-Tune done: Smooth Score %d -> %d, average FPS %d -> %d, 1%% low %d -> %d. Changed: %s. Undo Auto-Tune (in FPS) puts your old settings back.",
                firstResult.score, end.score, Math.round(firstResult.avg), Math.round(end.avg), Math.round(firstResult.low1), Math.round(end.low1), list));
        Settings.set("autotune.last", firstResult.score + " -> " + end.score + ": " + list);
        Settings.save();
    }

    /** "b:false" -> "OFF" and so on, for the chat message. */
    private static String nice(Knob n, String v) {
        for (Try t : tries) if (t.knob == n && t.value.equals(v)) return t.name;
        String s = v.substring(2);
        if (s.equals("true")) return "ON";
        if (s.equals("false")) return "OFF";
        return s.charAt(0) + s.substring(1).toLowerCase(Locale.ROOT);
    }

    // =================================================================== backup / undo

    /** Saves every setting as it is now (only if there is no backup yet, so Undo always goes to before the first Auto-Tune). */
    private static void backup() {
        newBackup = !canUndo();
        if (!newBackup) return;
        Map<Knob, String> m = new LinkedHashMap<Knob, String>();
        for (Knob n : KNOBS) { try { m.put(n, n.get()); } catch (Throwable ignored) {} }
        Settings.set(BACKUP, text(m));
        Settings.save();
    }

    /** "vsync=b:true|clouds=e:FANCY|..." */
    private static String text(Map<Knob, String> m) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Knob, String> e : m.entrySet()) b.append(b.length() > 0 ? "|" : "").append(e.getKey().key).append('=').append(e.getValue());
        return b.toString();
    }

    private static Map<Knob, String> read(String s) {
        Map<Knob, String> m = new LinkedHashMap<Knob, String>();
        for (String part : s.split("\\|")) {
            int eq = part.indexOf('=');
            Knob n = eq <= 0 ? null : knob(part.substring(0, eq));
            if (n != null && part.length() > eq + 2) m.put(n, part.substring(eq + 1));
        }
        return m;
    }

    public static boolean canUndo() { return Settings.getStr(BACKUP, "").length() > 0; }

    /** Puts back every setting from before Auto-Tune. */
    public static int undo() {
        if (running()) stop("undo");
        int n = putBack(read(Settings.getStr(BACKUP, "")));
        done();
        Settings.remove(BACKUP);
        Settings.remove("autotune.last");
        Settings.save();
        return n;
    }

    // =================================================================== what you see while it runs

    /** Drawn by the HUD layer. */
    public static void overlay() {
        if (step == Step.IDLE) return;
        Minecraft mc = Minecraft.getMinecraft();
        com.openclient.compat.ScaledResolution sr = new com.openclient.compat.ScaledResolution(mc);
        int total = tries.size() + 3, done = Math.max(0, Math.min(total, at + 2));
        String a = "Auto-Tune " + done + "/" + total + "  (Esc stops)";
        String b = at < 0 ? "Measuring your settings now" : current != null ? (checking ? "Checking again: " : "Trying ") + current.text() : "Checking the best settings together";
        int w = Math.max(mc.fontRendererObj.getStringWidth(a), mc.fontRendererObj.getStringWidth(b)) + 14;
        int x = sr.getScaledWidth() / 2 - w / 2, y = 4;
        Ui.rect(x, y, w, 26, 0xA0101418);
        Ui.rect(x, y + 25, (int) (w * done / (float) total), 1, 0xFF4C9BFF);
        mc.fontRendererObj.drawStringWithShadow(a, x + 7, y + 4, 0xFFFFFFFF);
        mc.fontRendererObj.drawStringWithShadow(b, x + 7, y + 14, 0xFF9FB3CC);
    }
}
