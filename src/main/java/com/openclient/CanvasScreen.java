package com.openclient;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** A big OpenClient window (780 x 440 of its own units) that follows the theme, the font and the menu size. */
abstract class CanvasScreen extends GuiScreen {
    static final int PW = 780, PH = 440;
    protected final GuiScreen parent;
    protected float ppu = 1f, ms = 1f, mx, my;
    protected int x0, y0, vw, vh;
    protected CanvasFont f, big;
    protected String tip;
    private int key = -1;

    CanvasScreen(GuiScreen parent) { this.parent = parent; }

    private static int fontKey() { return Theme.glass ? Registry.polyglass.getI("font") : 3; }

    private void layout() {
        float size = Math.max(0.6f, Math.min(1.6f, Settings.getFloat("menu.size", 1f))), p = Math.min(0.9f * mc.displayWidth / PW, 0.9f * mc.displayHeight / PH) * Math.min(1f, size);
        ppu = Math.max(p, 1f);
        ms = ppu / UIFont.scaleFactor();
        vw = Math.round(width / ms); vh = Math.round(height / ms);
        x0 = (vw - PW) / 2; y0 = (vh - PH) / 2;
        int kb = Math.max(1, Math.max(Math.round(ppu / 1.6f), Math.min((int) (ppu + 0.1f), (int) Math.ceil(ppu * 0.6f))));      // on a 1920 x 1080 screen the letters were only 8 pixels tall
        f = new CanvasFont(ppu, ms, kb);
        big = new CanvasFont(ppu, ms, kb + 1);
        key = fontKey();
        if (key < 3) {
            CanvasFont a = new CanvasFont(ppu, ms, key, Math.max(9, Math.round(8.6f * ppu)), false), b = new CanvasFont(ppu, ms, key, Math.max(12, Math.round(14f * ppu)), true);
            if (a.works() && b.works()) { f = a; big = b; }
        }
    }

    @Override public void initGui() { layout(); Keyboard.enableRepeatEvents(true); OpenMainMenu.loadSkin(); }
    @Override public void onGuiClosed() { Keyboard.enableRepeatEvents(false); Settings.save(); }
    @Override public boolean doesGuiPauseGame() { return false; }

    /** False = only the game is shown right now, without the window. */
    protected boolean windowShown() { return true; }
    protected abstract float side();
    protected abstract void content();
    protected abstract void click(int button);
    protected void window() { Ui.window(x0, y0, PW, PH, side(), 12); }
    protected void bare() {}
    protected void wheel(int dir) {}

    @Override
    public void drawScreen(int x, int y, float pt) {
        if (f == null || key != fontKey()) layout();
        mx = x / ms; my = y / ms;
        tip = null;
        boolean shown = windowShown();
        if (shown) {
            Ui.backdrop(width, height);
            if (Theme.glass) Glass.capture(Theme.blur());
            Gui.drawRect(0, 0, width, height, Theme.DIM);
        }
        GlStateManager.pushMatrix();
        GlStateManager.scale(ms, ms, 1f);
        GlStateManager.enableBlend();
        if (shown) {
            window();
            content();
            unclip();
            if (tip != null) {
                float w = f.w(tip) + 14, tx = Math.min(mx + 10, vw - w - 4), ty = Math.max(4, my - 20);
                Ui.round(tx, ty, w, 18, 5, Theme.TIP);
                f.mid(tip, tx + 7, ty, 18, Theme.TIP_TEXT);
            }
        } else bare();
        GlStateManager.popMatrix();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    protected boolean hot(float x, float y, float w, float h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    protected boolean hot(float[] b) { return hot(b[0], b[1], b[2], b[3]); }

    protected void clip(float x, float y, float w, float h) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(Math.max(0, Math.round(x * ppu)), Math.max(0, mc.displayHeight - Math.round((y + h) * ppu)), Math.max(0, Math.round(w * ppu)), Math.max(0, Math.round(h * ppu)));
    }
    protected void unclip() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }

    protected void button(String t, float[] b, boolean primary) {
        boolean h = hot(b);
        Ui.round(b[0], b[1], b[2], b[3], Math.min(7f, b[3] / 2f), primary ? (h ? Ui.accentHot() : Ui.ACCENT) : (h ? Theme.FIELD_HOT : Theme.dark ? Theme.FIELD : Theme.mix(Theme.FIELD, Theme.LINE, 0.6f)));
        f.midCenter(f.fit(t, b[2] - 8), b[0] + b[2] / 2f, b[1], b[3], primary ? 0xFFFFFFFF : Theme.TEXT);
    }

    protected void iconButton(String icon, float x, float y, float s) {
        Ui.round(x, y, s, s, s / 2f, hot(x, y, s, s) ? Theme.FIELD_HOT : Theme.FIELD);
        Icons.draw(Icons.named(icon), Math.round(x + s / 2f - 5), Math.round(y + s / 2f - 5), 10, Theme.ICON);
    }

    protected void card(float[] b, boolean on) {
        boolean h = hot(b);
        if (Theme.glass) {
            Ui.round(b[0], b[1], b[2], b[3], 9, on ? 0x55FFFFFF : h ? Theme.CARD_HOT : Theme.CARD);
            Glass.stroke(b[0], b[1], b[2], b[3], 9, on ? 1.4f : 0.6f);
        } else {
            Ui.round(b[0] - 1.5f, b[1] - 1.5f, b[2] + 3, b[3] + 3, 10, on ? Ui.ACCENT : h ? Theme.alpha(Ui.ACCENT, 0x60) : Theme.LINE);
            Ui.round(b[0], b[1], b[2], b[3], 9, h ? Theme.CARD_HOT : Theme.CARD);
        }
    }

    protected void toggle(float x, float y, boolean on) {
        Ui.round(x, y, 26, 14, 7, on ? Ui.ACCENT : Theme.PILL_OFF);
        Ui.round(on ? x + 14 : x + 2, y + 2, 10, 10, 5, 0xFFFFFFFF);
    }

    /** You, with whatever is on right now, inside this box. */
    protected void you(float cx, float feet, float s, float yaw) {
        try { OpenMainMenu.preview(cx, feet, s, yaw, OpenMainMenu.ALL); } catch (Throwable t) { Knives.logOnce("dressing room", t); }
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableDepth();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    protected static void sound() {
        net.minecraft.client.Minecraft.getMinecraft().getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.create(new net.minecraft.util.ResourceLocation("gui.button.press"), 1f));
    }

    @Override protected void mouseClicked(int x, int y, int b) { mx = x / ms; my = y / ms; click(b); }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d != 0) wheel(d > 0 ? -1 : 1);
    }
}
