package com.openclient;

import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

/**
 * Called by Forge's loading screen every time it picks a drawing color (see SplashTransformer).
 * Each time it asks for our background color (once before the logo, once after the loading bars),
 * we paint the whole screen with the blue and white gradient. The second paint covers the bars,
 * so the loading screen shows only the gradient.
 */
public final class SplashHook {
    private SplashHook() {}

    public static int fix(int color) {
        System.setProperty("openclient.splash.called", "1");
        if ((color & 0xFFFFFF) != SplashSetup.BG) return color;
        try { gradient(); } catch (Throwable ignored) {}
        return 0xFFFFFF;
    }

    private static void gradient() {
        int w = Math.max(1, Display.getWidth()), h = Math.max(1, Display.getHeight());
        // Forge draws on a 640 x 480 area centered in the window
        float x0 = 320 - w / 2f, x1 = 320 + w / 2f, y0 = 240 - h / 2f, y1 = 240 + h / 2f;
        boolean tex = GL11.glIsEnabled(GL11.GL_TEXTURE_2D), blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glColor3ub((byte) 0x2D, (byte) 0x5B, (byte) 0xFF); GL11.glVertex2f(x0, y0);   // top left: blue
        GL11.glColor3ub((byte) 0x86, (byte) 0xA8, (byte) 0xFF); GL11.glVertex2f(x0, y1);   // bottom left: light blue
        GL11.glColor3ub((byte) 0xF3, (byte) 0xF7, (byte) 0xFF); GL11.glVertex2f(x1, y1);   // bottom right: white
        GL11.glColor3ub((byte) 0x86, (byte) 0xA8, (byte) 0xFF); GL11.glVertex2f(x1, y0);   // top right: light blue
        GL11.glEnd();
        GL11.glPopMatrix();
        if (tex) GL11.glEnable(GL11.GL_TEXTURE_2D);
        if (blend) GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor3f(1f, 1f, 1f);
    }
}
