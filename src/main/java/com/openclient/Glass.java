package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * Frosted glass: takes what is on the screen, makes it blurry (by shrinking and stretching it a few times, which is very
 * cheap) and draws it inside rounded panels with a soft light edge. Without blur it is plain see-through.
 */
final class Glass {
    private Glass() {}

    private static final Framebuffer[] F = new Framebuffer[6];
    private static int w = 0, h = 0, result = -1;
    private static boolean broken = false;

    /** True when the last capture worked and panels can show the blurry picture. */
    static boolean live() { return result >= 0; }

    /** Takes the picture that is on the screen right now. blur: 0 to 1. */
    static void capture(float blur) {
        result = -1;
        if (broken || blur < 0.02f || !OpenGlHelper.isFramebufferEnabled() || Cosmetics.quality() == Cosmetics.LOW) return;
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer main = mc.getFramebuffer();
        if (main == null || main.framebufferTexture < 0) return;
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        try {
            if (w != mc.displayWidth || h != mc.displayHeight) {
                for (int i = 0; i < F.length; i++) { if (F[i] != null) F[i].deleteFramebuffer(); F[i] = null; }
                w = mc.displayWidth; h = mc.displayHeight;
            }
            int steps = blur < 0.25f ? 2 : blur < 0.6f ? 3 : 4;
            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_TRANSFORM_BIT);
            GL11.glMatrixMode(GL11.GL_PROJECTION); GL11.glPushMatrix(); GL11.glLoadIdentity(); GL11.glOrtho(0, 1, 0, 1, -1, 1);
            GL11.glMatrixMode(GL11.GL_MODELVIEW); GL11.glPushMatrix(); GL11.glLoadIdentity();
            GL11.glDisable(GL11.GL_SCISSOR_TEST); GL11.glDisable(GL11.GL_DEPTH_TEST); GL11.glDisable(GL11.GL_ALPHA_TEST); GL11.glDisable(GL11.GL_CULL_FACE); GL11.glDisable(GL11.GL_LIGHTING); GL11.glDisable(GL11.GL_FOG);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            int tex = main.framebufferTexture, tw = main.framebufferTextureWidth, th = main.framebufferTextureHeight, vw = main.framebufferWidth, vh = main.framebufferHeight;
            for (int i = 0; i < steps; i++) { pass(tex, vw / (float) tw, vh / (float) th, 1f / vw, 1f / vh, i, 0.5f); Framebuffer f = F[i]; tex = f.framebufferTexture; tw = f.framebufferTextureWidth; th = f.framebufferTextureHeight; vw = f.framebufferWidth; vh = f.framebufferHeight; }
            for (int i = steps - 2; i >= 1; i--) { pass(tex, vw / (float) tw, vh / (float) th, 1f / vw, 1f / vh, i, 0.75f + 0.5f * blur); Framebuffer f = F[i]; tex = f.framebufferTexture; tw = f.framebufferTextureWidth; th = f.framebufferTextureHeight; vw = f.framebufferWidth; vh = f.framebufferHeight; }
            result = tex;
            ru = vw / (float) tw; rv = vh / (float) th;
        } catch (Throwable t) {
            broken = true;
            System.out.println("[OpenClient] glass blur turned off: " + t);
        } finally {
            GL11.glMatrixMode(GL11.GL_PROJECTION); GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW); GL11.glPopMatrix();
            GL11.glPopAttrib();
            main.bindFramebuffer(true);
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
    }

    private static float ru = 1f, rv = 1f;

    /** Draws one picture into a smaller (or bigger) one: four times, a little moved, mixed together. */
    private static void pass(int tex, float u, float v, float du, float dv, int to, float spread) {
        int k = 2 << to;
        if (F[to] == null) {
            F[to] = new Framebuffer(Math.max(8, w / k), Math.max(8, h / k), false);
            F[to].setFramebufferFilter(GL11.GL_LINEAR);
        }
        F[to].bindFramebuffer(true);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        for (int i = 0; i < 4; i++) {
            float ox = (i % 2 == 0 ? -1 : 1) * du * spread * u, oy = (i < 2 ? -1 : 1) * dv * spread * v;
            GL11.glColor4f(1f, 1f, 1f, 1f / (i + 1));
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(ox, oy); GL11.glVertex2f(0, 0);
            GL11.glTexCoord2f(u + ox, oy); GL11.glVertex2f(1, 0);
            GL11.glTexCoord2f(u + ox, v + oy); GL11.glVertex2f(1, 1);
            GL11.glTexCoord2f(ox, v + oy); GL11.glVertex2f(0, 1);
            GL11.glEnd();
        }
        if (tex == Minecraft.getMinecraft().getFramebuffer().framebufferTexture) {                 // Minecraft wants its own picture sharp
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        }
    }

    private static final FloatBuffer MV = GLAllocation.createDirectFloatBuffer(16), PR = GLAllocation.createDirectFloatBuffer(16);

    /**
     * One glass panel in whatever drawing space is set up. tint: the color laid over it (its alpha is how strong),
     * bright: how bright the picture behind it is (0 to 1), edge: how strong the light edge is.
     */
    static void panel(float x, float y, float ww, float hh, float r, int tint, float bright, float edge) {
        r = Math.max(0f, Math.min(r, Math.min(ww, hh) / 2f));
        GlStateManager.depthMask(false);                     // so things drawn later are never hidden behind the glass
        if (result >= 0) {
            ((java.nio.Buffer) MV).clear(); ((java.nio.Buffer) PR).clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MV);
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PR);
            float ax = MV.get(0) * PR.get(0), bx = MV.get(12) * PR.get(0) + PR.get(12), ay = MV.get(5) * PR.get(5), by = MV.get(13) * PR.get(5) + PR.get(13);
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.bindTexture(result);
            GlStateManager.color(bright, bright, bright, 1f);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            vert(x + ww / 2f, y + hh / 2f, ax, bx, ay, by);
            ring(x, y, ww, hh, r, ax, bx, ay, by);
            GL11.glEnd();
            GlStateManager.enableAlpha();
            GlStateManager.color(1f, 1f, 1f, 1f);
        } else if ((tint >>> 24) < 120) tint = Theme.mix(tint, 0xD0141A2C, 0.75f);        // no blur: a darker see-through, so text stays readable
        Ui.round(x, y, ww, hh, r, tint);
        if (edge > 0.01f) stroke(x, y, ww, hh, r, edge);
        GlStateManager.depthMask(true);
    }

    /** A glass panel whose right side is slanted: from x0 to xt at the top and to xb at the bottom. */
    static void slab(float x0, float xt, float xb, float y, float hh, int tint, float bright) {
        GlStateManager.depthMask(false);
        float[][] p = {{x0, y}, {xt, y}, {xb, y + hh}, {x0, y + hh}};
        GlStateManager.disableCull();
        if (result >= 0) {
            ((java.nio.Buffer) MV).clear(); ((java.nio.Buffer) PR).clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MV);
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PR);
            float ax = MV.get(0) * PR.get(0), bx = MV.get(12) * PR.get(0) + PR.get(12), ay = MV.get(5) * PR.get(5), by = MV.get(13) * PR.get(5) + PR.get(13);
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.bindTexture(result);
            GlStateManager.color(bright, bright, bright, 1f);
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            for (float[] q : p) vert(q[0], q[1], ax, bx, ay, by);
            GL11.glEnd();
        } else if ((tint >>> 24) < 160) tint = Theme.mix(tint | 0xFF000000, 0xFF121829, 0.85f);     // no blur: solid, or the chat behind it would show through the buttons
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, (tint >>> 24) / 255f);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        for (float[] q : p) GL11.glVertex2f(q[0], q[1]);
        GL11.glEnd();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
    }

    private static void vert(float x, float y, float ax, float bx, float ay, float by) {
        GL11.glTexCoord2f((x * ax + bx + 1f) * 0.5f * ru, (y * ay + by + 1f) * 0.5f * rv);
        GL11.glVertex2f(x, y);
    }

    private static void ring(float x, float y, float ww, float hh, float r, float ax, float bx, float ay, float by) {
        float[][] c = {{x + r, y + r, 180}, {x + ww - r, y + r, 270}, {x + ww - r, y + hh - r, 0}, {x + r, y + hh - r, 90}};
        for (int k = 0; k <= 4; k++) for (int i = 0; i <= (k == 4 ? 0 : 8); i++) {
            double a = Math.toRadians(c[k % 4][2] + 90.0 * i / 8);
            vert(c[k % 4][0] + (float) Math.cos(a) * r, c[k % 4][1] + (float) Math.sin(a) * r, ax, bx, ay, by);
        }
    }

    /** The light edge of the glass: bright at the top left, soft at the bottom. */
    static void stroke(float x, float y, float ww, float hh, float r, float k) {
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        float t = Math.max(0.5f, Math.min(1f, hh / 40f));
        float[][] c = {{x + r, y + r, 180}, {x + ww - r, y + r, 270}, {x + ww - r, y + hh - r, 0}, {x + r, y + hh - r, 90}};
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        for (int q = 0; q <= 4; q++) for (int i = 0; i <= (q == 4 ? 0 : 8); i++) {
            double a = Math.toRadians(c[q % 4][2] + 90.0 * i / 8);
            float co = (float) Math.cos(a), si = (float) Math.sin(a), px = c[q % 4][0] + co * r, py = c[q % 4][1] + si * r;
            float up = 1f - (py - y) / Math.max(1f, hh), al = k * (0.16f + 0.42f * up * up + 0.10f * (1f - (px - x) / Math.max(1f, ww)));
            GL11.glColor4f(1f, 1f, 1f, al);
            GL11.glVertex2f(px, py);
            GL11.glVertex2f(px - co * t, py - si * t);
        }
        GL11.glEnd();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
    }
}
