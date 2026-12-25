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
    /** Free because you are doing an emote (not because of the key). */
    private static boolean emoteCam = false;
    private static boolean free() { return freeOn && (!emoteCam || Emotes.camera()); }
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
        boolean emote = mc.player != null && Emotes.camera();                // while you emote the camera is free too
        boolean want = emote || m != null && m.isOn() && mc.player != null && mc.screen == null && Keys.down(m.getI("key"));
        if (freeOn && emoteCam != emote) want = false;                       // from one to the other: put everything back first
        if (want && !freeOn) {
            freeOn = true;
            emoteCam = emote;
            camYaw = mc.player.getYRot();
            camPitch = mc.player.getXRot();
            if (!emote) {                                                    // an emote picks its own view
                oldView = mc.options.getCameraType();
                mc.options.setCameraType(VIEWS[Math.max(0, Math.min(2, m.getI("persp")))]);
            }
        } else if (!want && freeOn) {
            freeOn = false;
            if (oldView != null) mc.options.setCameraType(oldView);
            oldView = null;
        }
        hurtCam(mc);
        TikTok.tick();
    }

    /** The mouse moved. True = Free Look took it (your character does not turn). */
    public static boolean turn(net.minecraft.world.entity.Entity e, double dx, double dy) {
        if (TikTok.mouseLocked() && e == Minecraft.real().player) return true;     // TikTok Recorder: mouse locked
        if (!free() || e != Minecraft.real().player) return false;
        camYaw += (float) dx * 0.15f;
        camPitch = net.minecraft.util.Mth.clamp(camPitch + (float) dy * 0.15f, -90f, 90f);
        return true;
    }

    /** How much to add to the camera's turn this frame ({yaw, pitch}), or null when Free Look is off. */
    public static float[] camOffset() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.player == null) return null;
        if (!free()) return null;
        return new float[]{camYaw - mc.player.getYRot(), camPitch - mc.player.getXRot()};
    }

    /** Character spin: how much to turn your own character's body this frame (0 = not spinning). */
    public static float bodySpin(net.minecraft.world.entity.Entity e) {
        return e == Minecraft.real().player ? TikTok.spin() : 0f;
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
