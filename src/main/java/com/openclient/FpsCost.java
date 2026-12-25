package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;

/**
 * Measures how long this PC needs to draw your body with everything on (wings, hat, aura, trail, pet) at Low, Medium and High,
 * compared with just your body. That time is the same for every frame, so it says how many FPS you would lose at any FPS.
 */
final class FpsCost {
    private static final int ROUNDS = 24, TIMES = 4;
    private final double[][] ms = new double[4][ROUNDS];
    private int round = -12;                                      // the first ones only load the models
    private Framebuffer fb;
    boolean failed = false;

    boolean done() { return failed || round >= ROUNDS; }
    float progress() { return Math.max(0f, Math.min(1f, (round + 12f) / (ROUNDS + 12f))); }

    /** Extra time per frame in milliseconds. q: 0 low, 1 medium, 2 high. */
    double cost(int q) {
        double c = 0;
        for (int i = 0; i <= q; i++) c = Math.max(c, mid(ms[i + 1]) - mid(ms[0]));        // more effects never cost less
        return Math.max(0.005, c);
    }

    private static double mid(double[] a) { double[] b = a.clone(); Arrays.sort(b); return b[b.length / 3]; }

    /** What is left of this many FPS. */
    int after(int fps, int q) { return (int) Math.max(1, Math.round(1000.0 / (1000.0 / fps + cost(q)))); }

    private static Outfits.Outfit everything() {
        Outfits.Outfit o = new Outfits.Outfit();
        for (String[] s : new String[][]{{"wings.on", "true"}, {"wings.wing", "3"}, {"hats.on", "true"}, {"hats.hat", "0"}, {"auras.on", "true"}, {"auras.aura", "2"}, {"trails.on", "true"}, {"trails.trail", "0"}, {"pets.on", "true"}, {"pets.pet", "5"}}) o.v.put(s[0], s[1]);
        return o;
    }

    /** One small step of the test, once per frame. */
    void step(Minecraft mc) {
        if (done()) return;
        if (!OpenGlHelper.isFramebufferEnabled()) { failed = true; return; }
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        String old = Settings.getStr("cosmetics.quality", "");
        GlStateManager.pushMatrix();
        try {
            if (fb == null) fb = new Framebuffer(mc.displayWidth, mc.displayHeight, true);
            fb.bindFramebuffer(true);
            net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
            float w = sr.getScaledWidth(), h = sr.getScaledHeight();
            Outfits.Outfit all = everything(), none = new Outfits.Outfit();
            for (int v = 0; v < 4; v++) {
                (v == 0 ? none : all).v.put("cosmetics.quality", String.valueOf(Math.max(0, v - 1)));
                Outfits.pretend(v == 0 ? none : all);
                GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_COLOR_BUFFER_BIT);
                GL11.glFinish();
                long a = System.nanoTime();
                for (int i = 0; i < TIMES; i++) OpenMainMenu.running(w / 2f, h * 0.8f, h * 0.22f, 160f, i);           // about as big as you are in F5
                GL11.glFinish();
                if (round >= 0) ms[v][round] = (System.nanoTime() - a) / 1e6 / TIMES;
            }
            round++;
        } catch (Throwable t) {
            failed = true;
            Knives.logOnce("fps test", t);
            Knives.restoreStack(depth + 1);
        } finally {
            Outfits.pretend(null);
            mc.getFramebuffer().bindFramebuffer(true);
            GlStateManager.popMatrix();
            GlStateManager.enableBlend();
            GlStateManager.disableDepth();
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (done()) close();
        }
    }

    void close() { if (fb != null) { fb.deleteFramebuffer(); fb = null; Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true); } }
}
