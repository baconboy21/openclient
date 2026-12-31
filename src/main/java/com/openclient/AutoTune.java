package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Auto-Tune: tries video settings one at a time on YOUR PC, measures each with Smooth Score, and keeps only the
 * ones that really make the game smoother. Your settings are saved first, and Undo Auto-Tune puts them all back.
 *
 * It never touches your render distance or how fights look (particles, shadows, dropped items...) unless you tick
 * those boxes before it starts. It also never moves you: on a server you just stand still. In singleplayer it turns
 * the camera slowly so every try sees the same land.
 */
public final class AutoTune {
    public AutoTune() {}

    private static final String BACKUP = "autotune.backup", RUN = "autotune.run";     // RUN: how it was before the run that is going on now
    private static final int TRY_SECS = 8;

    /** One thing to try: a setting and the value to try. */
    private static final class Try {
        final FpsBoost.Opt opt;
        final int idx;
        Try(FpsBoost.Opt opt, int idx) { this.opt = opt; this.idx = idx; }
        String text() { return opt.label + " " + opt.names[idx]; }
    }

    private enum Step { IDLE, SETTLE, MEASURE }

    private static Step step = Step.IDLE;
    private static final List<Try> tries = new ArrayList<Try>();
    private static int at = -1;                  // -2 = first baseline, -1 = second baseline, tries.size() = final check
    private static long settleUntil = 0L;
    private static double best = 0, first = 0, margin = 1.5, base1 = 0;
    private static Try current;
    private static final Map<FpsBoost.Opt, Integer> kept = new LinkedHashMap<FpsBoost.Opt, Integer>();   // what we keep, as exact values
    private static final Map<FpsBoost.Opt, Integer> start = new LinkedHashMap<FpsBoost.Opt, Integer>();  // how it was, as exact values
    private static float lookYaw, lookPitch;
    private static boolean newBackup = false;
    private static int starts = 0;               // how often the settings you have now were measured
    private static double hit = 0;               // a try that looked better: now the old setting is measured once more to be sure
    private static boolean checking = false;
    private static SmoothScore.Result firstResult;
    private static boolean turning = false;
    private static long measureStart = 0L;

    public static boolean running() { return step != Step.IDLE; }

    /** Settings that change how fights look: only tried when you allow it. */
    private static boolean fightLook(FpsBoost.Opt o) {
        String l = o.label;
        return l.equals("Particles") || l.equals("Entity Shadows") || l.equals("Dropped Items") || l.startsWith("Explosion")
                || l.startsWith("Flame") || l.startsWith("Smoke") || l.equals("Held Item Tooltips") || l.startsWith("Connected Textures");
    }

    private static FpsBoost.Opt opt(String label) {
        for (FpsBoost.Opt o : FpsBoost.OPTS) if (o.label.equals(label)) return o;
        return null;
    }

    /** Adds "try these values" for a setting, skipping the value it has now and anything not in this game. */
    private static void add(String label, int... idx) {
        FpsBoost.Opt o = opt(label);
        if (o == null || !FpsBoost.available(o)) return;
        if (Vk.on() && (label.equals("Use VBOs") || label.equals("Fast Render") || label.equals("Render Regions"))) return;     // Vulkan draws the world its own way
        int now = FpsBoost.index(o);
        for (int i : idx) if (i >= 0 && i < o.names.length && i != now) tries.add(new Try(o, i));
    }

    // =================================================================== start / stop

