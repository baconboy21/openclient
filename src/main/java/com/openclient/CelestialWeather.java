package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Celestial Weather: soft glowing effects in the world. Stardust floats around you, meteors streak across the sky,
 * and when it rains the drops glow. Everything is drawn as light (added on top), so it looks best at night.
 */
public class CelestialWeather {
    private static final Random R = new Random();
    private static ResourceLocation glow;
    private static long last = 0, nextMeteor = 0;
    private static int showerLeft = 0;

    private static final class Dust { double x, y, z; float vx, vy, vz, size, phase, mix; }
    private static final class Meteor { double x, y, z; float vx, vy, vz, age, life, size, mix; }
    private static final class Drop { double x, y, z; boolean covered; float mix; }

    private static final List<Dust> dust = new ArrayList<Dust>();
    private static final List<Meteor> meteors = new ArrayList<Meteor>();
    private static final List<Drop> drops = new ArrayList<Drop>();

    private static void ensureGlow(Minecraft mc) {
        if (glow != null) return;
        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                float dx = (x - 15.5f) / 15.5f, dy = (y - 15.5f) / 15.5f;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a = Math.max(0f, 1f - d);
                a = a * a * (0.35f + 0.65f * a);
                img.setRGB(x, y, ((int) (a * 255f) << 24) | 0xFFFFFF);
            }
        }
        glow = mc.getTextureManager().getDynamicTextureLocation("oc_glow", new DynamicTexture(img));
    }

    private static int fc1, fc2;                       // the two colors, read once per frame
    private static float rX, rY, rZ, uX, uY, uZ;       // camera "right" and "up" directions (to face sparks at you)

    private static int mixColor(Module m, float t) {
        int a = fc1, b = fc2;
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** One glowing square facing the camera. Must be called between glBegin(GL_QUADS) and glEnd (no matrix work per spark). */
    private static void spark(float rx, float ry, float rz, float size, int rgb, float alpha) {
        if (alpha <= 0.003f) return;
        GlStateManager.color(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, Math.min(1f, alpha));
        float ax = rX * size, ay = rY * size, az = rZ * size, bx = uX * size, by = uY * size, bz = uZ * size;
        GL11.glTexCoord2f(0f, 0f); GL11.glVertex3f(rx - ax + bx, ry - ay + by, rz - az + bz);
        GL11.glTexCoord2f(1f, 0f); GL11.glVertex3f(rx + ax + bx, ry + ay + by, rz + az + bz);
        GL11.glTexCoord2f(1f, 1f); GL11.glVertex3f(rx + ax - bx, ry + ay - by, rz + az - bz);
        GL11.glTexCoord2f(0f, 1f); GL11.glVertex3f(rx - ax - bx, ry - ay - by, rz - az - bz);
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent e) {
        Module m = Registry.weather;
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || !m.isOn() || mc.theWorld == null || mc.getRenderViewEntity() == null) { last = 0; return; }
        try {
            draw(m, mc, e.partialTicks);
        } catch (Throwable t) {
            // never break the game for a pretty effect
        }
    }

    private void draw(Module m, Minecraft mc, float pt) {
        Entity v = mc.getRenderViewEntity();
        double cx = v.lastTickPosX + (v.posX - v.lastTickPosX) * pt;
        double cy = v.lastTickPosY + (v.posY - v.lastTickPosY) * pt + v.getEyeHeight();
        double cz = v.lastTickPosZ + (v.posZ - v.lastTickPosZ) * pt;
        long now = System.nanoTime();
        float dt = last == 0 ? 0.016f : Math.max(0.001f, Math.min(0.1f, (now - last) / 1e9f));
        last = now;
        float night = SkyHook.active() ? 1f : Math.max(0f, Math.min(1f, 1f - mc.theWorld.getSunBrightness(pt) * 1.25f));
        if (m.getB("night") && night < 0.15f) return;
        float vis = 0.35f + 0.65f * night;
        float pvX = mc.getRenderManager().playerViewX, pvY = mc.getRenderManager().playerViewY;
        float t = (now / 1_000_000L) / 1000f;
        fc1 = m.color("c1");
        fc2 = m.color("c2");
        {   // same turn the old per-spark rotate(-pvY, Y) then rotate(pvX, X) made, worked out once
            double th = Math.toRadians(-pvY), ph = Math.toRadians(pvX);
            float ct = (float) Math.cos(th), st = (float) Math.sin(th), cp = (float) Math.cos(ph), sp = (float) Math.sin(ph);
            rX = ct; rY = 0f; rZ = -st;
            uX = sp * st; uY = cp; uZ = sp * ct;
        }

        boolean fog = GL11.glIsEnabled(GL11.GL_FOG), alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST), blend = GL11.glIsEnabled(GL11.GL_BLEND),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), light = GL11.glIsEnabled(GL11.GL_LIGHTING);
        try {
            ensureGlow(mc);
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0);        // add light
            GlStateManager.depthMask(false);
            GlStateManager.enableDepth();
            GlStateManager.enableTexture2D();
            mc.getTextureManager().bindTexture(glow);

            // ---- stardust
            if (m.getB("dust")) {
                int want = (int) (m.getF("amount") * Cosmetics.amount());
                while (dust.size() > want) dust.remove(dust.size() - 1);
                while (dust.size() < want) {
                    Dust d = new Dust();
                    place(d, cx, cy, cz, true);
                    dust.add(d);
                }
                GL11.glBegin(GL11.GL_QUADS);
                for (Dust d : dust) {
                    d.x += d.vx * dt; d.y += d.vy * dt; d.z += d.vz * dt;
                    double dx = d.x - cx, dy = d.y - cy, dz = d.z - cz;
                    if (dx * dx + dy * dy + dz * dz > 18 * 18) place(d, cx, cy, cz, false);
                    float tw = 0.5f + 0.5f * (float) Math.sin(t * 1.6 + d.phase);
                    float fadeEdge = 1f - (float) Math.min(1.0, Math.sqrt(dx * dx + dy * dy + dz * dz) / 18.0);
                    spark((float) (d.x - cx), (float) (d.y - cy), (float) (d.z - cz), d.size, mixColor(m, d.mix), 0.9f * tw * vis * Math.min(1f, fadeEdge * 3f));
                }
                GL11.glEnd();
            } else dust.clear();

            // ---- meteors
            if (m.getB("meteors")) {
                long ms = System.currentTimeMillis();
                if (ms > nextMeteor) {
                    if (showerLeft <= 0 && R.nextInt(4) == 0) showerLeft = 4 + R.nextInt(6);       // sometimes a whole shower
                    spawnMeteor(cx, cy, cz);
                    if (showerLeft > 0) { showerLeft--; nextMeteor = ms + 150 + R.nextInt(350); }
                    else nextMeteor = ms + (long) ((5000 + R.nextInt(9000)) / Math.max(0.3f, m.getF("rate")));
                }
                for (int i = meteors.size() - 1; i >= 0; i--) {
                    Meteor mt = meteors.get(i);
                    mt.age += dt;
                    if (mt.age > mt.life) { meteors.remove(i); continue; }
                    mt.x += mt.vx * dt; mt.y += mt.vy * dt; mt.z += mt.vz * dt;
                    float fade = (float) Math.sin(Math.PI * mt.age / mt.life);
                    int rgb = mixColor(m, mt.mix);
                    GL11.glBegin(GL11.GL_QUADS);
                    for (int k = 0; k < 18; k++) {
                        float back = k * 0.035f;
                        float a = fade * (1f - k / 18f) * (0.35f + 0.65f * Math.max(night, 0.4f));
                        spark((float) (mt.x - cx) - mt.vx * back, (float) (mt.y - cy) - mt.vy * back, (float) (mt.z - cz) - mt.vz * back,
                                mt.size * (1f - k / 26f), k == 0 ? 0xFFFFFF : rgb, a);
                    }
                    GL11.glEnd();
                }
            } else meteors.clear();

            // ---- glowing rain
            boolean raining = mc.theWorld.getRainStrength(pt) > 0.2f;
            if (m.getB("rain") && raining) {
                while (drops.size() < 220) {
                    Drop d = new Drop();
                    placeDrop(mc, d, cx, cy, cz, true);
                    drops.add(d);
                }
                GlStateManager.disableTexture2D();
                GL11.glLineWidth(1.6f);
                GL11.glBegin(GL11.GL_LINES);
                for (Drop d : drops) {
                    d.y -= 16 * dt;
                    if (d.y < cy - 5) placeDrop(mc, d, cx, cy, cz, false);
                    if (d.covered) continue;
                    int rgb = mixColor(m, d.mix);
                    float rx = (float) (d.x - cx), ry = (float) (d.y - cy), rz = (float) (d.z - cz);
                    GlStateManager.color(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 0.7f);
                    GL11.glVertex3f(rx, ry, rz);
                    GL11.glVertex3f(rx, ry + 0.7f, rz);
                }
                GL11.glEnd();
                GlStateManager.enableTexture2D();
            } else drops.clear();
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.depthMask(true);
            if (fog) GlStateManager.enableFog(); else GlStateManager.disableFog();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            if (light) GlStateManager.enableLighting(); else GlStateManager.disableLighting();
        }
    }

    private static void place(Dust d, double cx, double cy, double cz, boolean anywhere) {
        double a = R.nextDouble() * Math.PI * 2, b = (R.nextDouble() - 0.5) * 2, r = (anywhere ? R.nextDouble() : 0.7 + R.nextDouble() * 0.3) * 15;
        double h = Math.sqrt(Math.max(0, 1 - b * b));
        d.x = cx + Math.cos(a) * h * r;
        d.y = cy + b * r * 0.7;
        d.z = cz + Math.sin(a) * h * r;
        d.vx = (R.nextFloat() - 0.5f) * 0.5f;
        d.vy = (R.nextFloat() - 0.4f) * 0.35f;
        d.vz = (R.nextFloat() - 0.5f) * 0.5f;
        d.size = 0.05f + R.nextFloat() * 0.09f;
        d.phase = R.nextFloat() * 6.28f;
        d.mix = R.nextFloat();
    }

    private static void placeDrop(Minecraft mc, Drop d, double cx, double cy, double cz, boolean anyHeight) {
        double a = R.nextDouble() * Math.PI * 2, r = Math.sqrt(R.nextDouble()) * 11;
        d.x = cx + Math.cos(a) * r;
        d.z = cz + Math.sin(a) * r;
        d.y = anyHeight ? cy - 4 + R.nextDouble() * 14 : cy + 8 + R.nextDouble() * 6;
        d.mix = R.nextFloat();
        d.covered = !mc.theWorld.canSeeSky(new net.minecraft.util.BlockPos(d.x, d.y, d.z));
    }

    private static void spawnMeteor(double cx, double cy, double cz) {
        Meteor mt = new Meteor();
        double yaw = R.nextDouble() * Math.PI * 2, elev = Math.toRadians(25 + R.nextDouble() * 45);
        double dist = 70 + R.nextDouble() * 25;
        mt.x = cx + Math.cos(yaw) * Math.cos(elev) * dist;
        mt.y = cy + Math.sin(elev) * dist;
        mt.z = cz + Math.sin(yaw) * Math.cos(elev) * dist;
        double dir = yaw + Math.PI / 2 + (R.nextDouble() - 0.5) * 0.8;       // sideways and down
        float speed = 55 + R.nextFloat() * 35;
        mt.vx = (float) Math.cos(dir) * speed * 0.8f;
        mt.vz = (float) Math.sin(dir) * speed * 0.8f;
        mt.vy = -speed * (0.35f + R.nextFloat() * 0.3f);
        mt.life = 1.1f + R.nextFloat() * 1.0f;
        mt.size = 1.0f + R.nextFloat() * 0.9f;
        mt.mix = R.nextFloat();
        meteors.add(mt);
    }
}
