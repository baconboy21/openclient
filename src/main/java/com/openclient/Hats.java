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

/** Puts your hat and mask on your head. Units are 1/16 block, like the player model: up is negative and the face looks toward -z. */
public class Hats implements LayerRenderer<AbstractClientPlayer> {
    private final RenderPlayer renderer;

    public Hats(RenderPlayer renderer) { this.renderer = renderer; }

    @Override
    public boolean shouldCombineTextures() { return false; }

    @Override
    public void doRenderLayer(AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float pt, float age,
                              float headYaw, float headPitch, float scale) {
        boolean bare = p.getCurrentArmor(3) == null, horns = Registry.hats != null && Registry.hats.isOn() && (Registry.hats.getB("helmet") || bare),
                mask = Registry.masks != null && Registry.masks.isOn() && (Registry.masks.getB("helmet") || bare);
        if (!(horns || mask) || p != Minecraft.getMinecraft().thePlayer || p.isInvisible() || p.isDead) return;
        boolean tex = GL11.glIsEnabled(GL11.GL_TEXTURE_2D), light = GL11.glIsEnabled(GL11.GL_LIGHTING),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), blend = GL11.glIsEnabled(GL11.GL_BLEND);
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        try {
        GlStateManager.pushMatrix();
        if (p.isSneaking()) GlStateManager.translate(0f, 0.2f, 0f);
        renderer.getMainModel().bipedHead.postRender(0.0625f);
        float bright = CosModel.lightAt(p);
        if (horns) hat(age, bright);
        if (mask) Wear.head(Registry.masks, "mask" + Registry.masks.getI("mask"), age, bright);
        if (tex) GlStateManager.enableTexture2D();
        if (light) GlStateManager.enableLighting();
        if (cull) GlStateManager.enableCull();
        if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
        GlStateManager.popMatrix();
        } catch (Throwable t) {
            Knives.logOnce("hat", t);
        } finally {
            Knives.restoreStack(depth);
        }
    }

    /** The hat you picked, on a head (call after bipedHead.postRender). */
    static void hat(float age, float light) {
        int k = Registry.hats.getI("hat");
        if (k == 0) horns(age);
        else Wear.head(Registry.hats, Wear.hatFile(k), age, light);
    }

    /** The horns on a head (call after bipedHead.postRender): in F5, on the title screen and in the preview. */
    static void horns(float age) {
        Module m = Registry.hats;
        float a = age * m.getF("hspeed");
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, -0.25f, m.getF("hback") * 0.0625f);
        GlStateManager.rotate(-m.getF("tilt"), 1f, 0f, 0f);            // leans back or forward around the middle of the head
        GlStateManager.translate(0f, 0.25f, 0f);
        Knives.drawHorns(m.getF("hsize"), m.getF("hup"), m.getF("spread"), a);
        if (m.getB("fire")) drawFire(a, m.getF("fsize"), m.color("fcolor") & 0xFFFFFF, Knives.hornBob(a));
        GlStateManager.popMatrix();
    }

    // ---- drawing helpers

    static void box(WorldRenderer w, float x0, float y0, float z0, float x1, float y1, float z1, int rgb) {
        quad(w, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, rgb, 1f);       // top (y0 is the higher one: up is negative)
        quad(w, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, rgb, 0.5f);     // bottom
        quad(w, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, rgb, 0.82f);    // front
        quad(w, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, rgb, 0.82f);    // back
        quad(w, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, rgb, 0.66f);    // left
        quad(w, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, rgb, 0.66f);    // right
    }

    static void quad(WorldRenderer w, float ax, float ay, float az, float bx, float by, float bz,
                     float cx, float cy, float cz, float dx, float dy, float dz, int rgb, float shade) {
        float r = ((rgb >> 16) & 255) / 255f * shade, g = ((rgb >> 8) & 255) / 255f * shade, b = (rgb & 255) / 255f * shade;
        w.pos(ax, ay, az).color(r, g, b, 1f).endVertex();
        w.pos(bx, by, bz).color(r, g, b, 1f).endVertex();
        w.pos(cx, cy, cz).color(r, g, b, 1f).endVertex();
        w.pos(dx, dy, dz).color(r, g, b, 1f).endVertex();
    }
    // =================================================================== fire between the horns

    private static final net.minecraft.util.ResourceLocation[] FLAME = {
            new net.minecraft.util.ResourceLocation("openclient", "textures/hats/flame0.png"),
            new net.minecraft.util.ResourceLocation("openclient", "textures/hats/flame1.png")};
    private static boolean flameSmooth = false;
    private static final java.nio.FloatBuffer MV = net.minecraft.client.renderer.GLAllocation.createDirectFloatBuffer(16);
    /** Each flame layer: picture, width, height (pixels), see-through, how fast it moves, where its wobble starts, mirrored. */
    private static final float[][] LAYERS = {
            {0, 12f, 20f, 0.80f, 1.00f, 0.0f, 0},
            {1, 10f, 17f, 0.60f, 1.35f, 2.1f, 1},
            {0, 6.5f, 11f, 0.55f, 1.70f, 4.3f, 1}};

    /**
     * A soft glowing fireball rising from the top of the head, between the horns, like a Roblox fire hat. A few
     * flame pictures (made for OpenClient, smooth, no pixels) are stacked; each one flickers, stretches and wobbles
     * at its own speed, always faces the camera, and glows (adds light) so it stays bright in the dark.
     * size: 1 = normal, color: white = real fire colors, bob: the same small float up and down as the horns.
     */
    static void drawFire(float age, float size, int color, float bob) {
        Minecraft mc = Minecraft.getMinecraft();
        float bx = net.minecraft.client.renderer.OpenGlHelper.lastBrightnessX, by = net.minecraft.client.renderer.OpenGlHelper.lastBrightnessY;
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, 240f, 240f);
        float r = ((color >> 16) & 255) / 255f, g = ((color >> 8) & 255) / 255f, b = (color & 255) / 255f;
        GlStateManager.pushMatrix();
        GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
        GlStateManager.translate(0f, -8f + bob, 0f);             // the top of the head, in the middle
        // face the camera: keep where we are and how big things are, drop the turning
        ((java.nio.Buffer) MV).clear();               // (cast: the game runs on Java 8)
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MV);
        float up = MV.get(5) < 0f ? -1f : 1f;                    // menus count y downward, the world counts it upward
        ((java.nio.Buffer) MV).clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MV);
        float s = (float) Math.sqrt(MV.get(0) * MV.get(0) + MV.get(1) * MV.get(1) + MV.get(2) * MV.get(2));
        MV.put(0, s); MV.put(1, 0); MV.put(2, 0);
        MV.put(4, 0); MV.put(5, s * up); MV.put(6, 0);
        MV.put(8, 0); MV.put(9, 0); MV.put(10, s);
        ((java.nio.Buffer) MV).rewind();
        GL11.glLoadMatrix(MV);                                   // from here: x right, y UP, in pixels
        GlStateManager.scale(size, size, size);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0);       // glow: each layer adds its light
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.003f);
        GlStateManager.depthMask(false);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        int q = Cosmetics.quality(), left = q == Cosmetics.LOW ? 1 : q == Cosmetics.MEDIUM ? 2 : LAYERS.length;   // fewer layers = less glow to draw
        for (float[] L : LAYERS) {
            if (left-- <= 0) break;
            mc.getTextureManager().bindTexture(FLAME[(int) L[0]]);
            if (!flameSmooth) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            }
            float tm = age * 0.25f * L[4] + L[5];
            float sx = 1f + 0.07f * MathHelper.sin(tm * 1.3f);
            float sy = 1f + 0.09f * MathHelper.sin(tm * 1.7f + 1f) + 0.04f * MathHelper.sin(tm * 3.1f);
            float sway = 0.5f * MathHelper.sin(tm * 0.9f);
            float roll = 4f * MathHelper.sin(tm * 0.7f);
            float hw = L[1] * sx / 2f, h = L[2] * sy;
            float u0 = L[6] > 0 ? 1f : 0f, u1 = 1f - u0;
            GlStateManager.pushMatrix();
            GlStateManager.rotate(roll, 0f, 0f, 1f);
            GlStateManager.color(r, g, b, L[3]);
            w.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            w.pos(-hw, -1f, 0).tex(u0, 1).endVertex();
            w.pos(hw, -1f, 0).tex(u1, 1).endVertex();
            w.pos(hw + sway, h - 1f, 0).tex(u1, 0).endVertex();
            w.pos(-hw + sway, h - 1f, 0).tex(u0, 0).endVertex();
            t.draw();
            GlStateManager.popMatrix();
        }
        flameSmooth = true;
        GlStateManager.depthMask(true);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
        net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, bx, by);
    }
}
