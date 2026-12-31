package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import java.io.IOException;
import java.util.List;

/** The FPS screen: every setting that can raise FPS, three pages (Performance, Details, Animations), plus Boost everything. */
public class FpsScreen extends GuiScreen {
    private final GuiScreen parent;
    private int page = 0;
    private List<FpsBoost.Opt> opts;
    private String status = "";

    public FpsScreen(GuiScreen parent) { this.parent = parent; }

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
            drawCenteredString(mc.fontRendererObj, displayString, xPosition + width / 2, yPosition + (height - 8) / 2, col);
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        opts = FpsBoost.page(page);
        int cw = Math.min(170, (width - 30) / 2);
        int left = width / 2 - cw - 4, right = width / 2 + 4;
        int rows = (opts.size() + 1) / 2;
        int rh = Math.max(13, Math.min(22, (height - 104) / Math.max(1, rows)));      // ends above the Auto-Tune row
        for (int i = 0; i < opts.size(); i++) {
            FpsBoost.Opt o = opts.get(i);
            Flat b = new Flat(100 + i, (i % 2 == 0) ? left : right, 50 + (i / 2) * rh, cw, rh - 1, text(o));
            b.enabled = FpsBoost.available(o);
            buttonList.add(b);
        }
        int tw = 90, tx = width / 2 - (tw * 3 + 8) / 2;
        for (int p = 0; p < 3; p++) {
            Flat t = new Flat(10 + p, tx + p * (tw + 4), 28, tw, 18, FpsBoost.PAGES[p]);
            t.active = p == page;
            buttonList.add(t);
        }
        int by = height - 26, bw = Math.min(130, (width - 40) / 3);
        buttonList.add(new Flat(1, width / 2 - bw * 3 / 2 - 4, by, bw, 20, "Boost everything"));
        Flat u = new Flat(2, width / 2 - bw / 2, by, bw, 20, "Undo boost");
        u.enabled = FpsBoost.canUndo();
        buttonList.add(u);
        buttonList.add(new Flat(3, width / 2 + bw / 2 + 4, by, bw, 20, "Done"));
        // Auto-Tune: tries settings and keeps the smoothest ones (it asks first)
        int aw = Math.min(150, (width - 40) / 2);
        buttonList.add(new Flat(5, width / 2 - aw - 2, by - 24, aw, 20, "Auto-Tune"));
        Flat au = new Flat(6, width / 2 + 2, by - 24, aw, 20, "Undo Auto-Tune");
        au.enabled = AutoTune.canUndo();
        buttonList.add(au);
        if (!FpsBoost.optiFine()) buttonList.add(new Flat(4, width - 112, 6, 104, 18, "Get OptiFine"));
    }

    private static String text(FpsBoost.Opt o) {
        if (!FpsBoost.available(o)) return o.label + ": OptiFine only";
        int v = FpsBoost.value(o);
        if (o.vanilla == 5) return o.label + ": " + v;                                  // also the ones not in our list, like 7
        if (o.vanilla == 1 && v < 260) return o.label + ": " + v;
        return o.label + ": " + o.names[FpsBoost.index(o)];
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        if (b.id >= 100) {
            FpsBoost.Opt o = opts.get(b.id - 100);
            int next = (FpsBoost.index(o) + 1) % o.names.length;
            FpsBoost.set(o, next);
            b.displayString = text(o);
        } else if (b.id >= 10 && b.id <= 12) {
            page = b.id - 10;
            initGui();
        } else if (b.id == 1) {
            int n = FpsBoost.boostAll();
            status = n + " settings changed for more FPS" + (FpsBoost.optiFine() ? "." : " (OptiFine ones skipped: OptiFine is not in this game).");
            initGui();
        } else if (b.id == 2) {
            FpsBoost.undo();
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
            FpsBoost.openOptiFinePage();
            status = "Download OptiFine HD U M5 for 1.8.9, put it in your mods folder, then restart the game.";
        }
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == 1) mc.displayGuiScreen(parent);
    }

    @Override
    public void onGuiClosed() { FpsBoost.finish(); }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        if (status.length() > 0) drawCenteredString(fontRendererObj, status, width / 2, 10, 0xFF55FF55);
        else drawCenteredString(fontRendererObj, "FPS Boost", width / 2, 10, 0xFFFFFFFF);
        if (!FpsBoost.optiFine()) drawCenteredString(fontRendererObj, "OptiFine not found: only the normal Minecraft settings work (press Get OptiFine)", width / 2, 19, 0xFFE0A030);
        super.drawScreen(mx, my, pt);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
