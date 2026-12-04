package com.openclient;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.ITickableSound;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * More OpenClient features: Skip Front View, Crosshair in F5, Quest Reminder, Chat Macros, Auto-Copy Screenshots,
 * high quality (2K / 4K) screenshots, FPS Benchmark, AFK Status, Borderless Window, Sound Mixer, plus the
 * Mouse Trail, Duels Opponent, SkyWars Overlay and Bridge Goals HUD pieces. Everything runs on your own PC;
 * only the Duels / SkyWars stats ask Hypixel, with your own key.
 */
public class Extras {
    private static void chat(String s) {
        Minecraft mc = Minecraft.getMinecraft();
        try { if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("§b[OpenClient] §f" + s)); } catch (Throwable ignored) {}
    }

    // ====================================================== every tick

    private long lastQuestCheck = 0L;
    private final long[] macroAt = new long[12];
    private static long copyAt = 0L, copyAfter = 0L;
    private static boolean hiresPending = false;
    private static float lastYaw, lastPitch;
    private static double lastX, lastZ;
    private static long lastActive = System.currentTimeMillis();
    private boolean borderApplied = false;
    private int savedW = 854, savedH = 480;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        try { borderless(mc); } catch (Throwable ignored) {}
        if (mc.theWorld == null || mc.thePlayer == null) return;
        try { hitParticles(mc); } catch (Throwable ignored) {}
        boolean free = mc.currentScreen == null;

        // Skip Front View: F5 goes first person -> behind you -> first person
        if (Registry.skipFront != null && Registry.skipFront.isOn() && mc.gameSettings.thirdPersonView == 2) mc.gameSettings.thirdPersonView = 0;

        // AFK: any turning, walking, clicking or menu counts as being here
        if (mc.thePlayer.rotationYaw != lastYaw || mc.thePlayer.rotationPitch != lastPitch || mc.thePlayer.posX != lastX || mc.thePlayer.posZ != lastZ
                || !free || org.lwjgl.input.Mouse.isButtonDown(0) || org.lwjgl.input.Mouse.isButtonDown(1)) lastActive = System.currentTimeMillis();
        lastYaw = mc.thePlayer.rotationYaw; lastPitch = mc.thePlayer.rotationPitch; lastX = mc.thePlayer.posX; lastZ = mc.thePlayer.posZ;

        // Quest Reminder: once a day, the first time you are in a Bed Wars lobby
        if (System.currentTimeMillis() - lastQuestCheck > 3000L) {
            lastQuestCheck = System.currentTimeMillis();
            Module q = Registry.questReminder;
            if (q != null && q.isOn() && QolMods.onHypixel(mc)) {
                List<String> side = StatsOverlay.sidebarLines(mc);
                String today = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());
                if (!side.isEmpty() && side.get(0).toUpperCase().contains("BED WARS") && StatsOverlay.bedwarsState(mc) == 0
                        && !today.equals(Settings.getStr("questreminder.day", ""))) {
                    Settings.set("questreminder.day", today);
                    chat("Don't forget your daily Bed Wars quests! Type §e/quests§f or talk to the Quest Master in the lobby.");
                }
            }
        }

        // Chat Macros: one message per key press (Hypixel's rule), never repeated on its own
        Module cm = Registry.chatMacros;
        if (cm != null && cm.isOn() && free) {
            String[][] pre = {{"k_rejoin", "/rejoin"}, {"k_lobby", "/l"}, {"k_warp", "/p warp"}, {"k_party", "/chat p"}, {"k_all", "/chat a"}, {"k_gl", "gl"}};
            int slot = 0;
            for (String[] p : pre) macro(mc, cm, slot++, p[0], p[1]);
            for (int i = 1; i <= 5; i++) macro(mc, cm, slot++, "c" + i, cm.getS("m" + i));
        }

        // Auto-Copy: after F2 (or OpenClient's own screenshot keys) copy the new picture
        if (Registry.autoCopy != null && Registry.autoCopy.isOn() && Keys.pressed("autocopy.f2", mc.gameSettings.keyBindScreenshot.getKeyCode())) afterScreenshot();
        if (copyAt != 0L && System.currentTimeMillis() >= copyAt) { copyAt = 0L; copyNewest(mc); }

        // high quality screenshot key (Photo Mode)
        Module pm = Registry.photoMode;
        if (pm != null && pm.isOn() && free && Keys.pressed("photomode.hires", pm.getI("hires"))) hiresPending = true;
    }

    private void macro(Minecraft mc, Module cm, int slot, String keyOpt, String msg) {
        int code = cm.getI(keyOpt);
        if (!Keys.pressed("macro." + keyOpt, code) || msg == null) return;
        String m = msg.trim();
        if (m.isEmpty() || System.currentTimeMillis() - macroAt[slot] < 1000L) return;     // at most once a second each
        macroAt[slot] = System.currentTimeMillis();
        mc.thePlayer.sendChatMessage(m);
    }

    /** AFK Status: no turning, walking or clicking for the picked number of minutes. */
    public static boolean afk() {
        Module m = Registry.afkStatus;
        return m != null && m.isOn() && Minecraft.getMinecraft().theWorld != null
                && System.currentTimeMillis() - lastActive > (long) (m.getF("minutes") * 60000f);
    }

    // ====================================================== Auto-Copy Screenshots

    /** A screenshot was just taken: copy it in a moment (when the file is fully saved). */
    public static void afterScreenshot() {
        if (Registry.autoCopy == null || !Registry.autoCopy.isOn()) return;
        copyAfter = System.currentTimeMillis() - 1500L;
        copyAt = System.currentTimeMillis() + 900L;
    }

    private static void copyNewest(Minecraft mc) {
        File[] fs = new File(mc.mcDataDir, "screenshots").listFiles();
        if (fs == null) return;
        File best = null;
        for (File f : fs) if (f.isFile() && f.getName().toLowerCase().endsWith(".png") && f.lastModified() >= copyAfter && (best == null || f.lastModified() > best.lastModified())) best = f;
        if (best == null) return;
        final File f = best;
        final boolean tell = Registry.autoCopy.getB("tell");
        new Thread(new Runnable() {
            public void run() {
                if (GalleryScreen.copyToClipboard(f) && tell) Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                    public void run() { chat("Screenshot copied. Paste it in Discord or anywhere."); }
                });
            }
        }, "OpenClient auto copy").start();
    }

    // ====================================================== high quality screenshots, FPS benchmark (every frame)

    private static boolean hiresActive = false, hiresHid = false;
    private static int hiOw, hiOh, hiW, hiH;
    private static long benchStart = 0L, lastFrameNs = 0L;
    private static final List<Float> benchFrames = new ArrayList<Float>();

    @SubscribeEvent
    public void onRender(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase == TickEvent.Phase.START) {
            if (hiresPending && mc.theWorld != null) {
                hiresPending = false;
                try {
                    hiOw = mc.displayWidth; hiOh = mc.displayHeight;
                    hiH = Registry.photoMode.getI("hiresize") == 0 ? 1440 : 2160;
                    hiW = Math.round(hiH * (hiOw / (float) Math.max(1, hiOh)));
                    hiresHid = !mc.gameSettings.hideGUI;
                    mc.gameSettings.hideGUI = true;
                    mc.displayWidth = hiW; mc.displayHeight = hiH;
                    mc.getFramebuffer().createBindFramebuffer(hiW, hiH);
                    mc.entityRenderer.updateShaderGroupSize(hiW, hiH);
                    hiresActive = true;
                } catch (Throwable t) {
                    restoreHires(mc);
                }
            }
            return;
        }
        if (hiresActive) {
            IChatComponent msg = null;
            try { msg = ScreenShotHelper.saveScreenshot(mc.mcDataDir, hiW, hiH, mc.getFramebuffer()); } catch (Throwable ignored) {}
            restoreHires(mc);
            if (msg != null) { mc.ingameGUI.getChatGUI().printChatMessage(msg); afterScreenshot(); }
            else chat("Couldn't take the big screenshot on this PC. Try 2K instead of 4K.");
        }
        // benchmark: time every frame
        long now = System.nanoTime();
        if (benchStart != 0L && lastFrameNs != 0L) {
            benchFrames.add((now - lastFrameNs) / 1e6f);
            if (System.currentTimeMillis() - benchStart >= 30000L) finishBench();
        }
        lastFrameNs = now;
    }

    private static void restoreHires(Minecraft mc) {
        hiresActive = false;
        try {
            mc.displayWidth = hiOw; mc.displayHeight = hiOh;
            mc.getFramebuffer().createBindFramebuffer(hiOw, hiOh);
            mc.entityRenderer.updateShaderGroupSize(hiOw, hiOh);
        } catch (Throwable ignored) {}
        if (hiresHid) mc.gameSettings.hideGUI = false;
        hiresHid = false;
    }

    public static void startBench() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) {
            Registry.benchmark.note = baseBenchNote + " Join a world first, then press Start.";
            return;
        }
        benchFrames.clear();
        benchStart = System.currentTimeMillis();
        lastFrameNs = 0L;
        mc.displayGuiScreen(null);
        chat("FPS test started: play or look around normally for 30 seconds.");
    }

    public static String baseBenchNote = "";

    private static void finishBench() {
        benchStart = 0L;
        if (benchFrames.size() < 10) return;
        List<Float> f = new ArrayList<Float>(benchFrames);
        float total = 0f;
        for (float v : f) total += v;
        Collections.sort(f);
        float avg = 1000f * f.size() / Math.max(1f, total);
        float p99 = f.get(Math.min(f.size() - 1, (int) (f.size() * 0.99f)));
        float worst = f.get(f.size() - 1);
        String res = String.format(java.util.Locale.US, "Average %d FPS, lowest 1%% %d FPS, worst frame %d FPS.", Math.round(avg), Math.round(1000f / p99), Math.round(1000f / worst));
        chat("FPS test done: " + res);
        Registry.benchmark.note = baseBenchNote + " Last test: " + res;
    }

    // ====================================================== Crosshair in F5

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onCrossPre(RenderGameOverlayEvent.Pre e) {
        if (e.type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (Registry.f5Cross != null && Registry.f5Cross.isOn() && mc.gameSettings.thirdPersonView != 0) e.setCanceled(true);   // ours is drawn below
    }

    @SubscribeEvent
    public void onCrossPost(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (Registry.f5Cross == null || !Registry.f5Cross.isOn() || mc.gameSettings.thirdPersonView == 0 || mc.currentScreen != null) return;
        int w = e.resolution.getScaledWidth(), h = e.resolution.getScaledHeight();
        if (Registry.crosshair != null && Registry.crosshair.isOn()) { Crosshair.draw(Registry.crosshair, w / 2f, h / 2f); return; }
        mc.getTextureManager().bindTexture(Gui.icons);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(775, 769, 1, 0);
        GlStateManager.enableAlpha();
        GlStateManager.color(1f, 1f, 1f, 1f);
        mc.ingameGUI.drawTexturedModalRect(w / 2 - 7, h / 2 - 7, 0, 0, 16, 16);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
    }

    // ====================================================== Borderless Window

    private void borderless(Minecraft mc) throws Exception {
        Module m = Registry.borderless;
        boolean want = m != null && m.isOn() && !mc.isFullScreen();
        if (want == borderApplied) return;
        borderApplied = want;
        if (!want && mc.isFullScreen()) {                       // F11 fullscreen took over: leave the window alone, come back after
            System.setProperty("org.lwjgl.opengl.Window.undecorated", "false");
            return;
        }
        DisplayMode desk = Display.getDesktopDisplayMode();
        if (want) {
            savedW = Math.max(320, Display.getWidth());
            savedH = Math.max(240, Display.getHeight());
            System.setProperty("org.lwjgl.opengl.Window.undecorated", "true");
            Display.setDisplayMode(new DisplayMode(desk.getWidth(), desk.getHeight()));
            Display.setLocation(0, 0);
            Display.setResizable(false);
            resize(mc, desk.getWidth(), desk.getHeight());
        } else {
            System.setProperty("org.lwjgl.opengl.Window.undecorated", "false");
            int w = Math.min(savedW, desk.getWidth()), h = Math.min(savedH, desk.getHeight());
            if (w >= desk.getWidth() && h >= desk.getHeight()) { w = 854; h = 480; }
            Display.setDisplayMode(new DisplayMode(w, h));
            Display.setLocation((desk.getWidth() - w) / 2, (desk.getHeight() - h) / 2);
            Display.setResizable(true);
            resize(mc, w, h);
        }
    }

    private static void resize(Minecraft mc, int w, int h) {
        try {
            java.lang.reflect.Method r = ReflectionHelper.findMethod(Minecraft.class, mc, new String[]{"resize", "func_71370_a"}, int.class, int.class);
            r.invoke(mc, w, h);
        } catch (Throwable ignored) {}
    }

    // ====================================================== Sound Mixer

    @SubscribeEvent
    public void onSound(PlaySoundEvent e) {
        Module m = Registry.soundMixer;
        if (m == null || !m.isOn() || e.result == null || e.result instanceof ITickableSound || e.name == null) return;
        String n = e.name;
        String opt = n.startsWith("step.") ? "steps"
                : (n.startsWith("game.") && (n.contains("hurt") || n.contains(".die"))) ? "hits"
                : (n.equals("random.explode") || n.equals("game.tnt.primed") || n.startsWith("fireworks.") || n.equals("mob.ghast.fireball")) ? "boom"
                : (n.equals("random.bow") || n.equals("random.bowhit")) ? "bows"
                : n.startsWith("dig.") ? "blocks"
                : (n.equals("random.eat") || n.equals("random.burp") || n.equals("random.drink")) ? "eat"
                : n.startsWith("fire.") ? "fire"
                : null;
        if (opt == null) return;
        float k = m.getF(opt) / 100f;
        if (k >= 0.999f) return;
        e.result = k <= 0.001f ? null : new Scaled(e.result, k);
    }

    /** The same sound, just quieter. */
    private static final class Scaled implements ISound {
        private final ISound s;
        private final float k;
        Scaled(ISound s, float k) { this.s = s; this.k = k; }
        public ResourceLocation getSoundLocation() { return s.getSoundLocation(); }
        public boolean canRepeat() { return s.canRepeat(); }
        public int getRepeatDelay() { return s.getRepeatDelay(); }
        public float getVolume() { return s.getVolume() * k; }
        public float getPitch() { return s.getPitch(); }
        public float getXPosF() { return s.getXPosF(); }
        public float getYPosF() { return s.getYPosF(); }
        public float getZPosF() { return s.getZPosF(); }
        public AttenuationType getAttenuationType() { return s.getAttenuationType(); }
    }

    // ====================================================== Hit Particles (white spark / off)

    private static java.lang.reflect.Field fxLayersF, emittersF;
    private static boolean fxTried = false;

    /** Runs at the end of every tick, after the game made this tick's particles and before they are drawn. */
    private static void hitParticles(Minecraft mc) throws Exception {
        Module m = Registry.hitParticles;
        if (m == null || !m.isOn() || mc.effectRenderer == null) return;
        if (!fxTried) {                                      // find the particle lists by their type (names change in the real game)
            fxTried = true;
            for (java.lang.reflect.Field f : net.minecraft.client.particle.EffectRenderer.class.getDeclaredFields()) {
                if (f.getType() == List[][].class) { f.setAccessible(true); fxLayersF = f; }
                else if (f.getType() == List.class) { f.setAccessible(true); emittersF = f; }
            }
        }
        if (fxLayersF == null) return;
        boolean off = m.getI("style") == 1;
        if (off && emittersF != null) {
            List<?> em = (List<?>) emittersF.get(mc.effectRenderer);
            if (em != null) em.clear();                     // hit sparks come from these
        }
        List<?>[][] layers = (List<?>[][]) fxLayersF.get(mc.effectRenderer);
        if (layers == null) return;
        for (List<?>[] layer : layers) {
            if (layer == null) continue;
            for (List<?> list : layer) {
                if (list == null || list.isEmpty()) continue;
                java.util.Iterator<?> it = list.iterator();
                while (it.hasNext()) {
                    Object o = it.next();
                    if (!(o instanceof net.minecraft.client.particle.EntityCrit2FX)) continue;
                    if (off) it.remove();
                    else ((net.minecraft.client.particle.EntityCrit2FX) o).setRBGColorF(1f, 1f, 1f);
                }
            }
        }
    }

    // ====================================================== HUD: Duels Opponent

    private static EntityPlayer opponent(Minecraft mc) {
        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p == mc.thePlayer || p.getUniqueID() == null || p.getUniqueID().version() != 4) continue;
            if (mc.getNetHandler() == null || mc.getNetHandler().getPlayerInfo(p.getUniqueID()) == null) continue;
            return p;
        }
        return null;
    }

    private static boolean sideHas(Minecraft mc, String word) {
        for (String s : StatsOverlay.sidebarLines(mc)) if (s.toUpperCase().contains(word)) return true;
        return false;
    }

    public static class Duels extends TextHud {
        public Duels() {
            super("duelsstats", "Duels Opponent", false, 0.70f, 0.05f);
            cat("Server");
            bool("ws", "Show winstreak", true);
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            List<String> out = new ArrayList<String>();
            if (preview) { out.add("Opponent: §cHerobrine"); out.add("Wins: 4210  WLR: 2.84"); out.add("Winstreak: 12 (best 57)"); return out; }
            if (mc.theWorld == null || !QolMods.onHypixel(mc)) return null;
            List<String> side = StatsOverlay.sidebarLines(mc);
            if (side.isEmpty() || !side.get(0).toUpperCase().contains("DUELS")) return null;
            EntityPlayer o = opponent(mc);
            if (o == null) return null;
            out.add("Opponent: " + o.getName());
            if (!HypixelData.hasKey()) { out.add("§7Needs your Hypixel key (Stats Overlay)"); return out; }
            JsonObject s = HypixelData.get(o.getUniqueID());
            if (s == null) { out.add("§7Looking up..."); return out; }
            if (s == HypixelData.NICK) { out.add(Palette.badCode() + "NICKED §7(stats hidden)"); return out; }
            int wins = HypixelData.num(s, "Duels", "wins"), losses = HypixelData.num(s, "Duels", "losses");
            out.add("Wins: " + wins + "  WLR: " + String.format(java.util.Locale.US, "%.2f", wins / (float) Math.max(1, losses)));
            if (getB("ws")) {
                String cur = HypixelData.has(s, "Duels", "current_winstreak") ? String.valueOf(HypixelData.num(s, "Duels", "current_winstreak")) : "hidden";
                out.add("Winstreak: " + cur + " (best " + HypixelData.num(s, "Duels", "best_overall_winstreak") + ")");
            }
            return out;
        }
    }

    // ====================================================== HUD: SkyWars Overlay

    public static class SkyWars extends TextHud {
        public SkyWars() {
            super("skywarsoverlay", "SkyWars Overlay", false, 0.01f, 0.12f);
            cat("Server");
            cycle("when", "When to show it", new String[]{"Waiting lobby, and while holding Tab", "Only while holding Tab", "Whole game"}, 0);
            num("max", "Most players shown", 4f, 16f, 1f, 12f);
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            List<String> out = new ArrayList<String>();
            if (preview) {
                out.add("§6[24✯] §fHerobrine  §7K §f8200  §7W §f1900  §7KDR §f3.10");
                out.add("§7[7✯] §fAlex  §7K §f430  §7W §f60  §7KDR §f0.92");
                return out;
            }
            if (mc.theWorld == null || !QolMods.onHypixel(mc)) return null;
            List<String> side = StatsOverlay.sidebarLines(mc);
            if (side.isEmpty() || !side.get(0).toUpperCase().contains("SKYWARS")) return null;
            boolean tab = Keys.down(mc.gameSettings.keyBindPlayerList.getKeyCode());
            boolean waiting = sideHas(mc, "PLAYERS:") || sideHas(mc, "WAITING") || sideHas(mc, "STARTING IN");
            int when = getI("when");
            if (!(when == 2 || tab || (when == 0 && waiting))) return null;
            if (!HypixelData.hasKey()) { out.add("SkyWars Overlay: §7needs your Hypixel key (Stats Overlay)"); return out; }
            final List<Object[]> rows = new ArrayList<Object[]>();
            for (NetworkPlayerInfo i : mc.getNetHandler().getPlayerInfoMap()) {
                UUID id = i.getGameProfile() == null ? null : i.getGameProfile().getId();
                if (id == null || id.version() != 4) continue;
                JsonObject s = HypixelData.get(id);
                String name = i.getGameProfile().getName();
                if (s == null) { rows.add(new Object[]{-1f, "§7[?] §f" + name + " §7looking up..."}); continue; }
                if (s == HypixelData.NICK) { rows.add(new Object[]{1e9f, Palette.badCode() + "NICK §f" + name}); continue; }
                int lvl = HypixelData.skywarsLevel(HypixelData.num(s, "SkyWars", "skywars_experience"));
                int k = HypixelData.num(s, "SkyWars", "kills"), d = HypixelData.num(s, "SkyWars", "deaths"), wn = HypixelData.num(s, "SkyWars", "wins");
                float kdr = k / (float) Math.max(1, d);
                String lc = lvl >= 20 ? "§6" : lvl >= 10 ? "§e" : "§7";
                rows.add(new Object[]{kdr * kdr * Math.max(1, lvl), lc + "[" + lvl + "✯] §f" + name + "  §7K §f" + k + "  §7W §f" + wn
                        + "  §7KDR §f" + String.format(java.util.Locale.US, "%.2f", kdr)});
            }
            Collections.sort(rows, new Comparator<Object[]>() {
                public int compare(Object[] a, Object[] b) { return Float.compare((Float) b[0], (Float) a[0]); }   // scariest first
            });
            int max = Math.round(getF("max"));
            for (int i = 0; i < rows.size() && i < max; i++) out.add((String) rows.get(i)[1]);
            return out;
        }
    }

    // ====================================================== HUD: Bridge Goals

    public static class Bridge extends TextHud {
        public Bridge() {
            super("bridgegoals", "Bridge Goals", false, 0.45f, 0.05f);
            cat("Server");
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return list("Goals: §cRed 3 §7- §9Blue 2", "Your goals: 2");
            if (mc.theWorld == null || !QolMods.onHypixel(mc)) return null;
            if (!sideHas(mc, "BRIDGE")) return null;
            int red = -1, blue = -1;
            String mine = null;
            for (String raw : StatsOverlay.sidebarRaw(mc)) {
                String plain = net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(raw);
                if (plain == null) continue;
                String t = plain.trim();
                if (t.startsWith("[R]") || t.toUpperCase().startsWith("RED")) red = dots(raw);
                else if (t.startsWith("[B]") || t.toUpperCase().startsWith("BLUE")) blue = dots(raw);
                else if (t.toUpperCase().startsWith("GOALS:")) mine = t.substring(6).trim();
            }
            if (red < 0 && blue < 0) return null;
            List<String> out = new ArrayList<String>();
            out.add("Goals: §cRed " + Math.max(0, red) + " §7- §9Blue " + Math.max(0, blue));
            if (mine != null) out.add("Your goals: " + mine);
            return out;
        }

        /** Counts the goal dots that are colored in (gray ones are goals not scored yet). */
        private static int dots(String raw) {
            int n = 0;
            char color = 'f';
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                if (c == '§' && i + 1 < raw.length()) { color = Character.toLowerCase(raw.charAt(++i)); continue; }
                if ((c == '⬤' || c == '●') && color != '7' && color != '8') n++;
            }
            return n;
        }
    }
}
