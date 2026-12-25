package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * TikTok Recorder: smooth camera moves around you, with one key. It hides the HUD, chat and name tags, turns the effects
 * to High and can show the 9:16 frame, so you only have to film. Everything goes back to how it was when it stops.
 */
public class TikTok {
    static final String[] MOVES = {"Orbit", "Dolly zoom", "Follow", "Low angle", "Spin", "Still", "Drone rise (singleplayer)", "Fly path (singleplayer)"};
    private static final int ORBIT = 0, DOLLY = 1, FOLLOW = 2, LOW = 3, SPIN = 4, STILL = 5, DRONE = 6, FLY = 7;

    private static boolean run = false, stopSoon = false;
    private static int countdown = 0;                       // ticks left before it starts
    private static final List<double[]> path = new ArrayList<double[]>();
    private static Object pathWorld;

    private float baseYaw, camYaw, camPitch, t, clock, addYaw, addPitch, addBody;
    private long last = 0L;
    private int oldView = 0;
    private boolean oldHud = false, shifted = false, dist = false, fovSet = false, swapped = false;
    private float oldFov = 70f;
    private EntityOtherPlayerMP cam;
    private static Field fDist, fDistOld, fView;

    /** Filming right now? (effects go to High, name tags are hidden) */
    static boolean filming() { return run; }
    static boolean hidesTags() { return run && Registry.tiktok.getB("hide"); }

