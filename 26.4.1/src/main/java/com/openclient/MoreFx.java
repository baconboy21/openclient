package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.TickEvent;
import com.openclient.compat.RenderWorldLastEvent;
import com.openclient.compat.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** When the hit, bed break and win effects play. They are only pictures on your screen: nothing is sent to the server. */
public class MoreFx {
    static final String[] HITS = {"Sparks", "Sakura", "Lightning", "Ice", "Void", "Fire", "Gold", "Stars", "Random"};
    static final String[] BEDS = {"TNT", "Lightning", "Black Hole", "Sakura", "Fire Tornado", "Emerald Sword", "Random"};
    static final String[] WINS = {"Fireworks", "Golden Dragon", "Gold Rain", "Sakura Storm", "Ring of Swords", "Galaxy", "Random"};
    private static final Random RND = new Random();

    /** The settings all three share. */
    static Module options(Module m, float speed) {
        return m.num("size", "Size", 0.4f, 1.8f, 0.05f, 1f).num("speed", "Speed", 0.5f, 2f, 0.1f, speed).num("strength", "Strength (%)", 10f, 100f, 5f, 100f)
                .col("color", "Effect color (white = its own colors)", 0xFFFFFF);
    }

    private static int pick(Module m, int n) { int k = m.getI("effect"); return k >= n ? RND.nextInt(n) : k; }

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
        KillFx.playMore(m, KillFx.HITS + pick(m, 8), t.getX() + dx / d * 0.35, t.getY() + t.getBbHeight() * 0.62, t.getZ() + dz / d * 0.35, toMe(t.getX(), t.getZ()));
    }

    // =================================================================== beds

    /** Beds near you (the foot half) and the direction they lie in. */
    private static final Map<BlockPos, Integer> beds = new LinkedHashMap<BlockPos, Integer>();
    private static Object world = null;
    private int ticks = 0;
    private BlockPos hitting = null;
    private long hittingAt = 0L;
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.bedFx;
        if (on(Registry.hitFx) || on(m) || on(Registry.winFx)) KillFx.loadMore();
        if (mc.theWorld != world) { world = mc.theWorld; beds.clear(); }
        if (mc.theWorld == null || mc.thePlayer == null || !on(m)) { beds.clear(); return; }
        if (Minecraft.real().options.keyAttack.isDown() && Minecraft.real().hitResult instanceof net.minecraft.world.phys.BlockHitResult && Minecraft.real().hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            hitting = ((net.minecraft.world.phys.BlockHitResult) Minecraft.real().hitResult).getBlockPos();
            hittingAt = System.currentTimeMillis();
        }
        int px = (int) Math.floor(mc.thePlayer.getX()), py = (int) Math.floor(mc.thePlayer.getY()), pz = (int) Math.floor(mc.thePlayer.getZ());
        // look for beds: one slice of the space around you every tick, so it costs nothing you can feel
        int x = px - 12 + ticks++ % 25;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int z = pz - 12; z <= pz + 12; z++) for (int y = py - 6; y <= py + 6; y++) {
            q.set(x, y, z);
            net.minecraft.world.level.block.state.BlockState s = mc.theWorld.getBlockState(q);
            if (s.getBlock() instanceof net.minecraft.world.level.block.BedBlock && s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT && beds.size() < 40) beds.put(new BlockPos(x, y, z), s.getValue(net.minecraft.world.level.block.BedBlock.FACING).get2DDataValue());
        }
        for (Iterator<Map.Entry<BlockPos, Integer>> it = beds.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Integer> b = it.next();
            BlockPos p = b.getKey();
            if (p.distSqr(new BlockPos(px, py, pz)) > 60 * 60 || !mc.theWorld.hasChunkAt(p)) { it.remove(); continue; }
            if (mc.theWorld.getBlockState(p).getBlock() instanceof net.minecraft.world.level.block.BedBlock) continue;
            it.remove();
            net.minecraft.core.Direction f = net.minecraft.core.Direction.from2DDataValue(b.getValue());
            boolean mine = hitting != null && System.currentTimeMillis() - hittingAt < 1500L && hitting.distSqr(p) <= 2.1;
            if (m.getI("which") == 1 && !mine) continue;
            float yaw = f.getAxis() == net.minecraft.core.Direction.Axis.X ? 0f : (float) (Math.PI / 2);          // lies the way the bed did
            KillFx.playMore(m, KillFx.BEDS + pick(m, 6), p.getX() + 0.5 + f.getStepX() * 0.5, p.getY(), p.getZ() + 0.5 + f.getStepZ() * 0.5, yaw);
        }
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
        KillFx.playMore(m, KillFx.WINS + pick(m, 6), p.getX(), Math.floor(p.getY() + 0.01), p.getZ(), (float) Math.toRadians(-p.getYRot()) + (float) Math.PI);
    }

    /** The Test buttons. */
    static void test(final Module m) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return;
        KillFx.loadMore();
        mc.displayGuiScreen(null);
        double yaw = Math.toRadians(mc.thePlayer.getYRot()), far = m == Registry.hitFx ? 2.4 : 4.5, x = mc.thePlayer.getX() - Math.sin(yaw) * far, z = mc.thePlayer.getZ() + Math.cos(yaw) * far, y = Math.floor(mc.thePlayer.getY() + 0.01);
        if (m == Registry.winFx) win(m);
        else if (m == Registry.hitFx) KillFx.playMore(m, KillFx.HITS + pick(m, 8), x, y + 1.25, z, toMe(x, z));
        else KillFx.playMore(m, KillFx.BEDS + pick(m, 6), x, y, z, toMe(x, z));
    }
}
