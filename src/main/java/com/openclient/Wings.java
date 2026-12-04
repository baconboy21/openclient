package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

import java.util.UUID;

/**
 * Wings: two bat-style wings on your back. They are drawn from shapes (no picture), flap by themselves, and
 * other OpenClient users see yours (the settings travel as a short text through the presence server).
 */
public class Wings implements LayerRenderer<AbstractClientPlayer> {
    // outline of one wing, {outward, up} in 1/16 blocks, measured from the shoulder; the fan centre is P
    private static final float[][] OUT = {{0.0f, 0.8f}, {6.0f, 7.5f}, {13.5f, 12.0f}, {20.2f, 12.8f}, {15.9f, 5.6f}, {23.2f, 3.8f}, {15.2f, -1.5f}, {18.8f, -4.5f}, {10.4f, -6.8f}, {11.2f, -9.0f}, {4.5f, -7.4f}, {4.5f, -6.0f}, {0.0f, -4.5f}};
    private static final float PX = 8f, PY = 2f;

    // Angel wing: soft arch on top, feathers (pointed tips) along the bottom
    private static final float[][] ANGEL = {{0f, 2f}, {5.6f, 8.0f}, {11.0f, 11.7f}, {16.2f, 14.2f}, {20.9f, 15.6f}, {25.1f, 15.9f}, {28.7f, 15.3f}, {31.5f, 13.8f}, {33.5f, 11.6f}, {34.7f, 8.8f}, {35.0f, 5.6f}, {35f, 5f}, {34.0f, 5.5f}, {33f, -3f}, {31.0f, -1.5f}, {29f, -9f}, {27.0f, -6.5f}, {25f, -13f}, {22.5f, -9.5f}, {20f, -15f}, {17.5f, -10.0f}, {15f, -14f}, {12.5f, -8.0f}, {10f, -11f}, {7.5f, -4.5f}, {5f, -7f}, {1.5f, -2f}};
    // Dragon wing (like the Ender Dragon's, but small): an arm with four finger bones and a membrane between them
    private static final float[][] DRAGON = {{0f, 1f}, {8f, 10f}, {20f, 17f}, {37f, 10f}, {32.0f, 6.0f}, {33f, -3f}, {25.5f, -5.0f}, {24f, -12f}, {15.5f, -9.5f}, {13f, -12f}, {6.0f, -6.5f}, {5f, -6f}, {0f, -2f}};
    private static final float[][] DRAGON_BONES = {{0f, 1f, 8f, 10f}, {8f, 10f, 20f, 17f}, {20f, 17f, 37f, 10f}, {20f, 17f, 33f, -3f}, {20f, 17f, 24f, -12f}, {20f, 17f, 13f, -12f}, {20f, 17f, 5f, -6f}};

    private static volatile java.util.Map<String, String> others = java.util.Collections.emptyMap();

    /** My wings as text, as "RRGGBB,size,speed,glow" ("" = none). */
    public static String mine() {
        Module m = Registry.wings;
        if (m == null || !m.isOn()) return "";
        int[] c = colors(m);
        return String.format(java.util.Locale.US, "%06X,%.1f,%.1f,%d,%d,%d,%06X", c[0],
                m.getF("size"), m.getF("speed"), m.getB("glow") ? 1 : 0, m.getI("style"), m.getB("rainbow") ? 1 : 0, c[1]);
    }

    /** Default look of each style: {outline, fill}. Bat = gray + near black, Angel = soft blue-white, Dragon = purple + black. */
    private static final int[][] STYLE_COLORS = {{0x8A8A94, 0x17171B}, {0xD7EAFF, 0xB9D4F2}, {0xB45AFF, 0x0D0912}};

    /** {outline, fill} that this module should draw with right now. */
    private static int[] colors(Module m) {
        int st = Math.max(0, Math.min(2, m.getI("style")));
        if (m.getB("auto")) return STYLE_COLORS[st];
        return new int[]{m.color("color") & 0xFFFFFF, m.color("color2") & 0xFFFFFF};
    }

    private static final java.util.Map<java.util.UUID, String> keys = new java.util.HashMap<java.util.UUID, String>();
    private static final java.util.Map<String, float[]> parsed = new java.util.HashMap<String, float[]>();

    public static void setOthers(java.util.Map<String, String> m) { others = m; }

    @Override
    public boolean shouldCombineTextures() { return false; }

