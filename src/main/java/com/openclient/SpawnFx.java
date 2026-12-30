package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Spawn Effects: when you join a world or server, a game starts or you respawn, you arrive with a show (made with the same tools as the kill effects).
 *
 * The camera looks at you from the front until you are there (about a second), then you are back in first person and the
 * last lights fade away. Anything you do (walk, click, jump, open a menu) and any hit
 * ends it at once, so it is never in the way. It is ONLY a picture on your screen: your player does not move, nothing is
 * sent to the server and nobody else sees it.
 */
public class SpawnFx {
    static final String[] NAMES = {"Superhero Landing", "Lightning Strike", "Portal Step", "UFO Drop-Off", "Hologram Build", "Sakura Swirl", "Random", "Elevator", "Summoning Circle", "Paper Plane"};
    static final String[] WHEN = {"Every time I spawn in", "Game start and respawn", "Only game start", "Only respawn"};
    /** At this picture you have arrived: back to your own view, and the lights fade away. */
    static final int[] REAL = {34, 23, 45, 65, 43, 72, 49, 46, 52};

    private static KillFx.Show show;                  // the one that is playing
    private static boolean hidden = false;            // the effect shows you right now, so the real you is not drawn
    private static int savedView = 0, slot = 0;
    private static long startedAt = 0L, graceUntil = 0L;
    private static double sx, sy, sz;
    private static boolean landing = false, fresh = false;      // landing: not on the ground yet, the effect comes along; fresh: not one picture drawn yet
    private static long lastFrame = 0L;

    // waiting for the right moment
    private static long until = 0L, readyAt = 0L;     // until 0 = not waiting
    private static boolean needJump = false, again = false, dead = false, joined = false, joining = false;     // joined: a new world, not looked at yet; joining: waiting because of that
    private static double ax, ay, az;
    private static int still = 0;

    // joining: servers move you, change your slot or open a screen in the first moments. That must not cost you the effect.
    private static boolean owed = false;              // you joined and have not seen it yet
    private static int tries = 0;
    private static String why = "";                   // what we are waiting for (for the log)

    private static void log(String s) { System.out.println("[OpenClient] spawn effect: " + s); }
    private static Object world = null;

    static boolean playing() { return show != null; }

    /** True while the effect draws you, so the real player (and his shadow) must not be drawn. */
    static boolean hides(Entity e) { return hidden && e == Minecraft.getMinecraft().thePlayer && Minecraft.getMinecraft().currentScreen == null; }

    private static boolean on() { Module m = Registry.spawnFx; return m != null && m.isOn(); }

    // =================================================================== when

    /** "The game starts in 1 second!": plays as soon as the server has put you on your island. */
    static void gameStarts() { if (on() && Registry.spawnFx.getI("when") != 3) arm(true, 6000L); }

    /** You are back after dying. */
    static void respawned() { if (on() && Registry.spawnFx.getI("when") != 2) arm(false, 4000L); }

    private static void arm(boolean jump, long wait) {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        long now = System.currentTimeMillis();
        if (p == null || show != null || now - startedAt < 3000L) return;
        needJump = jump; again = !jump; joining = false;
        ax = p.posX; ay = p.posY; az = p.posZ;
        until = now + wait; readyAt = 0L; still = 0;
    }

    private static double far(EntityPlayerSP p, double x, double y, double z) {
        double a = p.posX - x, b = p.posY - y, c = p.posZ - z;
        return Math.sqrt(a * a + b * b + c * c);
    }

    /** Standing on the ground, alive and not a ghost that waits to respawn. */
    private static boolean ready(Minecraft mc, EntityPlayerSP p) {
        return (p.onGround || joining) && p.getHealth() > 0f && !p.isDead && (joining || !p.isInvisible()) && !p.isRiding() && !p.isPlayerSleeping() && !p.isSpectator()
                && (joining || !p.capabilities.isFlying) && (joining || !p.capabilities.allowFlying || p.capabilities.isCreativeMode) && mc.currentScreen == null && !(needJump && far(p, ax, ay, az) < 6.0);
    }

    /** You are doing something: the effect must not be in your way. */
    private static boolean busy(Minecraft mc) {
        GameSettings g = mc.gameSettings;
        return g.keyBindForward.isKeyDown() || g.keyBindBack.isKeyDown() || g.keyBindLeft.isKeyDown() || g.keyBindRight.isKeyDown() || g.keyBindJump.isKeyDown() || g.keyBindSneak.isKeyDown()
                || g.keyBindAttack.isKeyDown() || g.keyBindUseItem.isKeyDown() || g.keyBindDrop.isKeyDown() || Registry.freeLook != null && Registry.freeLook.isOn() && Keys.down(Registry.freeLook.getI("key"));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        try { tick(mc); }
        catch (Throwable e) { stop(mc); until = 0L; Knives.logOnce("spawn effect", e); }
    }

