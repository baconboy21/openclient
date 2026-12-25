package com.openclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * A little ghost that floats around you (part of the Ghost Module). Our own pixel design:
 * a round head, big eyes and a curly tail. It always faces the camera and bobs up and down.
 */
public final class GhostFloat {
    private GhostFloat() {}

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

    private static boolean lapping = false;
    private static long lapStart = 0L, nextVisit = 0L;
    private static double startAng = 0.0;

    /** Drawn after the players and mobs (from a Fabric world render event). */
    public static void render(net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext ctx) {
        Module m = Registry.ghost;
        if (m == null || !m.isOn() || !m.getB("floater")) return;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        net.minecraft.client.player.LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;
        net.minecraft.client.Camera cam = mc.gameRenderer.mainCamera();
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        net.minecraft.world.phys.Vec3 v = cam.position(), pp = p.getPosition(pt);
        long nowMs = System.currentTimeMillis();
        double time = (nowMs % 1000000L) / 1000.0;
        double ang = time * 0.9;
        long wait = (long) (m.getF("wait") * 1000f);
        if (!mc.options.getCameraType().isFirstPerson()) {
            if (!m.getB("tpshow")) return;                       // third person: only if you want it
        } else {
            int mode = m.getI("fpmode");
            if (mode == 2) return;                              // never on screen
            if (mode == 0) {
                // comes and goes: one lap starting behind you, then away for a few seconds
                final double speed = 0.9, lapMs = 2 * Math.PI / speed * 1000.0;
                if (nextVisit == 0L) nextVisit = nowMs + wait;
                if (!lapping && nowMs >= nextVisit) {
                    lapping = true; lapStart = nowMs;
                    double yawRad = Math.toRadians(p.getYRot());
                    startAng = Math.atan2(Math.cos(yawRad), -Math.sin(yawRad)) + Math.PI;   // straight behind the camera
                }
                if (!lapping) return;
                double t = nowMs - lapStart;
                if (t > lapMs) { lapping = false; nextVisit = nowMs + wait; return; }
                ang = startAng + t / 1000.0 * speed;
            }
        }
        double wx = pp.x + Math.cos(ang) * 1.05 - v.x;
        double wy = pp.y + 1.55 + Math.sin(time * 2.1) * 0.12 - v.y;
        double wz = pp.z + Math.sin(ang) * 1.05 - v.z;
        int rgb = m.getB("rainbow") ? (java.awt.Color.HSBtoRGB((float) ((time * 0.25) % 1.0), 0.7f, 1f) & 0xFFFFFF) : (m.color("floatcolor") & 0xFFFFFF);
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;

        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(wx, wy, wz);
        ps.rotate(cam.rotation());                              // face the camera
        ps.rotate(com.mojang.math.Axis.ZP.rotationDegrees((float) Math.sin(time * 1.7) * 6f));   // sway
        float u = 0.045f * m.getF("floatsize");
        ps.scale(-u, -u, u);
        ctx.submitNodeCollector().submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads(), (pose, vc) -> body(pose, vc, r, g, b));
        ps.popPose();
    }

    private static void body(PoseStack.Pose pose, VertexConsumer vc, float r, float g, float b) {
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
                vc.addVertex(pose, x0, y0, 0).setColor(cr, cg, cb, ca);
                vc.addVertex(pose, x0 + 1, y0, 0).setColor(cr, cg, cb, ca);
                vc.addVertex(pose, x0 + 1, y0 + 1, 0).setColor(cr, cg, cb, ca);
                vc.addVertex(pose, x0, y0 + 1, 0).setColor(cr, cg, cb, ca);
            }
        }
    }
}
