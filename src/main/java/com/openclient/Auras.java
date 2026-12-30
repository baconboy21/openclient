package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;

/** Auras (a ring of flames, petals, light ... around your feet) and trails (what you leave behind while you run). */
public class Auras {
    static final String[] AURAS = {"Inferno", "Lightning", "Sakura", "Emerald Runes", "Void", "Frost", "Holy", "Galaxy", "Water Dragon", "Money"};
    static final String[] TRAILS = {"Sakura", "Fire", "Lightning", "Galaxy", "Rainbow", "Shadow", "Money", "Water", "Pixel", "Footprints"};
    private static final float TAU = (float) (Math.PI * 2);

    /** A steady random number (0 to 1) for thing number i. */
    static float h(int i, int k) {
        int n = i * 374761393 + k * 668265263 + 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        n ^= n >>> 16;
        return (n & 0xFFFFFF) / 16777216f;
    }

    private static float sin(float a) { return (float) Math.sin(a); }
    private static float cos(float a) { return (float) Math.cos(a); }
    private static float fr(float a) { return a - (float) Math.floor(a); }

    // =================================================================== auras

    private static float clear = 1f;                                      // first person: less while you bridge

    /** Draws your aura around (0, 0, 0) = your feet, y up. low = first person: nothing above your waist. */
    static void aura(float light, boolean low) {
        Module m = Registry.auras;
        CosModel.Paint p = CosModel.paint(m, light);
        float t = (System.currentTimeMillis() % 3600000L) / 1000f * m.getF("speed"), size = m.getF("size"), tall = m.getF("tall"), many = m.getF("many") * Cosmetics.amount();
        int streak = KillStreak.level();
        float g = streak == 0 ? 0f : streak * Registry.killStreak.getF("grow") / 100f;              // a kill streak: bigger and brighter
        size *= 1f + 0.16f * g; tall *= 1f + 0.22f * g; many *= 1f + 0.25f * g;
        if (!Glow.start(p, (low ? m.getF("fpstrength") / 100f * clear : 1f) * (1f + (low ? 0.08f : 0.22f) * g), low ? 0.85f : 99f)) return;
        if (low) tall *= 0.55f;
        switch (m.getI("aura")) {
            case 0: inferno(t, size, tall, many); break;
            case 1: lightning(t, size, tall, many); break;
            case 2: sakura(t, size, tall, many); break;
            case 3: emerald(t, size, tall, many); break;
            case 4: dark(t, size, tall, many); break;
            case 5: frost(t, size, tall, many); break;
            case 6: holy(t, size, tall, many); break;
            default: NewStyles.aura(m.getI("aura"), t, size, tall, many); break;
        }
        if (g > 0f) KillStreak.shine(m.getI("aura"), t, size, low ? g * 0.3f : g);
        Glow.draw();
    }

