package com.openclient;

import com.openclient.compat.*;
import java.io.IOException;
import java.util.List;

/** The FPS screen: every setting that can raise FPS, three pages (Performance, Details, Animations), plus Boost everything. */
public class FpsScreen extends GuiScreen {
    private final net.minecraft.client.gui.screens.Screen parent;
    private int page = 0;
    private List<FpsMore.Opt> opts;
    private String status = "";

    public FpsScreen(net.minecraft.client.gui.screens.Screen parent) { this.parent = parent; }
    FpsScreen page(int p) { page = p; return this; }

    private static class Flat extends GuiButton {
        boolean active;
        Flat(int id, int x, int y, int w, int h, String t) { super(id, x, y, w, h, t); }
        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            hovered = enabled && Ui.in(mx, my, xPosition, yPosition, width, height);
            int bg = !enabled ? 0xB0101012 : active ? 0xE02A5C9E : hovered ? 0xE02A2A32 : 0xD0181A1E;
            Ui.rect(xPosition, yPosition, width, height, bg);
            Ui.outline(xPosition, yPosition, width, height, active ? 0x66FFFFFF : 0x33FFFFFF);
            int col = !enabled ? 0xFF6A6A72 : hovered ? 0xFFFFFF55 : 0xFFF2F2F6;
            int tw = mc.fontRendererObj.getStringWidth(displayString);
            mc.fontRendererObj.drawStringWithShadow(displayString, xPosition + (width - tw) / 2f, yPosition + (height - 8) / 2f, col);
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        opts = FpsMore.page(page);
        int cw = Math.min(170, (width - 30) / 2);
        int left = width / 2 - cw - 4, right = width / 2 + 4;
        int rows = (opts.size() + 1) / 2;
        // the rows end above the line of text and the Auto-Tune row, so nothing hides behind anything
        int rh = Math.max(13, Math.min(22, (height - 120) / Math.max(1, rows)));
        for (int i = 0; i < opts.size(); i++) buttonList.add(new Flat(100 + i, (i % 2 == 0) ? left : right, 50 + (i / 2) * rh, cw, rh - 1, text(opts.get(i))));
        int tw = 90, tx = width / 2 - (tw * 3 + 8) / 2;
        for (int p = 0; p < 3; p++) {
            Flat t = new Flat(10 + p, tx + p * (tw + 4), 28, tw, 18, FpsMore.PAGES[p]);
            t.active = p == page;
            buttonList.add(t);
        }
        int by = height - 26, bw = Math.min(130, (width - 40) / 3);
        buttonList.add(new Flat(1, width / 2 - bw * 3 / 2 - 4, by, bw, 20, "Boost everything"));
        Flat u = new Flat(2, width / 2 - bw / 2, by, bw, 20, "Undo boost");
        u.enabled = FpsMore.canUndo();
        buttonList.add(u);
        buttonList.add(new Flat(3, width / 2 + bw / 2 + 4, by, bw, 20, "Done"));
        // Auto-Tune: tries settings and keeps the smoothest ones (it asks first)
        int aw = Math.min(150, (width - 40) / 2);
        buttonList.add(new Flat(5, width / 2 - aw - 2, by - 24, aw, 20, "Auto-Tune"));
        Flat au = new Flat(6, width / 2 + 2, by - 24, aw, 20, "Undo Auto-Tune");
        au.enabled = AutoTune.canUndo();
        buttonList.add(au);
        if (!FpsBoost.sodium()) buttonList.add(new Flat(4, width - 112, 6, 104, 18, "Get Sodium"));
    }

    private static String text(FpsMore.Opt o) { return o.label + ": " + o.names[o.index()]; }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        if (b.id >= 100) {
            FpsMore.Opt o = opts.get(b.id - 100);
            o.pick((o.index() + 1) % o.names.length);
            b.displayString = text(o);
        } else if (b.id >= 10 && b.id <= 12) {
            page = b.id - 10;
            initGui();
        } else if (b.id == 1) {
            status = FpsMore.boostAll() + " settings changed for more FPS.";
            initGui();
        } else if (b.id == 2) {
            FpsMore.undo();
            status = "Back to how they were.";
            initGui();
        } else if (b.id == 3) {
            mc.displayGuiScreen(parent);
        } else if (b.id == 5) {
            mc.displayGuiScreen(new AutoTuneScreen(this));
        } else if (b.id == 6) {
            int n = AutoTune.undo();
            status = "Auto-Tune undone: " + n + " settings back to how they were.";
            initGui();
        } else if (b.id == 4) {
            FpsBoost.openSodiumPage();
            status = "Download Sodium for " + OpenClient.MC + ", put it in your mods folder, then restart the game.";
        }
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
    }

    @Override
    public void onGuiClosed() { FpsMore.finish(); }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "FPS Boost", width / 2, 10, 0xFFFFFFFF);
        for (GuiButton b : buttonList) b.drawButton(mc, mx, my);
        String line = status;
        int col = 0xFF55FF55;
        for (GuiButton b : buttonList) if (b.id >= 100 && b.isMouseOver()) { line = opts.get(b.id - 100).tip; col = 0xFFD8D8E2; }
        if (line.length() > 0) {
            int max = width - 16;
            while (line.length() > 4 && fontRendererObj.getStringWidth(line) > max) line = line.substring(0, line.length() - 4) + "...";
            drawCenteredString(fontRendererObj, line, width / 2, height - 62, col);
        }
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