    static void start() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        mc.displayGuiScreen(null);
        if (run || countdown > 0) { stopSoon = true; return; }
        Module m = Registry.tiktok;
        int mv = m.getI("move");
        if (mv >= DRONE && !mc.isSingleplayer()) { say("This move flies away from you, so it only works in singleplayer."); return; }
        if (mv == FLY && points(mc).size() < 2) { say("Fly somewhere and press " + Keys.name(m.getI("point")) + " to set camera spots (2 or more), then press " + Keys.name(m.getI("start")) + "."); return; }
        countdown = 1 + 20 * (int) m.getF("count");
    }

    static void clearPath() { path.clear(); say("Camera path cleared."); }

    private static List<double[]> points(Minecraft mc) {
        if (pathWorld != mc.theWorld) { path.clear(); pathWorld = mc.theWorld; }
        return path;
    }

    private static void say(String s) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI != null) mc.ingameGUI.setRecordPlaying(s, false);
    }

    private static Field field(Class<?> c, String... n) { Field f = ReflectionHelper.findField(c, n); f.setAccessible(true); return f; }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.tiktok;
        if (m == null) return;
        if (mc.thePlayer == null || !m.isOn()) { countdown = 0; if (run) stop(mc); return; }
        boolean free = mc.currentScreen == null;
        if (Keys.pressed("tiktok.start", m.getI("start")) && free) start();
        if (Keys.pressed("tiktok.point", m.getI("point")) && free && m.getI("move") == FLY && !run) {
            if (!mc.isSingleplayer()) say("Fly path only works in singleplayer.");
            else {
                List<double[]> l = points(mc);
                EntityPlayerSP p = mc.thePlayer;
                double yaw = p.rotationYaw;
                if (!l.isEmpty()) { double was = l.get(l.size() - 1)[3]; yaw = was + net.minecraft.util.MathHelper.wrapAngleTo180_double(yaw - was); }   // turn the short way
                l.add(new double[]{p.posX, p.posY, p.posZ, yaw, p.rotationPitch});
                say("Camera spot " + l.size() + " set." + (l.size() < 2 ? " Set at least one more." : " Press " + Keys.name(m.getI("start")) + " to film."));
            }
        }
        if (countdown > 0) {
            if (stopSoon) { stopSoon = false; countdown = 0; say("Stopped."); return; }
            if (countdown > 1 && (countdown - 1) % 20 == 0) mc.thePlayer.playSound("note.pling", 0.5f, 1f);
            if (--countdown == 0) begin(mc);
        }
        if (run && (stopSoon || m.getF("length") > 0.5f && clock >= m.getF("length") || mc.thePlayer.isDead)) stop(mc);
        stopSoon = false;
    }

    private void begin(Minecraft mc) {
        EntityPlayerSP p = mc.thePlayer;
        run = true;
        last = 0L;
        t = clock = 0f;
        baseYaw = camYaw = p.rotationYaw;
        camPitch = p.rotationPitch;
        oldView = mc.gameSettings.thirdPersonView;
        oldHud = mc.gameSettings.hideGUI;
        mc.gameSettings.thirdPersonView = 1;
        if (Registry.tiktok.getB("hide")) mc.gameSettings.hideGUI = true;
    }

    private void stop(Minecraft mc) {
        run = false;
        after(mc);
        distance(mc, 4f);
        mc.gameSettings.thirdPersonView = oldView;
        mc.gameSettings.hideGUI = oldHud;
        cam = null;
        say("Done filming.");
    }

    private void distance(Minecraft mc, float d) {
        try {
            if (fDist == null) {
                fDist = field(EntityRenderer.class, "thirdPersonDistance", "field_78490_B");
                fDistOld = field(EntityRenderer.class, "thirdPersonDistanceTemp", "field_78491_C");
            }
            fDist.setFloat(mc.entityRenderer, d);
            fDistOld.setFloat(mc.entityRenderer, d);
        } catch (Throwable t) { Knives.logOnce("camera distance", t); }
    }

    private static float soft(float k) { k = Math.max(0f, Math.min(1f, k)); return k * k * (3f - 2f * k); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRender(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase == TickEvent.Phase.END) {
            after(mc);
            return;
        }
        Module m = Registry.tiktok;
        EntityPlayerSP p = mc.thePlayer;
        if (!run || p == null || mc.theWorld == null) return;
        long now = System.nanoTime();
        float dt = last == 0L || mc.isGamePaused() ? 0f : Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        clock += dt;
        float pt = e.renderTickTime, sp = m.getF("speed") / 100f, sm = m.getF("smooth") / 100f;
        float ramp = m.getB("ramp") ? 0.22f + 1.6f * soft((float) (0.5 + 0.9 * Math.sin(clock * 1.55)) ) : 1f;          // fast, then slow motion
        t += dt * sp * ramp * soft(clock / (0.25f + 1.6f * sm));                                                      // starts softly
        if (mc.currentScreen == null && mc.inGameHasFocus) look(mc, p, m.getB("lockmouse"));

        int mv = m.getI("move");
        float dir = m.getI("dir") == 1 ? -1f : 1f, far = m.getF("dist"), tilt = m.getF("tilt"), yaw, pitch = tilt;
        if (!mc.isSingleplayer()) far = Math.min(far, 4f);                                      // on servers never further than normal F5
        float fov = -1f, body = 0f;
        float real = p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * pt;
        switch (mv) {
            case ORBIT: yaw = baseYaw + 180f + dir * 45f * t; break;
            case DOLLY: {
                yaw = baseYaw + 180f;
                float w = (float) (0.5 - 0.5 * Math.cos(t * 1.1)), near = Math.min(far, 2.2f), d = near + (Math.max(far, mc.isSingleplayer() ? 7f : 4f) - near) * w;
                fov = (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(100) / 2) * near / d));
                far = d;
                break;
            }
            case FOLLOW: {
                float k = 1f - (float) Math.exp(-dt * (9f - 7.8f * sm));
                camYaw += net.minecraft.util.MathHelper.wrapAngleTo180_float(real - camYaw) * k;
                yaw = camYaw;
                break;
            }
            case LOW:
                yaw = baseYaw + 180f + dir * 22f * (float) Math.sin(t * 0.7f);
                pitch = -(float) Math.toDegrees(Math.asin(Math.min(0.85f, 1.3f / Math.max(1.6f, far))));
                break;
            case SPIN: yaw = baseYaw + 180f; body = dir * 120f * t; break;
            case DRONE: {
                float k = soft(t / 9f);
                yaw = baseYaw + dir * 14f * t; pitch = 8f + 72f * k; far = far + 20f * k;
                break;
            }
            case FLY: fly(mc, p); return;
            default: yaw = baseYaw + 180f; break;
        }
        pitch = Math.max(-89f, Math.min(89f, pitch));
        distance(mc, far); dist = true;
        if (fov > 0f) { oldFov = mc.gameSettings.fovSetting; mc.gameSettings.fovSetting = fov; fovSet = true; }
        addYaw = yaw - real;
        addPitch = pitch - (p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * pt);
        addBody = body;
        shift(p, 1f);
        shifted = true;
    }

    /** Your mouse still turns you while you film (or does nothing, when it is locked). Read here so the camera does not shake. */
    private void look(Minecraft mc, EntityPlayerSP p, boolean lock) {
        int dx = org.lwjgl.input.Mouse.getDX(), dy = org.lwjgl.input.Mouse.getDY();
        if (lock) return;
        float f = mc.gameSettings.mouseSensitivity * 0.6f + 0.2f, g = f * f * f * 8f;
        p.setAngles(dx * g, dy * g * (mc.gameSettings.invertMouse ? -1 : 1));
    }

    private void shift(EntityPlayerSP p, float k) {
        p.rotationYaw += addYaw * k; p.prevRotationYaw += addYaw * k;
        p.rotationPitch += addPitch * k; p.prevRotationPitch += addPitch * k;
        p.renderYawOffset += addBody * k; p.prevRenderYawOffset += addBody * k;
        p.rotationYawHead += addBody * k; p.prevRotationYawHead += addBody * k;
    }

    /** While your own character is drawn, its head must look where YOU look, not where the camera looks. */
    static TikTok me;
    public TikTok() { me = this; }
    static void model(EntityPlayerSP p, boolean before) {
        if (me == null || !me.shifted) return;
        float d = before ? -me.addPitch : me.addPitch;
        p.rotationPitch += d; p.prevRotationPitch += d;
    }

    /** Everything back, right after the picture was drawn: the game itself never notices the camera. */
    private void after(Minecraft mc) {
        if (shifted && mc.thePlayer != null) shift(mc.thePlayer, -1f);
        shifted = false;
        if (fovSet) mc.gameSettings.fovSetting = oldFov;
        fovSet = false;
        if (swapped) view(mc, mc.thePlayer);
        swapped = false;
    }

    private void view(Minecraft mc, Entity to) {
        try {
            if (fView == null) fView = field(Minecraft.class, "renderViewEntity", "field_175622_Z");
            fView.set(mc, to);
        } catch (Throwable t) { Knives.logOnce("camera path", t); }
    }

    private static double curve(double a, double b, double c, double d, double t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    private void fly(Minecraft mc, EntityPlayerSP p) {
        List<double[]> l = points(mc);
        if (l.size() < 2) { stopSoon = true; return; }
        double at = Math.min(l.size() - 1.0001, t / 2.4), u = at - (int) at;
        if (t / 2.4 > l.size() - 1 + 0.5) stopSoon = true;                                       // the end: one last look, then stop
        int i = (int) at;
        double[] a = l.get(Math.max(0, i - 1)), b = l.get(i), c = l.get(i + 1), d = l.get(Math.min(l.size() - 1, i + 2)), v = new double[5];
        for (int k = 0; k < 5; k++) v[k] = curve(a[k], b[k], c[k], d[k], u);
        if (cam == null || cam.worldObj != mc.theWorld) cam = new EntityOtherPlayerMP(mc.theWorld, p.getGameProfile());
        cam.posX = cam.prevPosX = cam.lastTickPosX = v[0];
        cam.posY = cam.prevPosY = cam.lastTickPosY = v[1];
        cam.posZ = cam.prevPosZ = cam.lastTickPosZ = v[2];
        cam.rotationYaw = cam.prevRotationYaw = cam.rotationYawHead = cam.prevRotationYawHead = (float) v[3];
        cam.rotationPitch = cam.prevRotationPitch = Math.max(-89f, Math.min(89f, (float) v[4]));
        cam.setEntityBoundingBox(new net.minecraft.util.AxisAlignedBB(v[0] - 0.3, v[1], v[2] - 0.3, v[0] + 0.3, v[1] + 1.8, v[2] + 0.3));
        distance(mc, 0f);
        view(mc, cam);
        swapped = true;
    }

    // =================================================================== the countdown and the 9:16 frame

    @SubscribeEvent
    public void onOverlay(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.END && (countdown > 0 || run && Registry.tiktok.getB("frame"))) overlay(Minecraft.getMinecraft());
    }

    private void overlay(Minecraft mc) {
        if (mc.currentScreen != null || mc.theWorld == null) return;
        mc.entityRenderer.setupOverlayRendering();
        ScaledResolution sr = new ScaledResolution(mc);
        int w = sr.getScaledWidth(), h = sr.getScaledHeight(), fw = Math.round(h * 9f / 16f), l = (w - fw) / 2;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableDepth();
        if (l > 0) {
            Gui.drawRect(0, 0, l, h, 0x70000000);
            Gui.drawRect(l + fw, 0, w, h, 0x70000000);
            Gui.drawRect(l, 0, l + 1, h, 0xC0FFFFFF);
            Gui.drawRect(l + fw - 1, 0, l + fw, h, 0xC0FFFFFF);
        }
        if (countdown > 1) {
            String s = String.valueOf((countdown - 2) / 20 + 1);
            float k = 5f;
            GlStateManager.pushMatrix();
            GlStateManager.translate(w / 2f, h / 2f, 0f);
            Ui.round(-26, -26, 52, 52, 26, 0x90101626);
            GlStateManager.scale(k, k, 1f);
            mc.fontRendererObj.drawString(s, -mc.fontRendererObj.getStringWidth(s) / 2f + 0.5f, -3.5f, 0xFFFFFFFF, false);
            GlStateManager.popMatrix();
        }
        GlStateManager.enableDepth();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }
}
