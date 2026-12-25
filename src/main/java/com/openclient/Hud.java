package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Draws every enabled HUD element and the custom crosshair. */
public class Hud {
    /** The element whose options page is open: drawn with an outline so you can see where it is. */
    public static HudElement highlight = null;

    /** {x, y, width, height} of an element on screen, in GUI pixels. */
    public static int[] bounds(HudElement el, ScaledResolution sr) {
        float s = el.scale();
        int bw = (int) (el.w * s);
        int bh = (int) (el.h * s);
        int[] fp = el.fixedPos(sr, bw, bh);
        if (fp != null) return new int[]{fp[0], fp[1], bw, bh};
        int px = (int) (el.getX() * sr.getScaledWidth()) - (el.rightAnchor ? bw : 0);
        int py = (int) (el.getY() * sr.getScaledHeight());
        return new int[]{px, py, bw, bh};
    }

    public static void render(Minecraft mc, HudElement el, ScaledResolution sr, boolean preview) {
        int[] b = bounds(el, sr);
        float s = el.scale();
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) b[0], (float) b[1], 0f);
        GlStateManager.scale(s, s, 1f);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        try {
            el.draw(mc, preview);
        } catch (Throwable t) {
            // one broken HUD piece must never crash the game: skip it this frame and note it once in the log
            el.w = 0;
            el.h = 0;
            org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
            if (broken.add(el.id)) System.out.println("[OpenClient] HUD piece '" + el.id + "' hit an error and was skipped: " + t);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static final java.util.Set<String> broken = new java.util.HashSet<String>();

    @SubscribeEvent
    public void onPre(RenderGameOverlayEvent.Pre e) {
        if (e.type == RenderGameOverlayEvent.ElementType.CHAT && PauseScreen.hidesChat()) {
            e.setCanceled(true);
            return;
        }
        // Hide Boss Bar: the big text and bar at the top ("Playing TNT Run on MC.HYPIXEL.NET")
        // Stats Overlay replaces the tab list in Bedwars (when it is turned off, the normal tab list comes back)
        if (e.type == RenderGameOverlayEvent.ElementType.PLAYER_LIST && StatsOverlay.hidesTab(Minecraft.getMinecraft())) {
            e.setCanceled(true);
            return;
        }
        if (e.type == RenderGameOverlayEvent.ElementType.BOSSHEALTH && Registry.bossBar != null && Registry.bossBar.isOn()) {
            e.setCanceled(true);
            return;
        }
        if (e.type != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
        if (!Registry.crosshair.isOn()) return;
        e.setCanceled(true);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.thirdPersonView != 0) return;
        ScaledResolution sr = new ScaledResolution(mc);
        float cx = sr.getScaledWidth() / 2f;
        float cy = sr.getScaledHeight() / 2f;
        Crosshair.draw(Registry.crosshair, cx, cy);
    }

    @SubscribeEvent
    public void onPost(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.gameSettings.hideGUI) return;
        Elements.poll();
        if (mc.currentScreen instanceof HudEditor) return; // the editor draws them itself
        boolean any = false;
        for (HudElement el : Registry.HUDS) if (el.isOn() || el == highlight) { any = true; break; }
        if (!any) return;                                  // nothing to draw: skip the work
        ScaledResolution sr = new ScaledResolution(mc);
        boolean menu = mc.currentScreen instanceof ModMenu;
        for (HudElement el : Registry.HUDS) {
            boolean show = el.isOn() || (menu && el == highlight);
            if (show) render(mc, el, sr, menu);
            if (menu && el == highlight) {
                int[] b = bounds(el, sr);
                int bw = Math.max(b[2], 12), bh = Math.max(b[3], 10), c = Ui.ACCENT;
                Gui.drawRect(b[0] - 1, b[1] - 1, b[0] + bw + 1, b[1], c);
                Gui.drawRect(b[0] - 1, b[1] + bh, b[0] + bw + 1, b[1] + bh + 1, c);
                Gui.drawRect(b[0] - 1, b[1], b[0], b[1] + bh, c);
                Gui.drawRect(b[0] + bw, b[1], b[0] + bw + 1, b[1] + bh, c);
            }
        }
    }
}
