package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.Keyboard;
import com.openclient.compat.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The HUD Borders mod: turn the border on and pick its color for every HUD piece, all in one place. */
public class BordersScreen extends GuiScreen {
    private static final int[] SWATCH = {0xFFFFFF, 0x000000, 0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x5555FF,
            0xAA55FF, 0xFF55FF, 0x3D5AFE};
    private static final int ROW = 18, SW = 14;

    private final net.minecraft.client.gui.screens.Screen parent;
    private int scroll = 0;
    private int px, py, pw, ph;

    public BordersScreen(net.minecraft.client.gui.screens.Screen parent) { this.parent = parent; }

    /** HUD pieces that are on and have a border option. */
    private static List<HudElement> list() {
        List<HudElement> l = new ArrayList<HudElement>();
        for (HudElement e : Registry.HUDS) if (e.isOn() && e.opt("border") != null && e.opt("bordercol") != null) l.add(e);
        return l;
    }

    private int visibleRows() { return Math.max(1, (ph - 72) / ROW); }

    private void layout() {
        pw = Math.min(344, width - 16);
        int want = 72 + (list().size() + 1) * ROW;
        ph = Math.max(120, Math.min(height - 16, want));
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    private int toggleX() { return px + pw - 12 - SWATCH.length * SW - 34; }
    private int swX(int s) { return px + pw - 12 - SWATCH.length * SW + s * SW; }
    private int[] doneR() { return new int[]{px + pw / 2 - 50, py + ph - 26, 100, 18}; }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        layout();
        Ui.round(px, py, pw, ph, 8, Theme.BG);
        Ui.outline(px, py, pw, ph, Theme.LINE);
        String title = "§lHUD Borders";
        fontRendererObj.drawString(title, px + (pw - fontRendererObj.getStringWidth(title)) / 2, py + 9, Theme.TITLE);
        String sub = Registry.hudBorders.isOn() ? "Only the HUD pieces that are on are listed." : "This mod is off, so no borders show right now.";
        fontRendererObj.drawString(sub, px + (pw - fontRendererObj.getStringWidth(sub)) / 2, py + 22, Registry.hudBorders.isOn() ? Theme.MUTED : 0xFFE0A030);

        List<HudElement> l = list();
        int rows = visibleRows();
        scroll = Math.max(0, Math.min(Math.max(0, l.size() + 1 - rows), scroll));
        int top = py + 38;
        for (int i = 0; i < rows; i++) {
            int idx = i + scroll - 1;               // -1 = the "every piece" row
            if (idx >= l.size()) break;
            int y = top + i * ROW;
            if (idx < 0) {
                Ui.round(px + 8, y - 2, pw - 16, ROW, 4, Theme.CARD);
                fontRendererObj.drawString("Every piece", px + 14, y + 3, Ui.ACCENT);
                boolean all = !l.isEmpty();
                for (HudElement e : l) all &= e.getB("border");
                drawToggle(toggleX(), y + 1, all);
                for (int s = 0; s < SWATCH.length; s++) drawSwatch(swX(s), y + 1, SWATCH[s], false);
                continue;
            }
            HudElement e = l.get(idx);
            String n = fontRendererObj.trimStringToWidth(e.name, toggleX() - px - 22);
            fontRendererObj.drawString(n, px + 14, y + 3, Theme.TEXT);
            drawToggle(toggleX(), y + 1, e.getB("border"));
            int cur = e.color("bordercol") & 0xFFFFFF;
            for (int s = 0; s < SWATCH.length; s++) drawSwatch(swX(s), y + 1, SWATCH[s], SWATCH[s] == cur);
        }
        if (l.isEmpty()) {
            String m = "Turn on some HUD mods first.";
            fontRendererObj.drawString(m, px + (pw - fontRendererObj.getStringWidth(m)) / 2, top + ROW + 4, Theme.MUTED);
        }

        int[] d = doneR();
        boolean dh = Ui.in(mx, my, d[0], d[1], d[2], d[3]);
        Ui.round(d[0], d[1], d[2], d[3], 4, dh ? Ui.accentHot() : Ui.ACCENT);
        String t = "Done";
        fontRendererObj.drawString(t, d[0] + (d[2] - fontRendererObj.getStringWidth(t) + 1) / 2, d[1] + 5, 0xFFFFFFFF);
        super.drawScreen(mx, my, pt);
    }

    private void drawToggle(int x, int y, boolean on) {
        Ui.round(x, y, 24, 12, 6, on ? Ui.ACCENT : Theme.PILL_OFF);
        Ui.round(x + (on ? 13 : 2), y + 2, 8, 8, 4, 0xFFFFFFFF);
    }

    private void drawSwatch(int x, int y, int rgb, boolean picked) {
        if (picked) { Gui.drawRect(x - 2, y - 2, x + 13, y + 13, Theme.TITLE); Gui.drawRect(x - 1, y - 1, x + 12, y + 12, Theme.BG); }
        Gui.drawRect(x, y, x + 11, y + 11, 0xFF000000 | rgb);
        if (rgb == 0xFFFFFF || rgb == 0x000000) Ui.outline(x, y, 11, 11, 0x40808080);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        super.mouseClicked(mx, my, btn);
        if (btn != 0) return;
        layout();
        int[] d = doneR();
        if (Ui.in(mx, my, d[0], d[1], d[2], d[3])) { close(); return; }
        List<HudElement> l = list();
        int rows = visibleRows(), top = py + 38;
        for (int i = 0; i < rows; i++) {
            int idx = i + scroll - 1;
            if (idx >= l.size()) break;
            int y = top + i * ROW;
            List<HudElement> targets = new ArrayList<HudElement>();
            if (idx < 0) targets.addAll(l); else targets.add(l.get(idx));
            if (Ui.in(mx, my, toggleX(), y + 1, 24, 12)) {
                boolean next = true;
                if (idx < 0) { for (HudElement e : l) next &= e.getB("border"); next = !next; }
                else next = !l.get(idx).getB("border");
                for (HudElement e : targets) e.setOpt(e.opt("border"), next);
                return;
            }
            for (int s = 0; s < SWATCH.length; s++) {
                if (Ui.in(mx, my, swX(s) - 1, y, SW, 13)) {
                    for (HudElement e : targets) {
                        e.setColor(e.opt("bordercol"), SWATCH[s]);
                        e.setOpt(e.opt("border"), true);
                    }
                    return;
                }
            }
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) scroll += wheel > 0 ? -1 : 1;
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) close();
    }

    private void close() {
        Settings.save();
        mc.displayGuiScreen(parent);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
