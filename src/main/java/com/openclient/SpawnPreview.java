package com.openclient;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

import java.io.IOException;

/** Spawn Effects preview: the effect plays over and over with your own skin, big, with a button for each one. Works on the title screen too. */
public class SpawnPreview extends GuiScreen {
    private static final int PW = 240, PH = 202;
    private final GuiScreen parent;
    private int px, py;

    public SpawnPreview(GuiScreen parent) { this.parent = parent; }

    @Override
    public void initGui() {
        px = width - PW - 10;
        py = Math.max(6, (height - PH) / 2);
        FxPreview.spawnAgain();
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    @Override
    public void onGuiClosed() { Settings.save(); }

    private int[] box(int i) {
        int w = (PW - 24) / 2;
        return new int[]{px + 10 + i % 2 * (w + 4), py + 54 + i / 2 * 22, w};
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        if (mc.theWorld == null) drawDefaultBackground();
        Gui.drawRect(0, 0, width, height, 0xB00A0E1A);                     // dark, so the lights stand out
        float[] now = FxPreview.spawnNow();
        if (now != null) scene((int) now[0], now[1]);
        Module m = Registry.spawnFx;
        Ui.round(px, py, PW, PH, 8, Theme.glass ? 0xE6181C2A : Theme.alpha(Theme.BG, 0xE8));
        Ui.outline(px, py, PW, PH, Theme.LINE);
        fontRendererObj.drawString("\u00a7lSpawn Effects preview", px + 10, py + 9, Theme.TITLE);
        fontRendererObj.drawString(now == null ? "Loading..." : "Now: " + FxPreview.spawnLabel(), px + 10, py + 22, Theme.MUTED);
        fontRendererObj.drawString("Pick your effect", px + 10, py + 41, Theme.TEXT);
        for (int i = 0; i < SpawnFx.NAMES.length; i++) { int[] b = box(i); int k = m.opt("effect").order[i]; button(b[0], b[1], b[2], SpawnFx.NAMES[k], m.getI("effect") == k, mx, my); }
        button(px + 10, py + PH - 28, PW - 20, "Done", true, mx, my);
    }

    private void scene(int pick, float t) {
        int mv = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH), pr = GL11.glGetInteger(GL11.GL_PROJECTION_STACK_DEPTH);
        try {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.translate(-(PW + 10f) / width, 0f, 0f);         // in the middle of the free space, next to the box
            Project.gluPerspective(60f, mc.displayWidth / (float) Math.max(1, mc.displayHeight), 0.05f, 60f);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            float down = 8f, a = (float) Math.toRadians(down);
            GlStateManager.translate(0f, -1.25f, -4.6f);
            GlStateManager.rotate(down, 1f, 0f, 0f);
            KillFx.previewSpawn(Registry.spawnFx, pick, t, OpenMainMenu.mySkin(), new float[]{1f, 0f, 0f, 0f, (float) Math.cos(a), -(float) Math.sin(a)});
        } catch (Throwable e) {
            Knives.logOnce("spawn effect preview", e);
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            for (int i = GL11.glGetInteger(GL11.GL_PROJECTION_STACK_DEPTH); i > pr && i > 1; i--) GlStateManager.popMatrix();
            Knives.restoreStack(mv);
            GlStateManager.disableDepth();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
        }
    }

    private void button(int x, int y, int w, String t, boolean main, int mx, int my) {
        boolean hv = Ui.in(mx, my, x, y, w, 18);
        Ui.round(x, y, w, 18, 4, main ? (hv ? Ui.accentHot() : Ui.ACCENT) : (hv ? Theme.FIELD_HOT : Theme.FIELD));
        fontRendererObj.drawString(t, x + (w - fontRendererObj.getStringWidth(t)) / 2, y + 5, main ? 0xFFFFFFFF : Theme.TEXT);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn != 0) return;
        Module m = Registry.spawnFx;
        for (int i = 0; i < SpawnFx.NAMES.length; i++) {
            int[] b = box(i);
            if (Ui.in(mx, my, b[0], b[1], b[2], 18)) { m.setOpt(m.opt("effect"), m.opt("effect").order[i]); FxPreview.spawnAgain(); return; }
        }
        if (Ui.in(mx, my, px + 10, py + PH - 28, PW - 20, 18)) mc.displayGuiScreen(parent);
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
    }
}