    @Override
    public void doRenderLayer(AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float pt, float age,
                              float headYaw, float headPitch, float scale) {
        if (p.isInvisible() || p.isDead) return;
        Minecraft mc = Minecraft.getMinecraft();
        int rgb, rgb2;
        float size, speed;
        boolean glow, rainbow = false;
        int style = 0;
        if (p == mc.thePlayer) {
            Module m = Registry.wings;
            if (m == null || !m.isOn()) return;
            int[] cc = colors(m);
            rgb = cc[0]; rgb2 = cc[1];
            size = m.getF("size");
            speed = m.getF("speed");
            glow = m.getB("glow");
            style = m.getI("style");
            rainbow = m.getB("rainbow");
        } else {
            if (Registry.wings == null || others.isEmpty()) return;   // no server: other players' wings are never fetched
            if (p.getDistanceSqToEntity(mc.getRenderViewEntity() == null ? mc.thePlayer : mc.getRenderViewEntity()) > 48.0 * 48.0) return;   // too far to see; saves work in big fights
            String key = keys.get(p.getUniqueID());
            if (key == null) { key = p.getUniqueID().toString().replace("-", "").toLowerCase(); keys.put(p.getUniqueID(), key); }
            String s = others.get(key);
            if (s == null || s.length() == 0) return;
            float[] c = parsed.get(s);
            if (c == null) {
                try {
                    String[] a = s.split(",");
                    int r1 = Integer.parseInt(a[0], 16) & 0xFFFFFF;
                    float sz = Math.max(0.3f, Math.min(2.5f, Float.parseFloat(a[1])));
                    float sp = Math.max(0.1f, Math.min(4f, Float.parseFloat(a[2])));
                    int stl = a.length > 4 ? Math.max(0, Math.min(2, Integer.parseInt(a[4]))) : 0;
                    int r2 = a.length > 6 ? Integer.parseInt(a[6], 16) & 0xFFFFFF : STYLE_COLORS[stl][1];
                    c = new float[]{r1, sz, sp, a.length > 3 && a[3].equals("1") ? 1f : 0f, stl, a.length > 5 && a[5].equals("1") ? 1f : 0f, r2};
                } catch (Throwable t) {
                    c = new float[]{-1f};
                }
                if (parsed.size() > 500) parsed.clear();
                parsed.put(s, c);
            }
            if (c.length < 7) return;
            rgb = (int) c[0]; size = c[1]; speed = c[2]; glow = c[3] > 0f; style = (int) c[4]; rainbow = c[5] > 0f; rgb2 = (int) c[6];
        }
        draw(p, rgb, rgb2, size, speed, glow, style, rainbow, age, limbSwingAmount, scale);
    }

    private static int hsb(float h, float s, float v) { return java.awt.Color.HSBtoRGB(h, s, v); }

    /** Color of one point: your color, or a rainbow that slides along the wing and over time. */
    private static void put(WorldRenderer wr, float x, float y, float r, float g, float b, float mul, float alpha,
                            boolean rb, float hueT, float u, float white) {
        float cr = r, cg = g, cb = b;
        if (rb) {
            int c = hsb((hueT + u * 0.012f) % 1f, 0.8f, 1f);
            cr = ((c >> 16) & 255) / 255f; cg = ((c >> 8) & 255) / 255f; cb = (c & 255) / 255f;
        }
        cr = (cr + (1f - cr) * white) * mul; cg = (cg + (1f - cg) * white) * mul; cb = (cb + (1f - cb) * white) * mul;
        wr.pos(x, y, 0).color(cr, cg, cb, alpha).endVertex();
    }

