package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

/**
 * The cash fans of the Money Spread emote: a fan of green bills in each fist. The emote file says how the fan
 * is turned, how wide it opens ("spread") and how big it is ("scale", so it can pop in). A spread of 10 or more
 * means "throwing": a stack in the left hand and bills flying off it (spread - 10 = seconds since the start).
 * Built from colored shapes, no pictures. Units are 1/16 block, like the player model.
 */
public class EmoteProp implements LayerRenderer<AbstractClientPlayer> {
    private static final int BILLS = 9;
    private static final float LEN = 7f, WIDE = 3f;        // one bill, in 1/16 blocks
    private final RenderPlayer renderer;

    public EmoteProp(RenderPlayer renderer) { this.renderer = renderer; }

    @Override
    public boolean shouldCombineTextures() { return false; }

    @Override
    public void doRenderLayer(AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float pt, float age,
                              float headYaw, float headPitch, float scale) {
        if (Registry.emotes == null || !Registry.emotes.isOn() || p.isInvisible()) return;
        float[] pr = Emotes.propNow(p.getUniqueID(), p == Minecraft.getMinecraft().thePlayer);
        if (pr == null) return;
        if (pr[3] < 0f) { fingers(pr); return; }
        boolean tex = GL11.glIsEnabled(GL11.GL_TEXTURE_2D), light = GL11.glIsEnabled(GL11.GL_LIGHTING),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        boolean rain = pr[3] >= 10f;
        float open = rain ? 0.12f : pr[3];
        if (rain) flying(pr[3] - 10f);
        for (int side = rain ? 1 : 0; side < 2; side++) {
            GlStateManager.pushMatrix();
            if (side == 0) renderer.getMainModel().postRenderArm(0.0625f);
            else if (renderer.getMainModel() instanceof Emotes.Model) ((Emotes.Model) renderer.getMainModel()).leftHand(0.0625f);
            else renderer.getMainModel().bipedLeftArm.postRender(0.0625f);
            GlStateManager.translate((side == 0 ? -1f : 1f) / 16f, 10f / 16f, 0f);   // in the fist
            float s = pr[4] / 16f;
            GlStateManager.scale(s, s, s);
            float mirror = side == 0 ? 1f : -1f;                                    // the left hand is a mirror of the right
            GlStateManager.rotate((float) Math.toDegrees(pr[0]), 1f, 0f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(pr[1]) * mirror, 0f, 1f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(pr[2]) * mirror, 0f, 0f, 1f);
            for (int i = 0; i < BILLS; i++) {
                GlStateManager.pushMatrix();
                GlStateManager.rotate((float) Math.toDegrees((i - (BILLS - 1) / 2f) * open / (BILLS - 1)), 0f, 0f, 1f);   // "spread" is how wide the whole fan opens
                bill((i - (BILLS - 1) / 2f) * (rain ? 0.16f : 0.06f));
                GlStateManager.popMatrix();
            }
            GlStateManager.popMatrix();
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
        if (tex) GlStateManager.enableTexture2D();
        if (light) GlStateManager.enableLighting();
        if (cull) GlStateManager.enableCull();
    }

    private static final float RAIN_START = 0.6f, RAIN_TURN = 3.2f, EVERY = 0.08f, LIVES = 1.5f;

    /** The bills in the air. Every bill follows from the time alone, so nothing has to be remembered per player. */
    private static void flying(float t) {
        int last = (int) Math.floor((t - RAIN_START) / EVERY), round = Math.round(RAIN_TURN / EVERY);
        for (int i = Math.max(0, last - (int) (LIVES / EVERY)); i <= last; i++) {
            float born = RAIN_START + i * EVERY, age = t - born;
            if (age < 0f || age > LIVES) continue;
            int k = i % round;                                                      // the same bills again on every turn, so the loop has no jump
            float a = (float) Math.toRadians(24d * Math.sin((born - RAIN_START) * 2d * Math.PI / RAIN_TURN));   // where the body was facing
            float r1 = rnd(k, 1), r2 = rnd(k, 2), r3 = rnd(k, 3);
            float x = -3f + (-7f + 8f * r1) * age, z = -10f - (20f + 9f * r2) * age * (1f - 0.22f * age);
            float y = 4.5f - (6f + 6f * r3) * age + 27f * age * age;
            boolean down = y > 23.7f;
            if (down) y = 23.7f - k % 7 * 0.05f;
            float s = Math.min(1f, Math.min(age * 12f, (LIVES - age) * 5f)) / 16f * 0.75f;
            GlStateManager.pushMatrix();
            GlStateManager.translate((x * MathHelper.cos(a) + z * MathHelper.sin(a)) / 16f, y / 16f, (-x * MathHelper.sin(a) + z * MathHelper.cos(a)) / 16f);
            GlStateManager.scale(s, s, s);
            GlStateManager.rotate(360f * r2 + (down ? 0f : 200f * age), 0f, 1f, 0f);
            GlStateManager.rotate(down ? 90f : 90f + 70f * MathHelper.sin(age * 9f + r1 * 6f), 1f, 0f, 0f);
            GlStateManager.translate(0f, LEN / 2f, 0f);
            bill(0f);
            GlStateManager.popMatrix();
        }
    }

    private static float rnd(int i, int n) { double v = Math.sin(i * 12.9898 + n * 78.233) * 43758.5453; return (float) (v - Math.floor(v)); }

    /** Take the L: two fingers of the right hand in the shape of an L, in the color of your own skin's hand. */
    private void fingers(float[] pr) {
        GlStateManager.pushMatrix();
        renderer.getMainModel().postRenderArm(0.0625f);
        GlStateManager.translate(-1f / 16f, 9f / 16f, 0f);
        GlStateManager.scale(pr[4] / 16f, pr[4] / 16f, pr[4] / 16f);
        GlStateManager.rotate((float) Math.toDegrees(pr[0]), 1f, 0f, 0f);
        GlStateManager.rotate((float) Math.toDegrees(pr[1]), 0f, 1f, 0f);
        GlStateManager.rotate((float) Math.toDegrees(pr[2]), 0f, 0f, 1f);
        box(-0.2f, -6.6f, -3.4f, 1.4f, 0f, -1.9f);
        box(-0.2f, -1.5f, -3.4f, 4.6f, 0f, -1.9f);
        GlStateManager.popMatrix();
    }

    private static void box(float x0, float y0, float z0, float x1, float y1, float z1) {
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(7, DefaultVertexFormats.POSITION_TEX_NORMAL);
        float[][] p = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] f = {{1, 0, 3, 2}, {4, 5, 6, 7}, {0, 4, 7, 3}, {5, 1, 2, 6}, {0, 1, 5, 4}, {7, 6, 2, 3}};
        float[][] n = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}};
        for (int i = 0; i < 6; i++) for (int k = 0; k < 4; k++) {
            float[] v = p[f[i][k]];
            w.pos(v[0], v[1], v[2]).tex((45f + (k == 0 || k == 3 ? 1.6f : 0.2f)) / 64f, (28.2f + (k < 2 ? 0f : 1.6f)) / 64f).normal(n[i][0], n[i][1], n[i][2]).endVertex();
        }
        t.draw();
    }

    /** One bill standing up from the hand: dark green, a lighter middle and a dot, on both sides. */
    private static void bill(float z) {
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(7, DefaultVertexFormats.POSITION_COLOR);
        rect(w, -WIDE / 2f, 0f, WIDE / 2f, -LEN, z, 0x2E7D32);
        rect(w, -WIDE / 2f + 0.5f, -0.5f, WIDE / 2f - 0.5f, -LEN + 0.5f, z - 0.02f, 0x66BB6A);
        rect(w, -WIDE / 2f + 0.5f, -0.5f, WIDE / 2f - 0.5f, -LEN + 0.5f, z + 0.02f, 0x66BB6A);
        rect(w, -0.6f, -LEN / 2f - 0.6f, 0.6f, -LEN / 2f + 0.6f, z - 0.04f, 0x1B5E20);
        rect(w, -0.6f, -LEN / 2f - 0.6f, 0.6f, -LEN / 2f + 0.6f, z + 0.04f, 0x1B5E20);
        t.draw();
    }

    private static void rect(WorldRenderer w, float x1, float y1, float x2, float y2, float z, int rgb) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        w.pos(x1, y1, z).color(r, g, b, 1f).endVertex();
        w.pos(x2, y1, z).color(r, g, b, 1f).endVertex();
        w.pos(x2, y2, z).color(r, g, b, 1f).endVertex();
        w.pos(x1, y2, z).color(r, g, b, 1f).endVertex();
    }
}
