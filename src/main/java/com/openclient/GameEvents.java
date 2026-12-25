package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Game helpers that read the chat and the screen on your own PC:
 * Kill Sounds, Auto /who, Session Stats, Hotbar Numbers and Photo Mode.
 * Nothing here talks to any website.
 */
public class GameEvents {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    // ---- session stats (since you started the game) ----
    public static int kills, finals, deaths, finalDeaths, beds, wins, losses, games;

    public static void resetStats() { kills = finals = deaths = finalDeaths = beds = wins = losses = games = 0; }

    private Object world;            // the world we last saw (a new world = a new game)
    private int ticks = 0;
    private int lastState = 0;       // Bed Wars: 0 none, 1 waiting, 2 playing
    private long inGameAt = 0L;      // last time we saw a Bed Wars game running
    private boolean resultCounted = false;
    private long whoAt = 0L;
    private boolean whoDone = false;
    private long glAt = 0L;
    private boolean glDone = false;
    /** When you joined the current world (for the pause menu's session time). */
    public static long joinedAt = System.currentTimeMillis();

    // ---- W-tap trainer ----
    private static boolean sawStop = false;     // let go of W (or pressed S) since the last hit
    private static long lastFightHit = 0L;
    public static int wtapGood, wtapTotal, wtapResult = -1;   // result: 1 good, 0 no reset, 2 not sprinting
    public static long wtapAt = 0L;

    // ---- photo mode ----
    private static boolean photo = false;
    private boolean hidSet = false;  // photo mode is the one hiding the HUD
    private int snap = 0;            // 1 = take a clean screenshot this frame
    private boolean snapHid = false;
    private static boolean hideTags = false;

    // ====================================================== chat

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public void onChat(ClientChatReceivedEvent e) {
        if (e.message == null || e.type == 2) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || !QolMods.onHypixel(mc)) return;
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(e.message.getUnformattedText());
        if (plain == null) return;
        String t = plain.trim();