    private static void tick(Minecraft mc) {
        EntityPlayerSP p = mc.thePlayer;
        long now = System.currentTimeMillis();
        if (mc.theWorld != world) { world = mc.theWorld; until = 0L; dead = false; stop(mc); startedAt = 0L; joined = mc.theWorld != null; owed = false; tries = 0; }
        if (on()) { KillFx.loadSpawn(); OpenMainMenu.loadSkin(); if (mc.theWorld == null) KillFx.warm(); }                                                  // already in the menus, so it is there when you join
        if (p == null || mc.theWorld == null) { stop(mc); return; }
        if (show != null) {
            if (landing) {
                sx = p.posX; sy = p.posY; sz = p.posZ;
                if (p.onGround || now - startedAt > 1500L) landing = false;
            }
            boolean mine = now > graceUntil && busy(mc);                               // you did something yourself
            if (owed && !mine && now - startedAt < 1500L) {                            // the server is still setting you up: go along with it
                slot = p.inventory.currentItem;
                if (far(p, sx, sy, sz) > 0.6) { show.x = sx = p.posX; show.y = sy = p.posY; show.z = sz = p.posZ; landing = !p.onGround; }
            }
            double d = far(p, sx, sy, sz);
            boolean done = KillFx.frame(show) >= show.real;
            String end = done ? "finished" : mine ? "you moved or clicked" : !KillFx.alive(show) ? "it was cleared" : mc.currentScreen != null ? "a screen opened: " + mc.currentScreen.getClass().getSimpleName()
                    : p.hurtTime > 0 ? "you got hit" : p.getHealth() <= 0f ? "you died" : d > 0.6 ? "you were moved" : mc.gameSettings.thirdPersonView != 2 ? "the camera was changed"
                    : p.inventory.currentItem != slot ? "you changed the slot" : Emotes.showsFront() ? "an emote" : null;
            if (end != null) {
                log("stopped, " + end);
                stop(mc);
                if (done || mine) owed = false;
                else if (owed && ++tries < 5) {                                        // not your doing: play it again as soon as it can
                    startedAt = 0L;
                    arm(false, 15000L);
                    joining = until != 0L;
                    return;
                }
                if (d > 3.0 && again && now - startedAt < 1500L) {                     // the server moved you a moment later: play it there
                    startedAt = 0L;
                    arm(false, 2000L);
                    again = false;
                }
            }
        }
        if (!on()) { until = 0L; dead = false; joined = false; return; }
        if (joined) {                                                                  // a new world, a server or a lobby: as soon as you can see it
            joined = false;
            if (Registry.spawnFx.getI("when") == 0) { arm(false, 30000L); joining = owed = until != 0L; }
        }
        if (p.getHealth() <= 0f) dead = true;                                          // the normal way to die (not Bed Wars)
        else if (dead) { dead = false; respawned(); }
        if (until == 0L) return;
        if (now > until) { until = 0L; if (joining) log("did not play, waited too long for: " + why); return; }
        if (!ready(mc, p)) {
            still = 0; readyAt = 0L;
            why = mc.currentScreen != null ? "the screen " + mc.currentScreen.getClass().getSimpleName() : p.isRiding() ? "riding" : p.isSpectator() ? "spectator" : "you to be ready";
            return;
        }
        if (readyAt == 0L) readyAt = now;
        if (now - readyAt > (joining ? 3000L : 600L)) { until = 0L; owed = false; log("did not play, " + (busy(mc) ? "you were already moving" : "it was not loaded yet")); return; }                              // you are already running: leave you alone
        if (busy(mc) || Emotes.showsFront()) { still = 0; return; }
        if (joining || ++still >= 2) { if (start(mc, p, 0L)) until = 0L; }             // joining: right away, on the first picture of the world
    }

    // =================================================================== playing

    private static boolean start(Minecraft mc, EntityPlayerSP p, long grace) {
        KillFx.Show s = KillFx.playSpawn(Registry.spawnFx, p);
        if (s == null) return false;
        show = s;
        startedAt = System.currentTimeMillis();
        graceUntil = startedAt + grace;
        sx = p.posX; sy = p.posY; sz = p.posZ;
        slot = p.inventory.currentItem;
        savedView = mc.gameSettings.thirdPersonView;
        mc.gameSettings.thirdPersonView = 2;
        landing = !p.onGround;
        fresh = true;
        log("started, " + s.e.name + (joining ? " (joined)" : ""));
        return true;
    }

    private static void stop(Minecraft mc) {
        hidden = false;
        if (show == null) return;
        if (KillFx.frame(show) >= show.real && Minecraft.getMinecraft().theWorld != null) KillFx.fade(show); else KillFx.end(show);      // you arrived: the lights fade; you skipped it: gone at once
        show = null;
        if (mc.gameSettings.thirdPersonView == 2 && !Emotes.showsFront()) mc.gameSettings.thirdPersonView = savedView;      // you pressed F5 yourself: that stays
    }

    /** The Test button. */
    static void test() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return;
        mc.displayGuiScreen(null);
        stop(mc);
        if (Emotes.showsFront()) return;
        KillFx.readSpawn();
        start(mc, mc.thePlayer, 350L);                                                 // the click on the button does not count
    }

    /** Decided once per picture, so there is never a moment with two of you or none. */
    @SubscribeEvent
    public void onFrame(TickEvent.RenderTickEvent ev) {
        if (ev.phase != TickEvent.Phase.START) return;
        long now = System.currentTimeMillis();
        if (show != null) {                                                            // a world that is still loading can stutter: the effect waits instead of skipping ahead
            if (fresh) { fresh = false; show.start = now; }
            else if (now - lastFrame > 70L) show.start += now - lastFrame - 30L;
            if (KillFx.frame(show) >= show.real) { stop(Minecraft.getMinecraft()); owed = false; log("finished"); }        // you are there: back to your own view on this very picture
        }
        lastFrame = now;
        hidden = show != null && KillFx.alive(show) && KillFx.frame(show) < show.real;
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (show != null && p != null) p.renderYawOffset = p.prevRenderYawOffset = p.rotationYaw;     // the real you stands the same way
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onPlayer(RenderPlayerEvent.Pre e) {
        if (hides(e.entityPlayer)) e.setCanceled(true);
    }

    static boolean hidden() { return hidden; }

    /** You are still falling onto the ground: the effect moves along with you. */
    static boolean follows(KillFx.Show s) { return landing && s == show; }
}
