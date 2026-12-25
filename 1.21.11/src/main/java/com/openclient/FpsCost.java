package com.openclient;

import com.mojang.blaze3d.systems.RenderSystem;
import com.openclient.compat.Minecraft;

import java.util.Arrays;

/** Measures what the effects cost on this PC: you with wings, a hat, an aura and more, drawn on a hidden picture. */
final class FpsCost {
    private static final int ROUNDS = 24, TIMES = 4;
    private final double[][] ms = new double[4][ROUNDS];
    private int round = -12;                                      // the first ones only load the models
    private com.mojang.blaze3d.pipeline.TextureTarget fb;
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

    private boolean waiting = false;

    /** One small step of the test, once per frame. */
    void step(Minecraft mc) {
        if (done() || waiting) return;
        waiting = true;
        Minecraft.real().execute(this::measure);                       // between two pictures, when nothing else is being drawn
    }

    private void measure() {
        waiting = false;
        if (done()) return;
        com.mojang.blaze3d.textures.GpuTextureView oc = RenderSystem.outputColorTextureOverride, od = RenderSystem.outputDepthTextureOverride;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            int w = Math.max(64, mc.displayWidth), h = Math.max(64, mc.displayHeight);
            if (fb == null) fb = new com.mojang.blaze3d.pipeline.TextureTarget("openclient fps test", w, h, true);
            RenderSystem.outputColorTextureOverride = fb.getColorTextureView();
            RenderSystem.outputDepthTextureOverride = fb.getDepthTextureView();
            Outfits.Outfit all = everything(), none = new Outfits.Outfit();
            for (int v = 0; v < 4; v++) {
                (v == 0 ? none : all).v.put("cosmetics.quality", String.valueOf(Math.max(0, v - 1)));
                Outfits.pretend(v == 0 ? none : all);
                RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(fb.getColorTexture(), 0, fb.getDepthTexture(), 1.0);
                org.lwjgl.opengl.GL11.glFinish();
                long a = System.nanoTime();
                for (int i = 0; i < TIMES; i++) OpenMainMenu.direct(w, h, w / 2f, h * 0.8f, h * 0.22f, 160f, i);           // about as big as you are in F5
                org.lwjgl.opengl.GL11.glFinish();
                if (round >= 0) ms[v][round] = (System.nanoTime() - a) / 1e6 / TIMES;
            }
            round++;
        } catch (Throwable t) {
            failed = true;
            Knives.logOnce("fps test", t);
        } finally {
            Outfits.pretend(null);
            RenderSystem.outputColorTextureOverride = oc;
            RenderSystem.outputDepthTextureOverride = od;
            if (done()) close();
        }
    }

    void close() { if (fb != null) { fb.destroyBuffers(); fb = null; } }
}
