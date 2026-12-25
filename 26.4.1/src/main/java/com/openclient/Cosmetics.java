package com.openclient;

import com.openclient.compat.Old;
import net.minecraft.client.player.LocalPlayer;
import com.openclient.compat.TickEvent;
import com.openclient.compat.RenderWorldLastEvent;
import com.openclient.compat.Minecraft;
import com.openclient.gl.GlStateManager;
import com.openclient.gl.Tessellator;
import com.openclient.gl.WorldRenderer;
import com.openclient.gl.DefaultVertexFormats;
import com.openclient.compat.Keyboard;
import com.openclient.gl.GL11;

/**
 * What every cosmetic shares: the effects quality (Low, Medium, High or Auto), the key that hides all of them at once,
 * and drawing wings in first person without ever covering the middle of your screen.
 */
public class Cosmetics {
    static final int LOW = 0, MEDIUM = 1, HIGH = 2;
    static final String[] QUALITY = {"Low (most FPS)", "Medium", "High (best look)", "Auto (follows your FPS)"};

    /** Builds the "Cosmetic Settings" card. */
    static Module build() {
        Module m = new Module("cosmetics", "Cosmetic Settings", "Cosmetics", true)
                .cycle("quality", "Effects quality", QUALITY, 3)
                .key("hide", "Hide or show every cosmetic", Keyboard.KEY_H)
                .action("setup", "First-time setup (style, outfit, quality)", "Open", new Runnable() {
                    public void run() { Minecraft mc = Minecraft.getMinecraft(); mc.displayGuiScreen(new SetupScreen(mc.currentScreen)); }
                })
                .section("FIRST PERSON")
                .bool("fp", "Show cosmetics in first person", true)
                .num("clear", "Empty circle around your crosshair (%)", 10f, 60f, 5f, 35f);
        m.lockedOn = m.noSwitch = true;                          // only settings: there is nothing to turn off
        m.note = "These settings are for every cosmetic at once. Effects quality: Low has fewer particles and no extra glow. Auto starts on High and turns the effects down by itself "
                + "when your FPS drops, then back up when it is fine again. The hide key takes your wings, hats, sword, ghost, kill effects and glowing weather away until you press it again, "
                + "for sweaty games. First person: wings, auras, trails, pets and swords have their own \"Show in first person\" switch, this one turns all of them off at once. Hats and masks never show in first person. Nothing is ever drawn inside the "
                + "empty circle, so you can always see who you are fighting.";
        return m;
    }

    // =================================================================== hide everything with one key

    private static boolean hidden = false;

    /** True while you hid your cosmetics. The mod menu still shows the real switches. */
    static boolean hideNow() { return hidden && !(Minecraft.getMinecraft().currentScreen instanceof ModMenu); }

    // =================================================================== effects quality

    static final AutoQuality AUTO = new AutoQuality();

    /** LOW, MEDIUM or HIGH: what the effects should use right now. */
    static int quality() {
        if (TikTok.filming()) return HIGH;                        // filming: the best look
        Module m = Registry.cosmetics;
        int q = m == null ? HIGH : m.getI("quality");
        return q == 3 ? AUTO.level : q;
    }

    /** How many of the loose bits (particles, sparks) to draw: 0 to 1. */
    static float amount() { int q = quality(); return q == LOW ? 0.35f : q == MEDIUM ? 0.7f : 1f; }

    /** Looks at your FPS once a second and picks a level. It waits longer before going up again if going up was a mistake. */
    static final class AutoQuality {
        int level = HIGH;
        private int bad = 0, good = 0, wait = 15, sinceUp = 999;

        /** fps: frames in the last second, cap: the most your settings allow (0 = no limit). */
        void second(int fps, int cap) {
            float low = cap > 0 ? Math.min(60f, cap * 0.75f) : 60f, fine = cap > 0 ? Math.min(75f, cap * 0.9f) : 75f;
            if (sinceUp < 999) sinceUp++;
            if (fps < low) { bad++; good = 0; }
            else { bad = 0; good = fps >= fine ? good + 1 : 0; }
            if (bad >= 3 && level > LOW) {
                level--;
                bad = 0;
                if (sinceUp < 30) wait = Math.min(300, wait * 2);
            } else if (good >= wait && level < HIGH) {
                level++;
                good = 0;
                sinceUp = 0;
            }
        }
    }