    private static void draw(AbstractClientPlayer p, int rgb, int rgb2, float size, float speed, boolean glow, int style, boolean rainbow,
                             float age, float limbAmt, float unit) {
        boolean busy = limbAmt > 0.1f || !p.onGround;
        float rate = (busy ? 0.32f : 0.1f) * speed * (style == 2 ? 0.75f : 1f);
        float amp = busy ? 24f : 13f;
        float baseSweep = style == 1 ? 22f : style == 2 ? 30f : 32f;
        if (style == 1) amp *= 0.7f;
        if (style == 2) amp *= 1.2f;
        float sweep = baseSweep + amp * (float) Math.sin(age * rate);
        float dy = 1.0f, dz = 2.6f;
        if (p.isSneaking()) { sweep += 12f; dy += 3.2f; dz += 0.6f; }
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        float r2 = ((rgb2 >> 16) & 255) / 255f, g2 = ((rgb2 >> 8) & 255) / 255f, b2 = (rgb2 & 255) / 255f;
        float hueT = (System.currentTimeMillis() % 4000L) / 4000f;
        float[][] out = style == 1 ? ANGEL : style == 2 ? DRAGON : OUT;
        float cx = style == 1 ? 13f : style == 2 ? 14f : PX, cy = style == 1 ? 4f : 2f;
        float k = size * (style == 1 ? 0.72f : style == 2 ? 0.66f : 1f);   // angel and dragon shapes are bigger on paper, so they are scaled down to fit the player
        float fillMul = rainbow ? (style == 1 ? 0.95f : 0.45f) : 1f, fillA = style == 1 ? 0.95f : 0.82f, fillWhite = rainbow && style == 1 ? 0.55f : 0f;

        boolean tex = GL11.glIsEnabled(GL11.GL_TEXTURE_2D), light = GL11.glIsEnabled(GL11.GL_LIGHTING),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.depthMask(true);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        GlStateManager.pushMatrix();
        GlStateManager.scale(unit, unit, unit);      // everything below is in 1/16 blocks, like the player model
        for (int side = -1; side <= 1; side += 2) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(side * 1.5f, dy, dz);
            GlStateManager.rotate(-side * sweep, 0f, 1f, 0f);
            // membrane / feathers
            wr.begin(6, DefaultVertexFormats.POSITION_COLOR);
            put(wr, side * cx * k, -cy * k, r2, g2, b2, fillMul, fillA, rainbow, hueT, cx, fillWhite);
            for (int i = 0; i <= out.length; i++) {
                float[] o = out[i % out.length];
                put(wr, side * o[0] * k, -o[1] * k, r2, g2, b2, fillMul, fillA, rainbow, hueT, o[0], fillWhite);
            }
            t.draw();
            float white = style == 1 ? 0.7f : 0f;
            if (style == 1) {
                // feather lines: from the middle out to every notch
                GL11.glLineWidth(1.4f);
                wr.begin(1, DefaultVertexFormats.POSITION_COLOR);
                for (int i = 7; i < out.length; i += 2) {
                    put(wr, side * cx * k, -cy * k, r, g, b, 0.75f, 0.55f, rainbow, hueT, cx, 0.3f);
                    put(wr, side * out[i][0] * k, -out[i][1] * k, r, g, b, 0.75f, 0.55f, rainbow, hueT, out[i][0], 0.3f);
                }
                t.draw();
            }
            if (style == 2) {
                // bones: brighter, thicker lines, like the dragon's wing fingers
                GL11.glLineWidth(3f);
                wr.begin(1, DefaultVertexFormats.POSITION_COLOR);
                for (float[] bn : DRAGON_BONES) {
                    put(wr, side * bn[0] * k, -bn[1] * k, r, g, b, 0.9f, 1f, rainbow, hueT, bn[0], 0.1f);
                    put(wr, side * bn[2] * k, -bn[3] * k, r, g, b, 0.9f, 1f, rainbow, hueT, bn[2], 0.1f);
                }
                t.draw();
            }
            if (glow) {
                GL11.glLineWidth(6f);
                outline(t, wr, out, side, k, r, g, b, 0.18f, rainbow, hueT, white);
            }
            GL11.glLineWidth(2.2f);
            outline(t, wr, out, side, k, r, g, b, 1f, rainbow, hueT, white);
            GlStateManager.popMatrix();
        }
        GlStateManager.popMatrix();
        GL11.glLineWidth(1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        if (tex) GlStateManager.enableTexture2D();
        if (light) GlStateManager.enableLighting();
        if (cull) GlStateManager.enableCull();
        if (!blend) GlStateManager.disableBlend();
    }

    private static void outline(Tessellator t, WorldRenderer wr, float[][] out, int side, float k, float r, float g, float b, float a,
                                boolean rb, float hueT, float white) {
        wr.begin(2, DefaultVertexFormats.POSITION_COLOR);
        for (float[] o : out) put(wr, side * o[0] * k, -o[1] * k, r, g, b, 1f, a, rb, hueT, o[0], white);
        t.draw();
    }
}
