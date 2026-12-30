package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/** A trail behind the arrows you shoot and the pearls you throw. Never behind somebody else's. */
public class ShotTrails {
    static final String[] STYLES = {"Sakura", "Fire", "Lightning", "Galaxy", "Rainbow", "Frost", "Shadow", "Money", "Dragon"};

    private static final int[] BASE = {0xFF5FA8, 0xF04A08, 0x1668F0, 0x4A18B8, 0, 0x3AA8F0, 0x10061C, 0x127A38, 0x1450C0};

    static final class Point { double x, y, z; long at; float along; }

    private static final class Shot { Entity e; boolean pearl; final List<Point> path = new ArrayList<Point>(); }

    private static final List<Shot> shots = new ArrayList<Shot>();
    private static final Set<Integer> known = new HashSet<Integer>();
    private static Object world = null;
    private static long bowAt = 0L, pearlAt = 0L;

    private static boolean on() { return Registry.shotTrails != null && Registry.shotTrails.isOn(); }

    /** You right-clicked with a pearl in your hand (also a very quick click). */
    @SubscribeEvent
    public void onClick(PlayerInteractEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.action == PlayerInteractEvent.Action.LEFT_CLICK_BLOCK || e.world != mc.theWorld || e.entityPlayer != mc.thePlayer || mc.thePlayer == null) return;
        ItemStack h = mc.thePlayer.getHeldItem();
        if (h != null && h.getItem() == Items.ender_pearl) pearlAt = System.currentTimeMillis();
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP me = mc.thePlayer;
        if (mc.theWorld != world || !on()) { world = mc.theWorld; shots.clear(); known.clear(); }
        if (!on() || mc.theWorld == null || me == null) return;
        long now = System.currentTimeMillis();
        ItemStack h = me.getHeldItem();
        if (me.isUsingItem() && h != null && h.getItem() == Items.bow) bowAt = now;
        Module m = Registry.shotTrails;
        Set<Integer> here = new HashSet<Integer>();
        for (Entity e : mc.theWorld.loadedEntityList) {
            boolean arrow = e instanceof EntityArrow, pearl = e instanceof EntityEnderPearl;
            if (!arrow && !pearl) continue;
            here.add(e.getEntityId());
            if (!known.add(e.getEntityId()) || !m.getB(arrow ? "bow" : "pearl")) continue;
            Entity by = arrow ? ((EntityArrow) e).shootingEntity : null;
            boolean near = e.getDistanceSqToEntity(me) < 64.0, mine = by != null ? by == me : near && now - (arrow ? bowAt : pearlAt) < 900L;      // the server does not say who threw a pearl
            if (!mine || by != null && !near) continue;
            if (pearl) pearlAt = 0L;
            Shot s = new Shot();
            s.e = e; s.pearl = pearl;
            while (shots.size() >= 8) shots.remove(0);
            shots.add(s);
        }
        known.retainAll(here);
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent ev) {
        if (shots.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity v = mc.getRenderViewEntity();
        if (v == null || Cosmetics.hideNow()) return;
        Module m = Registry.shotTrails;
        long now = System.currentTimeMillis(), life = (long) (m.getF("len") * 1000f);
        float pt = ev.partialTicks;
        double vx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt, vy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt, vz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        try {
            for (Iterator<Shot> it = shots.iterator(); it.hasNext(); ) {
                Shot s = it.next();
                if (!s.e.isDead) {
                    double x = s.e.lastTickPosX + (s.e.posX - s.e.lastTickPosX) * pt, y = s.e.lastTickPosY + (s.e.posY - s.e.lastTickPosY) * pt + s.e.height / 2, z = s.e.lastTickPosZ + (s.e.posZ - s.e.lastTickPosZ) * pt;
                    add(s.path, x, y, z, now);
                }
                while (!s.path.isEmpty() && now - s.path.get(0).at > life) s.path.remove(0);
                if (s.path.isEmpty() && (s.e.isDead || s.e.ticksExisted > 5)) { it.remove(); continue; }
                if (s.path.size() < 2) continue;
                Point o = s.path.get(0);
                double ox = o.x, oy = o.y, oz = o.z;
                GlStateManager.pushMatrix();
                GlStateManager.translate(ox - vx, oy - vy, oz - vz);
                paint(m, m.getI(s.pearl ? "pearlstyle" : "bowstyle"), s.path, ox, oy, oz, now, life, new float[]{(float) (vx - ox), (float) (vy - oy) + v.getEyeHeight(), (float) (vz - oz)});
                GlStateManager.popMatrix();
            }
        } catch (Throwable t) {
            Knives.logOnce("bow or pearl trail", t);
        } finally {
            Knives.restoreStack(depth);
        }
    }

    static void add(List<Point> l, double x, double y, double z, long at) {
        Point last = l.isEmpty() ? null : l.get(l.size() - 1);
        double d = last == null ? 0 : Math.sqrt((x - last.x) * (x - last.x) + (y - last.y) * (y - last.y) + (z - last.z) * (z - last.z));
        if (last != null && d < 0.12) return;
        Point p = new Point();
        p.x = x; p.y = y; p.z = z; p.at = at;
        p.along = last == null ? 0f : last.along + (float) d;
        if (l.size() > 500) l.remove(0);
        l.add(p);
    }

    /** Draws a path. ox, oy, oz: what is taken off every place, so big coordinates stay sharp. */
    static void paint(Module m, int style, List<Point> l, double ox, double oy, double oz, long now, long life, float[] eye) {
        if (l.size() < 2 || !Glow.start(CosModel.paint(m, 1f), m.getF("strength") / 100f, 9999f)) return;
        float wide = m.getF("width"), t = (now % 600000L) / 1000f, amt = Math.max(0.4f, Cosmetics.amount());
        if (eye != null) Glow.eye(eye[0], eye[1], eye[2]);
        int beat = (int) (t * 14f);
        float gap = (style == 1 ? 0.22f : 0.38f) / amt * (eye == null ? 1.6f : 1f);
        float jx = 0, jy = 0, jz = 0;
        for (int i = 1; i < l.size(); i++) {
            Point p = l.get(i - 1), q = l.get(i);
            float a = Math.max(0f, 1f - (now - q.at) / (float) life);
            float x0 = (float) (p.x - ox), y0 = (float) (p.y - oy), z0 = (float) (p.z - oz), x1 = (float) (q.x - ox), y1 = (float) (q.y - oy), z1 = (float) (q.z - oz);
            float see = 1f, w = eye == null ? wide * 2f : wide;                                 // bigger in the small preview
            if (eye != null) {
                float d = (float) Math.sqrt((x1 - eye[0]) * (x1 - eye[0]) + (y1 - eye[1]) * (y1 - eye[1]) + (z1 - eye[2]) * (z1 - eye[2]));
                see = Math.max(0f, Math.min(1f, (d - 1.5f) / 3f));                              // nothing right in front of your eyes
                w *= Math.max(1f, Math.min(3f, d / 14f));                                     // and far away you still see it
            }
            a *= see;
            if (a > 0f) Glow.line(x0, y0, z0, x1, y1, z1, 0.40f * w * (0.4f + 0.6f * a), Glow.STREAK, style == 4 ? java.awt.Color.HSBtoRGB((q.along * 0.09f - t * 0.5f) % 1f, 0.95f, 0.95f) & 0xFFFFFF : BASE[style], a * 0.85f, false);      // solid color underneath, so it also shows in front of a bright sky
            if (a > 0f) switch (style) {
                case 0: Glow.line(x0, y0, z0, x1, y1, z1, 0.20f * w * a, Glow.STREAK, 0xFF7AB8, a * 0.8f); break;
                case 1: Glow.line(x0, y0, z0, x1, y1, z1, 0.34f * w * a, Glow.STREAK, 0xFF6A10, a); Glow.line(x0, y0, z0, x1, y1, z1, 0.14f * w * a, Glow.STREAK, 0xFFE08A, a); break;
                case 2: {
                    float s = 0.16f * w, kx = (Auras.h(i, beat) - 0.5f) * s, ky = (Auras.h(i, beat + 7) - 0.5f) * s, kz = (Auras.h(i, beat + 13) - 0.5f) * s;
                    Glow.line(x0, y0, z0, x1, y1, z1, 0.30f * w * a, Glow.STREAK, 0x2A8AFF, a * 0.7f);
                    Glow.line(x0 + jx, y0 + jy, z0 + jz, x1 + kx, y1 + ky, z1 + kz, 0.10f * w, Glow.STREAK, 0xD8F2FF, a);
                    jx = kx; jy = ky; jz = kz;
                    break;
                }
                case 3: Glow.line(x0, y0, z0, x1, y1, z1, 0.46f * w * (0.4f + 0.6f * a), Glow.STREAK, 0x6A2AE0, a * 0.8f); Glow.line(x0, y0, z0, x1, y1, z1, 0.16f * w, Glow.STREAK, 0x9ADCFF, a * 0.8f); break;
                case 4: {
                    int c = java.awt.Color.HSBtoRGB((q.along * 0.09f - t * 0.5f) % 1f, 0.8f, 1f) & 0xFFFFFF;
                    Glow.line(x0, y0, z0, x1, y1, z1, 0.34f * w * (0.3f + 0.7f * a), Glow.STREAK, c, a); Glow.line(x0, y0, z0, x1, y1, z1, 0.09f * w, Glow.STREAK, 0xFFFFFF, a * 0.7f);
                    break;
                }
                case 6: case 7: case 8: NewStyles.shotLine(style, x0, y0, z0, x1, y1, z1, w, a, q.along, t); break;
                default: Glow.line(x0, y0, z0, x1, y1, z1, 0.26f * w * a, Glow.STREAK, 0x7FD4FF, a * 0.85f); Glow.line(x0, y0, z0, x1, y1, z1, 0.08f * w, Glow.STREAK, 0xFFFFFF, a * 0.8f);
            }
            for (int k = (int) Math.ceil(p.along / gap); k * gap < q.along; k++) {                      // the small things: always on the same spot of the path
                float f = (k * gap - p.along) / Math.max(1e-4f, q.along - p.along), age = (now - q.at) / 1000f, b = see * Math.max(0f, 1f - (now - q.at) / (float) life);
                if (b <= 0f) continue;
                float r = (0.05f + 0.20f * age) * w, x = x0 + (x1 - x0) * f + (Auras.h(k, 1) - 0.5f) * 2f * r, y = y0 + (y1 - y0) * f + (Auras.h(k, 2) - 0.5f) * 2f * r, z = z0 + (z1 - z0) * f + (Auras.h(k, 3) - 0.5f) * 2f * r, s = 0.8f + 0.5f * Auras.h(k, 4);
                switch (style) {
                    case 0: { float turn = t * 3f + k; Glow.bill(x, y - 0.25f * age, z, 0.17f * w * s * (0.35f + 0.65f * Math.abs((float) Math.sin(turn))), 0.21f * w * s, turn * 0.6f, Glow.PETAL, k % 3 == 0 ? 0xFFB6D6 : k % 3 == 1 ? 0xFFDCEB : 0xFF8FC0, Math.min(1f, b * 2f), false); break; }
                    case 1: Glow.bill(x, y + 0.35f * age, z, 0.34f * w * s * b, 0.42f * w * s * b, 0f, Glow.FLAME + (k + (int) (t * 9f)) % 3, 0xFFFFFF, b, false); if (k % 2 == 0) Glow.bill(x, y + 0.7f * age, z, 0.07f, 0.07f, 0f, Glow.DOT, 0xFFA030, b, true); break;
                    case 2: if (Auras.h(k, beat) > 0.45f) Glow.bill(x, y, z, 0.2f * w * s, 0.2f * w * s, k, Glow.STAR, 0xC8ECFF, b, true); break;
                    case 3: Glow.bill(x, y, z, 0.42f * w * s, 0.42f * w * s, 0f, Glow.DOT, k % 2 == 0 ? 0x7A3AF0 : 0x2A6AFF, b * 0.55f, true); Glow.bill(x, y, z, 0.15f * w * s, 0.15f * w * s, t + k, Glow.STAR, 0xFFFFFF, b * (0.6f + 0.4f * (float) Math.sin(t * 7f + k)), true); break;
                    case 4: if (k % 2 == 0) Glow.bill(x, y, z, 0.16f * w * s, 0.16f * w * s, t * 2f + k, Glow.STAR, java.awt.Color.HSBtoRGB(k * 0.13f % 1f, 0.6f, 1f) & 0xFFFFFF, b, true); break;
                    case 6: case 7: case 8: NewStyles.shotBit(style, k, x, y, z, w, s, b, age, t); break;
                    default: Glow.bill(x, y - 0.15f * age, z, 0.20f * w * s, 0.20f * w * s, t + k, Glow.FLAKE, 0xE8F8FF, b, true);
                }
            }
        }
        if (style == 8) dragon(l, ox, oy, oz, now, life, wide, t, eye);
        Glow.draw();
    }

    private static void dragon(List<Point> l, double ox, double oy, double oz, long now, long life, float wide, float t, float[] eye) {
        NewStyles.P[] p = new NewStyles.P[l.size()];
        for (int i = 0; i < p.length; i++) {
            Point q = l.get(i);
            NewStyles.P o = p[i] = new NewStyles.P();
            o.x = (float) (q.x - ox); o.y = (float) (q.y - oy); o.z = (float) (q.z - oz); o.along = q.along;
            o.sec = eye == null ? wide * 2f : wide;
            if (eye == null) continue;
            float d = (float) Math.sqrt((o.x - eye[0]) * (o.x - eye[0]) + (o.y - eye[1]) * (o.y - eye[1]) + (o.z - eye[2]) * (o.z - eye[2]));
            o.see = Math.max(0f, Math.min(1f, (d - 1.5f) / 3f));
            o.sec *= Math.max(1f, Math.min(3f, d / 14f));
        }
        NewStyles.shotDragon(p, t, Math.min(1f, 3f * Math.max(0f, 1f - (now - l.get(l.size() - 1).at) / (float) life)));
    }
}