    private int ticks = 0, inWorld = 0;
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.cosmetics;
        if (m == null) return;
        if (ticks % 600 == 599) CosModel.tidy();
        SkyPic.clouds(mc);
        if (Keys.pressed("hidecosmetics", m.getI("hide")) && mc.currentScreen == null && mc.thePlayer != null) {
            hidden = !hidden;
            Old.actionBar(hidden
                    ? "Cosmetics hidden. Press " + Keys.name(m.getI("hide")) + " to show them." : "Cosmetics are back.");
        }
        boolean playing = mc.theWorld != null && mc.currentScreen == null && Minecraft.real().isWindowActive();
        inWorld = playing ? inWorld + 1 : 0;                      // menus, loading and alt-tab say nothing about your FPS
        if (++ticks % 20 != 0 || inWorld < 100 || m.getI("quality") != 3) return;
        int limit = Minecraft.real().options.framerateLimit().get(), cap = limit < 260 ? limit : 0;
        if (Minecraft.real().options.enableVsync().get()) {
            int hz = 60;
            try { hz = Math.max(30, Math.round(refresh())); } catch (Throwable ignored) {}
            cap = cap == 0 ? hz : Math.min(cap, hz);
        }
        AUTO.second(Minecraft.getDebugFPS(), cap);
    }

    private static float refresh() {
        com.mojang.blaze3d.platform.VideoMode v = Minecraft.real().getWindow().getActiveVideoMode();
        return v == null ? 60f : v.getRefreshRate();
    }

    // =================================================================== first person

    /** Is this cosmetic on, and should it show in first person? */
    static boolean first(Module c) {
        return c != null && Registry.cosmetics != null && Registry.cosmetics.getB("fp") && c.isOn() && c.getB("fp");
    }

    private static float bridge = 0f;
    private static long bridgeAt = 0;

    /** 1 = you see it normally, 0 = you hold blocks or sneak (bridging), so nothing may be in the way. It fades in between. */
    static float bridging(Module c) {
        if (c.opt("fpbridge") == null || !c.getB("fpbridge")) return 1f;
        net.minecraft.client.player.LocalPlayer p = Minecraft.getMinecraft().thePlayer;
        long now = System.currentTimeMillis();
        float dt = Math.min(200L, now - bridgeAt) / 1000f;
        bridgeAt = now;
        boolean b = p != null && (p.isShiftKeyDown() || p.getMainHandItem() != null && p.getMainHandItem().getItem() instanceof net.minecraft.world.item.BlockItem);
        bridge = b ? Math.min(1f, bridge + dt * 6f) : Math.max(0f, bridge - dt * 2f);
        return 1f - bridge;
    }

    /** Right before Minecraft draws your hand (called by HandItemMixin): your wings and your pet at the edges of your view. */
    static void firstPerson(LocalPlayer p, float pt) {
        boolean wings = first(Registry.wings) && !Wings.covered(p), pet = first(Registry.pets);
        if (!wings && !pet || p.isInvisible() || p.isRemoved() || Emotes.bare(p)) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            com.openclient.gl.Gl.lightmap(false);
            GlStateManager.disableLighting();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            hole(mc, Registry.cosmetics.getF("clear") / 100f);
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            GlStateManager.enableCull();
            GlStateManager.enableTexture2D();
            float age = p.tickCount + pt;
            if (wings) {
                GlStateManager.pushMatrix();
                Wings.firstPerson(p, age, p.xRotO + (p.getXRot() - p.xRotO) * pt, Old.limb(p, pt));
                GlStateManager.popMatrix();
            }
            if (pet) {
                float yaw = p.yRotO + (p.getYRot() - p.yRotO) * pt, lag = p.yBobO + (p.yBob - p.yBobO) * pt - yaw;
                GlStateManager.pushMatrix();
                Wear.petFirst(age, CosModel.lightAt(p), Math.max(-40f, Math.min(40f, lag)));
                GlStateManager.popMatrix();
            }
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);          // your hand always goes on top
        } catch (Throwable t) {
            Knives.logOnce("cosmetics in first person", t);
        }
    }

    /**
     * Keeps the middle of the screen empty: an invisible circle right in front of the camera. You cannot see it, but
     * whatever is drawn after it is "behind" it there, so the game skips those pixels.
     */
    private static void hole(Minecraft mc, float size) {
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        GlStateManager.disableTexture2D();
        GlStateManager.disableCull();
        GlStateManager.colorMask(false, false, false, false);
        try {
            float ry = size, rx = size * mc.displayHeight / Math.max(1f, mc.displayWidth);
            Tessellator t = Tessellator.getInstance();
            WorldRenderer w = t.getWorldRenderer();
            w.begin(GL11.GL_TRIANGLE_FAN, DefaultVertexFormats.POSITION);
            w.pos(0, 0, -0.9999).endVertex();
            for (int i = 0; i <= 40; i++) {
                double a = Math.PI * 2 * i / 40;
                w.pos(Math.cos(a) * rx, Math.sin(a) * ry, -0.9999).endVertex();
            }
            t.draw();
        } finally {
            GlStateManager.colorMask(true, true, true, true);
        }
    }
}