    /** Starts Auto-Tune. renderDistance / fights: you said it may try those too. Returns an error text, or null. */
    public static String begin(boolean renderDistance, boolean fights) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return "Join a world first (singleplayer is best).";
        if (running() || SmoothScore.running()) return "A test is already running.";
        backup();
        tries.clear();
        // the ones that help the most on most PCs first
        add("Use VBOs", 1, 0);
        add("VSync", 0);
        add("Fast Render", 1);
        add("Fast Math", 1);
        add("Render Regions", 1);
        add("Smooth FPS", 0, 1);
        add("Chunk Updates", 0, 2);
        add("Dynamic Updates", 0);
        add("Lazy Chunk Loading", 1);
        add("Smart Animations", 1);
        add("Graphics", 0);
        add("Smooth Lighting", 0, 1);
        add("Clouds", 3, 1);
        add("Trees", 1, 3);
        add("Translucent Blocks", 1);
        if (fights) {
            add("Particles", 1, 2);
            add("Entity Shadows", 0);
            add("Dropped Items", 1);
            add("Explosion Animation", 0);
            add("Smoke Animation", 0);
        }
        if (renderDistance) {
            FpsBoost.Opt rd = opt("Render Distance");
            if (rd != null) {
                int now = FpsBoost.index(rd);
                if (now - 1 >= 0) tries.add(new Try(rd, now - 1));
                if (now - 2 >= 0) tries.add(new Try(rd, now - 2));
            }
        }
        // never try a fight setting or the render distance without the boxes ticked (double check)
        for (int i = tries.size() - 1; i >= 0; i--) {
            Try t = tries.get(i);
            if ((!fights && fightLook(t.opt)) || (!renderDistance && t.opt.vanilla == 5)) tries.remove(i);
        }
        kept.clear();
        start.clear();
        for (FpsBoost.Opt o : FpsBoost.OPTS) if (FpsBoost.available(o)) { int v = FpsBoost.value(o); if (v >= 0) { kept.put(o, v); start.put(o, v); } }
        Settings.set(RUN, text(start));
        Settings.save();
        lookYaw = mc.thePlayer.rotationYaw;
        lookPitch = mc.thePlayer.rotationPitch;
        turning = mc.isSingleplayer();                       // never move on a server
        at = -2;
        starts = 0;
        checking = false;
        current = null;
        mc.displayGuiScreen(null);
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
        FpsBoost.finish();
        ended(false);
        SmoothScore.chat("Auto-Tune stopped" + (why.length() > 0 ? " (" + why + ")" : "") + ". Your old settings are back.");
    }

    /** Sets every setting in the list that is different now. */
    private static int putBack(Map<FpsBoost.Opt, Integer> how) {
        int n = 0;
        for (Map.Entry<FpsBoost.Opt, Integer> e : how.entrySet()) if (FpsBoost.value(e.getKey()) != e.getValue()) { FpsBoost.setValue(e.getKey(), e.getValue()); n++; }
        return n;
    }

    /** The run is over. changed: some settings are different now, so Undo has something to do. */
    private static void ended(boolean changed) {
        Minecraft mc = Minecraft.getMinecraft();
        if (turning && mc.thePlayer != null) {
            mc.thePlayer.rotationYaw = mc.thePlayer.prevRotationYaw = lookYaw;
            mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = lookPitch;
        }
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
        FpsBoost.finish();
        Settings.remove(RUN);
        if (s.equals(Settings.getStr(BACKUP, ""))) Settings.remove(BACKUP);        // nothing left to undo
        Settings.save();
        System.out.println("[OpenClient] Auto-Tune was cut off last time: " + n + " settings put back.");
    }

    // =================================================================== the steps

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!looked && mc.currentScreen != null) afterRestart();
        if (step == Step.IDLE) return;
        if (mc.theWorld == null) { stop("you left the world"); return; }
        if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat)) { stop("a menu was opened"); return; }
        if (step == Step.SETTLE && System.currentTimeMillis() >= settleUntil) {
            step = Step.MEASURE;
            measureStart = System.currentTimeMillis();
            SmoothScore.start(TRY_SECS, new SmoothScore.Callback() {
                public void done(SmoothScore.Result r) { measured(r); }
            }, false);
        }
    }

    @SubscribeEvent
    public void onRender(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START || step != Step.MEASURE || !turning) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || !mc.isSingleplayer()) return;
        float p = (System.currentTimeMillis() - measureStart) / (TRY_SECS * 1000f);
        mc.thePlayer.rotationYaw = mc.thePlayer.prevRotationYaw = p * 360f;
        mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = 8f;
    }

    private static void measured(SmoothScore.Result r) {
        if (step == Step.IDLE) return;
        double v = r.raw;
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
                if (hit > v + margin) {                      // really better: keep it
                    best = hit;
                    FpsBoost.set(current.opt, current.idx);
                    kept.put(current.opt, FpsBoost.value(current.opt));
                } else {
                    best = v;                                // the whole game just runs better now than before
                }
            } else if (v > best + margin) {                  // looks better: measure the old setting once more
                hit = v;
                checking = true;
                FpsBoost.setValue(current.opt, kept.get(current.opt));
                reload();
                settle(4000L);
                return;
            } else {                                         // not better: put back what we keep
                Integer k = kept.get(current.opt);
                if (k != null) FpsBoost.setValue(current.opt, k);
            }
        } else if (at == tries.size()) {                     // the final check
            finish(r);
            return;
        }
        at++;
        if (at < tries.size()) {
            current = tries.get(at);
            FpsBoost.set(current.opt, current.idx);
            reload();
            settle(4000L);
        } else {
            current = null;
            reload();
            settle(4000L);                                   // measure everything we kept together
        }
    }

    private static void reload() {
        Minecraft mc = Minecraft.getMinecraft();
        try { if (mc.renderGlobal != null) mc.renderGlobal.loadRenderers(); } catch (Throwable ignored) {}
    }

    private static void finish(SmoothScore.Result end) {
        step = Step.IDLE;
        List<String> changed = new ArrayList<String>();
        for (Map.Entry<FpsBoost.Opt, Integer> e : kept.entrySet()) {
            Integer was = start.get(e.getKey());
            if (was != null && !was.equals(e.getValue())) changed.add(e.getKey().label + " " + e.getKey().names[FpsBoost.index(e.getKey())]);
        }
        if (changed.isEmpty() || end.raw < first - margin) {
            putBack(start);
            FpsBoost.finish();
            ended(false);
            SmoothScore.chat("Auto-Tune done: your settings were already the smoothest for this PC (Smooth Score " + firstResult.score + "). Nothing changed.");
            return;
        }
        FpsBoost.finish();
        ended(true);
        String list = String.join(", ", changed);
        SmoothScore.chat(String.format(Locale.US, "Auto-Tune done: Smooth Score %d -> %d, average FPS %d -> %d, 1%% low %d -> %d. Changed: %s. Undo Auto-Tune (in FPS) puts your old settings back.",
                firstResult.score, end.score, Math.round(firstResult.avg), Math.round(end.avg), Math.round(firstResult.low1), Math.round(end.low1), list));
        Settings.set("autotune.last", firstResult.score + " -> " + end.score + ": " + list);
        Settings.save();
    }

    // =================================================================== backup / undo

    /** Saves every setting as it is now (only if there is no backup yet, so Undo always goes to before the first Auto-Tune). */
    private static void backup() {
        newBackup = !canUndo();
        if (!newBackup) return;
        Map<FpsBoost.Opt, Integer> m = new LinkedHashMap<FpsBoost.Opt, Integer>();
        for (FpsBoost.Opt o : FpsBoost.OPTS) if (FpsBoost.available(o) && FpsBoost.value(o) >= 0) m.put(o, FpsBoost.value(o));
        Settings.set(BACKUP, text(m));
        Settings.save();
    }

    /** "Graphics=0|VSync=1|..." */
    private static String text(Map<FpsBoost.Opt, Integer> m) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<FpsBoost.Opt, Integer> e : m.entrySet()) b.append(b.length() > 0 ? "|" : "").append(e.getKey().label).append('=').append(e.getValue());
        return b.toString();
    }

    private static Map<FpsBoost.Opt, Integer> read(String s) {
        Map<FpsBoost.Opt, Integer> m = new LinkedHashMap<FpsBoost.Opt, Integer>();
        for (String part : s.split("\\|")) {
            int eq = part.lastIndexOf('=');
            FpsBoost.Opt o = eq <= 0 ? null : opt(part.substring(0, eq));
            if (o == null || !FpsBoost.available(o)) continue;
            try { m.put(o, Integer.parseInt(part.substring(eq + 1))); } catch (NumberFormatException ignored) {}
        }
        return m;
    }

    public static boolean canUndo() { return Settings.getStr(BACKUP, "").length() > 0; }

    /** Puts back every setting from before Auto-Tune. */
    public static int undo() {
        if (running()) stop("undo");
        int n = putBack(read(Settings.getStr(BACKUP, "")));
        FpsBoost.finish();
        Settings.remove(BACKUP);
        Settings.remove("autotune.last");
        Settings.save();
        return n;
    }

    // =================================================================== what you see while it runs

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.ALL || step == Step.IDLE) return;
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution sr = e.resolution;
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
