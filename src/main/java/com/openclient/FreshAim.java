package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.ARBSync;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.opengl.GLSync;

/**
 * Fresh Aim: less time between moving your mouse and seeing it.
 * 1. The graphics card can have finished "orders" for pictures waiting in line. Every picture in that line shows an old aim.
 *    We put a marker behind each frame and wait for it before the next frame looks at your mouse, so the line stays empty.
 * 2. Minecraft reads the mouse right after the last frame, and then it may wait (FPS limit) or do other work. We ask Windows again
 *    right before the camera turns.
 * It only changes WHEN the mouse is read. Every movement is still counted once, by Minecraft itself, and nothing is added or smoothed.
 */
public class FreshAim {
    private static final int MOST = 3;
    private final GLSync[] line = new GLSync[MOST];
    private int waiting = 0, can = -1;          // can: -1 = not looked yet, 0 = no markers here, 1 = OpenGL 3.2, 2 = the older add-on

    static Module build() {
        Module m = new Module("freshaim", "Fresh Aim", "Misc", false)
                .cycle("line", "Pictures allowed to wait in line", new String[]{"None (least lag)", "One (more FPS)"}, 0);
        m.note = "Your aim shows up on your screen a tiny bit sooner. It reads your mouse at the last moment before a frame is drawn, and it stops finished frames from waiting in line at your graphics card. "
                + "It never moves your aim, smooths it or changes your sensitivity. It helps most when your graphics card is the slow part. If your FPS is already very high, or with VSync, you may not feel a difference. It can cost some FPS.";
        return m;
    }

    private static boolean on() {
        Minecraft mc = Minecraft.getMinecraft();
        return Registry.freshAim != null && Registry.freshAim.isOn() && mc.theWorld != null && mc.currentScreen == null;
    }

    private boolean ready() {
        if (can < 0) {
            ContextCapabilities c = GLContext.getCapabilities();
            can = c.OpenGL32 ? 1 : c.GL_ARB_sync ? 2 : 0;
        }
        return can > 0;
    }

    /** The picture is drawn: put a marker behind it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDrawn(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        try {
            if (!on() || Vk.on() || !ready()) return;          // Vulkan has its own line of pictures
            if (waiting == MOST) drop();
            GLSync s = can == 1 ? GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0) : ARBSync.glFenceSync(ARBSync.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            if (s != null) line[waiting++] = s;
        } catch (Throwable t) { can = 0; }
    }

    /** The next picture is about to start: wait for the ones before it, then read the mouse. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onStart(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        try {
            if (!on()) { while (waiting > 0) drop(); return; }
            int keep = Registry.freshAim.getI("line") == 1 ? 1 : 0;
            while (waiting > keep) {
                if (can == 1) GL32.glClientWaitSync(line[0], GL32.GL_SYNC_FLUSH_COMMANDS_BIT, 50000000L);      // never longer than 0.05 seconds
                else ARBSync.glClientWaitSync(line[0], ARBSync.GL_SYNC_FLUSH_COMMANDS_BIT, 50000000L);
                drop();
            }
            if (Minecraft.getMinecraft().inGameHasFocus && !(Minecraft.getMinecraft().mouseHelper instanceof RawMouse.Helper)) Display.processMessages();     // Raw Input Mouse always reads it fresh
        } catch (Throwable t) { can = 0; waiting = 0; }
    }

    private void drop() {
        GLSync s = line[0];
        for (int i = 1; i < waiting; i++) line[i - 1] = line[i];
        line[--waiting] = null;
        if (can == 1) GL32.glDeleteSync(s); else ARBSync.glDeleteSync(s);
    }
}
