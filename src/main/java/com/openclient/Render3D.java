package com.openclient;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/** Things drawn in the 3D world: the block outline and the build-height-limit plane. */
public class Render3D {

    // ---------------- real players only (no NPCs) ----------------
    /** A real player is one that is in the tab list. Server NPCs (fake players) are not, so they are skipped. */
    public static boolean isRealPlayer(EntityPlayer p) {
        Minecraft mc = Minecraft.getMinecraft();
        if (p == mc.thePlayer) return true;
        if (mc.getNetHandler() == null) return false;
        return mc.getNetHandler().getPlayerInfo(p.getUniqueID()) != null;
    }

    // ---------------- hitboxes: only a white box, only on players ----------------
    @SubscribeEvent
    public void onHitboxes(RenderWorldLastEvent e) {
        if (!Registry.hitbox.isOn()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.getRenderViewEntity() == null) return;
        net.minecraft.entity.Entity v = mc.getRenderViewEntity();
        float pt = e.partialTicks;
        double vx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt;
        double vy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt;
        double vz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
        boolean started = false;
        for (EntityPlayer p : mc.theWorld.playerEntities) {
            if (p.isDead) continue;
            if (p == mc.thePlayer && mc.gameSettings.thirdPersonView == 0) continue;
            double dx0 = p.posX - vx, dz0 = p.posZ - vz;
            if (dx0 * dx0 + dz0 * dz0 > 96.0 * 96.0) continue;                 // too far to matter
            if (!isRealPlayer(p)) continue;
            if (!started) {
                started = true;
                GlStateManager.disableTexture2D();
                GlStateManager.disableLighting();
                GlStateManager.disableCull();
                GlStateManager.disableBlend();
            }
            double x = p.lastTickPosX + (p.posX - p.lastTickPosX) * pt - vx;
            double y = p.lastTickPosY + (p.posY - p.lastTickPosY) * pt - vy;
            double z = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * pt - vz;
            double hw = p.width / 2.0;
            RenderGlobal.drawOutlinedBoundingBox(new AxisAlignedBB(x - hw, y, z - hw, x + hw, y + p.height, z + hw), 255, 255, 255, 255);
        }
        if (started) {
            GlStateManager.enableTexture2D();
            GlStateManager.enableCull();
        }
    }

