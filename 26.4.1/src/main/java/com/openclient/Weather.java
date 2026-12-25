package com.openclient;

import com.openclient.compat.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Celestial Weather: glowing stardust floats around you and meteors streak across the sky.
 * Made with Minecraft's own particles, only on your screen.
 */
public final class Weather {
    private Weather() {}

    private static final Random R = new Random();
    private static final List<double[]> METEORS = new ArrayList<double[]>();   // x, y, z, dx, dy, dz, ticks left

    /** Every tick, from OpenClient. */
    public static void tick() {
        Module m = Registry.weather;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (m == null || !m.isOn() || mc.player == null || mc.level == null || mc.isPaused()) { METEORS.clear(); return; }
        if (m.getB("night")) {
            long t = mc.level.getDefaultClockTime() % 24000L;
            if (t < 13000L || t > 23000L) { METEORS.clear(); return; }
        }
        int c1 = m.color("c1"), c2 = m.color("c2");
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();

        if (m.getB("dust")) {                                   // stardust drifting around you
            float per = m.getF("amount") / 20f;
            int n = (int) per + (R.nextFloat() < per - (int) per ? 1 : 0);
            for (int i = 0; i < n; i++) {
                double x = px + (R.nextDouble() - 0.5) * 24, y = py + R.nextDouble() * 10 - 2, z = pz + (R.nextDouble() - 0.5) * 24;
                int c = R.nextBoolean() ? c1 : c2;
                mc.level.addParticle(new net.minecraft.core.particles.DustParticleOptions(c, 0.6f + R.nextFloat() * 0.6f),
                        x, y, z, (R.nextDouble() - 0.5) * 0.02, 0.01, (R.nextDouble() - 0.5) * 0.02);
            }
        }

        if (m.getB("meteors")) {
            // about one meteor every 6 seconds at rate 1, sometimes a whole shower
            if (R.nextFloat() < 0.008f * m.getF("rate")) {
                int count = R.nextFloat() < 0.15f ? 4 + R.nextInt(5) : 1;
                double ang = R.nextDouble() * Math.PI * 2;
                for (int i = 0; i < count; i++) {
                    double a = ang + (R.nextDouble() - 0.5) * 0.4;
                    double sx = px - Math.cos(a) * 40 + (R.nextDouble() - 0.5) * 30, sz = pz - Math.sin(a) * 40 + (R.nextDouble() - 0.5) * 30;
                    double sy = py + 35 + R.nextDouble() * 20;
                    METEORS.add(new double[]{sx, sy, sz, Math.cos(a) * 2.2, -0.6 - R.nextDouble() * 0.4, Math.sin(a) * 2.2, 25 + R.nextInt(15) + i * 3});
                }
            }
            for (int i = METEORS.size() - 1; i >= 0; i--) {
                double[] me = METEORS.get(i);
                for (int k = 0; k < 4; k++) {                   // a short glowing tail every tick
                    double f = k / 4.0;
                    mc.level.addAlwaysVisibleParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            me[0] - me[3] * f, me[1] - me[4] * f, me[2] - me[5] * f, 0, 0, 0);
                }
                me[0] += me[3]; me[1] += me[4]; me[2] += me[5];
                if (--me[6] <= 0) METEORS.remove(i);
            }
        } else METEORS.clear();
    }
}
