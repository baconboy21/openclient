package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Live preview for Item Position and Low Fire: the menu gets out of the way so you see your own hand (and fake fire)
 * in the game, with the sliders on the side. Every change shows right away.
 */
public class HandPreview extends GuiScreen {
    private final GuiScreen parent;
    private final Module m;
    private final boolean fire;
    private final List<Module.Opt> opts = new ArrayList<Module.Opt>();
    private Module.Opt dragging;
    private boolean compare = false;           // true = show the normal look for a moment

    private int px, py, pw, ph;
    private int ROW = 26;                      // smaller on a small screen (big GUI size), so Reset and Done always fit

    public HandPreview(GuiScreen parent, Module m) {
        this.parent = parent;
        this.m = m;
        this.fire = m == Registry.lowFire;
        for (Module.Opt o : m.opts) if (!o.hidden && (o.type == Module.Opt.NUM || o.type == Module.Opt.BOOL)) opts.add(o);
        m.setOn(true);                         // you came here to use it
    }

    public static Runnable opener(final Module m) {
        return new Runnable() {
            public void run() {
                Minecraft mc = Minecraft.getMinecraft();
                mc.displayGuiScreen(new HandPreview(mc.currentScreen, m));
            }
        };
    }

    @Override
    public void initGui() {
        pw = 190;
        for (Module.Opt o : opts) pw = Math.max(pw, fontRendererObj.getStringWidth(o.label) + (o.type == Module.Opt.BOOL ? 54 : 58));
        pw = Math.min(pw, width - 20);
        int n = Math.max(1, opts.size());
        ROW = Math.max(18, Math.min(26, (height - 12 - 94) / n));
        ph = 94 + n * ROW + (ROW == 26 ? Math.min(28, Math.max(0, height - 12 - 94 - n * ROW)) : 0);
        px = width - pw - 10;
        py = Math.max(6, (height - ph) / 2);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }     // keep the game (and your hand) moving

    @Override
    public void onGuiClosed() {
        HandView.previewOff = false;
        Settings.save();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void drawScreen(int mx, int my, float pt) {
        if (fire && mc.theWorld != null) fakeFire();

        Ui.round(px, py, pw, ph, 8, Theme.glass ? 0xE6181C2A : Theme.alpha(Theme.BG, 0xE8));
        Ui.outline(px, py, pw, ph, Theme.LINE);
        fontRendererObj.drawString("§l" + m.name + " preview", px + 10, py + 9, Theme.TITLE);
        String hint;
        if (mc.theWorld == null) hint = "Join a world to see it live.";
        else if (fire) hint = "This fire is only a preview.";
        else if (mc.thePlayer != null && mc.thePlayer.getHeldItem() == null) hint = "Hold a sword or block to see it.";
        else hint = "Look at your hand while you slide.";
        fontRendererObj.drawString(hint, px + 10, py + 22, Theme.MUTED);

        // before / after switch
        int cy = py + 38;
        fontRendererObj.drawString("Show the normal look", px + 10, cy + 2, Theme.TEXT);
        Ui.toggle(px + pw - 34, cy + 1, compare);

        int y = py + 60;
        for (Module.Opt o : opts) {
            if (o.type == Module.Opt.BOOL) {
                boolean on = m.getB(o.key);
                fontRendererObj.drawString(fontRendererObj.trimStringToWidth(o.label, pw - 50), px + 10, y + 4, Theme.TEXT);
                Ui.toggle(px + pw - 34, y + 3, on);
            } else {
                float v = m.getF(o.key);
                String val = o.step < 1f ? String.format(java.util.Locale.US, "%.2f", v) : String.valueOf(Math.round(v));
                fontRendererObj.drawString(fontRendererObj.trimStringToWidth(o.label, pw - 50), px + 10, y, Theme.TEXT);
                fontRendererObj.drawString(val, px + pw - 10 - fontRendererObj.getStringWidth(val), y, Ui.accentText());
                int sx = px + 10, sw = pw - 20, sy = y + 13;
                float k = (v - o.min) / (o.max - o.min);
                Ui.round(sx, sy, sw, 4, 2, Theme.FIELD);
                Ui.round(sx, sy, sw * k, 4, 2, Ui.ACCENT);
                Ui.round(sx + sw * k - 4, sy - 3, 9, 9, 4.5f, 0xFFFFFFFF);
            }
            y += ROW;
        }

        int by = py + ph - 28, bw = (pw - 26) / 2;
        button(px + 10, by, bw, "Reset", false, mx, my);
        button(px + 16 + bw, by, bw, "Done", true, mx, my);
    }

    private void button(int x, int y, int w, String t, boolean main, int mx, int my) {
        boolean hv = Ui.in(mx, my, x, y, w, 18);
        Ui.round(x, y, w, 18, 4, main ? (hv ? Ui.accentHot() : Ui.ACCENT) : (hv ? Theme.FIELD_HOT : Theme.FIELD));
        fontRendererObj.drawString(t, x + (w - fontRendererObj.getStringWidth(t)) / 2, y + 5, main ? 0xFFFFFFFF : Theme.TEXT);
    }

    /** Draws the first-person fire like the game does (same camera), so you can see the Low Fire settings without burning. */
    private void fakeFire() {
        if (!compare && m.getB("hide")) return;
        try {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            Project.gluPerspective(70f, mc.displayWidth / (float) Math.max(1, mc.displayHeight), 0.05f, 10f);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.enableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.disableCull();
            if (compare) HandView.drawFire(0f, 0.9f);
            else HandView.drawFire(m.getF("height") / 100f, m.getF("opacity") / 100f);
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        } catch (Throwable ignored) {}
    }

    // ---------------------------------------------------------------- input

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn != 0) return;
        if (Ui.in(mx, my, px + pw - 40, py + 34, 36, 18)) { setCompare(!compare); return; }
        int y = py + 60;
        for (Module.Opt o : opts) {
            if (o.type == Module.Opt.BOOL && Ui.in(mx, my, px + 4, y, pw - 8, ROW - 4)) { m.setOpt(o, !m.getB(o.key)); return; }
            if (o.type == Module.Opt.NUM && Ui.in(mx, my, px + 4, y + 8, pw - 8, 14)) { dragging = o; slide(mx); return; }
            y += ROW;
        }
        int by = py + ph - 28, bw = (pw - 26) / 2;
        if (Ui.in(mx, my, px + 10, by, bw, 18)) { m.resetOptions(); setCompare(false); return; }
        if (Ui.in(mx, my, px + 16 + bw, by, bw, 18)) mc.displayGuiScreen(parent);
    }

    private void setCompare(boolean c) {
        compare = c;
        HandView.previewOff = c && !fire;      // Item Position: the hand goes back to normal while this is on
    }

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long time) {
        if (dragging != null) slide(mx);
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        dragging = null;
    }

    private void slide(int mx) {
        Module.Opt o = dragging;
        float k = Math.max(0f, Math.min(1f, (mx - (px + 10)) / (float) (pw - 20)));
        float v = o.min + k * (o.max - o.min);
        v = Math.round(v / o.step) * o.step;
        v = Math.max(o.min, Math.min(o.max, v));
        m.setOpt(o, Math.round(v * 1000f) / 1000f);
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
    }
}
