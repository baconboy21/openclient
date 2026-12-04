package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * Christmas Mode: snow falling on the title screen, a little snow on top of the buttons, "Merry Christmas!" and a
 * Santa hat on your player. By default it turns itself on from December 1st to January 2nd.
 */
public final class Christmas {
    private Christmas() {}

    private static final int N = 140;
    private static final float[] fx = new float[N], fy = new float[N], fs = new float[N], fw = new float[N];
    private static boolean seeded = false;
    private static long lastNs = 0L;

    /** Is it Christmas time (or set to Always)? */
    public static boolean active() {
        Module m = Registry.christmas;
        if (m == null || !m.isOn()) return false;
        if (m.getI("when") == 1) return true;
        Calendar c = Calendar.getInstance();
        int mon = c.get(Calendar.MONTH), day = c.get(Calendar.DAY_OF_MONTH);
        return mon == Calendar.DECEMBER || (mon == Calendar.JANUARY && day <= 2);
    }

    public static boolean santa() { return active() && Registry.christmas.getB("hat"); }

    private static boolean calm() { return Registry.reduceMotion != null && Registry.reduceMotion.isOn(); }

    /** Snow over the title screen background (call right after the background is drawn). */
    public static void drawSnow(int w, int h) { drawSnow(w, h, true); }

    /** drift = false: only the falling flakes (the pause menu). */
    public static void drawSnow(int w, int h, boolean drift) {
        if (!active() || !Registry.christmas.getB("snow")) return;
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        if (calm()) dt = 0f;                                          // Reduce Motion: the snow stays still
        if (!seeded) {
            Random r = new Random(7);
            for (int i = 0; i < N; i++) { fx[i] = r.nextFloat(); fy[i] = r.nextFloat(); fs[i] = 0.5f + r.nextFloat(); fw[i] = r.nextFloat() * 6.28f; }
            seeded = true;
        }
        float t = (System.currentTimeMillis() % 100000L) / 1000f;
        for (int i = 0; i < N; i++) {
            fy[i] += dt * (0.03f + 0.05f * fs[i]);
            if (fy[i] > 1.02f) { fy[i] = -0.02f; fx[i] = (fx[i] + 0.37f) % 1f; }
            float x = fx[i] * w + (float) Math.sin(t * 0.8f + fw[i]) * 8f, y = fy[i] * h;
            float s = 1f + fs[i] * 1.6f;
            Ui.round(x, y, s, s, s / 2f, 0xD8FFFFFF);
        }
        if (!drift) return;
        // a soft drift of snow along the bottom
        for (int x = 0; x < w; x += 6) {
            float hh = 6f + (float) Math.sin(x * 0.05f) * 3f + (float) Math.sin(x * 0.013f + 1f) * 3f;
            Ui.rect(x, (int) (h - hh), 6, (int) Math.ceil(hh), 0xE8F4F8FF);
        }
    }

    /** Snow caps on top of the title screen buttons and the "Merry Christmas!" text (call after the buttons are drawn). */
    public static void drawCaps(List<GuiButton> buttons, float splashX, float splashY) {
        if (!active()) return;
        Module m = Registry.christmas;
        if (m.getB("caps")) {
            for (GuiButton b : buttons) {
                if (!b.visible || b.width < 40) continue;
                float x = b.xPosition + 3, w = b.width - 6;
                Ui.round(x, b.yPosition - 2.5f, w, 4.5f, 2.2f, 0xFFF7FAFF);
                Ui.round(x + w * 0.18f, b.yPosition - 3.5f, w * 0.22f, 3f, 1.5f, 0xFFF7FAFF);      // lumpy snow
                Ui.round(x + w * 0.62f, b.yPosition - 3.2f, w * 0.16f, 2.6f, 1.3f, 0xFFF7FAFF);
            }
        }
        if (m.getB("splash")) {
            Minecraft mc = Minecraft.getMinecraft();
            String s = "Merry Christmas!";
            float k = calm() ? 1f : 1f + (float) Math.abs(Math.sin((System.currentTimeMillis() % 1000L) / 1000f * Math.PI)) * 0.08f;
            GlStateManager.pushMatrix();
            GlStateManager.translate(splashX, splashY, 0f);
            GlStateManager.rotate(-12f, 0f, 0f, 1f);
            GlStateManager.scale(1.4f * k, 1.4f * k, 1f);
            mc.fontRendererObj.drawStringWithShadow(s, -mc.fontRendererObj.getStringWidth(s) / 2f, -4f, 0xFFFFFF00);
            GlStateManager.popMatrix();
        }
    }
}
