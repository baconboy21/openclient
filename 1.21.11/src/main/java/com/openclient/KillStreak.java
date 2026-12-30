package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;

/** Counts your kills in this life. At 3, 5 and 10 your aura grows and a burst goes off around you. */
final class KillStreak {
    private KillStreak() {}

    private static int kills = 0, burstLevel = 0, demo = 0, nextDemo = 1;
    private static long burstAt = 0L, demoUntil = 0L;
    private static Object world = null;
    /** The preview in the menu shows this level (0 = not a preview). */
    static int shown = 0;
    private static final int[] AURA = {0xFF8A20, 0x58C4FF, 0xFF80BC, 0x40FFB0, 0xA050FF, 0xBFEAFF, 0xFFD060, 0x9A6AFF, 0x3AB0FF, 0x50E070}, PLAIN = {0x5B8CFF, 0xB060FF, 0xFFC83A};

    private static boolean on() { return Registry.killStreak != null && Registry.killStreak.isOn(); }

    private static int need(int level) { return Math.round(Registry.killStreak.getF("k" + level)); }

    private static int levelOf(int n) { return n >= need(3) ? 3 : n >= need(2) ? 2 : n >= need(1) ? 1 : 0; }

    /** How strong your aura is now: 0 = normal, 3 = the most. */
    static int level() {
        if (shown > 0) return shown;
        if (!on() || Minecraft.getMinecraft().theWorld == null) return 0;
        return System.currentTimeMillis() < demoUntil ? demo : levelOf(kills);
    }

    static void kill() {
        fresh();
        if (!on()) return;
        kills++;
        int l = levelOf(kills);
        if (l == 0 || l == levelOf(kills - 1) && !(l == 3 && (kills - need(3)) % 5 == 0)) return;
        burst(l, kills);
    }

    static void death() { kills = 0; }

    /** A new game or lobby starts at zero. */
    private static void fresh() {
        Object w = Minecraft.getMinecraft().theWorld;
        if (w != world) { world = w; kills = 0; }
    }

    private static void burst(int l, int n) {
        burstLevel = l;
        burstAt = System.currentTimeMillis();
        Minecraft mc = Minecraft.getMinecraft();
        if (Registry.killStreak.getB("text") && mc.thePlayer != null) Old.actionBar(n + " KILL STREAK!");
        if (Registry.killStreak.getB("sound") && mc.thePlayer != null) Old.sound("entity.player.levelup", 0.5f, 0.9f + 0.25f * l);
    }

    /** The Test button: level 1, then 2, then 3. */
    static void test() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        mc.displayGuiScreen(null);
        demo = nextDemo;
        nextDemo = nextDemo % 3 + 1;
        demoUntil = System.currentTimeMillis() + 6000L;
        burst(demo, need(demo));
    }

    /** The extra light on the ground while a streak runs (inside Auras.aura). */
    static void shine(int aura, float t, float size, float g) {
        int c = AURA[Math.max(0, Math.min(AURA.length - 1, aura))];
        Glow.flat(0f, 0.025f, 0f, 1.75f * size, 0f, Glow.FLOOR, c, Math.min(1f, 0.3f * g), true);
        Glow.flat(0f, 0.045f, 0f, (1.25f + 0.05f * (float) Math.sin(t * 3f)) * size, t * 0.8f, Glow.RING, c, Math.min(1f, 0.35f * g), true);
    }

    /** The burst around your feet, y up. see: 0 to 1. low: first person, so nothing comes near your eyes. */
    static void draw(float light, boolean low, float see) {
        if (!on()) return;
        fresh();
        long age = System.currentTimeMillis() - burstAt;
        if (age < 1100L) paint(burstLevel, age / 1100f, light, low, see);
    }

    static void paint(int l, float q, float light, boolean low, float see) {
        Module m = Registry.killStreak;
        CosModel.Paint p = CosModel.paint(m, light);
        if (see < 0.02f || !Glow.start(p, m.getF("strength") / 100f * see * (low ? 0.7f : 1f), low ? 0.9f : 99f)) return;
        boolean aura = Registry.auras.isOn();
        int c = aura ? AURA[Math.max(0, Math.min(AURA.length - 1, Registry.auras.getI("aura")))] : PLAIN[l - 1];
        float out = 1f - (1f - q) * (1f - q) * (1f - q), a = 1f - q, big = 1.9f + 0.7f * l;
        for (int i = 0; i < l; i++) {
            float o = Math.max(0f, out - 0.16f * i);
            Glow.flat(0f, 0.05f + 0.01f * i, 0f, 0.3f + big * o, i, Glow.SHOCK, c, a * 0.95f, true);
        }
        Glow.flat(0f, 0.04f, 0f, big * 0.8f, 0f, Glow.FLOOR, c, a * 0.8f, true);
        int n = Math.round((16 + 12 * l) * Math.max(0.4f, Cosmetics.amount()));
        for (int i = 0; i < n; i++) {
            float e = (float) (Math.PI * 2) * (i + Auras.h(i, 3)) / n, r = 0.4f + big * out * (0.55f + 0.45f * Auras.h(i, 1)), y = 0.15f + (0.5f + 1.5f * Auras.h(i, 2)) * (float) Math.sin(Math.min(1f, q * 1.15f) * Math.PI) * (0.7f + 0.25f * l);
            float x = r * (float) Math.cos(e), z = r * (float) Math.sin(e), s = (0.12f + 0.14f * Auras.h(i, 4)) * (0.5f + 0.5f * a);
            Glow.bill(x, y, z, s * 1.6f, s * 1.6f, q * 4f + i, Glow.STAR, i % 3 == 0 ? 0xFFFFFF : c, a, true);
        }
        if (!low) for (int i = 0; i < 4 + 3 * l; i++) {
            float e = (float) (Math.PI * 2) * i / (4 + 3 * l), r = 0.5f + big * 0.45f * out;
            Glow.stand(r * (float) Math.cos(e), 0f, r * (float) Math.sin(e), 0.28f, (1.2f + 0.7f * l) * (0.3f + 0.7f * out), 0f, 0f, Glow.BEAM, c, a * 0.75f, true);
        }
        Glow.draw();
    }
}
