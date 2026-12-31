package com.openclient;

import com.openclient.compat.*;
import java.util.List;

public final class Extras {
    private Extras() {}

    // ====================================================== HUD: Duels Opponent

    private static net.minecraft.world.entity.player.Player opponent(Minecraft mc) {
        for (net.minecraft.world.entity.player.Player p : Minecraft.real().level.players()) {
            if (p == mc.thePlayer || p.getUUID() == null || p.getUUID().version() != 4) continue;
            if (Minecraft.real().getConnection() == null || Minecraft.real().getConnection().getPlayerInfo(p.getUUID()) == null) continue;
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
        protected java.util.List<String> lines(Minecraft mc, boolean preview) {
            java.util.List<String> out = new java.util.ArrayList<String>();
            if (preview) { out.add("Opponent: §cHerobrine"); out.add("Wins: 4210  WLR: 2.84"); out.add("Winstreak: 12 (best 57)"); return out; }
            if (mc.theWorld == null || !QolMods.onHypixel()) return null;
            java.util.List<String> side = StatsOverlay.sidebarLines(mc);
            if (side.isEmpty() || !side.get(0).toUpperCase().contains("DUELS")) return null;
            net.minecraft.world.entity.player.Player o = opponent(mc);
            if (o == null) return null;
            out.add("Opponent: " + o.getScoreboardName());
            if (!HypixelData.hasKey()) { out.add("§7Needs your Hypixel key (Stats Overlay)"); return out; }
            com.google.gson.JsonObject s = HypixelData.get(o.getUUID());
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
        protected java.util.List<String> lines(Minecraft mc, boolean preview) {
            java.util.List<String> out = new java.util.ArrayList<String>();
            if (preview) {
                out.add("§6[24✯] §fHerobrine  §7K §f8200  §7W §f1900  §7KDR §f3.10");
                out.add("§7[7✯] §fAlex  §7K §f430  §7W §f60  §7KDR §f0.92");
                return out;
            }
            if (mc.theWorld == null || !QolMods.onHypixel()) return null;
            java.util.List<String> side = StatsOverlay.sidebarLines(mc);
            if (side.isEmpty() || !side.get(0).toUpperCase().contains("SKYWARS")) return null;
            boolean tab = Keys.down(OpenClient.keyOf(Minecraft.real().options.keyPlayerList));
            boolean waiting = sideHas(mc, "PLAYERS:") || sideHas(mc, "WAITING") || sideHas(mc, "STARTING IN");
            int when = getI("when");
            if (!(when == 2 || tab || (when == 0 && waiting))) return null;
            if (!HypixelData.hasKey()) { out.add("SkyWars Overlay: §7needs your Hypixel key (Stats Overlay)"); return out; }
            final java.util.List<Object[]> rows = new java.util.ArrayList<Object[]>();
            for (net.minecraft.client.multiplayer.PlayerInfo i : G.tabPlayers()) {
                java.util.UUID id = G.infoId(i);
                if (id == null || id.version() != 4) continue;
                com.google.gson.JsonObject s = HypixelData.get(id);
                String name = i.getProfile().name();
                if (s == null) { rows.add(new Object[]{-1f, "§7[?] §f" + name + " §7looking up..."}); continue; }
                if (s == HypixelData.NICK) { rows.add(new Object[]{1e9f, Palette.badCode() + "NICK §f" + name}); continue; }
                int lvl = HypixelData.skywarsLevel(HypixelData.num(s, "SkyWars", "skywars_experience"));
                int k = HypixelData.num(s, "SkyWars", "kills"), d = HypixelData.num(s, "SkyWars", "deaths"), wn = HypixelData.num(s, "SkyWars", "wins");
                float kdr = k / (float) Math.max(1, d);
                String lc = lvl >= 20 ? "§6" : lvl >= 10 ? "§e" : "§7";
                rows.add(new Object[]{kdr * kdr * Math.max(1, lvl), lc + "[" + lvl + "✯] §f" + name + "  §7K §f" + k + "  §7W §f" + wn
                        + "  §7KDR §f" + String.format(java.util.Locale.US, "%.2f", kdr)});
            }
            java.util.Collections.sort(rows, new java.util.Comparator<Object[]>() {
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
        protected java.util.List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return list("Goals: §cRed 3 §7- §9Blue 2", "Your goals: 2");
            if (mc.theWorld == null || !QolMods.onHypixel()) return null;
            if (!sideHas(mc, "BRIDGE")) return null;
            int red = -1, blue = -1;
            String mine = null;
            for (String raw : StatsOverlay.sidebarRaw(mc)) {
                String plain = com.openclient.compat.EnumChatFormatting.getTextWithoutFormattingCodes(raw);
                if (plain == null) continue;
                String t = plain.trim();
                if (t.startsWith("[R]") || t.toUpperCase().startsWith("RED")) red = dots(raw);
                else if (t.startsWith("[B]") || t.toUpperCase().startsWith("BLUE")) blue = dots(raw);
                else if (t.toUpperCase().startsWith("GOALS:")) mine = t.substring(6).trim();
            }
            if (red < 0 && blue < 0) return null;
            java.util.List<String> out = new java.util.ArrayList<String>();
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

    public static String baseBenchNote = "";

    // ====================================================== FPS Benchmark
    private static long benchStart = 0L, lastFrameNs = 0L;
    private static final java.util.List<Float> benchFrames = new java.util.ArrayList<Float>();

    /** The FPS Benchmark is now Smooth Score (SmoothScore.java). */
    public static void startBench() { SmoothScore.startFromMenu(); }

    private static void oldBench() {
        if (Minecraft.real().level == null) {
            Registry.benchmark.note = baseBenchNote + " Join a world first, then press Start.";
            return;
        }
        benchFrames.clear();
        benchStart = System.currentTimeMillis();
        lastFrameNs = 0L;
        Minecraft.getMinecraft().displayGuiScreen(null);
        chat("FPS test started: play or look around normally for 30 seconds.");
    }

    /** Every frame (from the HUD). */
    public static void frame() {
        if (benchStart == 0L) return;                       // the old test: only if something still starts it
        long now = System.nanoTime();
        if (benchStart != 0L && lastFrameNs != 0L) {
            benchFrames.add((now - lastFrameNs) / 1e6f);
            if (System.currentTimeMillis() - benchStart >= 30000L) finishBench();
        }
        lastFrameNs = now;
    }

    private static void finishBench() {
        benchStart = 0L;
        if (benchFrames.size() < 10) return;
        java.util.List<Float> f = new java.util.ArrayList<Float>(benchFrames);
        float total = 0f;
        for (float v : f) total += v;
        java.util.Collections.sort(f);
        float avg = 1000f * f.size() / Math.max(1f, total);
        float p99 = f.get(Math.min(f.size() - 1, (int) (f.size() * 0.99f)));
        float worst = f.get(f.size() - 1);
        String res = String.format(java.util.Locale.US, "Average %d FPS, lowest 1%% %d FPS, worst frame %d FPS.", Math.round(avg), Math.round(1000f / p99), Math.round(1000f / worst));
        chat("FPS test done: " + res);
        Registry.benchmark.note = baseBenchNote + " Last test: " + res;
    }

    // ====================================================== Borderless Window
    private static boolean borderApplied = false;

    private static void borderless() {
        Module m = Registry.borderless;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        boolean full = mc.getWindow().isFullscreen();
        boolean want = m != null && m.isOn() && !full;
        if (want == borderApplied) return;
        borderApplied = want;
        long h = org.lwjgl.glfw.GLFW.glfwGetCurrentContext();
        if (h == 0L) return;
        if (want) {
            long mon = org.lwjgl.glfw.GLFW.glfwGetPrimaryMonitor();
            org.lwjgl.glfw.GLFWVidMode vm = org.lwjgl.glfw.GLFW.glfwGetVideoMode(mon);
            if (vm == null) return;
            org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(h, org.lwjgl.glfw.GLFW.GLFW_DECORATED, org.lwjgl.glfw.GLFW.GLFW_FALSE);
            org.lwjgl.glfw.GLFW.glfwSetWindowPos(h, 0, 0);
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(h, vm.width(), vm.height());
        } else {
            // Borderless turned off (by you or by loading a profile): go to real fullscreen, so the game never pops out of full screen.
            org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(h, org.lwjgl.glfw.GLFW.GLFW_DECORATED, org.lwjgl.glfw.GLFW.GLFW_TRUE);
            if (!full) mc.getWindow().toggleFullScreen();
        }
    }

    // ====================================================== Sound Mixer
    /** How loud this sound may be (1 = normal), from Sound Mixer. path = the sound's name, like "entity.generic.explode". */
    public static float soundVolume(String path) {
        Module m = Registry.soundMixer;
        if (m == null || !m.isOn() || path == null) return 1f;
        String n = path;
        String opt = n.endsWith(".step") ? "steps"
                : (n.startsWith("entity.") && (n.endsWith(".hurt") || n.endsWith(".death") || n.contains(".attack."))) ? "hits"
                : (n.equals("entity.generic.explode") || n.equals("entity.tnt.primed") || n.startsWith("entity.firework_rocket.") || n.equals("entity.ghast.shoot")) ? "boom"
                : (n.equals("entity.arrow.shoot") || n.equals("entity.arrow.hit") || n.equals("entity.arrow.hit_player")) ? "bows"
                : (n.startsWith("block.") && (n.endsWith(".break") || n.endsWith(".place") || n.endsWith(".hit"))) ? "blocks"
                : (n.equals("entity.generic.eat") || n.equals("entity.player.burp") || n.equals("entity.generic.drink")) ? "eat"
                : n.startsWith("block.fire.") ? "fire"
                : null;
        if (opt == null) return 1f;
        return Math.max(0f, Math.min(1f, m.getF(opt) / 100f));
    }

    private static void chat(String s) { Minecraft.getMinecraft().addChat("\u00a7b[OpenClient] \u00a7f" + s); }

    private static long lastQuestCheck = 0L;
    private static final long[] macroAt = new long[12];
    private static long copyAt = 0L, copyAfter = 0L;
    private static float lastYaw, lastPitch;
    private static double lastX, lastZ;
    private static long lastActive = System.currentTimeMillis();

    /** Every game tick (from OpenClient): Skip Front View, AFK Status, Quest Reminder, Chat Macros, Auto-Copy Screenshots. */
    public static void tick() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        try { borderless(); } catch (Throwable ignored) {}
        if (mc.level == null || mc.player == null) return;
        boolean free = mc.screen == null;

        // Skip Front View: F5 goes first person -> behind you -> first person
        if (Registry.skipFront != null && Registry.skipFront.isOn() && !Emotes.showsFront() && !SpawnFx.playing() && mc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT)
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);

        // AFK: any turning, walking, clicking or menu counts as being here
        net.minecraft.client.player.LocalPlayer p = mc.player;
        if (p.getYRot() != lastYaw || p.getXRot() != lastPitch || p.getX() != lastX || p.getZ() != lastZ
                || !free || Mouse.isButtonDown(0) || Mouse.isButtonDown(1)) lastActive = System.currentTimeMillis();
        lastYaw = p.getYRot(); lastPitch = p.getXRot(); lastX = p.getX(); lastZ = p.getZ();

        // Quest Reminder: once a day, the first time you are in a Bed Wars lobby
        if (System.currentTimeMillis() - lastQuestCheck > 3000L) {
            lastQuestCheck = System.currentTimeMillis();
            Module q = Registry.questReminder;
            if (q != null && q.isOn() && QolMods.onHypixel()) {
                java.util.List<String[]> side = G.sidebar();
                String title = side == null ? "" : EnumChatFormatting.getTextWithoutFormattingCodes(side.get(0)[0]).toUpperCase();
                String today = new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date());
                if (title.contains("BED WARS") && StatsOverlay.bedwarsState() == 0 && !today.equals(Settings.getStr("questreminder.day", ""))) {
                    Settings.set("questreminder.day", today);
                    chat("Don't forget your daily Bed Wars quests! Type \u00a7e/quests\u00a7f or talk to the Quest Master in the lobby.");
                }
            }
        }

        // Chat Macros: one message per key press (Hypixel's rule), never repeated on its own
        Module cm = Registry.chatMacros;
        if (cm != null && cm.isOn() && free) {
            String[][] pre = {{"k_rejoin", "/rejoin"}, {"k_lobby", "/l"}, {"k_warp", "/p warp"}, {"k_party", "/chat p"}, {"k_all", "/chat a"}, {"k_gl", "gl"}};
            int slot = 0;
            for (String[] pr : pre) macro(cm, slot++, pr[0], pr[1]);
            for (int i = 1; i <= 5; i++) macro(cm, slot++, "c" + i, cm.getS("m" + i));
        }

        // Auto-Copy: after F2 copy the new picture
        if (Registry.autoCopy != null && Registry.autoCopy.isOn() && Keys.pressed("autocopy.f2", OpenClient.keyOf(mc.options.keyScreenshot))) afterScreenshot();
        if (copyAt != 0L && System.currentTimeMillis() >= copyAt) { copyAt = 0L; copyNewest(); }
    }

    private static void macro(Module cm, int slot, String keyOpt, String msg) {
        int code = cm.getI(keyOpt);
        if (!Keys.pressed("macro." + keyOpt, code) || msg == null) return;
        String m = msg.trim();
        if (m.isEmpty() || System.currentTimeMillis() - macroAt[slot] < 1000L) return;     // at most once a second each
        macroAt[slot] = System.currentTimeMillis();
        G.sendChat(m);
    }

    /** AFK Status: no turning, walking or clicking for the picked number of minutes. */
    public static boolean afk() {
        Module m = Registry.afkStatus;
        return m != null && m.isOn() && Minecraft.real().level != null
                && System.currentTimeMillis() - lastActive > (long) (m.getF("minutes") * 60000f);
    }

    /** A screenshot was just taken: copy it in a moment (when the file is fully saved). */
    public static void afterScreenshot() {
        if (Registry.autoCopy == null || !Registry.autoCopy.isOn()) return;
        copyAfter = System.currentTimeMillis() - 1500L;
        copyAt = System.currentTimeMillis() + 900L;
    }

    private static void copyNewest() {
        java.io.File[] fs = new java.io.File(Minecraft.getMinecraft().mcDataDir, "screenshots").listFiles();
        if (fs == null) return;
        java.io.File best = null;
        for (java.io.File f : fs) if (f.isFile() && f.getName().toLowerCase().endsWith(".png") && f.lastModified() >= copyAfter && (best == null || f.lastModified() > best.lastModified())) best = f;
        if (best == null) return;
        final java.io.File f = best;
        final boolean tell = Registry.autoCopy.getB("tell");
        new Thread(() -> {
            if (GalleryScreen.copyToClipboard(f) && tell) Minecraft.getMinecraft().execute(() -> chat("Screenshot copied. Paste it in Discord or anywhere."));
        }, "OpenClient auto copy").start();
    }
}
