package com.openclient;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Blocks you place light up for a moment. It only looks at your own clicks and only draws: nothing is sent to the server. */
public class BlockGlow {
    static final String[] STYLES = {"Glow", "Wave", "Sparkles", "Ripple", "Neon", "Petals"};

    private static final class Spot { BlockPos pos; Block block; IBlockState before; long at; int color; }

    private static final List<Spot> waiting = new ArrayList<Spot>(), placed = new ArrayList<Spot>();
    private static Object world = null;

    private static boolean on() { return Registry.blockGlow != null && Registry.blockGlow.isOn(); }

    @SubscribeEvent
    public void onClick(PlayerInteractEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || e.world != mc.theWorld || e.entityPlayer != mc.thePlayer || !on() || e.pos == null || e.face == null) return;
        if (mc.thePlayer.getHeldItem() == null || !(mc.thePlayer.getHeldItem().getItem() instanceof ItemBlock)) return;
        Spot s = new Spot();
        s.pos = mc.theWorld.getBlockState(e.pos).getBlock().isReplaceable(mc.theWorld, e.pos) ? e.pos : e.pos.offset(e.face);
        s.block = ((ItemBlock) mc.thePlayer.getHeldItem().getItem()).getBlock();
        s.before = mc.theWorld.getBlockState(s.pos);
        s.at = System.currentTimeMillis();
        if (s.before.getBlock() != s.block) waiting.add(s);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != world || !on()) { world = mc.theWorld; waiting.clear(); placed.clear(); }
        if (mc.theWorld == null || waiting.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Iterator<Spot> it = waiting.iterator(); it.hasNext(); ) {
            Spot s = it.next();
            IBlockState b = mc.theWorld.getBlockState(s.pos);
            if (b.getBlock() == s.block) {
                it.remove();
                s.at = now;
                try { s.color = b.getBlock().getMapColor(b).colorValue; } catch (Throwable t) { s.color = 0; }
                s.color = bright(s.color);
                while (placed.size() >= 40) placed.remove(0);
                placed.add(s);
            } else if (now - s.at > 400L) it.remove();
        }
    }

    /** The block's own color, made bright enough to glow. */
    static int bright(int c) {
        float[] q = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
        if (c == 0 || q[1] < 0.12f) return 0x9CC8FF;
        return java.awt.Color.HSBtoRGB(q[0], Math.min(0.85f, q[1] * 1.15f), 1f) & 0xFFFFFF;
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent ev) {
        if (placed.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity v = mc.getRenderViewEntity();
        if (v == null || Cosmetics.hideNow()) return;
        Module m = Registry.blockGlow;
        long now = System.currentTimeMillis();
        float life = m.getF("time") * 1000f, pt = ev.partialTicks;
        double vx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt, vy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt, vz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        try {
            GlStateManager.pushMatrix();
            if (Glow.start(CosModel.paint(m, 1f), m.getF("strength") / 100f, 9999f)) {
                Glow.eye(0f, v.getEyeHeight(), 0f);
                for (Iterator<Spot> it = placed.iterator(); it.hasNext(); ) {
                    Spot s = it.next();
                    float q = (now - s.at) / life;
                    if (q >= 1f || mc.theWorld.getBlockState(s.pos).getBlock() != s.block) { it.remove(); continue; }
                    paint(m.getI("style"), (float) (s.pos.getX() - vx), (float) (s.pos.getY() - vy), (float) (s.pos.getZ() - vz), q, s.color, s.pos.hashCode());
                }
                Glow.draw();
            }
            GlStateManager.popMatrix();
        } catch (Throwable t) {
            Knives.logOnce("block glow", t);
        } finally {
            Knives.restoreStack(depth);
        }
    }

    private static final float[] P = new float[12];
    private static final int[][] FACES = {{0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 3, 2}, {4, 5, 7, 6}}, EDGES = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    /** One block with its lowest corner at x, y, z. q: 0 = just placed, 1 = over. Call between Glow.start and Glow.draw. */
    static void paint(int style, float x, float y, float z, float q, int c, int seed) {
        if (style >= 3) { NewStyles.block(style, x, y, z, q, seed); return; }
        float a = q < 0.3f ? 1f : (1f - q) / 0.7f, g = 0.004f + (style == 1 ? 0.10f * q : 0f), s0 = -g, s1 = 1f + g;
        float[][] k = new float[8][];
        for (int i = 0; i < 8; i++) k[i] = new float[]{x + ((i & 1) == 0 ? s0 : s1), y + ((i & 2) == 0 ? s0 : s1), z + ((i & 4) == 0 ? s0 : s1)};
        if (style != 2) for (int[] f : FACES) {
            for (int i = 0; i < 4; i++) System.arraycopy(k[f[i]], 0, P, i * 3, 3);
            float in = a * (style == 0 ? 1f : 0.45f);
            Glow.quad(P, Glow.WHITE, 0.3f, 0.3f, 0.7f, 0.7f, c, in * 0.38f, in * 0.38f, 0.5f, false);      // solid too, so white blocks glow as well
            Glow.quad(P, Glow.WHITE, 0.3f, 0.3f, 0.7f, 0.7f, c, in * 0.45f, in * 0.45f, 0.5f, true);
        }
        for (int[] e : EDGES) {
            float[] u = k[e[0]], v = k[e[1]];
            Glow.line(u[0], u[1], u[2], v[0], v[1], v[2], 0.26f, Glow.STREAK, c, a * (style == 2 ? 0.3f : 0.65f));
            Glow.line(u[0], u[1], u[2], v[0], v[1], v[2], 0.07f, Glow.STREAK, 0xFFFFFF, a * (style == 2 ? 0.4f : 0.9f));
        }
        if (style == 1) Glow.flat(x + 0.5f, y + 1.02f, z + 0.5f, 0.35f + 1.0f * (1f - (1f - q) * (1f - q)), 0f, Glow.SHOCK, c, a * 0.9f, true);
        if (style == 2) for (int i = 0; i < 12; i++) {
            float px = x + Auras.h(seed + i, 1), pz = z + Auras.h(seed + i, 2), up = y + 0.2f + 0.9f * Auras.h(seed + i, 3) + q * 0.8f, s = (0.10f + 0.12f * Auras.h(seed + i, 4)) * (1f - q * 0.5f);
            Glow.bill(px, up, pz, s * 1.5f, s * 1.5f, i + q * 3f, Glow.STAR, i % 3 == 0 ? 0xFFFFFF : c, 1f - q, true);
        }
    }
}