        // Auto /who: Hypixel says this right before every game starts
        if (t.equals("The game starts in 1 second!") && !glDone && Registry.autoGg != null && Registry.autoGg.isOn() && Registry.autoGg.getB("gl")) {
            glDone = true;
            glAt = System.currentTimeMillis() + 1000L + (long) (Registry.autoGg.getF("gldelay") * 1000f);
        }
        if (t.equals("The game starts in 1 second!") && !whoDone && Registry.autoWho != null && Registry.autoWho.isOn()) {
            if (!Registry.autoWho.getB("bwonly") || StatsOverlay.bedwarsState(mc) != 0) {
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
            if (respawnAt != 0L) { respawnAt = 0L; beepBack(mc); }
            SpawnFx.respawned();
        }

        // Lobby Music: pause the music when a game starts
        if (t.equals("The game starts in 1 second!")) { musicGameStart(); SpawnFx.gameStarts(); }

        if (StatsOverlay.bedwarsState(mc) != 2) return;     // the rest is only for Bed Wars games
        String me = mc.thePlayer.getName();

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

    /** You respawn in n seconds: beep at 3, 2 and 1. */
    private static void respawnIn(int n) {
        respawnAt = System.currentTimeMillis() + n * 1000L;
        beeped = 99;
    }

    private static void beep(Minecraft mc, float pitch) {
        Module m = Registry.respawnBeep;
        if (m == null || !m.isOn() || mc.thePlayer == null) return;
        if (!KillAudio.playVanilla("note.pling", m.getF("volume") / 100f, pitch)) mc.thePlayer.playSound("note.pling", m.getF("volume") / 100f, pitch);
    }

    private static void beepBack(Minecraft mc) {
        Module m = Registry.respawnBeep;
        if (m != null && m.isOn() && m.getB("back")) beep(mc, 2f);
    }

    private static void respawnTick(Minecraft mc) {
        if (respawnAt == 0L) return;
        long left = respawnAt - System.currentTimeMillis();
        if (left <= 0L) { respawnAt = 0L; beepBack(mc); SpawnFx.respawned(); return; }
        int sec = (int) ((left + 999L) / 1000L);                // 3, 2, 1
        if (sec <= 3 && sec < beeped) { beeped = sec; beep(mc, 1f); }
    }

    // ====================================================== Bed Break Sounds

    private static final String BED_MINE = "mob.wither.death", BED_OTHER = "mob.enderdragon.growl";
    private static long bedSoundAt = 0L;          // last time Hypixel sent a bed sound
    private static long bedChatAt = 0L;           // a bed message we may still need a sound for
    private static boolean bedChatMine = false;

    /**
     * Hypixel's bed sounds are Minecraft "hostile mob" sounds, so they were silent with the Hostile Creatures slider
     * at 0. We take them over and play them at your Master volume instead (no double sound when the slider is up).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSound(PlaySoundEvent e) {
        if (e.name == null || e.result == null) return;
        boolean mine = e.name.equals(BED_MINE), other = e.name.equals(BED_OTHER);
        if (!mine && !other) return;
        Module m = Registry.bedSounds;
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || !m.isOn() || mc.thePlayer == null || !QolMods.onHypixel(mc)) return;
        float pitch = 1f;
        try { pitch = e.result.getPitch(); } catch (Throwable ignored) {}
        e.result = null;                                         // ours plays instead
        bedSoundAt = System.currentTimeMillis();
        bedChatAt = 0L;
        playBed(mine, pitch);
    }

    private static void playBed(boolean mine, float pitch) {
        Module m = Registry.bedSounds;
        if (m == null || !m.isOn() || !m.getB(mine ? "mine" : "others")) return;
        Minecraft mc = Minecraft.getMinecraft();
        String n = mine ? BED_MINE : BED_OTHER;
        float vol = m.getF("volume") / 100f;
        if (!KillAudio.playVanilla(n, vol, pitch) && mc.thePlayer != null) mc.thePlayer.playSound(n, vol, pitch);
    }

    /** A bed message in chat: if Hypixel's own sound doesn't arrive, we play it ourselves. */
    private static void bedChat(boolean mine) {
        if (System.currentTimeMillis() - bedSoundAt < 1500L) return;   // the sound already came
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
            public void run() {
                Minecraft.getMinecraft().addScheduledTask(new Runnable() { public void run() { playBed(false, 1f); } });
            }
        }, 2200L);
    }

    // ====================================================== Lobby Music (in the Media Player)

    private static boolean musicPausedByUs = false;
    private static long musicPauseAt = 0L;

    private static boolean lobbyMusic() {
        Module m = Registry.mediaHud;
        return m != null && m.isOn() && m.getB("lobbymusic");
    }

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
    public static void onHit(Minecraft mc) {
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
                if (wt != null && wt.isOn() && wt.getB("sound") && wtapResult == 1) mc.thePlayer.playSound("random.click", 0.3f, 1.8f);
            }
            sawStop = false;
        } catch (Throwable ignored) {}
    }

    // ====================================================== every tick

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            boolean newWorld = mc.theWorld != world && mc.theWorld != null;
            if (mc.theWorld != world) {                     // joined a new world (new game or lobby)
                if (world == null && mc.theWorld != null) joinedAt = System.currentTimeMillis();
                respawnAt = 0L;
                world = mc.theWorld;
                glDone = false;
                glAt = 0L;
                lastState = 0;
                resultCounted = false;
                whoDone = false;
                whoAt = 0L;
            }
            if (ticks++ % 20 == 0) HudThemes.tick();
            if (mc.theWorld == null || mc.thePlayer == null) return;
            if (mc.thePlayer.getHealth() <= 0f) KillStreak.death();
            respawnTick(mc);
            bedTick();
            musicTick(newWorld && musicPauseAt == 0L);

            if (glAt != 0L && System.currentTimeMillis() >= glAt) {
                glAt = 0L;
                String msg = Registry.autoGg.getS("glmsg").trim();
                if (Registry.autoGg.isOn() && msg.length() > 0) mc.thePlayer.sendChatMessage(msg);
            }
            if (!mc.gameSettings.keyBindForward.isKeyDown() || mc.gameSettings.keyBindBack.isKeyDown()) sawStop = true;

            if (whoAt != 0L && System.currentTimeMillis() >= whoAt) {
                whoAt = 0L;
                if (Registry.autoWho.isOn()) mc.thePlayer.sendChatMessage("/who");
            }

            if (QolMods.onHypixel(mc)) {
                int st = StatsOverlay.bedwarsState(mc);
                if (st == 2) {
                    if (lastState == 1) games++;            // waiting lobby -> game: a new game started
                    inGameAt = System.currentTimeMillis();
                }
                lastState = st;
                if (!resultCounted && System.currentTimeMillis() - inGameAt < 60000L) result(mc);
            }

            photoKeys(mc);
        } catch (Throwable ignored) {}
    }

    /** The big VICTORY! / GAME OVER! title at the end of a Bed Wars game. */
    private void result(Minecraft mc) {
        String title;
        try {
            title = (String) ReflectionHelper.getPrivateValue(GuiIngame.class, mc.ingameGUI, "displayedTitle", "field_175201_x");
        } catch (Throwable t) {
            return;
        }
        if (title == null || title.isEmpty()) return;
        String p = EnumChatFormatting.getTextWithoutFormattingCodes(title);
        if (p == null) return;
        p = p.toUpperCase();
        if (p.contains("VICTORY")) { wins++; resultCounted = true; MoreFx.onWin(); }
        else if (p.contains("GAME OVER")) { losses++; resultCounted = true; }
    }

    // ====================================================== hotbar numbers

    @SubscribeEvent
    public void onHotbar(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.HOTBAR) return;
        Module m = Registry.hotbarNums;
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || !m.isOn() || mc.thePlayer == null) return;
        float k = m.getF("size");
        int left = e.resolution.getScaledWidth() / 2 - 90, top = e.resolution.getScaledHeight() - 19;
        int sel = mc.thePlayer.inventory.currentItem;
        GlStateManager.disableDepth();
        for (int i = 0; i < 9; i++) {
            int col = (i == sel && m.getB("selected")) ? m.color("selcol") : m.color("color");
            GlStateManager.pushMatrix();
            GlStateManager.translate(left + i * 20 + 2, top, 300f);
            GlStateManager.scale(k, k, 1f);
            mc.fontRendererObj.drawString(slotKey(mc, i), 0f, 0f, col, m.getB("shadow"));
            GlStateManager.popMatrix();
        }
        GlStateManager.enableDepth();
    }

    /** The key you set for this hotbar slot in Minecraft's Controls, kept short ("1", "Q", "M4", "LSh"). */
    static String slotKey(Minecraft mc, int i) {
        try {
            int code = mc.gameSettings.keyBindsHotbar[i].getKeyCode();
            if (code == 0) return "";                                   // no key set for this slot
            String n = net.minecraft.client.settings.GameSettings.getKeyDisplayString(code);
            if (n == null || n.isEmpty()) return "";
            if (n.startsWith("Button ")) return "M" + n.substring(7);     // mouse buttons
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

    @SubscribeEvent
    public void onDebug(RenderGameOverlayEvent.Pre e) {
        if (e.type != RenderGameOverlayEvent.ElementType.DEBUG) return;
        Module m = Registry.simpleF3;
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || !m.isOn() || mc.thePlayer == null || mc.theWorld == null) return;
        e.setCanceled(true);                                         // our short one instead of the wall of text
        try {
            net.minecraft.entity.Entity p = mc.getRenderViewEntity() != null ? mc.getRenderViewEntity() : mc.thePlayer;
            net.minecraft.util.BlockPos pos = new net.minecraft.util.BlockPos(p.posX, p.getEntityBoundingBox().minY, p.posZ);
            List<String> l = new ArrayList<String>();
            l.add("FPS: " + Minecraft.getDebugFPS());
            l.add(String.format(java.util.Locale.US, "XYZ: %.1f / %.1f / %.1f", p.posX, p.getEntityBoundingBox().minY, p.posZ));
            l.add("Block: " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            float yaw = net.minecraft.util.MathHelper.wrapAngleTo180_float(p.rotationYaw);
            net.minecraft.util.EnumFacing f = p.getHorizontalFacing();
            String axis = f == net.minecraft.util.EnumFacing.NORTH ? "-Z" : f == net.minecraft.util.EnumFacing.SOUTH ? "+Z" : f == net.minecraft.util.EnumFacing.WEST ? "-X" : "+X";
            String dir = f.getName().substring(0, 1).toUpperCase() + f.getName().substring(1);
            l.add(String.format(java.util.Locale.US, "Facing: %s (%s)  %.1f", dir, axis, yaw));
            if (mc.theWorld.isBlockLoaded(pos)) l.add("Biome: " + mc.theWorld.getBiomeGenForCoords(pos).biomeName);
            if (m.getB("light") && mc.theWorld.isBlockLoaded(pos)) l.add("Light: " + mc.theWorld.getChunkFromBlockCoords(pos).getLightSubtracted(pos, 0));
            if (m.getB("ping") && !mc.isIntegratedServerRunning() && mc.getNetHandler() != null) {
                net.minecraft.client.network.NetworkPlayerInfo pi = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
                if (pi != null) l.add("Ping: " + pi.getResponseTime() + "ms");
            }
            if (m.getB("time")) {
                long t = (mc.theWorld.getWorldTime() + 6000L) % 24000L;   // 0 = 6:00 in the morning
                l.add(String.format("Time: %d:%02d (day %d)", t / 1000L, (t % 1000L) * 60L / 1000L, mc.theWorld.getWorldTime() / 24000L + 1));
            }
            int y = 2;
            for (String s : l) {
                int w = mc.fontRendererObj.getStringWidth(s);
                net.minecraft.client.gui.Gui.drawRect(1, y - 1, 2 + w + 1, y + 8, 0x90505050);
                mc.fontRendererObj.drawString(s, 2, y, 0xE0E0E0);
                y += 9;
            }
        } catch (Throwable ignored) {}
    }

    // ====================================================== photo mode

    public static boolean photoOn() { return photo; }

    private void photoKeys(Minecraft mc) {
        Module m = Registry.photoMode;
        if (m == null) return;
        boolean free = mc.currentScreen == null;
        if (Keys.pressed("photomode.toggle", m.getI("key")) && free && m.isOn()) {
            photo = !photo;
            if (!photo) chat(mc, "§bPhoto mode off.");
        }
        if (photo && (!m.isOn() || mc.theWorld == null)) photo = false;
        if (photo) {
            if (!mc.gameSettings.hideGUI) { mc.gameSettings.hideGUI = true; hidSet = true; }
        } else if (hidSet) {
            mc.gameSettings.hideGUI = false;
            hidSet = false;
        }
        hideTags = photo && m.getB("nametags") || TikTok.hidesTags();
        if (Keys.pressed("photomode.snap", m.getI("snap")) && free && m.isOn() && snap == 0) snap = 1;
    }

    @SubscribeEvent
    public void onRender(TickEvent.RenderTickEvent e) {
        if (snap == 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) { snap = 0; return; }
        if (e.phase == TickEvent.Phase.START) {
            snapHid = !mc.gameSettings.hideGUI;
            mc.gameSettings.hideGUI = true;
            hideTags = Registry.photoMode.getB("nametags");
        } else {
            try {
                IChatComponent msg = ScreenShotHelper.saveScreenshot(mc.mcDataDir, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
                if (snapHid) mc.gameSettings.hideGUI = false;
                hideTags = photo && Registry.photoMode.getB("nametags");
                if (msg != null) { mc.ingameGUI.getChatGUI().printChatMessage(msg); Extras.afterScreenshot(); }
            } catch (Throwable t) {
                if (snapHid) mc.gameSettings.hideGUI = false;
            }
            snapHid = false;
            snap = 0;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onTags(RenderLivingEvent.Specials.Pre e) {
        if (hideTags) e.setCanceled(true);
    }

    private static void chat(Minecraft mc, String s) {
        try { mc.ingameGUI.getChatGUI().printChatMessage(new net.minecraft.util.ChatComponentText(s)); } catch (Throwable ignored) {}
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
            if (!preview && getB("bwonly") && StatsOverlay.bedwarsState(mc) == 0) return null;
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
