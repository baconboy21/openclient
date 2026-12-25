package com.openclient;

import net.minecraft.block.BlockBed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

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
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        return (float) Math.atan2(p.posX - x, p.posZ - z);
    }

    // =================================================================== hits

    private long lastHit = 0L;

    @SubscribeEvent
    public void onAttack(AttackEntityEvent e) {
        Module m = Registry.hitFx;
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || !m.isOn() || e.entityPlayer != mc.thePlayer || !(e.target instanceof EntityLivingBase)) return;
        if (m.getB("players") && !(e.target instanceof EntityPlayer)) return;
        EntityLivingBase t = (EntityLivingBase) e.target;
        long now = System.currentTimeMillis();
        if (t.hurtResistantTime > t.maxHurtResistantTime / 2 + 1 || now - lastHit < 120L) return;      // only hits that count, not every click
        if (m.getB("combo") && Elements.combo < 1) return;
        lastHit = now;
        hit(m, t);
    }

    private static void hit(Module m, Entity t) {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        double dx = p.posX - t.posX, dz = p.posZ - t.posZ, d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        KillFx.playMore(m, KillFx.HITS + pick(m, 8), t.posX + dx / d * 0.35, t.posY + t.height * 0.62, t.posZ + dz / d * 0.35, toMe(t.posX, t.posZ));
    }

    // =================================================================== beds

    /** Beds near you (the foot half) and the direction they lie in. */
    private static final Map<BlockPos, Integer> beds = new LinkedHashMap<BlockPos, Integer>();
    private static Object world = null;
    private int ticks = 0;
    private BlockPos hitting = null;
    private long hittingAt = 0L;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.bedFx;
        if (on(Registry.hitFx) || on(m) || on(Registry.winFx)) KillFx.loadMore();
        if (mc.theWorld != world) { world = mc.theWorld; beds.clear(); }
        if (mc.theWorld == null || mc.thePlayer == null || !on(m)) { beds.clear(); return; }
        if (mc.gameSettings.keyBindAttack.isKeyDown() && mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            hitting = mc.objectMouseOver.getBlockPos();
            hittingAt = System.currentTimeMillis();
        }
        int px = (int) Math.floor(mc.thePlayer.posX), py = (int) Math.floor(mc.thePlayer.posY), pz = (int) Math.floor(mc.thePlayer.posZ);
        // look for beds: one slice of the space around you every tick, so it costs nothing you can feel
        int x = px - 12 + ticks++ % 25;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int z = pz - 12; z <= pz + 12; z++) for (int y = py - 6; y <= py + 6; y++) {
            q.set(x, y, z);
            net.minecraft.block.state.IBlockState s = mc.theWorld.getBlockState(q);
            if (s.getBlock() instanceof BlockBed && s.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT && beds.size() < 40) beds.put(new BlockPos(x, y, z), s.getValue(BlockBed.FACING).getHorizontalIndex());
        }
        for (Iterator<Map.Entry<BlockPos, Integer>> it = beds.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Integer> b = it.next();
            BlockPos p = b.getKey();
            if (p.distanceSq(px, py, pz) > 60 * 60 || !mc.theWorld.isBlockLoaded(p)) { it.remove(); continue; }
            if (mc.theWorld.getBlockState(p).getBlock() instanceof BlockBed) continue;
            it.remove();
            net.minecraft.util.EnumFacing f = net.minecraft.util.EnumFacing.getHorizontal(b.getValue());
            boolean mine = hitting != null && System.currentTimeMillis() - hittingAt < 1500L && hitting.distanceSq(p) <= 2.1;
            if (m.getI("which") == 1 && !mine) continue;
            float yaw = f.getAxis() == net.minecraft.util.EnumFacing.Axis.X ? 0f : (float) (Math.PI / 2);          // lies the way the bed did
            KillFx.playMore(m, KillFx.BEDS + pick(m, 6), p.getX() + 0.5 + f.getFrontOffsetX() * 0.5, p.getY(), p.getZ() + 0.5 + f.getFrontOffsetZ() * 0.5, yaw);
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
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (p == null) return;
        KillFx.playMore(m, KillFx.WINS + pick(m, 6), p.posX, Math.floor(p.posY + 0.01), p.posZ, (float) Math.toRadians(-p.rotationYaw) + (float) Math.PI);
    }

    /** The Test buttons. */
    static void test(final Module m) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return;
        KillFx.loadMore();
        mc.displayGuiScreen(null);
        double yaw = Math.toRadians(mc.thePlayer.rotationYaw), far = m == Registry.hitFx ? 2.4 : 4.5, x = mc.thePlayer.posX - Math.sin(yaw) * far, z = mc.thePlayer.posZ + Math.cos(yaw) * far, y = Math.floor(mc.thePlayer.posY + 0.01);
        if (m == Registry.winFx) win(m);
        else if (m == Registry.hitFx) KillFx.playMore(m, KillFx.HITS + pick(m, 8), x, y + 1.25, z, toMe(x, z));
        else KillFx.playMore(m, KillFx.BEDS + pick(m, 6), x, y, z, toMe(x, z));
    }
}
