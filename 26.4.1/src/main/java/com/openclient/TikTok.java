package com.openclient;

import com.openclient.compat.GlStateManager;
import com.openclient.compat.Gui;
import com.openclient.compat.MathHelper;
import com.openclient.compat.Minecraft;
import com.openclient.compat.Old;
import com.openclient.compat.ScaledResolution;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * TikTok Recorder: smooth camera moves around you, with one key. It hides the HUD, chat and name tags, turns the effects
 * to High and can show the 9:16 frame, so you only have to film. Everything goes back to how it was when it stops.
 */
public final class TikTok {
    private TikTok() {}
    static final String[] MOVES = {"Orbit", "Dolly zoom", "Follow", "Low angle", "Spin", "Still", "Drone rise (singleplayer)", "Fly path (singleplayer)"};
    private static final int ORBIT = 0, DOLLY = 1, FOLLOW = 2, LOW = 3, SPIN = 4, STILL = 5, DRONE = 6, FLY = 7;


    private static boolean run = false, stopSoon = false;
    private static int countdown = 0;                       // ticks left before it starts
    private static final List<double[]> path = new ArrayList<double[]>();
    private static Object pathWorld;
    private static float baseYaw, camYaw, t, clock, fov = -1f, body = 0f;
    private static long last = 0L;
    private static int oldView = 0;

    /** Filming right now? (effects go to High, name tags are hidden) */
    public static boolean filming() { return run; }
    /** The HUD, the chat and all name tags stay away while you film. */
    public static boolean hides() { return run && Registry.tiktok.getB("hide"); }
    static boolean mouseLocked() { return run && Registry.tiktok.getB("lockmouse"); }
    static float spin() { return run ? body : 0f; }
    static float fov(float normal) { return run && fov > 0f ? fov : normal; }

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

    private static void say(String s) { Old.actionBar(s); }

    static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.tiktok;
        if (m == null) return;
        if (mc.thePlayer == null || !m.isOn()) { countdown = 0; if (run) stop(); return; }
        boolean free = mc.currentScreen == null;
        if (Keys.pressed("tiktok.start", m.getI("start")) && free) start();
        if (Keys.pressed("tiktok.point", m.getI("point")) && free && m.getI("move") == FLY && !run) {
            if (!mc.isSingleplayer()) say("Fly path only works in singleplayer.");
            else {
                List<double[]> l = points(mc);
                LocalPlayer p = mc.thePlayer;
                double yaw = p.getYRot();
                if (!l.isEmpty()) { double was = l.get(l.size() - 1)[3]; yaw = was + MathHelper.wrapAngleTo180_float((float) (yaw - was)); }   // turn the short way
                l.add(new double[]{p.getX(), p.getEyeY(), p.getZ(), yaw, p.getXRot()});
                say("Camera spot " + l.size() + " set." + (l.size() < 2 ? " Set at least one more." : " Press " + Keys.name(m.getI("start")) + " to film."));
            }
        }
        if (countdown > 0) {
            if (stopSoon) { stopSoon = false; countdown = 0; say("Stopped."); return; }
            if (countdown > 1 && (countdown - 1) % 20 == 0) KillAudio.pling(0.5f, 1f);
            if (--countdown == 0) begin(mc);
        }
        if (run && (stopSoon || m.getF("length") > 0.5f && clock >= m.getF("length") || mc.thePlayer.isRemoved())) stop();
        stopSoon = false;
    }

    private static void begin(Minecraft mc) {
        run = true;
        last = 0L;
        t = clock = body = 0f;
        fov = -1f;
        baseYaw = camYaw = mc.thePlayer.getYRot();
        oldView = mc.gameSettings.thirdPersonView();
        Old.view(1);
    }

    private static void stop() {
        run = false;
        Old.view(oldView);
        say("Done filming.");
    }

    private static float soft(float k) { k = Math.max(0f, Math.min(1f, k)); return k * k * (3f - 2f * k); }

    /** Where the camera is in this picture (called by CameraMixin): {x, y, z, yaw, pitch}, or null when you are not filming. */
    public static double[] camera(float pt) {
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.tiktok;
        LocalPlayer p = mc.thePlayer;
        if (!run || p == null || mc.theWorld == null) return null;
        long now = System.nanoTime();
        float dt = last == 0L || Minecraft.real().isPaused() ? 0f : Math.min(0.1f, (now - last) / 1.0e9f);
        last = now;
        clock += dt;
        float sp = m.getF("speed") / 100f, sm = m.getF("smooth") / 100f;
        float ramp = m.getB("ramp") ? 0.22f + 1.6f * soft((float) (0.5 + 0.9 * Math.sin(clock * 1.55))) : 1f;          // fast, then slow motion
        t += dt * sp * ramp * soft(clock / (0.25f + 1.6f * sm));                                                       // starts softly
        int mv = m.getI("move");
        float dir = m.getI("dir") == 1 ? -1f : 1f, far = m.getF("dist"), tilt = m.getF("tilt"), yaw, pitch = tilt;
        if (!mc.isSingleplayer()) far = Math.min(far, 4f);                                      // on servers never further than normal F5
        fov = -1f; body = 0f;
        float real = p.yRotO + MathHelper.wrapAngleTo180_float(p.getYRot() - p.yRotO) * pt;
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
                camYaw += MathHelper.wrapAngleTo180_float(real - camYaw) * k;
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
            case FLY: return fly(mc);
            default: yaw = baseYaw + 180f; break;
        }
        pitch = Math.max(-89f, Math.min(89f, pitch));
        Vec3 eye = p.getEyePosition(pt), look = Vec3.directionFromRotation(pitch, yaw), to = eye.subtract(look.scale(far));
        net.minecraft.world.phys.HitResult hit = mc.theWorld.clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) to = eye.subtract(look.scale(Math.max(0.2, hit.getLocation().distanceTo(eye) - 0.2)));       // never inside a wall
        return new double[]{to.x, to.y, to.z, yaw, pitch};
    }

    private static double curve(double a, double b, double c, double d, double t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    private static double[] fly(Minecraft mc) {
        List<double[]> l = points(mc);
        if (l.size() < 2) { stopSoon = true; return null; }
        double at = Math.min(l.size() - 1.0001, t / 2.4), u = at - (int) at;
        if (t / 2.4 > l.size() - 1 + 0.5) stopSoon = true;                                       // the end: one last look, then stop
        int i = (int) at;
        double[] a = l.get(Math.max(0, i - 1)), b = l.get(i), c = l.get(i + 1), d = l.get(Math.min(l.size() - 1, i + 2)), v = new double[5];
        for (int k = 0; k < 5; k++) v[k] = curve(a[k], b[k], c[k], d[k], u);
        v[4] = Math.max(-89, Math.min(89, v[4]));
        return v;
    }

    // =================================================================== the countdown and the 9:16 frame

    /** While filming: only this instead of the whole HUD (called by GuiMixin). */
    public static void only(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        com.openclient.compat.Gfx.begin(g);
        try { overlay(Minecraft.getMinecraft()); } finally { com.openclient.compat.Gfx.end(); }
    }

    static void overlay(Minecraft mc) {
        if (!(countdown > 0 || run && Registry.tiktok.getB("frame")) || mc.currentScreen != null || mc.theWorld == null) return;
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
