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
        try { if (SplashSetup.picture == null || !picture()) gradient(); } catch (Throwable ignored) {}
        return 0xFFFFFF;
    }

    private static java.nio.ByteBuffer pixels;
    private static int pw, ph, tex = 0;
    private static float bar = 0f;

    /** Your title screen picture with the logo, and a bar that fills up while Forge loads. */
    private static boolean picture() {
        try {
            if (pixels == null && tex == 0) {
                java.io.InputStream in = SplashHook.class.getResourceAsStream("/assets/openclient/textures/sky/" + SplashSetup.picture + ".jpg");
                java.awt.image.BufferedImage b;
                try { b = javax.imageio.ImageIO.read(in); } finally { in.close(); }
                pw = b.getWidth(); ph = b.getHeight();
                int[] px = b.getRGB(0, 0, pw, ph, null, 0, pw);
                pixels = java.nio.ByteBuffer.allocateDirect(pw * ph * 4);
                for (int c : px) pixels.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) 255);
                ((java.nio.Buffer) pixels).flip();
            }
            int w = Math.max(1, Display.getWidth()), h = Math.max(1, Display.getHeight()), before = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            boolean t2 = GL11.glIsEnabled(GL11.GL_TEXTURE_2D), blend = GL11.glIsEnabled(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            if (tex == 0) {
                tex = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, pw, ph, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
                pixels = null;
            }
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
            float x0 = 320 - w / 2f, x1 = 320 + w / 2f, y0 = 240 - h / 2f, y1 = 240 + h / 2f, asp = w / (float) h, pic = pw / (float) ph;
            float u = asp < pic ? (1 - asp / pic) / 2f : 0f, v = asp > pic ? (1 - pic / asp) / 2f : 0f;
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColor3f(1f, 1f, 1f);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(u, v); GL11.glVertex2f(x0, y0);
            GL11.glTexCoord2f(u, 1 - v); GL11.glVertex2f(x0, y1);
            GL11.glTexCoord2f(1 - u, 1 - v); GL11.glVertex2f(x1, y1);
            GL11.glTexCoord2f(1 - u, v); GL11.glVertex2f(x1, y0);
            GL11.glEnd();
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            float goal = 0f;
            java.util.Iterator<net.minecraftforge.fml.common.ProgressManager.ProgressBar> it = net.minecraftforge.fml.common.ProgressManager.barIterator();
            if (it.hasNext()) {
                net.minecraftforge.fml.common.ProgressManager.ProgressBar b = it.next();
                goal = b.getStep() / (float) Math.max(1, b.getSteps());
                if (it.hasNext()) { net.minecraftforge.fml.common.ProgressManager.ProgressBar c = it.next(); goal += c.getStep() / (float) Math.max(1, c.getSteps()) / Math.max(1, b.getSteps()) * 0.9f; }
            }
            bar = Math.max(bar, bar + (Math.min(1f, goal) - bar) * 0.08f);
            float bw = w * 0.36f, bh = Math.max(4f, h / 130f), bx = 320 - bw / 2f, by = y0 + h * 0.80f;
            pill(bx, by, bw, bh, 1f, 1f, 1f, 0.35f);
            pill(bx, by, Math.max(bh, bw * bar), bh, 1f, 1f, 1f, 1f);
            GL11.glPopMatrix();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, before);
            if (t2) GL11.glEnable(GL11.GL_TEXTURE_2D); else GL11.glDisable(GL11.GL_TEXTURE_2D);
            if (!blend) GL11.glDisable(GL11.GL_BLEND);
            GL11.glColor3f(1f, 1f, 1f);
            return true;
        } catch (Throwable t) {
            System.out.println("[OpenClient] start picture skipped: " + t);
            SplashSetup.picture = null;
            return false;
        }
    }

    private static void pill(float x, float y, float w, float h, float r, float g, float b, float a) {
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex2f(x + w / 2f, y + h / 2f);
        for (int i = 0; i <= 24; i++) {
            double q = Math.PI / 2 + Math.PI * 2 * i / 24.0;
            float cx = i <= 12 ? x + h / 2f : x + w - h / 2f;
            GL11.glVertex2f(cx + (float) Math.cos(q) * h / 2f, y + h / 2f - (float) Math.sin(q) * h / 2f);
        }
        GL11.glVertex2f(x + h / 2f, y);
        GL11.glEnd();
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
