package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * The Christmas Santa hat (Christmas Mode). Built from colored boxes, no pictures. Units are 1/16 block, like the
 * player model: the head spans x -4..4, y -8..0 (up is negative), z -4..4 and the face looks toward -z.
 * (The old Hats mod with the other hats was removed; only the Santa hat for Christmas is left.)
 */
public class Hats implements LayerRenderer<AbstractClientPlayer> {
    private final RenderPlayer renderer;

    public Hats(RenderPlayer renderer) { this.renderer = renderer; }

    @Override
    public boolean shouldCombineTextures() { return false; }

    @Override
    public void doRenderLayer(AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float pt, float age,
                              float headYaw, float headPitch, float scale) {
        if (!Christmas.santa() || p != Minecraft.getMinecraft().thePlayer || p.isInvisible() || p.isDead) return;
        boolean tex = GL11.glIsEnabled(GL11.GL_TEXTURE_2D), light = GL11.glIsEnabled(GL11.GL_LIGHTING),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.pushMatrix();
        if (p.isSneaking()) GlStateManager.translate(0f, 0.2f, 0f);
        renderer.getMainModel().bipedHead.postRender(0.0625f);
        drawOnHead(age);
        if (tex) GlStateManager.enableTexture2D();
        if (light) GlStateManager.enableLighting();
        if (cull) GlStateManager.enableCull();
        if (blend) GlStateManager.enableBlend();
        GlStateManager.popMatrix();
    }

    /** Draws the hat on a head (call after bipedHead.postRender). Also used for your character on the title screen. */
    public static void drawOnHead(float age) {
        GlStateManager.pushMatrix();
        GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.disableBlend();
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
        santa(wr, 0xC8102E, age);
        t.draw();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    /**
     * Santa hat: a white fur band around the top of the head, a tall red cone made of 8 thin layers that get smaller and
     * curve back and to the side, then a floppy tip that bends down with a white pom-pom that swings a little.
     */
    private static void santa(WorldRenderer w, int red, float age) {
        box(w, -4.7f, -9.0f, -4.7f, 4.7f, -6.8f, 4.7f, 0xF4F6FF);                     // fur band (covers the top of the head)
        float y = -9.0f, x = 0f, z = 0f, hw = 0f;
        for (int i = 0; i < 8; i++) {                                                   // thin layers = a smooth curve
            hw = 4.1f - i * 0.4f;
            x = 0.045f * i * i;                                                         // curves to the side...
            z = 0.07f * i * i;                                                          // ...and back
            box(w, x - hw, y - 1f, z - hw, x + hw, y, z + hw, red);
            y -= 1f;
        }
        box(w, x + 0.6f, y - 0.2f, z - 1.1f, x + 2.6f, y + 1.6f, z + 1.1f, red);        // the tip bends over
        box(w, x + 2.2f, y + 1.0f, z - 0.9f, x + 3.8f, y + 3.0f, z + 0.9f, red);        // and hangs down
        float sw = (float) Math.sin(age * 0.15f) * 0.3f;                                 // pom-pom swings gently
        box(w, x + 2.6f + sw, y + 2.8f, z - 1.5f, x + 5.4f + sw, y + 5.6f, z + 1.5f, 0xF4F6FF);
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
}
