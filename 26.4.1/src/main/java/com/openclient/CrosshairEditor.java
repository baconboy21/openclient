package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.GuiScreen;

import java.io.IOException;

/** Draw your own crosshair on a 15 x 15 grid. Click or drag to paint, right click to erase. */
public class CrosshairEditor extends GuiScreen {
    private final boolean[][] grid;
    private int cell, gx, gy;
    private int paint = -1;       // 1 painting, 0 erasing while dragging
    private int copyStyle = 6;

    public CrosshairEditor() {
        grid = Crosshair.parse(Registry.crosshair.getS("grid"));
    }

    @Override
    public void initGui() {
        cell = Math.max(6, Math.min(16, (height - 90) / Crosshair.N));
        gx = width / 2 - cell * Crosshair.N / 2 - 70;
        gy = height / 2 - cell * Crosshair.N / 2;
    }

    private void save() {
        Registry.crosshair.setOpt(Registry.crosshair.opt("grid"), Crosshair.toString(grid));
        Registry.crosshair.setOpt(Registry.crosshair.opt("style"), Crosshair.CUSTOM);
    }

    /** On a small screen (big GUI size) everything moves closer together, so the preview never covers Done. */
    private boolean tight() { return cell * Crosshair.N < 194; }
    private int gap() { return tight() ? 20 : 24; }
    private int pick() { return tight() ? 11 : 14; }
    private int doneY() { return gy + gap() * 3 + (tight() ? 32 : 40); }

    private int bx() { return gx + cell * Crosshair.N + 16; }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        Gui.drawRect(0, 0, width, height, 0xB0000000);
        UIFont f = UIFont.get(8), t = UIFont.get(11);
        t.draw("Draw your crosshair", gx, gy - 22, 0xFFFFFFFF, false);
        Ui.round(gx - 6, gy - 6, cell * Crosshair.N + 12, cell * Crosshair.N + 12, 6, 0xFF14141A);
        for (int y = 0; y < Crosshair.N; y++) {
            for (int x = 0; x < Crosshair.N; x++) {
                int px = gx + x * cell, py = gy + y * cell;
                boolean mid = x == Crosshair.C && y == Crosshair.C;
                Gui.drawRect(px, py, px + cell - 1, py + cell - 1, grid[y][x] ? 0xFFFFFFFF : (mid ? 0xFF2E2E3A : 0xFF20202A));
            }
        }
        // buttons
        int x = bx(), y = gy;
        btn(f, "Clear", x, y, 90, mx, my); y += gap();
        btn(f, "Invert", x, y, 90, mx, my); y += gap();
        btn(f, "Copy a preset:", x, y, 90, mx, my); y += gap();
        f.draw(Crosshair.NAMES[copyStyle], x, y + 2, 0xFFB9B9C6, false);
        btn(f, "<", x + 90 - 36, y + pick(), 16, mx, my);
        btn(f, ">", x + 90 - 16, y + pick(), 16, mx, my);
        btn(f, "Done", x, doneY(), 90, mx, my);
        // live preview
        int free = gy + cell * Crosshair.N + 6 - (doneY() + 22), pvh = Math.max(34, Math.min(56, free));
        int pcx = x + 45, pcy = gy + cell * Crosshair.N + 6 - pvh / 2;
        Ui.round(pcx - 34, pcy - pvh / 2f, 68, pvh, 6, 0xFF2B3A2B);
        int ps = 2;
        for (int yy = 0; yy < Crosshair.N; yy++)
            for (int xx = 0; xx < Crosshair.N; xx++)
                if (grid[yy][xx]) Gui.drawRect(pcx - 15 + xx * ps, pcy - 15 + yy * ps, pcx - 15 + xx * ps + ps, pcy - 15 + yy * ps + ps, Registry.crosshair.color("color"));
    }

    private void btn(UIFont f, String s, int x, int y, int w, int mx, int my) {
        boolean hot = Ui.in(mx, my, x, y, w, 18);
        Ui.round(x, y, w, 18, 6, hot ? 0xFF3A3A46 : 0xFF26262E);
        f.drawCentered(s, x + w / 2f, y + (18 - f.height()) / 2f, 0xFFFFFFFF, false);
    }

    private boolean hit(int mx, int my, int x, int y, int w) { return Ui.in(mx, my, x, y, w, 18); }

    private void paintAt(int mx, int my, boolean on) {
        int x = (mx - gx) / cell, y = (my - gy) / cell;
        if (mx < gx || my < gy || x < 0 || y < 0 || x >= Crosshair.N || y >= Crosshair.N) return;
        grid[y][x] = on;
        save();
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn != 0 && btn != 1) return;
        int x = bx(), y = gy;
        if (btn == 0) {
            if (hit(mx, my, x, y, 90)) { for (boolean[] r : grid) java.util.Arrays.fill(r, false); save(); return; }
            y += gap();
            if (hit(mx, my, x, y, 90)) { for (boolean[] r : grid) for (int i = 0; i < r.length; i++) r[i] = !r[i]; save(); return; }
            y += gap();
            if (hit(mx, my, x, y, 90)) {
                boolean[][] p = Crosshair.preset(copyStyle);
                for (int i = 0; i < Crosshair.N; i++) grid[i] = p[i].clone();
                save();
                return;
            }
            y += gap();
            if (hit(mx, my, x + 90 - 36, y + pick(), 16)) { copyStyle = copyStyle <= 1 ? Crosshair.CUSTOM - 1 : copyStyle - 1; return; }
            if (hit(mx, my, x + 90 - 16, y + pick(), 16)) { copyStyle = copyStyle >= Crosshair.CUSTOM - 1 ? 1 : copyStyle + 1; return; }
            if (hit(mx, my, x, doneY(), 90)) { mc.displayGuiScreen(new ModMenu(Registry.crosshair)); return; }
        }
        paint = btn == 0 ? 1 : 0;
        paintAt(mx, my, paint == 1);
    }

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long time) {
        if (paint >= 0) paintAt(mx, my, paint == 1);
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) { paint = -1; }

    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (code == com.openclient.compat.Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(new ModMenu(Registry.crosshair)); return; }
        super.keyTyped(c, code);
    }

    @Override
    public void onGuiClosed() { Settings.save(); }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
