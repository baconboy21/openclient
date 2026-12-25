package com.openclient;

import com.openclient.compat.EnumChatFormatting;
import com.openclient.compat.Gui;
import com.openclient.compat.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Game helpers that read the chat and the screen on your own PC:
 * Kill Sounds, Auto /who, Auto GL, Respawn Beep, Session Stats, W-Tap Trainer, Hotbar Numbers and Photo Mode.
 * Nothing here talks to any website.
 */
public final class GameEvents {
    private GameEvents() {}

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    // ---- session stats (since you started the game) ----
    public static int kills, finals, deaths, finalDeaths, beds, wins, losses, games;

    public static void resetStats() { kills = finals = deaths = finalDeaths = beds = wins = losses = games = 0; }

    private static Object world;            // the world we last saw (a new world = a new game)
    private static int lastState = 0;       // Bed Wars: 0 none, 1 waiting, 2 playing
    private static long inGameAt = 0L;
    private static boolean resultCounted = false;
    private static long whoAt = 0L;
    private static boolean whoDone = false;
    private static long glAt = 0L;
    private static boolean glDone = false;
    /** When you joined the current world (for the pause menu's session time). */
    public static long joinedAt = System.currentTimeMillis();

    // ---- W-tap trainer ----
    private static boolean sawStop = false;
    private static long lastFightHit = 0L;
    public static int wtapGood, wtapTotal, wtapResult = -1;   // result: 1 good, 0 no reset, 2 not sprinting
    public static long wtapAt = 0L;

    // ---- photo mode ----
    private static boolean photo = false, hidSet = false;
    private static int snap = 0;            // ticks until the clean screenshot is taken
    private static boolean snapHid = false;

    // ====================================================== chat