    private static void inferno(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.5f * s, 0, Glow.FLOOR, 0xFF6A10, 0.8f, true);
        Glow.flat(0, 0.03f, 0, 1.06f * s, t * 0.6f, Glow.RING, 0xFF8A20, 0.9f, true);
        int k = Math.max(10, Math.round(34 * n));
        for (int i = 0; i < k; i++) {
            float e = TAU * i / k + 0.12f * sin(t * 1.3f + i), r = (0.93f + 0.07f * sin(i * 2.4f)) * s, f = 0.78f + 0.22f * sin(t * 9f + i * 1.7f) + 0.12f * sin(t * 15f + i * 3.1f);
            float hh = (0.42f + 0.55f * h(i, 1)) * f * hi, w = 0.36f + 0.10f * h(i, 2);
            Glow.stand(r * cos(e), 0f, r * sin(e), w, hh, -0.10f * cos(e), -0.10f * sin(e), Glow.FLAME + (i + (int) (t * 7f + h(i, 3) * 3f)) % 3, 0xFFFFFF, 0.92f, false);
        }
        for (int i = 0; i < 30 * n; i++) {
            float q = fr(t * (0.25f + 0.2f * h(i, 4)) + h(i, 5)), e = TAU * h(i, 6) + t * 0.4f, r = (0.6f + 0.6f * h(i, 7)) * s;
            Glow.bill(r * cos(e) + 0.08f * sin(t * 3f + i), 0.1f + 2.4f * q * hi, r * sin(e), 0.07f, 0.07f, 0, Glow.DOT, 0xFFA030, (1f - q) * Math.min(1f, q * 8f), true);
        }
    }

    private static void lightning(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.5f * s, 0, Glow.FLOOR, 0x2A8AFF, 0.75f, true);
        Glow.flat(0, 0.03f, 0, 1.1f * s, 0, Glow.SHOCK, 0x58C4FF, 0.55f + 0.2f * sin(t * 11f), true);
        int beat = (int) (t * 11f), K = 22;
        float px = 0, pz = 0;
        for (int i = 0; i <= K; i++) {                                 // the crackling ring
            float e = TAU * i / K, r = (0.88f + 0.20f * h(i % K, beat)) * s, x = r * cos(e), z = r * sin(e);
            if (i > 0) Glow.line(px, 0.06f, pz, x, 0.06f, z, 0.09f, Glow.STREAK + 0, 0x9ADCFF, 1f);
            px = x; pz = z;
        }
        for (int i = 0; i < 9 * n; i++) {                              // bolts that jump up for a blink
            int b = (int) (t * 7f + h(i, 1) * 9f);
            if (h(i, b) > 0.55f) continue;
            float e = TAU * h(i, b + 50), r = (0.78f + 0.25f * h(i, b + 90)) * s, hh = (0.6f + 1.2f * h(i, b + 130)) * hi;
            Glow.stand(r * cos(e), 0.02f + 0.5f * h(i, b + 170) * hi, r * sin(e), 0.45f, hh, 0.2f * (h(i, b + 7) - 0.5f), 0.2f * (h(i, b + 8) - 0.5f), Glow.BOLT + (b & 1), 0x8AD0FF, 0.95f, true);
        }
        for (int i = 0; i < 26 * n; i++) {
            float q = fr(t * 0.7f + h(i, 5)), e = TAU * h(i, 6), r = (0.6f + 0.6f * h(i, 7)) * s;
            Glow.bill(r * cos(e), 0.1f + 1.9f * q * hi, r * sin(e), 0.10f, 0.10f, 0, Glow.STAR, 0xC8ECFF, (1f - q) * (0.5f + 0.5f * sin(t * 30f + i)), true);
        }
    }

    private static void sakura(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.5f * s, 0, Glow.FLOOR, 0xFF7AB8, 0.65f, true);
        Glow.flat(0, 0.03f, 0, 1.10f * s, t * 0.3f, Glow.RING, 0xFF80BC, 0.9f, true);
        Glow.flat(0, 0.035f, 0, 0.78f * s, -t * 0.4f, Glow.RUNES, 0xFFA8D0, 0.5f, true);
        for (int i = 0; i < 64 * n; i++) {
            float q = fr(t * (0.10f + 0.07f * h(i, 1)) + h(i, 2)), e = TAU * h(i, 3) + t * (0.7f + 0.5f * h(i, 4)) + q * 3f, r = (0.72f + 0.42f * h(i, 5) + 0.12f * sin(t + i)) * s, sz = 0.09f + 0.08f * h(i, 6);
            float turn = t * (1.5f + 2f * h(i, 7)) + i;
            Glow.bill(r * cos(e), 0.05f + 2.4f * q * hi, r * sin(e), sz * (0.35f + 0.65f * Math.abs(sin(turn))), sz * 1.25f, turn * 0.6f, Glow.PETAL, i % 3 == 0 ? 0xFFB6D6 : i % 3 == 1 ? 0xFFDCEB : 0xFF8FC0, Math.min(1f, Math.min(q * 8f, (1f - q) * 5f)), false);
        }
    }

    private static void emerald(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.7f * s, 0, Glow.FLOOR, 0x10C080, 0.65f, true);
        Glow.flat(0, 0.03f, 0, 1.35f * s, t * 0.35f, Glow.CIRCLE, 0x40FFB0, 1f, true);
        Glow.flat(0, 0.55f * hi + 0.08f * sin(t * 1.4f), 0, 1.0f * s, -t * 0.7f, Glow.RUNES, 0x40FFB0, 0.55f, true);
        for (int i = 0; i < 26 * n; i++) {
            float q = fr(t * (0.22f + 0.15f * h(i, 1)) + h(i, 2)), e = TAU * h(i, 3), r = (0.55f + 0.75f * h(i, 4)) * s, a = Math.min(1f, Math.min(q * 6f, (1f - q) * 3f));
            if (i % 2 == 0) Glow.stand(r * cos(e), 2.0f * q * hi, r * sin(e), 0.05f, 0.40f * hi, 0, 0, Glow.STREAK, 0x70FFC4, a, true);
            else Glow.bill(r * cos(e), 0.1f + 2.0f * q * hi, r * sin(e), 0.10f, 0.10f, t + i, Glow.STAR, 0xB8FFE0, a, true);
        }
    }

    private static void dark(float t, float s, float hi, float n) {
        Glow.flat(0, 0.015f, 0, 1.35f * s, 0, Glow.DARK, 0x08000F, 0.75f, false);
        Glow.flat(0, 0.02f, 0, 1.6f * s, 0, Glow.FLOOR, 0x7A20E0, 0.85f, true);
        Glow.flat(0, 0.03f, 0, 1.12f * s, -t * 0.5f, Glow.RUNES, 0xA050FF, 0.8f, true);
        int k = Math.max(9, Math.round(26 * n));
        for (int i = 0; i < k; i++) {
            float e = TAU * i / k + 0.25f * t + 0.1f * sin(t * 1.1f + i), r = (0.98f + 0.08f * sin(i * 2.1f)) * s, f = 0.8f + 0.2f * sin(t * 6f + i * 1.9f), hh = (0.5f + 0.65f * h(i, 1)) * f * hi;
            Glow.stand(r * cos(e), 0f, r * sin(e), 0.40f, hh, -0.28f * cos(e) - 0.2f * sin(e), -0.28f * sin(e) + 0.2f * cos(e), Glow.VOID, 0xFFFFFF, 0.8f, false);
        }
        for (int i = 0; i < 7; i++) {                                  // crystals that float around you
            float e = TAU * i / 7f + t * 0.8f, r = 1.12f * s, y = (0.65f + 0.35f * sin(t * 1.3f + i * 1.8f)) * hi;
            Glow.crystal(r * cos(e), y, r * sin(e), 0.10f, 0.17f, 0, 0, 0x7A3AD8, 1f);
            Glow.crystal(r * cos(e), y, r * sin(e), 0.10f, -0.12f, 0, 0, 0x5A22B0, 1f);
        }
        for (int i = 0; i < 24 * n; i++) {
            float q = fr(t * 0.3f + h(i, 5)), e = TAU * h(i, 6) - t * 0.5f, r = (1.25f - 0.8f * q) * s;
            Glow.bill(r * cos(e), 0.1f + 1.9f * q * hi, r * sin(e), 0.07f, 0.07f, 0, Glow.DOT, 0xB070FF, (1f - q) * Math.min(1f, q * 6f), true);
        }
    }

    private static void frost(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.5f * s, 0, Glow.FLOOR, 0x60C8FF, 0.7f, true);
        Glow.flat(0, 0.03f, 0, 1.15f * s, t * 0.15f, Glow.FLAKE, 0xBFEAFF, 0.55f, true);
        for (int i = 0; i < 30; i++) {
            float e = TAU * i / 30f + 0.10f * h(i, 1), r = (0.95f + 0.13f * h(i, 2)) * s, hh = (0.16f + 0.42f * h(i, 3)) * hi * (0.92f + 0.08f * sin(t * 1.5f + i)), o = 0.12f + 0.16f * h(i, 4);
            Glow.crystal(r * cos(e), 0f, r * sin(e), 0.09f + 0.05f * h(i, 5), hh, o * cos(e), o * sin(e), 0xFFFFFF, 0.92f);
        }
        for (int i = 0; i < 44 * n; i++) {
            float q = fr(h(i, 2) - t * (0.07f + 0.06f * h(i, 1))), e = TAU * h(i, 3) + 0.4f * sin(t * 0.7f + i), r = (0.55f + 0.7f * h(i, 4)) * s, z = 0.07f + 0.09f * h(i, 5);
            Glow.bill(r * cos(e), 0.05f + 2.4f * q * hi, r * sin(e), z, z, t * (h(i, 6) - 0.5f) * 2f + i, Glow.FLAKE, 0xE8F8FF, 0.9f * Math.min(1f, Math.min(q * 8f, (1f - q) * 6f)), true);
        }
    }

    private static void holy(float t, float s, float hi, float n) {
        Glow.flat(0, 0.02f, 0, 1.6f * s, 0, Glow.FLOOR, 0xFFC040, 0.75f, true);
        Glow.flat(0, 0.03f, 0, 1.22f * s, t * 0.25f, Glow.RUNES, 0xFFD060, 0.9f, true);
        Glow.flat(0, 0.035f, 0, 0.95f * s, -t * 0.2f, Glow.RING, 0xFFE8A8, 0.8f, true);
        for (int i = 0; i < 16; i++) {
            float e = TAU * i / 16f + t * 0.10f, r = 1.03f * s, a = 0.34f + 0.22f * sin(t * 1.7f + i * 2.3f);
            Glow.stand(r * cos(e), 0f, r * sin(e), 0.34f, (0.9f + 1.1f * h(i, 1)) * hi, 0, 0, Glow.BEAM, 0xFFE090, a, true);
        }
        for (int i = 0; i < 13 * n; i++) {
            float q = fr(h(i, 2) - t * 0.07f * (0.7f + 0.6f * h(i, 3))), e = TAU * h(i, 4) + 0.5f * sin(t * 0.6f + i), r = (0.75f + 0.45f * h(i, 5)) * s;
            Glow.bill(r * cos(e) + 0.1f * sin(t * 1.4f + i), 0.1f + 2.5f * q * hi, r * sin(e), 0.24f, 0.24f, 0.9f * sin(t * 1.4f + i * 2f), Glow.FEATHER, 0xFFFFFF, Math.min(1f, Math.min(q * 8f, (1f - q) * 6f)), false);
        }
        for (int i = 0; i < 30 * n; i++) {
            float q = fr(t * 0.22f + h(i, 6)), e = TAU * h(i, 7), r = (0.5f + 0.7f * h(i, 8)) * s;
            Glow.bill(r * cos(e), 0.1f + 2.3f * q * hi, r * sin(e), 0.10f, 0.10f, 0, Glow.STAR, 0xFFF0B8, (1f - q) * (0.6f + 0.4f * sin(t * 6f + i)), true);
        }
    }

    /** The aura on a body (F5, the inventory, the title screen). The drawing space must be the player model's. */
    static void onBody(float light, boolean sneak) {
        if (Registry.auras.getB("still") && moving) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, 1.5f + (sneak ? -0.12f : 0f), 0f);
        GlStateManager.rotate(180f, 1f, 0f, 0f);                        // y up from here
        aura(light, false);
        GlStateManager.popMatrix();
    }

    private static boolean moving = false;

    // =================================================================== trails

    /** One moment of your run. */
    private static final class Step { double x, y, z; float yaw, limb, amount; long at; float along; }

    private static final ArrayDeque<Step> steps = new ArrayDeque<Step>();
    private static Object world = null;
    private static final float[] Q = new float[12];

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onWorldLast(RenderWorldLastEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.thePlayer;
        if (p == null || mc.getRenderViewEntity() == null) return;
        float pt = e.partialTicks;
        double px = p.lastTickPosX + (p.posX - p.lastTickPosX) * pt, py = p.lastTickPosY + (p.posY - p.lastTickPosY) * pt, pz = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * pt;
        net.minecraft.entity.Entity v = mc.getRenderViewEntity();
        double vx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt, vy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt, vz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
        double sx = p.posX - p.lastTickPosX, sz = p.posZ - p.lastTickPosZ;
        moving = sx * sx + sz * sz > 0.0016;
        boolean first = mc.gameSettings.thirdPersonView == 0;
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        try {
            Module a = Registry.auras;
            if (first && Cosmetics.first(a) && !(a.getB("still") && moving) && !p.isInvisible() && !p.isDead && !mc.gameSettings.hideGUI) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(px - vx, py - vy, pz - vz);
                clear = Cosmetics.bridging(a);
                if (clear > 0.02f) aura(CosModel.lightAt(p), true);
                GlStateManager.popMatrix();
            }
            if (Registry.killStreak.isOn() && !p.isInvisible() && !mc.gameSettings.hideGUI) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(px - vx, py - vy, pz - vz);
                KillStreak.draw(CosModel.lightAt(p), first, first ? Cosmetics.bridging(a) : 1f);
                GlStateManager.popMatrix();
            }
            trail(mc, p, px, py, pz, vx, vy, vz, pt, first);
        } catch (Throwable t) {
            Knives.logOnce("aura or trail", t);
        } finally {
            Knives.restoreStack(depth);
        }
    }

    private static void trail(Minecraft mc, EntityPlayerSP p, double px, double py, double pz, double vx, double vy, double vz, float pt, boolean first) {
        Module m = Registry.trails;
        if (m == null || !m.isOn() || p.isInvisible() || p.isDead || Emotes.bare(p)) { steps.clear(); return; }
        long now = System.currentTimeMillis(), life = (long) (m.getF("len") * 1000f);
        if (mc.theWorld != world) { world = mc.theWorld; steps.clear(); }
        Step last = steps.peekLast();
        double dx = last == null ? 9 : px - last.x, dy = last == null ? 9 : py - last.y, dz = last == null ? 9 : pz - last.z, d2 = dx * dx + dy * dy + dz * dz;
        if (last != null && d2 > 36.0) { steps.clear(); last = null; }           // teleported
        if ((last == null || d2 > 0.0144) && (!m.getB("sprint") || p.isSprinting())) {
            Step s = new Step();
            s.x = px; s.y = py; s.z = pz; s.at = now;
            s.yaw = p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * pt;
            s.limb = p.limbSwing - p.limbSwingAmount * (1f - pt); s.amount = Math.min(1f, p.limbSwingAmount);
            s.along = last == null || now - last.at > 400L ? 0f : last.along + (float) Math.sqrt(d2);
            steps.addLast(s);
        }
        while (!steps.isEmpty() && (now - steps.peekFirst().at > life || steps.size() > 400)) steps.removeFirst();
        if (steps.size() < 2 || (first && !Cosmetics.first(m))) return;
        float see = first ? Cosmetics.bridging(m) : 1f;
        if (see < 0.02f) return;
        fade = see;
        Step[] st = steps.toArray(new Step[0]);
        GlStateManager.pushMatrix();
        GlStateManager.translate(-vx, -vy, -vz);
        double ox = st[0].x, oy = st[0].y, oz = st[0].z;                        // close to 0, so big coordinates stay sharp
        GlStateManager.translate(ox, oy, oz);
        float ex = (float) (vx - ox), ey = (float) (vy - oy) + p.getEyeHeight(), ez = (float) (vz - oz);
        paint(m, CosModel.lightAt(p), st, ox, oy, oz, now, life, first, ex, ez, p.getLocationSkin(), "slim".equals(p.getSkinType()));
        GlStateManager.popMatrix();
        fade = 1f;
    }

    private static float fade = 1f;

    /** The trail behind a body in a menu, as if you were running on the spot. The drawing space must be the player model's. */
    static void trailOnBody(ResourceLocation skin, boolean slim) {
        Module m = Registry.trails;
        long now = System.currentTimeMillis(), life = (long) (m.getF("len") * 1000f);
        float speed = Math.min(5.5f, 3f / m.getF("len")), gap = Math.max(0.06f, speed * life / 1000f / 60f);          // about 3 blocks long
        long step = Math.max(1L, (long) (gap / speed * 1000f)), newest = now / step;
        int n = (int) (life / step);
        if (n < 2) return;
        Step[] st = new Step[n];
        for (int i = 0; i < n; i++) {                                  // every spot stays the same spot while it moves away behind you
            long k = newest - (n - 1 - i);
            Step s = st[i] = new Step();
            s.at = k * step;
            s.x = 0.10 * Math.sin(k * gap * 1.1); s.y = 0; s.z = -(now - s.at) / 1000.0 * speed;
            s.along = (k % 100000L) * gap;
            s.limb = (float) ((k * step % 600000L) / 1000.0 * 11.0); s.amount = 0.8f;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, 1.5f, 0f);
        GlStateManager.rotate(180f, 1f, 0f, 0f);                       // y up from here, and you look to +z
        paint(m, 1f, st, 0, 0, 0, now, life, false, 0, 0, skin, slim);
        GlStateManager.popMatrix();
    }

    private static void paint(Module m, float light, Step[] st, double ox, double oy, double oz, long now, long life, boolean first, float ex, float ez, ResourceLocation skin, boolean slim) {
        int kind = m.getI("trail");
        CosModel.Paint c = CosModel.paint(m, light);
        if (kind == 5) shadows(skin, slim, st, ox, oy, oz, now, life, c, m.getF("width"), first, ex, ez);
        else if (Glow.start(c, m.getF("strength") / 100f * fade, 9999f)) {
            float w = m.getF("width"), t = (now % 3600000L) / 1000f, amt = Cosmetics.amount();
            if (kind >= 6) { fresh(kind, st, ox, oy, oz, now, life, first, ex, ez, t, w, amt); return; }
            if (kind == 3) {
                band(st, ox, oy, oz, now, life, 0.62f, 0f, 1.05f * w, Glow.GALAXY, 0xFFFFFF, 0.95f, t, first, ex, ez);
                ribbon(st, ox, oy, oz, now, life, 0.95f, 0.85f * w, Glow.GALAXY, 0xFFFFFF, 0.75f, false, t, first, ex, ez);
            }
            if (kind == 4) {
                int[] rb = {0xFF3040, 0xFF8A20, 0xFFE030, 0x40D850, 0x30A0FF, 0x9A50FF};
                for (int k = 0; k < 6; k++) band(st, ox, oy, oz, now, life, 0.55f, (k - 2.5f) * 0.17f * w, 0.172f * w, Glow.WHITE, rb[k], 0.85f, t, first, ex, ez);
            }
            if (kind == 0) ribbon(st, ox, oy, oz, now, life, 0.95f, 0.8f * w, Glow.WHITE, 0xFF9AC8, 0.20f, true, t, first, ex, ez);
            if (kind == 2) ribbon(st, ox, oy, oz, now, life, 0.95f, 1.5f * w, Glow.BEAM, 0x3AA0FF, 0.22f, true, t, first, ex, ez);
            int beat = (int) (t * 14f);
            for (int i = 0; i < st.length; i++) {
                Step s = st[i];
                float age = (now - s.at) / (float) life, x = (float) (s.x - ox), y = (float) (s.y - oy), z = (float) (s.z - oz);
                float near = first ? near(x, z, ex, ez) : 1f;
                if (near <= 0f) continue;
                int id = (int) (s.at / 7L) ^ Math.round((float) (s.x * 31.0));
                if (kind == 0) for (int k = 0; k < 4; k++) {
                    if (h(id, k) > 0.85f * amt) continue;
                    float r = 0.42f * w * (h(id, k + 3) - 0.5f) * 2f, r2 = 0.42f * w * (h(id, k + 5) - 0.5f) * 2f, sec = (now - s.at) / 1000f, sz = 0.12f + 0.09f * h(id, k + 7), tr = sec * 4f + id;
                    float yy = Math.max(0.03f, 0.25f + 1.4f * h(id, k + 9) - 0.55f * sec * (0.5f + h(id, k + 11)));
                    Glow.bill(x + r + 0.15f * sin(sec * 2f + id), y + yy, z + r2 + 0.15f * cos(sec * 1.7f + id), sz * (0.35f + 0.65f * Math.abs(sin(tr))), sz * 1.25f, tr * 0.5f, Glow.PETAL, h(id, k + 13) < 0.5f ? 0xFFB6D6 : 0xFF8FC0, near * Math.min(1f, (1f - age) * 3f), false);
                } else if (kind == 1) {
                    if (h(id, 1) > 0.9f * amt + 0.1f) continue;
                    float f = 1f - age, r = 0.25f * w * (h(id, 3) - 0.5f) * 2f, hh = (0.45f + 0.75f * h(id, 4)) * f * (0.85f + 0.15f * sin(t * 14f + id));
                    Glow.stand(x + r, y, z + 0.25f * w * (h(id, 5) - 0.5f) * 2f, 0.42f * (0.4f + 0.6f * f) * w, hh, 0, 0, Glow.FLAME + ((int) (t * 8f + h(id, 6) * 3f)) % 3, 0xFFFFFF, near * Math.min(1f, f * 2f), false);
                    if (h(id, 7) < 0.4f * amt) Glow.bill(x + r, y + 0.2f + 1.5f * age * (0.5f + h(id, 8)), z, 0.07f, 0.07f, 0, Glow.DOT, 0xFFA030, near * f, true);
                } else if (kind == 2 && i > 0 && s.along > 0f) {
                    Step b = st[i - 1];
                    float bx = (float) (b.x - ox), by = (float) (b.y - oy), bz = (float) (b.z - oz);
                    for (int k = 0; k < 4; k++) {
                        float y0 = 0.35f + 0.40f * k * w, a = (1f - age) * near;
                        Glow.line(bx + j(i - 1, k, beat), by + y0 + j(i - 1, k + 9, beat), bz + j(i - 1, k + 19, beat), x + j(i, k, beat), y + y0 + j(i, k + 9, beat), z + j(i, k + 19, beat), 0.07f, Glow.WHITE, 0x9ADCFF, a * 0.9f);
                    }
                    if (h(id, beat) < 0.05f * amt) Glow.stand(x, y, z, 0.6f, 1.7f * w, 0, 0, Glow.BOLT + (beat & 1), 0x8AD0FF, near * (1f - age), true);
                } else if ((kind == 3 || kind == 4) && h(id, 2) < 0.35f * amt) {
                    float sz = 0.12f + 0.16f * h(id, 3);
                    Glow.bill(x + 0.7f * w * (h(id, 4) - 0.5f), y + 0.2f + 1.6f * h(id, 5), z + 0.7f * w * (h(id, 6) - 0.5f), sz, sz, 0, Glow.STAR, kind == 4 ? 0xFFFFFF : h(id, 7) < 0.5f ? 0xFFFFFF : 0xFF9AE8, near * (1f - age) * (0.6f + 0.4f * sin(t * 9f + id)), true);
                }
            }
            Glow.draw();
        }
    }

    /** The newer trails (see NewStyles). */
    private static void fresh(int kind, Step[] st, double ox, double oy, double oz, long now, long life, boolean first, float ex, float ez, float t, float w, float amt) {
        NewStyles.P[] p = new NewStyles.P[st.length];
        for (int i = 0; i < st.length; i++) {
            Step s = st[i];
            NewStyles.P o = p[i] = new NewStyles.P();
            o.x = (float) (s.x - ox); o.y = (float) (s.y - oy); o.z = (float) (s.z - oz);
            o.yaw = (float) Math.toRadians(s.yaw); o.along = s.along;
            o.sec = (now - s.at) / 1000f; o.age = Math.min(1f, (now - s.at) / (float) life);
            o.see = first ? near(o.x, o.z, ex, ez) : 1f;
            o.id = (int) (s.at / 7L) ^ Math.round((float) (s.x * 31.0));
            o.cut = i > 0 && s.along <= st[i - 1].along;
        }
        NewStyles.trail(kind, p, t, w, amt);
        Glow.draw();
    }

    private static float j(int i, int k, int beat) { return 0.26f * (h(i * 3 + k, beat) - 0.5f); }

    /** First person: nothing within a bit more than one block of your eyes. */
    private static float near(float x, float z, float ex, float ez) {
        float d = (float) Math.sqrt((x - ex) * (x - ex) + (z - ez) * (z - ez));
        return Math.max(0f, Math.min(1f, (d - 1.1f) / 1.2f));
    }

    /** A standing band along your path. */
    private static void ribbon(Step[] st, double ox, double oy, double oz, long now, long life, float mid, float tall, int cell, int rgb, float a, boolean add, float t, boolean first, float ex, float ez) {
        for (int i = 1; i < st.length; i++) {
            Step p = st[i - 1], q = st[i];
            if (q.along <= p.along) continue;
            float a0 = 1f - (now - p.at) / (float) life, a1 = 1f - (now - q.at) / (float) life;
            float x0 = (float) (p.x - ox), z0 = (float) (p.z - oz), x1 = (float) (q.x - ox), z1 = (float) (q.z - oz);
            if (first) { a0 *= near(x0, z0, ex, ez); a1 *= near(x1, z1, ex, ez); }
            float w0 = 0.07f * sin(p.along * 1.6f - t * 3f), w1 = 0.07f * sin(q.along * 1.6f - t * 3f), y0 = (float) (p.y - oy) + mid + w0, y1 = (float) (q.y - oy) + mid + w1;
            float u0 = fr(p.along * 0.4f), u1 = Math.min(1f, u0 + (q.along - p.along) * 0.4f), h0 = tall * 0.5f * Math.min(1f, a0 * 2.5f), h1 = tall * 0.5f * Math.min(1f, a1 * 2.5f);
            Q[0] = x0; Q[1] = y0 - h0; Q[2] = z0; Q[3] = x1; Q[4] = y1 - h1; Q[5] = z1; Q[6] = x1; Q[7] = y1 + h1; Q[8] = z1; Q[9] = x0; Q[10] = y0 + h0; Q[11] = z0;
            Glow.quad(Q, cell, u0, 1f, u1, 0f, rgb, a * Math.min(1f, a0 * 1.6f), a * Math.min(1f, a1 * 1.6f), 1f - a1, add);
        }
    }

    /** A lying band along your path, like a road in the air. side: how far from the middle. */
    private static void band(Step[] st, double ox, double oy, double oz, long now, long life, float mid, float side, float wide, int cell, int rgb, float a, float t, boolean first, float ex, float ez) {
        float lx = 0, lz = 0;
        boolean have = false;
        for (int i = 1; i < st.length; i++) {
            Step p = st[i - 1], q = st[i];
            if (q.along <= p.along) { have = false; continue; }
            float a0 = 1f - (now - p.at) / (float) life, a1 = 1f - (now - q.at) / (float) life, x0 = (float) (p.x - ox), z0 = (float) (p.z - oz), x1 = (float) (q.x - ox), z1 = (float) (q.z - oz);
            float dx = x1 - x0, dz = z1 - z0, l = (float) Math.sqrt(dx * dx + dz * dz);
            if (l < 1e-4f) continue;
            float sx = -dz / l, sz = dx / l;                                 // to the side of where you ran
            if (!have) { lx = sx; lz = sz; have = true; }
            float mx = lx + (sx - lx) * 0.5f, mz = lz + (sz - lz) * 0.5f;    // soft corners
            if (first) { a0 *= near(x0, z0, ex, ez); a1 *= near(x1, z1, ex, ez); }
            float k0 = Math.min(1f, a0 * 2.5f), k1 = Math.min(1f, a1 * 2.5f), i0 = (side - wide / 2) * k0, o0 = (side + wide / 2) * k0, i1 = (side - wide / 2) * k1, o1 = (side + wide / 2) * k1;
            float y0 = (float) (p.y - oy) + mid + 0.07f * sin(p.along * 1.6f - t * 3f), y1 = (float) (q.y - oy) + mid + 0.07f * sin(q.along * 1.6f - t * 3f);
            float u0 = fr(p.along * 0.4f), u1 = Math.min(1f, u0 + (q.along - p.along) * 0.4f);
            Q[0] = x0 + lx * i0; Q[1] = y0; Q[2] = z0 + lz * i0; Q[3] = x1 + mx * i1; Q[4] = y1; Q[5] = z1 + mz * i1;
            Q[6] = x1 + mx * o1; Q[7] = y1; Q[8] = z1 + mz * o1; Q[9] = x0 + lx * o0; Q[10] = y0; Q[11] = z0 + lz * o0;
            Glow.quad(Q, cell, u0, 1f, u1, 0f, rgb, a * Math.min(1f, a0 * 1.6f), a * Math.min(1f, a1 * 1.6f), 1f - a1, false);
            lx = mx; lz = mz;
        }
    }

    private static ModelPlayer wide, thin;

    /** See-through copies of you that stay behind and fade. */
    private static void shadows(ResourceLocation look, boolean slim, Step[] st, double ox, double oy, double oz, long now, long life, CosModel.Paint c, float size, boolean first, float ex, float ez) {
        ModelPlayer m = slim ? (thin == null ? thin = new ModelPlayer(0f, true) : thin) : (wide == null ? wide = new ModelPlayer(0f, false) : wide);
        int k = c.mode == 3 ? java.awt.Color.HSBtoRGB((now % 5000L) / 5000f, 0.7f, 1f) : c.mode == 0 ? 0x9A5AFF : c.c1;
        Minecraft.getMinecraft().getTextureManager().bindTexture(look);
        int skin = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        CosModel.begin();
        try {
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, skin);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.01f);
            float next = st[st.length - 1].along - 0.85f;
            for (int i = st.length - 1; i >= 0; i--) {
                Step s = st[i];
                if (s.along > next && i > 0 && st[i - 1].along < s.along) continue;
                next = s.along - 0.85f;
                float a = 1f - (now - s.at) / (float) life, x = (float) (s.x - ox), z = (float) (s.z - oz);
                if (first) a *= near(x, z, ex, ez);
                if (a <= 0.02f) continue;
                if (c.mode == 2) { float q = 1f - a; k = (Math.round(((c.c1 >> 16) & 255) + (((c.c2 >> 16) & 255) - ((c.c1 >> 16) & 255)) * q) << 16) | (Math.round(((c.c1 >> 8) & 255) + (((c.c2 >> 8) & 255) - ((c.c1 >> 8) & 255)) * q) << 8) | Math.round((c.c1 & 255) + ((c.c2 & 255) - (c.c1 & 255)) * q); }
                CosModel.tint(((k >> 16) & 255) / 255f, ((k >> 8) & 255) / 255f, (k & 255) / 255f, a * 0.55f * Math.min(1.5f, c.glow));
                GL11.glPushMatrix();
                GL11.glTranslatef(x, (float) (s.y - oy), z);
                GL11.glRotatef(180f - s.yaw, 0f, 1f, 0f);
                GL11.glScalef(-0.9375f, -0.9375f, 0.9375f);
                GL11.glTranslatef(0f, -1.5078125f, 0f);
                GL11.glColor4f(1f, 1f, 1f, 1f);
                m.isSneak = false; m.isRiding = false;
                float sw = cos(s.limb * 0.6662f) * s.amount;
                m.bipedRightLeg.rotateAngleX = sw * 1.4f; m.bipedLeftLeg.rotateAngleX = -sw * 1.4f; m.bipedRightArm.rotateAngleX = -sw; m.bipedLeftArm.rotateAngleX = sw;
                m.bipedHead.render(0.0625f); m.bipedBody.render(0.0625f); m.bipedRightArm.render(0.0625f); m.bipedLeftArm.render(0.0625f); m.bipedRightLeg.render(0.0625f); m.bipedLeftLeg.render(0.0625f);
                GL11.glPopMatrix();
            }
        } finally {
            CosModel.end();
        }
    }
}
