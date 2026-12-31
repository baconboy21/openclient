package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.Keyboard;

import java.io.IOException;

/** A little window in the middle of the screen in the look of the OpenClient menu (Quick Play, Auto Profile, Pack Switcher). */
abstract class SmallScreen extends GuiScreen {
    private final net.minecraft.client.gui.screens.Screen parent;
    protected int pw, ph, px, py;

    SmallScreen(net.minecraft.client.gui.screens.Screen parent, int pw, int ph) { this.parent = parent; this.pw = pw; this.ph = ph; }

    @Override
    public void initGui() { px = (width - pw) / 2; py = (height - ph) / 2; }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    @Override
    public void onGuiClosed() { Settings.save(); }

    protected void panel(String title, String sub) {
        if (mc.theWorld == null) drawDefaultBackground();
        Gui.drawRect(0, 0, width, height, 0x90080C16);
        Ui.round(px, py, pw, ph, 9, Theme.glass ? 0xE6181C2A : Theme.BG);
        UIFont.get(11).draw(title, px + 14, py + 11, Theme.TITLE, false);
        UIFont f = UIFont.get(7);
        if (f.width(sub) > pw - 20) f = UIFont.get(6);
        f.draw(sub, px + 14, py + 26, Theme.MUTED, false);
    }

    protected void button(int x, int y, int w, int h, String t, boolean main, int mx, int my) {
        boolean hv = Ui.in(mx, my, x, y, w, h);
        Ui.round(x, y, w, h, 5, main ? (hv ? Ui.accentHot() : Ui.ACCENT) : (hv ? Theme.CARD_HOT : Theme.CARD));
        UIFont f = UIFont.get(8);
        while (f.width(t) > w - 6 && t.length() > 4) t = t.substring(0, t.length() - 4).trim() + "...";
        f.drawCentered(t, x + w / 2f, y + (h - f.height()) / 2f, main ? 0xFFFFFFFF : Theme.TEXT, false);
    }

    protected void leave() { mc.displayGuiScreen(parent); }

    @Override
    protected void keyTyped(char c, int k) throws IOException { if (k == Keyboard.KEY_ESCAPE) leave(); }
}