    /** Every chat line (from the chat mixin), as plain text. */
    public static void onChat(String plain) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || !QolMods.onHypixel() || plain == null) return;
        String t = plain.trim();

        // Auto /who: Hypixel says this right before every game starts
        if (t.equals("The game starts in 1 second!") && !glDone && Registry.autoGg != null && Registry.autoGg.isOn() && Registry.autoGg.getB("gl")) {
            glDone = true;
            glAt = System.currentTimeMillis() + 1000L + (long) (Registry.autoGg.getF("gldelay") * 1000f);
        }
        if (t.equals("The game starts in 1 second!") && !whoDone && Registry.autoWho != null && Registry.autoWho.isOn()) {
            if (!Registry.autoWho.getB("bwonly") || StatsOverlay.bedwarsState() != 0) {
                whoDone = true;
                whoAt = System.currentTimeMillis() + 1000L + (long) (Registry.autoWho.getF("delay") * 1000f);
            }
        }

        // Respawn Beep: "You will respawn in 5 seconds!" / "You have respawned!"
        if (t.startsWith("You will respawn in ")) {
            try {
                int n = Integer.parseInt(t.substring(20).split(" ")[0]);
                if (n >= 1 && n <= 30) respawnIn(n);
            } catch (NumberFormatException ignored) {}
        } else if (t.equals("You have respawned!")) {
            if (respawnAt != 0L) { respawnAt = 0L; beepBack(); }
            SpawnFx.respawned();
        }

        // Lobby Music: pause the music when a game starts
        if (t.equals("The game starts in 1 second!")) { musicGameStart(); SpawnFx.gameStarts(); }

        if (StatsOverlay.bedwarsState() != 2) return;     // the rest is only for Bed Wars games
        String me = mc.getSession().getUsername();

        // beds: "BED DESTRUCTION > Blue Bed was destroyed by Name!"
        if (t.startsWith("BED DESTRUCTION >")) {
            bedChat(t.contains("Your Bed"));
            String last = lastWord(t);
            if (last.equalsIgnoreCase(me)) {
                beds++;
                ding("beds");
            }
            return;
        }

        // kills and deaths: "Victim was killed by Killer." (+ " FINAL KILL!")
        if (t.indexOf(':') >= 0) return;                    // someone talking, not a kill message
        boolean fin = t.endsWith("FINAL KILL!");
        if (fin) t = t.substring(0, t.length() - "FINAL KILL!".length()).trim();
        if (!t.endsWith(".")) return;
        t = t.substring(0, t.length() - 1);
        if (t.endsWith("reconnected") || t.endsWith("disconnected")) return;
        String[] w = t.split(" ");
        if (w.length < 2 || !NAME.matcher(w[0]).matches()) return;

        if (w[0].equalsIgnoreCase(me)) {                    // I died
            KillStreak.death();
            if (fin) finalDeaths++; else { deaths++; if (respawnAt == 0L) respawnIn(5); }
            return;
        }
        for (int i = 1; i < w.length; i++) {                // am I named as the killer?
            if (clean(w[i]).equalsIgnoreCase(me)) {
                KillFx.onKill(w[0], fin);
                KillStreak.kill();
                if (fin) { finals++; ding("finals"); }
                else { kills++; ding("kills"); }
                return;
            }
        }
    }

    // ====================================================== Respawn Beep

    private static long respawnAt = 0L;
    private static int beeped = 99;

    private static void respawnIn(int n) {
        respawnAt = System.currentTimeMillis() + n * 1000L;
        beeped = 99;
    }

    private static void beep(float pitch) {
        Module m = Registry.respawnBeep;
        if (m == null || !m.isOn()) return;
        KillAudio.pling(m.getF("volume") / 100f, pitch);
    }

    private static void beepBack() {
        Module m = Registry.respawnBeep;
        if (m != null && m.isOn() && m.getB("back")) beep(2f);
    }

    private static void respawnTick() {
        if (respawnAt == 0L) return;
        long left = respawnAt - System.currentTimeMillis();
        if (left <= 0L) { respawnAt = 0L; beepBack(); SpawnFx.respawned(); return; }
        int sec = (int) ((left + 999L) / 1000L);
        if (sec <= 3 && sec < beeped) { beeped = sec; beep(1f); }
    }

    // ====================================================== Bed Break Sounds

    private static final String BED_MINE = "entity.wither.death", BED_OTHER = "entity.ender_dragon.growl";
    private static long bedSoundAt = 0L, bedChatAt = 0L;
    private static boolean bedChatMine = false;

    /** Hypixel's bed sounds, played at your Master volume instead of the Hostile Creatures slider. True = ours plays instead. */
    public static boolean onSound(String id, float pitch) {
        boolean mine = id.equals(BED_MINE), other = id.equals(BED_OTHER);
        if (!mine && !other) return false;
        Module m = Registry.bedSounds;
        if (m == null || !m.isOn() || Minecraft.real().player == null || !QolMods.onHypixel()) return false;
        bedSoundAt = System.currentTimeMillis();
        bedChatAt = 0L;
        playBed(mine, pitch);
        return true;
    }

    private static void playBed(boolean mine, float pitch) {
        Module m = Registry.bedSounds;
        if (m == null || !m.isOn() || !m.getB(mine ? "mine" : "others")) return;
        KillAudio.playVanilla(mine ? BED_MINE : BED_OTHER, m.getF("volume") / 100f, pitch);
    }

    /** A bed message in chat: if Hypixel's own sound doesn't arrive, we play it ourselves. */
    private static void bedChat(boolean mine) {
        if (System.currentTimeMillis() - bedSoundAt < 1500L) return;
        bedChatAt = System.currentTimeMillis() + 700L;
        bedChatMine = mine;
    }

    private static void bedTick() {
        if (bedChatAt == 0L || System.currentTimeMillis() < bedChatAt) return;
        bedChatAt = 0L;
        if (System.currentTimeMillis() - bedSoundAt > 1500L) playBed(bedChatMine, 1f);
    }

    /** The Test button: your bed sound, then the other one. */
    public static void testBedSounds() {
        playBed(true, 1f);
        new java.util.Timer(true).schedule(new java.util.TimerTask() {
            public void run() { Minecraft.real().execute(() -> playBed(false, 1f)); }
        }, 2200L);
    }

    // ====================================================== Lobby Music (in the Media Player)

    private static boolean musicPausedByUs = false;
    private static long musicPauseAt = 0L;

    private static boolean lobbyMusic() {
        Module m = Registry.mediaHud;
        return m != null && m.isOn() && m.getB("lobbymusic");
    }

    /** "The game starts in 1 second!": pause your music a second later, when the game really starts. */
    private static void musicGameStart() {
        if (lobbyMusic()) musicPauseAt = System.currentTimeMillis() + 1000L;
    }

    private static void musicTick(boolean newWorld) {
        if (!lobbyMusic()) { musicPausedByUs = false; musicPauseAt = 0L; return; }
        MediaPlayer.want();                                 // keep the music helper running
        if (musicPauseAt != 0L && System.currentTimeMillis() >= musicPauseAt) {
            musicPauseAt = 0L;
            if (MediaPlayer.playing) { MediaPlayer.send("pause"); musicPausedByUs = true; }
        }
        if (newWorld && musicPausedByUs) {                  // back in a lobby (a new world): play again
            musicPausedByUs = false;
            MediaPlayer.send("play");
        }
    }

    private static String lastWord(String s) {
        String[] w = s.split(" ");
        return clean(w[w.length - 1]);
    }

    /** "Name's" / "Name!" / "Name." -> "Name" */
    private static String clean(String s) {
        String c = s.replaceAll("[^A-Za-z0-9_']", "");
        if (c.endsWith("'s")) c = c.substring(0, c.length() - 2);
        return c.replace("'", "");
    }

    /** Plays the Kill Sounds sound if that kind of event is switched on. */
    private static void ding(String kind) {
        Module m = Registry.killSound;
        if (m == null || !m.isOn() || !m.getB(kind)) return;
        KillAudio.play(m);
    }

    /** Plays the chosen sound once, for the "Test" button. */
    public static void testSound() { KillAudio.play(Registry.killSound); }

    /** Every hit you land (called from OpenClient after the combo counter goes up). */
    public static void onHit() {
        Minecraft mc = Minecraft.getMinecraft();
        try {
            Module cs = Registry.comboSound;
            if (cs != null && cs.isOn() && Elements.combo >= Math.round(cs.getF("min"))) KillAudio.playCombo(cs, Elements.combo);

            long now = System.currentTimeMillis();
            boolean fight = now - lastFightHit < 2000L;           // the first hit of a fight has nothing to compare with
            lastFightHit = now;
            if (fight && mc.thePlayer != null) {
                if (!mc.thePlayer.isSprinting()) wtapResult = 2;
                else if (sawStop) { wtapResult = 1; wtapGood++; }
                else wtapResult = 0;
                if (wtapResult != 2) wtapTotal++;
                wtapAt = now;
                Module wt = Registry.wtap;
                if (wt != null && wt.isOn() && wt.getB("sound") && wtapResult == 1) KillAudio.click(0.3f, 1.8f);
            }
            sawStop = false;
        } catch (Throwable ignored) {}
    }

    // ====================================================== every tick

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.client.Minecraft real = Minecraft.real();
        try {
            boolean newWorld = real.level != world && real.level != null;
            if (real.level != world) {
                if (world == null && real.level != null) joinedAt = System.currentTimeMillis();
                respawnAt = 0L;
                world = real.level;
                glDone = false; glAt = 0L; lastState = 0; resultCounted = false; whoDone = false; whoAt = 0L;
            }
            if (real.level == null || real.player == null) return;
            if (real.player.getHealth() <= 0f) KillStreak.death();
            respawnTick();
            bedTick();
            musicTick(newWorld && musicPauseAt == 0L);

            if (glAt != 0L && System.currentTimeMillis() >= glAt) {
                glAt = 0L;
                String msg = Registry.autoGg.getS("glmsg").trim();
                if (Registry.autoGg.isOn() && msg.length() > 0) G.sendChat(msg);
            }
            if (!G.forward() || G.back()) sawStop = true;

            if (whoAt != 0L && System.currentTimeMillis() >= whoAt) {
                whoAt = 0L;
                if (Registry.autoWho.isOn()) G.sendChat("/who");
            }

            if (QolMods.onHypixel()) {
                int st = StatsOverlay.bedwarsState();
                if (st == 2) {
                    if (lastState == 1) games++;
                    inGameAt = System.currentTimeMillis();
                }
                lastState = st;
                if (!resultCounted && System.currentTimeMillis() - inGameAt < 60000L) result();
            }

            photoKeys(real);
        } catch (Throwable ignored) {}
    }

    /** The big VICTORY! / GAME OVER! title at the end of a Bed Wars game. */
    private static void result() {
        net.minecraft.network.chat.Component t = ((com.openclient.mixin.GuiAccess) Minecraft.real().gui).oc$title();
        if (t == null) return;
        String p = EnumChatFormatting.getTextWithoutFormattingCodes(t.getString());
        if (p == null || p.isEmpty()) return;
        p = p.toUpperCase();
        if (p.contains("VICTORY")) { wins++; resultCounted = true; MoreFx.onWin(); }
        else if (p.contains("GAME OVER")) { losses++; resultCounted = true; }
    }

    // ====================================================== hotbar (numbers and Disable Hotbar Scrolling marks)

    /** Drawn right after Minecraft's hotbar. */
    public static void drawHotbar(int sw, int sh) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        int left = sw / 2 - 90;
        Module lock = Registry.hotbarLock;
        if (lock != null && lock.isOn() && lock.getB("marks")) {
            for (int i = 0; i < 9; i++) {
                if (!MiscMods.slotSkipped(i)) continue;
                int x = left + i * 20 + 2, y = sh - 19;
                Gui.drawRect(x, y, x + 16, y + 16, 0x55FF2222);
                Gui.drawRect(x, y + 17, x + 16, y + 19, 0xFFFF4040);
                mc.fontRendererObj.drawStringWithShadow("x", x + 11, y + 8, 0xFFFF6060);
            }
        }
        Module m = Registry.hotbarNums;
        if (m == null || !m.isOn()) return;
        float k = m.getF("size");
        int top = sh - 19;
        int sel = mc.thePlayer.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            int col = (i == sel && m.getB("selected")) ? m.color("selcol") : m.color("color");
            com.openclient.compat.GlStateManager.pushMatrix();
            com.openclient.compat.GlStateManager.translate(left + i * 20 + 2, top, 0f);
            com.openclient.compat.GlStateManager.scale(k, k, 1f);
            mc.fontRendererObj.drawString(slotKey(i), 0f, 0f, col, m.getB("shadow"));
            com.openclient.compat.GlStateManager.popMatrix();
        }
    }

    /** The key you set for this hotbar slot in Minecraft's Controls, kept short ("1", "Q", "M4", "LSh"). */
    static String slotKey(int i) {
        try {
            int code = OpenClient.keyOf(Minecraft.real().options.keyHotbarSlots[i]);
            if (code == 0) return "";
            if (code < 0) return "M" + (code + 101);                         // mouse buttons
            String n = Keys.name(code);
            if (n == null || n.isEmpty()) return "";
            if (n.startsWith("NUMPAD")) return "N" + n.substring(6);
            if (n.equals("LSHIFT") || n.equals("RSHIFT")) return n.charAt(0) + "Sh";
            if (n.equals("LCONTROL") || n.equals("RCONTROL")) return n.charAt(0) + "Ct";
            if (n.equals("LMENU") || n.equals("RMENU")) return n.charAt(0) + "Alt";
            if (n.equals("GRAVE")) return "`";
            return n.length() > 3 ? n.substring(0, 3) : n;
        } catch (Throwable t) {
            return String.valueOf(i + 1);
        }
    }

    // ====================================================== Simple F3

    /** Draws the short F3 screen when Simple F3 is on. True = Minecraft's own one is skipped. */
    public static boolean simpleF3(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        Module m = Registry.simpleF3;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (m == null || !m.isOn() || mc.player == null || mc.level == null) return false;
        if (!mc.getDebugOverlay().showDebugScreen()) return false;   // only while F3 is open
        com.openclient.compat.Gfx.begin(g);
        try {
            net.minecraft.world.entity.Entity p = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
            net.minecraft.core.BlockPos pos = p.blockPosition();
            List<String> l = new ArrayList<String>();
            l.add("FPS: " + mc.getFps());
            l.add(String.format(java.util.Locale.US, "XYZ: %.1f / %.1f / %.1f", p.getX(), p.getY(), p.getZ()));
            l.add("Block: " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            float yaw = net.minecraft.util.Mth.wrapDegrees(p.getYRot());
            net.minecraft.core.Direction f = p.getDirection();
            String axis = f == net.minecraft.core.Direction.NORTH ? "-Z" : f == net.minecraft.core.Direction.SOUTH ? "+Z" : f == net.minecraft.core.Direction.WEST ? "-X" : "+X";
            String dir = f.getName().substring(0, 1).toUpperCase() + f.getName().substring(1);
            l.add(String.format(java.util.Locale.US, "Facing: %s (%s)  %.1f", dir, axis, yaw));
            try {
                l.add("Biome: " + mc.level.getBiome(pos).unwrapKey().map(k -> k.identifier().getPath().replace('_', ' ')).orElse("?"));
            } catch (Throwable ignored) {}
            if (m.getB("light")) l.add("Light: " + mc.level.getMaxLocalRawBrightness(pos));
            if (m.getB("ping") && !mc.isLocalServer()) l.add("Ping: " + G.ping() + "ms");
            if (m.getB("time")) {
                long day = mc.level.getDefaultClockTime();
                long t = (day + 6000L) % 24000L;   // 0 = 6:00 in the morning
                l.add(String.format("Time: %d:%02d (day %d)", t / 1000L, (t % 1000L) * 60L / 1000L, day / 24000L + 1));
            }
            int y = 2;
            for (String s : l) {
                int w = mc.font.width(s);
                Gui.drawRect(1, y - 1, 2 + w + 1, y + 8, 0x90505050);
                Minecraft.getMinecraft().fontRendererObj.drawString(s, 2, y, 0xFFE0E0E0);
                y += 9;
            }
        } catch (Throwable ignored) {
        } finally {
            com.openclient.compat.Gfx.end();
        }
        return true;
    }

    // ====================================================== photo mode

    public static boolean photoOn() { return photo; }

    private static void photoKeys(net.minecraft.client.Minecraft mc) {
        Module m = Registry.photoMode;
        if (m == null) return;
        boolean free = mc.gui.screen() == null;
        if (Keys.pressed("photomode.toggle", m.getI("key")) && free && m.isOn()) {
            photo = !photo;
            if (!photo) Minecraft.getMinecraft().addChat("\u00a7bPhoto mode off.");
        }
        if (photo && (!m.isOn() || mc.level == null)) photo = false;
        if (photo) {
            if (!mc.gui.hud.isHidden()) { com.openclient.G.hideHud(true); hidSet = true; }
        } else if (hidSet && snap == 0) {
            com.openclient.G.hideHud(false);
            hidSet = false;
        }
        if (Keys.pressed("photomode.snap", m.getI("snap")) && free && m.isOn() && snap == 0) {
            snapHid = !mc.gui.hud.isHidden();
            com.openclient.G.hideHud(true);
            snap = 2;                       // wait a frame or two so the HUD is gone, then take it
        }
        if (m.isOn() && free && mc.level != null && Keys.pressed("photomode.hires", m.getI("hires"))) bigShot(mc, m.getI("hiresize") == 0 ? 1440 : 2160);
        if (snap > 0 && --snap == 0) {
            try {
                net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.gameRenderer.mainRenderTarget(), msg -> mc.execute(() -> {
                    mc.gui.hud.getChat().addClientSystemMessage(msg);
                    Extras.afterScreenshot();
                }));
            } catch (Throwable ignored) {}
            if (snapHid) com.openclient.G.hideHud(false);
            snapHid = false;
        }
    }

    /** High quality screenshot: the world is drawn once more, bigger than your screen (without the HUD and your hand). */
    static void bigShot(net.minecraft.client.Minecraft mc, int h) {
        com.mojang.blaze3d.platform.Window win = mc.getWindow();
        com.mojang.blaze3d.pipeline.RenderTarget rt = mc.gameRenderer.mainRenderTarget();
        int ow = win.getWidth(), oh = win.getHeight(), w = Math.round(h * (ow / (float) Math.max(1, oh)));
        boolean hid = mc.gui.hud.isHidden();
        try {
            com.openclient.G.hideHud(true);
            bigNow = true;
            win.setWidth(w); win.setHeight(h);
            mc.gameRenderer.resize(w, h);
            mc.gameRenderer.update(net.minecraft.client.DeltaTracker.ONE);
            mc.gameRenderer.extract(net.minecraft.client.DeltaTracker.ONE, true);
            mc.gameRenderer.renderLevel();
            mc.gameRenderer.gameRenderState().guiRenderState.reset();
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, rt, msg -> mc.execute(() -> {
                mc.gui.hud.getChat().addClientSystemMessage(msg);
                Extras.afterScreenshot();
            }));
        } catch (Throwable t) {
            Knives.logOnce("big screenshot", t);
            Minecraft.getMinecraft().addChat("Couldn't take the big screenshot on this PC. Try 2K instead of 4K.");
        } finally {
            bigNow = false;
            com.openclient.G.hideHud(hid);
            win.setWidth(ow); win.setHeight(oh);
            mc.gameRenderer.resize(ow, oh);
        }
    }
    private static boolean bigNow = false;

    /** Photo Mode with "hide name tags": no names above players while it is on (or while a clean screenshot is taken). */
    public static boolean hideTags() {
        Module m = Registry.photoMode;
        return m != null && (photo || snap > 0 || bigNow) && m.getB("nametags");
    }

    // ====================================================== W-Tap Trainer HUD

    public static class WTap extends TextHud {
        public WTap() {
            super("wtap", "W-Tap Trainer", false, 0.45f, 0.62f);
            cat("Mechanic");
            bool("stats", "Show how many were good", true);
            bool("sound", "Little click on a good W-tap", false);
            num("hide", "Hide after (seconds without hitting)", 2f, 30f, 1f, 5f);
            action("reset", "Start counting from zero", "Reset", new Runnable() {
                public void run() { wtapGood = 0; wtapTotal = 0; wtapResult = -1; }
            });
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            List<String> out = new ArrayList<String>();
            int r = preview ? 1 : wtapResult;
            if (!preview && (r < 0 || System.currentTimeMillis() - wtapAt > getF("hide") * 1000f)) return null;
            out.add(r == 1 ? "W-tap: " + Palette.goodCode() + "\u2714 Good" : r == 0 ? "W-tap: " + Palette.badCode() + "\u2718 No reset" : "W-tap: \u00a7e- Not sprinting");
            int g = preview ? 7 : wtapGood, t = preview ? 10 : wtapTotal;
            if (getB("stats") && t > 0) out.add("Good: " + g + "/" + t + " (" + Math.round(100f * g / t) + "%)");
            return out;
        }
    }

    // ====================================================== Session Stats HUD

    public static class SessionStats extends TextHud {
        public SessionStats() {
            super("sessionstats", "Session Stats", false, 0.01f, 0.30f);
            cat("Server");
            bool("bwonly", "Only show in Bed Wars", false);
            section("SHOW");
            bool("s_kills", "Kills", true);
            bool("s_finals", "Final kills", true);
            bool("s_deaths", "Deaths", false);
            bool("s_beds", "Beds broken", true);
            bool("s_wins", "Wins", true);
            bool("s_games", "Games played", true);
            bool("s_fkdr", "FKDR (final kills / final deaths)", true);
            bool("s_wlr", "Win rate", false);
            action("reset", "Start counting from zero", "Reset", new Runnable() {
                public void run() { resetStats(); }
            });
            section("SETTINGS");
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            if (!preview && getB("bwonly") && StatsOverlay.bedwarsState() == 0) return null;
            int k = preview ? 12 : kills, f = preview ? 9 : finals, d = preview ? 4 : deaths, fd = preview ? 2 : finalDeaths;
            int b = preview ? 3 : beds, wn = preview ? 2 : wins, ls = preview ? 1 : losses, g = preview ? 3 : games;
            List<String> out = new ArrayList<String>();
            if (getB("s_kills")) out.add("Kills: " + k);
            if (getB("s_finals")) out.add("Finals: " + f);
            if (getB("s_deaths")) out.add("Deaths: " + d);
            if (getB("s_beds")) out.add("Beds: " + b);
            if (getB("s_wins")) out.add("Wins: " + wn);
            if (getB("s_games")) out.add("Games: " + g);
            if (getB("s_fkdr")) out.add("FKDR: " + String.format(java.util.Locale.US, "%.2f", fd == 0 ? (float) f : f / (float) fd));
            if (getB("s_wlr")) out.add("Win rate: " + (wn + ls == 0 ? 0 : Math.round(100f * wn / (wn + ls))) + "%");
            return out;
        }
    }

}
