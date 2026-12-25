package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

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

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.cosmetics;
        if (m == null) return;
        if (ticks % 600 == 599) CosModel.tidy();
        SkyPic.clouds(mc);
        if (Keys.pressed("hidecosmetics", m.getI("hide")) && mc.currentScreen == null && mc.thePlayer != null) {
            hidden = !hidden;
            if (mc.ingameGUI != null) mc.ingameGUI.setRecordPlaying(hidden
                    ? "Cosmetics hidden. Press " + Keys.name(m.getI("hide")) + " to show them." : "Cosmetics are back.", false);
        }
        boolean playing = mc.theWorld != null && mc.currentScreen == null && org.lwjgl.opengl.Display.isActive();
        inWorld = playing ? inWorld + 1 : 0;                      // menus, loading and alt-tab say nothing about your FPS
        if (++ticks % 20 != 0 || inWorld < 100 || m.getI("quality") != 3) return;
        int limit = mc.gameSettings.limitFramerate, cap = limit < 260 ? limit : 0;
        if (mc.gameSettings.enableVsync) {
            int hz = 60;
            try { hz = Math.max(30, org.lwjgl.opengl.Display.getDisplayMode().getFrequency()); } catch (Throwable ignored) {}
            cap = cap == 0 ? hz : Math.min(cap, hz);
        }
        AUTO.second(Minecraft.getDebugFPS(), cap);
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
        net.minecraft.client.entity.EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        long now = System.currentTimeMillis();
        float dt = Math.min(200L, now - bridgeAt) / 1000f;
        bridgeAt = now;
        boolean b = p != null && (p.isSneaking() || p.getHeldItem() != null && p.getHeldItem().getItem() instanceof net.minecraft.item.ItemBlock);
        bridge = b ? Math.min(1f, bridge + dt * 6f) : Math.max(0f, bridge - dt * 2f);
        return 1f - bridge;
    }

    /** The last thing in the world, right before Minecraft draws your hand on top. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onWorldLast(RenderWorldLastEvent e) {
        boolean wings = first(Registry.wings) && !Wings.covered(Minecraft.getMinecraft().thePlayer), pet = first(Registry.pets);
        if (!wings && !pet) return;
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.client.entity.EntityPlayerSP p = mc.thePlayer;
        if (p == null || mc.getRenderViewEntity() != p || mc.gameSettings.thirdPersonView != 0 || mc.gameSettings.hideGUI || p.isPlayerSleeping()
                || p.isInvisible() || p.isDead || mc.playerController == null || mc.playerController.isSpectator()) return;
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG), blend = GL11.glIsEnabled(GL11.GL_BLEND), light = GL11.glIsEnabled(GL11.GL_LIGHTING), cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.disableFog();
            GlStateManager.disableLighting();
            mc.entityRenderer.disableLightmap();
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(true);
            GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);          // Minecraft clears it too, right after this, for your hand
            hole(mc, Registry.cosmetics.getF("clear") / 100f);
            HandRender.lens(mc, e.partialTicks);
            HandRender.camEffects(mc, e.partialTicks);
            float age = p.ticksExisted + e.partialTicks;
            if (wings) {
                GlStateManager.pushMatrix();
                Wings.firstPerson(p, age, p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * e.partialTicks,
                        p.prevLimbSwingAmount + (p.limbSwingAmount - p.prevLimbSwingAmount) * e.partialTicks);
                GlStateManager.popMatrix();
            }
            if (pet) {
                float yaw = p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * e.partialTicks, lag = p.prevRenderArmYaw + (p.renderArmYaw - p.prevRenderArmYaw) * e.partialTicks - yaw;
                GlStateManager.pushMatrix();
                Wear.petFirst(age, CosModel.lightAt(p), Math.max(-40f, Math.min(40f, lag)));
                GlStateManager.popMatrix();
            }
        } catch (Throwable t) {
            Knives.logOnce("cosmetics in first person", t);
        } finally {
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            Knives.restoreStack(depth + 1);
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            GlStateManager.depthMask(true);
            GlStateManager.enableTexture2D();
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (fog) GlStateManager.enableFog();
            if (light) GlStateManager.enableLighting(); else GlStateManager.disableLighting();
            if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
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
