package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.TickEvent;
import com.openclient.compat.RenderWorldLastEvent;
import com.openclient.compat.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** When the hit and win effects play. They are only pictures on your screen: nothing is sent to the server. */
public class MoreFx {
    static final String[] HITS = {"Sparks", "Sakura", "Lightning", "Ice", "Void", "Fire", "Gold", "Stars", "Random", "Comic", "Slash", "Hearts", "Pixels"};
    static final String[] WINS = {"Fireworks", "Golden Dragon", "Gold Rain", "Sakura Storm", "Ring of Swords", "Galaxy", "Random", "Spotlight", "Meteor Shower"};

    /** The settings both share. */
    static Module options(Module m, float speed) {
        return m.num("size", "Size", 0.4f, 1.8f, 0.05f, 1f).num("speed", "Speed", 0.5f, 2f, 0.1f, speed).num("strength", "Strength (%)", 10f, 100f, 5f, 100f)
                .col("color", "Effect color (white = its own colors)", 0xFFFFFF);
    }

    private static final int[] last = {-1, -1};
    private static int pick(Module m, int kind) { return last[kind] = KillFx.pick(m, kind == 0 ? HITS : WINS, last[kind]); }

    private static float toMe(double x, double z) {
        LocalPlayer p = Minecraft.getMinecraft().thePlayer;
        return (float) Math.atan2(p.getX() - x, p.getZ() - z);
    }

    // =================================================================== hits

    private static long lastHit = 0L;
    static void onAttack(Entity target) {
        Module m = Registry.hitFx;
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || !m.isOn() || !(target instanceof LivingEntity)) return;
        if (m.getB("players") && !(target instanceof Player)) return;
        LivingEntity t = (LivingEntity) target;
        long now = System.currentTimeMillis();
        if (t.getInvulnerableTime() > 11 || now - lastHit < 120L) return;      // only hits that count, not every click
        if (m.getB("combo") && Elements.combo < 1) return;
        lastHit = now;
        hit(m, t);
    }

    private static void hit(Module m, Entity t) {
        LocalPlayer p = Minecraft.getMinecraft().thePlayer;
        double dx = p.getX() - t.getX(), dz = p.getZ() - t.getZ(), d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        KillFx.playMore(m, KillFx.HITS + pick(m, 0), t.getX() + dx / d * 0.35, t.getY() + t.getBbHeight() * 0.62, t.getZ() + dz / d * 0.35, toMe(t.getX(), t.getZ()));
    }

    // =================================================================== reading them

    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END && (on(Registry.hitFx) || on(Registry.winFx))) KillFx.loadMore();
    }

    private static boolean on(Module m) { return m != null && m.isOn(); }

    // =================================================================== wins

    private static long lastWin = 0L;

    /** The big VICTORY title showed up (called by GameEvents). */
    static void onWin() {
        Module m = Registry.winFx;
        long now = System.currentTimeMillis();
        if (!on(m) || now - lastWin < 20000L) return;
        lastWin = now;
        win(m);
    }

    private static void win(Module m) {
        LocalPlayer p = Minecraft.getMinecraft().thePlayer;
        if (p == null) return;
        KillFx.playMore(m, KillFx.WINS + pick(m, 1), p.getX(), Math.floor(p.getY() + 0.01), p.getZ(), (float) Math.toRadians(-p.getYRot()) + (float) Math.PI);
    }

    /** The Test buttons. */
    static void test(final Module m) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return;
        KillFx.loadMore();
        mc.displayGuiScreen(null);
        double yaw = Math.toRadians(mc.thePlayer.getYRot()), far = m == Registry.hitFx ? 2.4 : 4.5, x = mc.thePlayer.getX() - Math.sin(yaw) * far, z = mc.thePlayer.getZ() + Math.cos(yaw) * far, y = Math.floor(mc.thePlayer.getY() + 0.01);
        if (m == Registry.winFx) win(m);
        else KillFx.playMore(m, KillFx.HITS + pick(m, 0), x, y + 1.25, z, toMe(x, z));
    }
}
