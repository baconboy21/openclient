package com.openclient;

import com.openclient.compat.Old;
import com.openclient.gl.GlStateManager;
import com.openclient.gl.Tessellator;
import com.openclient.gl.WorldRenderer;
import com.openclient.gl.DefaultVertexFormats;
import com.openclient.gl.GL11;

import java.util.ArrayList;
import java.util.List;

/** The moving pictures in the settings of Kill Streaks, Spawn Effects, Block Trails and Bow and Pearl Trails. */
final class FxPreview {
    private FxPreview() {}

    private static int step() { return (int) (System.currentTimeMillis() / 2200L % 4L); }

    static String label() {
        int l = step();
        return l == 0 ? "No streak" : "Level " + l + ": " + Math.round(Registry.killStreak.getF("k" + l)) + " kills";
    }

    static void draw(Module m, int x, int y, int w, int h, int cx) {
        if (m == Registry.killStreak) streak(cx, y + h - 34);
        else if (m == Registry.spawnFx) spawn(cx, y + h - 30, 42f, x, y, w, h);
        else if (m == Registry.blockGlow) Scene3D.flat(x, y, x + w, y + h, "block trail preview", () -> blocks(x, y, w, h));
        else Scene3D.flat(x, y, x + w, y + h, "shot trail preview", () -> shots(x, y, w, h));
    }

    private static void streak(int cx, float feet) {
        int l = step();
        KillStreak.shown = l;
        try { OpenMainMenu.preview(cx, feet, 50f, System.currentTimeMillis() % 12000L / 12000f * 360f, Registry.auras); } finally { KillStreak.shown = 0; }
        float q = System.currentTimeMillis() % 2200L / 1100f;
        if (l == 0 || q >= 1f) return;
        final float qq = q;
        Scene3D.flat((int) (cx - 170), (int) (feet - 160), (int) (cx + 170), (int) (feet + 60), "kill streak preview", () -> {
            space(cx, feet, 50f, 16f, 0f);
            KillStreak.paint(l, qq, 1f, false, 1f);
            GlStateManager.popMatrix();
        });
    }

    /** A drawing space with y up, looked at a bit from above. */
    private static void space(float x, float y, float s, float down, float turn) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 220f);
        GlStateManager.scale(s, -s, s * 0.6f);
        GlStateManager.rotate(down, 1f, 0f, 0f);
        GlStateManager.rotate(turn, 0f, 1f, 0f);
    }

    private static int spawnPick = -1, spawnShown = 0;
    private static long spawnT0 = 0L;

    static void spawnAgain() { spawnPick = -1; }

    /** The spawn effect to show and how far it is, over and over. Random: each round the next one. null = still loading. */
    static float[] spawnNow() {
        Module m = Registry.spawnFx;
        KillFx.loadSpawn();
        long now = System.currentTimeMillis();
        int pick = m.getI("effect"), n = SpawnFx.NAMES.length - 1;
        if (pick != spawnPick) { spawnPick = pick; spawnShown = Math.min(pick, n) % n; spawnT0 = now; }
        float len = KillFx.spawnSeconds(spawnShown, m.getF("speed"));
        if (len <= 0f) { spawnT0 = now; return null; }
        float t = (now - spawnT0) / 1000f;
        if (t < 0f || t > len + 0.8f) { spawnT0 = now; t = 0f; if (pick >= n) spawnShown = (spawnShown + 1) % n; }
        return new float[]{spawnShown, t};
    }

    static String spawnLabel() { return SpawnFx.NAMES[spawnShown]; }

    private static void spawn(final float x, final float feet, final float s, int bx, int by, int bw, int bh) {
        final float[] p = spawnNow();
        if (p == null) return;
        Scene3D.flat(bx, by, bx + bw, by + bh, "spawn effect preview", () -> spawn3d(p, x, feet, s));
    }

    private static void spawn3d(float[] p, float x, float feet, float s) {
        float down = 10f, a = (float) Math.toRadians(down);
        space(x, feet, s, down, 0f);
        KillFx.previewSpawn(Registry.spawnFx, (int) p[0], p[1], OpenMainMenu.mySkin(), new float[]{1f, 0f, 0f, 0f, (float) Math.cos(a), -(float) Math.sin(a)});
        GlStateManager.popMatrix();
    }

    private static final int[] WOOL = {0xE24B4B, 0xE24B4B, 0xE24B4B, 0xE24B4B, 0xE24B4B, 0xE24B4B, 0xE24B4B};

    private static void blocks(int x, int y, int w, int h) {
        Module m = Registry.blockGlow;
        float s = 36f, t = System.currentTimeMillis() % 6000L / 1000f, life = m.getF("time");
        space(x + w / 2f, y + h / 2f + 12f, s, 28f, 32f);
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        GlStateManager.enableDepth();
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        int n = Math.min(7, (int) (t / 0.45f) + 1);
        Tessellator te = Tessellator.getInstance();
        WorldRenderer r = te.getWorldRenderer();
        r.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < n; i++) cube(r, i - 3.5f, -0.5f, -0.5f, WOOL[i]);
        te.draw();
        GlStateManager.enableTexture2D();
        if (Glow.start(CosModel.paint(m, 1f), m.getF("strength") / 100f, 9999f)) {
            for (int i = 0; i < n; i++) {
                float q = (t - i * 0.45f) / life;
                if (q < 1f) BlockGlow.paint(m.getI("style"), i - 3.5f, -0.5f, -0.5f, q, BlockGlow.bright(WOOL[i]), i * 31);
            }
            Glow.draw();
        }
        GlStateManager.disableDepth();
        GlStateManager.popMatrix();
    }

    private static void cube(WorldRenderer r, float x, float y, float z, int c) {
        float[][] k = new float[8][];
        for (int i = 0; i < 8; i++) k[i] = new float[]{x + (i & 1), y + (i >> 1 & 1), z + (i >> 2 & 1)};
        int[][] f = {{0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 3, 2}, {4, 5, 7, 6}};
        float[] shade = {0.5f, 1f, 0.62f, 0.62f, 0.8f, 0.8f};
        for (int i = 0; i < 6; i++) for (int j : f[i]) r.pos(k[j][0], k[j][1], k[j][2]).color((c >> 16 & 255) / 255f * shade[i], (c >> 8 & 255) / 255f * shade[i], (c & 255) / 255f * shade[i], 1f).endVertex();
    }

    /** An arrow and a pearl flying in an arc, each with its trail. */
    private static void shots(int x, int y, int w, int h) {
        Module m = Registry.shotTrails;
        long now = System.currentTimeMillis(), life = (long) (m.getF("len") * 1000f);
        for (int k = 0; k < 2; k++) {
            if (!m.getB(k == 0 ? "bow" : "pearl")) continue;
            float s = 17f, wide = (w - 30) / s, half = (h - 24) / 2f / s;
            space(x + 15, y + 24 + (h - 24) / 2f * (k + 1), s, 0f, 0f);
            List<ShotTrails.Point> l = new ArrayList<ShotTrails.Point>();
            long cycle = 1500L + Math.min(1500L, life), at = (now + k * 700L) % cycle;
            for (long a = Math.max(0L, at - life); a <= at; a += 12L) {
                float q = a / 1500f;
                if (q > 1f) break;
                ShotTrails.add(l, q * wide, half * (0.22f + 2.2f * q * (1f - q)), 0.0, now - (at - a));
            }
            ShotTrails.paint(m, m.getI(k == 0 ? "bowstyle" : "pearlstyle"), l, 0, 0, 0, now, life, null);
            GlStateManager.popMatrix();
        }
    }
}
