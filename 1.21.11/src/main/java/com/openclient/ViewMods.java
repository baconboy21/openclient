package com.openclient;

import com.openclient.compat.Minecraft;

/**
 * Camera and view mods for 1.21.11:
 * Free Look (hold a key to look around without turning), Time Changer (your own time of day),
 * Hurt Cam (less or no screen shake when hit) and Hide Boss Bar.
 */
public final class ViewMods {
    private ViewMods() {}

    // ====================================================== Free Look

    /** True while the Free Look key is held. */
    public static boolean freeOn = false;
    /** Where the camera looks while Free Look is on (your character keeps facing the old way). */
    public static float camYaw, camPitch;
    private static net.minecraft.client.CameraType oldView;

    private static final net.minecraft.client.CameraType[] VIEWS = {
            net.minecraft.client.CameraType.FIRST_PERSON,
            net.minecraft.client.CameraType.THIRD_PERSON_BACK,
            net.minecraft.client.CameraType.THIRD_PERSON_FRONT};

    /** Every tick, from OpenClient. */
    public static void tick() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        Module m = Registry.freeLook;
        boolean want = m != null && m.isOn() && mc.player != null && mc.screen == null && Keys.down(m.getI("key"));
        if (want && !freeOn) {
            freeOn = true;
            camYaw = mc.player.getYRot();
            camPitch = mc.player.getXRot();
            oldView = mc.options.getCameraType();
            mc.options.setCameraType(VIEWS[Math.max(0, Math.min(2, m.getI("persp")))]);
        } else if (!want && freeOn) {
            freeOn = false;
            if (oldView != null) mc.options.setCameraType(oldView);
            oldView = null;
        }
        hurtCam(mc);
        tikTick(mc);
    }

    /** The mouse moved. True = Free Look took it (your character does not turn). */
    public static boolean turn(net.minecraft.world.entity.Entity e, double dx, double dy) {
        if (tikOn && tikLock && e == Minecraft.real().player) return true;     // TikTok Recorder: mouse locked
        if (!freeOn || e != Minecraft.real().player) return false;
        camYaw += (float) dx * 0.15f;
        camPitch = net.minecraft.util.Mth.clamp(camPitch + (float) dy * 0.15f, -90f, 90f);
        return true;
    }

    /** How much to add to the camera's turn this frame ({yaw, pitch}), or null when Free Look is off. */
    public static float[] camOffset() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.player == null) return null;
        float orbit = tikOn && Registry.tiktok.getI("mode") == 1 ? tikAngle() : 0f;
        if (!freeOn) return orbit == 0f ? null : new float[]{orbit, 0f};
        return new float[]{camYaw - mc.player.getYRot() + orbit, camPitch - mc.player.getXRot()};
    }

    // ====================================================== TikTok Recorder

    private static boolean tikOn = false, tikLock = true, tikPaused = false, pauseWas = false, lockWas = false;
    private static net.minecraft.client.CameraType tikOldView;
    private static float tikDeg = 0f;
    private static long tikLast = 0L;

    private static void tikTick(net.minecraft.client.Minecraft mc) {
        Module m = Registry.tiktok;
        boolean want = m != null && m.isOn() && mc.player != null;
        if (want && !tikOn) {
            tikOn = true; tikPaused = false; tikDeg = 0f; tikLast = System.nanoTime();
            tikLock = m.getB("lockmouse");
            tikOldView = mc.options.getCameraType();
            if (m.getB("third")) mc.options.setCameraType(m.getI("view") == 1 ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        } else if (!want && tikOn) {
            tikOn = false;
            if (tikOldView != null && m != null && m.getB("third")) mc.options.setCameraType(tikOldView);
            tikOldView = null;
        }
        if (!tikOn || mc.screen != null) return;
        boolean p = Keys.down(m.getI("key")), l = Keys.down(m.getI("lockkey"));
        if (p && !pauseWas) tikPaused = !tikPaused;
        if (l && !lockWas) tikLock = !tikLock;
        pauseWas = p; lockWas = l;
    }

    /** How far the spin has gone, in degrees (moves smoothly every frame). */
    public static float tikAngle() {
        if (!tikOn) return 0f;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - tikLast) / 1e9f);
        tikLast = now;
        if (!tikPaused) {
            float sp = Registry.tiktok.getF("speed") * (Registry.tiktok.getI("dir") == 1 ? -1f : 1f);
            tikDeg = (tikDeg + sp * dt) % 360f;
        }
        return tikDeg;
    }

    /** Character spin: how much to turn your own character's body this frame (0 = not spinning). */
    public static float bodySpin(net.minecraft.world.entity.Entity e) {
        if (!tikOn || e != Minecraft.real().player || Registry.tiktok.getI("mode") != 0) return 0f;
        return tikAngle();
    }

    // ====================================================== Time Changer

    /** The time of day the sky should show, or -1 for the real time. */
    public static long dayTime() {
        Module m = Registry.timeChanger;
        if (m == null || !m.isOn()) return -1L;
        int i = Math.max(0, Math.min(Registry.TIME_TICKS.length - 1, m.getI("time")));
        return Registry.TIME_TICKS[i];
    }

    // ====================================================== Hurt Cam

    private static boolean hurtSet = false;
    private static double savedTilt = 1.0;

    /** Uses Minecraft's own "Damage Tilt" setting; your old value comes back when the mod is off. */
    private static void hurtCam(net.minecraft.client.Minecraft mc) {
        Module m = Registry.hurtCam;
        net.minecraft.client.OptionInstance<Double> o = mc.options.damageTiltStrength();
        if (m != null && m.isOn()) {
            if (!hurtSet) { savedTilt = o.get(); hurtSet = true; }
            double want = Math.max(0.0, Math.min(1.0, m.getF("strength")));
            if (Math.abs(o.get() - want) > 0.001) o.set(want);
        } else if (hurtSet) {
            o.set(savedTilt);
            hurtSet = false;
        }
    }

    // ====================================================== Hide Boss Bar

    public static boolean hideBossBar() {
        Module m = Registry.bossBar;
        return m != null && m.isOn();
    }
}
