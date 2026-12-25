package com.openclient;

import com.openclient.compat.Gfx;
import com.openclient.compat.Minecraft;

import java.util.List;

/** More HUD pieces: Speedometer and Compass. */
public final class ExtraHuds {
    private ExtraHuds() {}

    /** How fast you move, in blocks per second (worked out from how far you went each tick). */
    public static class Speed extends TextHud {
        private double lastX, lastZ, lastY;
        private long lastTick = -1L;
        private double bps = 0;

        public Speed() {
            super("speed", "Speedometer", false, 0.01f, 0.36f);
            cat("Utility");
            bool("vertical", "Count going up and down too", false);
            cycle("unit", "Unit", new String[]{"Blocks per second", "km/h"}, 0);
            note = "Shows how fast you are moving. Sprinting is about 5.6 blocks per second, walking about 4.3.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            net.minecraft.client.multiplayer.ClientLevel lv = Minecraft.real().level;
            net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
            if (preview || p == null || lv == null) return list(fmt(5.61));
            long t = lv.getGameTime();
            if (t != lastTick) {
                if (lastTick >= 0 && t - lastTick < 5) {
                    double dx = p.getX() - lastX, dz = p.getZ() - lastZ, dy = getB("vertical") ? p.getY() - lastY : 0;
                    double now = Math.sqrt(dx * dx + dy * dy + dz * dz) * 20.0 / (t - lastTick);
                    bps += (now - bps) * 0.5;                  // a little smoothing so the number does not flicker
                    if (bps < 0.01) bps = 0;
                }
                lastTick = t; lastX = p.getX(); lastY = p.getY(); lastZ = p.getZ();
            }
            return list(fmt(bps));
        }

        private String fmt(double v) {
            return getI("unit") == 1 ? String.format(java.util.Locale.US, "Speed: %.1f km/h", v * 3.6) : String.format(java.util.Locale.US, "Speed: %.2f b/s", v);
        }
    }

    /** A strip at the top of the screen showing which way you face (N, E, S, W), like in many games. */
    public static class Compass extends HudElement {
        private static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

        public Compass() {
            super("compass", "Compass", false, 0.40f, 0.01f);
            cat("Utility");
            num("width", "Width", 80f, 300f, 10f, 160f);
            bool("degrees", "Show the exact angle", true);
            bool("marks", "Small marks between the letters", true);
            col("ncol", "North color", 0xFF5555);
            textOptions();
            bgOptions();
            note = "A compass strip that turns as you look around. N (red) is north. The sun rises in the east (E) and sets in the west (W).";
        }

        @Override
        public void draw(Minecraft mc, boolean preview) {
            net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
            float yaw = preview || p == null ? 160f : net.minecraft.util.Mth.wrapDegrees(p.getYRot());
            HF f = font();
            boolean sh = getB("shadow");
            int cw = Math.round(getF("width"));
            int fh = (int) Math.ceil(f.height());
            boolean deg = getB("degrees");
            w = cw;
            h = fh + 10 + (deg ? fh + 2 : 0);
            if (getB("bg")) drawBox(0, 0, w, h, bgColor());
            float half = cw / 2f, pxPerDeg = cw / 180f;                  // 180 degrees fit across the strip
            int col = color(), ncol = 0xFF000000 | color("ncol");
            for (int a = -180; a < 180; a += 15) {
                float d = net.minecraft.util.Mth.wrapDegrees(a - yaw);
                if (Math.abs(d) > 88f) continue;
                float x = half + d * pxPerDeg;
                if (a % 45 == 0) {
                    String n = NAMES[((a + 360) % 360) / 45];
                    f.draw(n, x - f.width(n) / 2f, 3, n.equals("N") ? ncol : col, sh);
                } else if (getB("marks")) {
                    com.openclient.compat.Gui.drawRect(Math.round(x), fh + 1, Math.round(x) + 1, fh + 4, (col & 0x00FFFFFF) | 0x99000000);
                }
            }
            // the little arrow in the middle shows exactly where you look
            Gfx.triangles(new float[]{half - 3, fh + 9, half + 3, fh + 9, half, fh + 5}, new int[]{col, col, col});
            if (deg) {
                String s = String.valueOf(Math.round((yaw + 180f) % 360f));     // 0 = north, 90 = east, like a real compass
                f.draw(s, half - f.width(s) / 2f, fh + 11, col, sh);
            }
        }
    }
}