    // ---------------- block outline ----------------
    @SubscribeEvent
    public void onHighlight(DrawBlockHighlightEvent e) {
        Module m = Registry.outline;
        if (!m.isOn()) return;
        MovingObjectPosition mop = e.target;
        if (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;
        Minecraft mc = Minecraft.getMinecraft();
        World w = mc.theWorld;
        BlockPos pos = mop.getBlockPos();
        Block b = w.getBlockState(pos).getBlock();
        if (b.getMaterial() == Material.air || !w.getWorldBorder().contains(pos)) return;
        e.setCanceled(true);

        b.setBlockBoundsBasedOnState(w, pos);
        EntityPlayer p = e.player;
        float pt = e.partialTicks;
        double dx = p.lastTickPosX + (p.posX - p.lastTickPosX) * pt;
        double dy = p.lastTickPosY + (p.posY - p.lastTickPosY) * pt;
        double dz = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * pt;
        AxisAlignedBB bb = b.getSelectedBoundingBox(w, pos).expand(0.002, 0.002, 0.002).offset(-dx, -dy, -dz);

        int c = m.color("color");
        int r = (c >> 16) & 255, g = (c >> 8) & 255, bl = c & 255;
        float fill = m.getF("fill");

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        if (m.getB("walls")) GlStateManager.disableDepth();
        if (fill > 0.01f) fillBox(bb, r, g, bl, (int) (fill * 255f));
        GL11.glLineWidth(m.getF("thick"));
        RenderGlobal.drawOutlinedBoundingBox(bb, r, g, bl, 255);
        GL11.glLineWidth(1.0f);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    private static void fillBox(AxisAlignedBB b, int r, int g, int bl, int a) {
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
        // bottom, top
        quad(wr, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, r, g, bl, a);
        quad(wr, b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ, r, g, bl, a);
        // north, south
        quad(wr, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.minY, b.minZ, r, g, bl, a);
        quad(wr, b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, r, g, bl, a);
        // west, east
        quad(wr, b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, r, g, bl, a);
        quad(wr, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ, r, g, bl, a);
        t.draw();
    }

    private static void quad(WorldRenderer wr, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4,
                             int r, int g, int b, int a) {
        wr.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        wr.pos(x2, y2, z2).color(r, g, b, a).endVertex();
        wr.pos(x3, y3, z3).color(r, g, b, a).endVertex();
        wr.pos(x4, y4, z4).color(r, g, b, a).endVertex();
    }

    // ---------------- build height limit plane ----------------
    // ---------------- block break progress, drawn inside the block ----------------
    @SubscribeEvent
    public void onBreakWorld(RenderWorldLastEvent e) {
        HudElement m = Registry.breakProgress;
        if (!m.isOn() || !m.getB("world") || Elements2.breakPos == null) return;
        float prog = Elements2.breakProgress;
        if (prog <= 0.001f) return;
        Minecraft mc = Minecraft.getMinecraft();
        BlockPos pos = Elements2.breakPos;
        Block b = mc.theWorld.getBlockState(pos).getBlock();
        if (b.getMaterial() == Material.air) return;
        b.setBlockBoundsBasedOnState(mc.theWorld, pos);
        EntityPlayer p = mc.thePlayer;
        float pt = e.partialTicks;
        double dx = p.lastTickPosX + (p.posX - p.lastTickPosX) * pt;
        double dy = p.lastTickPosY + (p.posY - p.lastTickPosY) * pt;
        double dz = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * pt;
        AxisAlignedBB full = b.getSelectedBoundingBox(mc.theWorld, pos).offset(-dx, -dy, -dz);
        double cx = (full.minX + full.maxX) / 2, cy = (full.minY + full.maxY) / 2, cz = (full.minZ + full.maxZ) / 2;
        double k = Math.min(1f, prog);
        double hx = (full.maxX - full.minX) / 2 * k, hy = (full.maxY - full.minY) / 2 * k, hz = (full.maxZ - full.minZ) / 2 * k;
        AxisAlignedBB in = new AxisAlignedBB(cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz);
        int c = m.color();
        int r = (c >> 16) & 255, g = (c >> 8) & 255, bl = c & 255;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();
        fillBox(in, r, g, bl, 150);
        if (m.getB("outline")) {
            int oc = m.color("ocolor");
            GL11.glLineWidth(2f);
            RenderGlobal.drawOutlinedBoundingBox(full.expand(0.002, 0.002, 0.002), (oc >> 16) & 255, (oc >> 8) & 255, oc & 255, 255);
            GL11.glLineWidth(1f);
        }
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();

        if (m.getB("percent")) {
            String txt = (int) (Math.min(1f, prog) * 100) + "%";
            if (Elements2.breakRate > 0.01f) {
                float left = Math.max(0f, (1f - prog) / Elements2.breakRate);
                txt += "  " + String.format(java.util.Locale.US, "%.1fs", left);
            }
            net.minecraft.client.gui.FontRenderer fr = mc.fontRendererObj;
            GlStateManager.pushMatrix();
            GlStateManager.translate(cx, full.maxY + 0.35, cz);
            GlStateManager.rotate(-mc.getRenderManager().playerViewY, 0f, 1f, 0f);
            GlStateManager.rotate(mc.getRenderManager().playerViewX, 1f, 0f, 0f);
            GlStateManager.scale(-0.025f, -0.025f, 0.025f);
            GlStateManager.disableLighting();
            GlStateManager.disableDepth();
            fr.drawStringWithShadow(txt, -fr.getStringWidth(txt) / 2f, 0, 0xFFFFFFFF);
            GlStateManager.enableDepth();
            GlStateManager.popMatrix();
        }
    }

    @SubscribeEvent
    public void onWorld(RenderWorldLastEvent e) {
        Module m = Registry.heightLimit;
        if (!m.isOn() || !m.getB("plane")) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.thePlayer;
        if (p == null || mc.theWorld == null) return;
        float pt = e.partialTicks;
        double px = p.lastTickPosX + (p.posX - p.lastTickPosX) * pt;
        double py = p.lastTickPosY + (p.posY - p.lastTickPosY) * pt;
        double pz = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * pt;
        double limit = m.getF("limit");
        if (Math.abs(py - limit) > m.getF("range")) return;

        int c = m.color("color");
        int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
        int R = 8;
        int cx = (int) Math.floor(px), cz = (int) Math.floor(pz);
        double y = limit - py;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GL11.glLineWidth(2.0f);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(1, DefaultVertexFormats.POSITION_COLOR);
        for (int i = -R; i <= R; i++) {
            double x = cx + i - px;
            double z = cz + i - pz;
            int a = Math.max(30, 190 - Math.abs(i) * 18);
            wr.pos(x, y, cz - R - pz).color(r, g, b, a).endVertex();
            wr.pos(x, y, cz + R + 1 - pz).color(r, g, b, a).endVertex();
            wr.pos(cx - R - px, y, z).color(r, g, b, a).endVertex();
            wr.pos(cx + R + 1 - px, y, z).color(r, g, b, a).endVertex();
        }
        t.draw();
        GL11.glLineWidth(1.0f);
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }
}
