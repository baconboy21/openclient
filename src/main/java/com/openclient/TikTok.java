package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

/** TikTok recording module. First mode: spin your character (or the camera) at a speed you choose. */
public class TikTok {
    private float angle = 0f;          // how far we have turned (degrees)
    private float applied = 0f;        // what we added this frame (so we can take it off again)
    private boolean wasDown = false, paused = false, wasOn = false, restorePersp = false;
    private int savedPersp = 0;
    private long last = 0L;
    private boolean camMode = false;
    private boolean locked = false, lockWasDown = false;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.tiktok;
        if (m == null || mc.thePlayer == null) return;
        boolean on = m.isOn();
        if (on && !wasOn) {
            angle = 0f;
            paused = false;
            locked = true;
            last = 0L;
            if (m.getB("third") && mc.gameSettings.thirdPersonView == 0) {
                savedPersp = 0;
                restorePersp = true;
                mc.gameSettings.thirdPersonView = m.getI("view") == 1 ? 2 : 1;
            }
        }
        if (!on && wasOn && restorePersp) {
            restorePersp = false;
            mc.gameSettings.thirdPersonView = savedPersp;
        }
        wasOn = on;
        if (!on || mc.currentScreen != null) return;
        int key = m.getI("key");
        boolean down = key > 0 && Keyboard.isKeyDown(key);
        if (down && !wasDown) paused = !paused;
        wasDown = down;
        int lk = m.getI("lockkey");
        boolean ld = lk > 0 && Keyboard.isKeyDown(lk);
        if (ld && !lockWasDown) locked = !locked;
        lockWasDown = ld;
    }

    @SubscribeEvent
    public void onRender(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.tiktok;
        EntityPlayerSP p = mc.thePlayer;
        if (m == null || p == null) return;
        if (e.phase == TickEvent.Phase.START) {
            applied = 0f;
            if (!m.isOn()) return;
            // lock mouse: throw away the mouse movement so the camera stays still
            if (locked && m.getB("lockmouse") && mc.currentScreen == null && mc.inGameHasFocus) {
                org.lwjgl.input.Mouse.getDX();
                org.lwjgl.input.Mouse.getDY();
            }
            long now = System.nanoTime();
            float dt = last == 0L ? 0f : Math.min(0.1f, (now - last) / 1.0e9f);
            last = now;
            if (!paused && !mc.isGamePaused()) {
                float dir = m.getI("dir") == 1 ? -1f : 1f;
                angle += dir * m.getF("speed") * dt;
                if (angle > 100000f || angle < -100000f) angle %= 360f;
            }
            if (angle == 0f) return;
            applied = angle;
            camMode = m.getI("mode") == 1;
            shift(p, applied);
        } else if (applied != 0f) {
            shift(p, -applied);
            applied = 0f;
        }
    }

    private void shift(EntityPlayerSP p, float a) {
        if (camMode) {
            p.rotationYaw += a;
            p.prevRotationYaw += a;
        } else {
            p.renderYawOffset += a;
            p.prevRenderYawOffset += a;
            p.rotationYawHead += a;
            p.prevRotationYawHead += a;
        }
    }
}
