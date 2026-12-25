package com.openclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Celestial Weather "Glowing rain": when it rains, glowing drops in your two colors fall around you (drawn as light). */
public final class GlowRain {
    private GlowRain() {}

    private static final Random R = new Random();
    private static final List<double[]> DROPS = new ArrayList<double[]>();   // x, y, z, mix, covered
    private static long last = 0L;

    public static void render(net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext ctx) {
        Module m = Registry.weather;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        long now = System.currentTimeMillis();
        float dt = last == 0L ? 0f : Math.min(0.1f, (now - last) / 1000f);
        last = now;
        if (m == null || !m.isOn() || !m.getB("rain") || mc.player == null || mc.level == null) { DROPS.clear(); return; }
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if (mc.level.getRainLevel(pt) <= 0.2f) { DROPS.clear(); return; }
        if (mc.isPaused()) dt = 0f;
        net.minecraft.world.phys.Vec3 cam = mc.gameRenderer.mainCamera().position();
        net.minecraft.world.phys.Vec3 pp = mc.player.getPosition(pt);
        double cx = pp.x, cy = pp.y, cz = pp.z;
        while (DROPS.size() < 220) DROPS.add(place(mc, new double[5], cx, cy, cz, true));
        int c1 = m.color("c1") & 0xFFFFFF, c2 = m.color("c2") & 0xFFFFFF;
        final float step = dt;
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), net.minecraft.client.renderer.rendertype.RenderTypes.lightning(), (pose, vc) -> drops(mc, pose, vc, step, cam, cx, cy, cz, c1, c2));
    }

    private static void drops(net.minecraft.client.Minecraft mc, PoseStack.Pose pose, VertexConsumer vc, float dt, net.minecraft.world.phys.Vec3 cam, double cx, double cy, double cz, int c1, int c2) {
        for (double[] d : DROPS) {
            d[1] -= 16 * dt;
            double dx = d[0] - cx, dz = d[2] - cz;
            if (d[1] < cy - 5 || dx * dx + dz * dz > 13 * 13) place(mc, d, cx, cy, cz, false);
            if (d[4] > 0.5) continue;                                      // under a roof: no drop
            float rx = (float) (d[0] - cam.x), ry = (float) (d[1] - cam.y), rz = (float) (d[2] - cam.z);
            float len = (float) Math.sqrt(rx * rx + rz * rz);
            if (len < 0.01f) continue;
            float sx = -rz / len * 0.022f, sz = rx / len * 0.022f;         // a thin streak that faces you
            int rgb = mix(c1, c2, (float) d[3]);
            float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
            vc.addVertex(pose, rx - sx, ry, rz - sz).setColor(r, g, b, 0.7f);
            vc.addVertex(pose, rx + sx, ry, rz + sz).setColor(r, g, b, 0.7f);
            vc.addVertex(pose, rx + sx, ry + 0.7f, rz + sz).setColor(r, g, b, 0f);
            vc.addVertex(pose, rx - sx, ry + 0.7f, rz - sz).setColor(r, g, b, 0f);
        }
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static double[] place(net.minecraft.client.Minecraft mc, double[] d, double cx, double cy, double cz, boolean anyHeight) {
        double a = R.nextDouble() * Math.PI * 2, r = Math.sqrt(R.nextDouble()) * 11;
        d[0] = cx + Math.cos(a) * r;
        d[2] = cz + Math.sin(a) * r;
        d[1] = anyHeight ? cy - 4 + R.nextDouble() * 14 : cy + 8 + R.nextDouble() * 6;
        d[3] = R.nextFloat();
        d[4] = mc.level.canSeeSky(net.minecraft.core.BlockPos.containing(d[0], d[1], d[2])) ? 0 : 1;
        return d;
    }
}
