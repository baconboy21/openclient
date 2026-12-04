package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/**
 * A little ghost that floats around you (part of the Ghost Module). It is our own pixel design:
 * a round head, big eyes and a curly tail. It always faces the camera and bobs up and down.
 */
public class GhostFloat {
    // B = body, W = eye white, P = pupil, K = blush
    private static final String[] ROWS = {
            "...BBBB...",
            "..BBBBBB..",
            ".BBBBBBBB.",
            ".BWWBBWWB.",
            ".BPWBBPWB.",
            ".BBBBBBBB.",
            ".BKBBBBKB.",
            ".BBBBBBBB.",
            "..BBBBBB..",
            "..BBBBBB..",
            "...BBBB...",
            "....BBB...",
            ".....BB...",
            "......B..."};

    private boolean lapping = false;
    private long lapStart = 0L, nextVisit = 0L;
    private double startAng = 0.0;

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent e) {
        Module m = Registry.ghost;
        if (m == null || !m.isOn() || !m.getB("floater")) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.getRenderViewEntity() == null) return;
        net.minecraft.entity.Entity v = mc.getRenderViewEntity();
        float pt = e.partialTicks;
        double vx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt;
        double vy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt;
        double vz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
        net.minecraft.client.entity.EntityPlayerSP p = mc.thePlayer;
        double px = p.lastTickPosX + (p.posX - p.lastTickPosX) * pt;
        double py = p.lastTickPosY + (p.posY - p.lastTickPosY) * pt;
        double pz = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * pt;
        long nowMs = System.currentTimeMillis();
        double time = (nowMs % 1000000L) / 1000.0;
        double ang = time * 0.9;
        if (mc.gameSettings.thirdPersonView != 0) {
            if (!m.getB("tpshow")) return;                  // third person: same spin speed as always
        } else {
            int mode = m.getI("fpmode");
            if (mode == 2) return;                          // never on screen
            if (mode == 0) {
                // comes and goes: one lap (same speed) starting behind you, then away for "wait" seconds
                final double speed = 0.9, lapMs = 2 * Math.PI / speed * 1000.0;
                if (nextVisit == 0L) nextVisit = nowMs + (long) (m.getF("wait") * 1000f);
                if (!lapping && nowMs >= nextVisit) {
                    lapping = true; lapStart = nowMs;
                    double yawRad = Math.toRadians(p.rotationYaw);
                    startAng = Math.atan2(Math.cos(yawRad), -Math.sin(yawRad)) + Math.PI;   // straight behind the camera
                }
                if (!lapping) return;
                double t = nowMs - lapStart;
                if (t > lapMs) { lapping = false; nextVisit = nowMs + (long) (m.getF("wait") * 1000f); return; }
                ang = startAng + t / 1000.0 * speed;
            }
        }
        double wx = px + Math.cos(ang) * 1.05 - vx;
        double wy = py + 1.55 + Math.sin(time * 2.1) * 0.12 - vy;
        double wz = pz + Math.sin(ang) * 1.05 - vz;

        int rgb = m.getB("rainbow") ? (java.awt.Color.HSBtoRGB((float) ((time * 0.25) % 1.0), 0.7f, 1f) & 0xFFFFFF) : (m.color("floatcolor") & 0xFFFFFF);
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;

        net.minecraft.client.renderer.entity.RenderManager rm = mc.getRenderManager();
        GlStateManager.pushMatrix();
        GlStateManager.translate(wx, wy, wz);
        GlStateManager.rotate(-rm.playerViewY, 0f, 1f, 0f);            // face the camera
        GlStateManager.rotate(rm.playerViewX, 1f, 0f, 0f);
        GlStateManager.rotate((float) Math.sin(time * 1.7) * 6f, 0f, 0f, 1f);   // sway
        float u = 0.045f * m.getF("floatsize");
        GlStateManager.scale(u, -u, u);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
        float ox = -ROWS[0].length() / 2f, oy = -ROWS.length / 2f;
        for (int y = 0; y < ROWS.length; y++) {
            String row = ROWS[y];
            for (int x = 0; x < row.length(); x++) {
                char c = row.charAt(x);
                if (c == '.') continue;
                float cr, cg, cb, ca = 0.92f;
                if (c == 'W') { cr = 1f; cg = 1f; cb = 1f; }
                else if (c == 'P') { cr = 0.1f; cg = 0.1f; cb = 0.2f; }
                else if (c == 'K') { cr = Math.min(1f, r * 0.5f + 0.6f); cg = g * 0.5f + 0.2f; cb = b * 0.5f + 0.3f; }
                else { cr = r; cg = g; cb = b; ca = 0.86f; }
                float x0 = ox + x, y0 = oy + y;
                wr.pos(x0, y0, 0).color(cr, cg, cb, ca).endVertex();
                wr.pos(x0 + 1, y0, 0).color(cr, cg, cb, ca).endVertex();
                wr.pos(x0 + 1, y0 + 1, 0).color(cr, cg, cb, ca).endVertex();
                wr.pos(x0, y0 + 1, 0).color(cr, cg, cb, ca).endVertex();
            }
        }
        t.draw();
        GlStateManager.enableTexture2D();
        GlStateManager.enableCull();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }
}
