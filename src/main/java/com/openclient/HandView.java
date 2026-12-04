package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Low Fire: the fire on your screen while you burn is drawn lower and see-through, so you can still see.
 * Item Position: before() / after() are called by the patched first-person item drawing (see OldAnimTransformer).
 */
public class HandView {
    /** The preview screen's "show the normal look" switch: skip Item Position for a moment. */
    static boolean previewOff = false;

    // ====================================================== Low Fire

    @SubscribeEvent
    public void onOverlay(RenderBlockOverlayEvent e) {
        if (e.overlayType != RenderBlockOverlayEvent.OverlayType.FIRE) return;
        Module m = Registry.lowFire;
        if (m == null || !m.isOn()) return;
        e.setCanceled(true);                                       // we draw our own, lower one
        if (m.getB("hide")) return;
        try {
            drawFire(m.getF("height") / 100f, m.getF("opacity") / 100f);
        } catch (Throwable ignored) {}
    }

    /** Minecraft's own first-person fire, moved down by 'down' and drawn at 'alpha'. */
    static void drawFire(float down, float alpha) {
        Minecraft mc = Minecraft.getMinecraft();
        Tessellator tes = Tessellator.getInstance();
        WorldRenderer wr = tes.getWorldRenderer();
        GlStateManager.color(1f, 1f, 1f, alpha);
        GlStateManager.depthFunc(519);
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        TextureAtlasSprite sp = mc.getTextureMapBlocks().getAtlasSprite("minecraft:blocks/fire_layer_1");
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        float u0 = sp.getMinU(), u1 = sp.getMaxU(), v0 = sp.getMinV(), v1 = sp.getMaxV();
        for (int i = 0; i < 2; i++) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(-(i * 2 - 1) * 0.24f, -0.3f - down, 0f);
            GlStateManager.rotate((i * 2 - 1) * 10f, 0f, 1f, 0f);
            wr.begin(7, DefaultVertexFormats.POSITION_TEX);
            wr.pos(-0.5, -0.5, -0.5).tex(u1, v1).endVertex();
            wr.pos(0.5, -0.5, -0.5).tex(u0, v1).endVertex();
            wr.pos(0.5, 0.5, -0.5).tex(u0, v0).endVertex();
            wr.pos(-0.5, 0.5, -0.5).tex(u1, v0).endVertex();
            tes.draw();
            GlStateManager.popMatrix();
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        GlStateManager.depthFunc(515);
    }

    // ====================================================== Item Position (called from the patched ItemRenderer)

    /** Start of placing the held item: move it. */
    public static void before() {
        try {
            Module m = Registry.itemPos;
            if (m == null || !m.isOn() || previewOff) return;
            GlStateManager.translate(m.getF("x"), m.getF("y"), -m.getF("z"));
        } catch (Throwable ignored) {}
    }

    /** End of placing the held item: turn it and resize it around its own middle. */
    public static void after() {
        looks();
        try {
            Module m = Registry.itemPos;
            if (m == null || !m.isOn() || previewOff) return;
            float rx = m.getF("rx"), ry = m.getF("ry"), rz = m.getF("rz"), s = m.getF("size");
            if (rx != 0f) GlStateManager.rotate(rx, 1f, 0f, 0f);
            if (ry != 0f) GlStateManager.rotate(ry, 0f, 1f, 0f);
            if (rz != 0f) GlStateManager.rotate(rz, 0f, 0f, 1f);
            if (s != 1f) GlStateManager.scale(s, s, s);
        } catch (Throwable ignored) {}
    }

    /** PvP Looks: a size for each kind of held item (smaller swords like most PvP packs). Called after after(). */
    public static void looks() {
        try {
            Module m = Registry.pvpLooks;
            if (m == null || !m.isOn() || previewOff) return;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
            net.minecraft.item.ItemStack st = mc.thePlayer == null ? null : mc.thePlayer.getHeldItem();
            if (st == null) return;
            net.minecraft.item.Item it = st.getItem();
            String k = it instanceof net.minecraft.item.ItemSword ? "sword" : it instanceof net.minecraft.item.ItemBlock ? "block"
                    : it instanceof net.minecraft.item.ItemBow ? "bow" : it instanceof net.minecraft.item.ItemTool ? "tool" : "other";
            float s = m.getF(k);
            if (s != 1f) GlStateManager.scale(s, s, s);
        } catch (Throwable ignored) {}
    }
}
