package com.openclient;

import com.openclient.compat.*;


import java.io.IOException;

/** Asks before Auto-Tune starts: what it does, and whether it may also try your render distance or fight looks. */
public class AutoTuneScreen extends GuiScreen {
    private final net.minecraft.client.gui.screens.Screen parent;
    private boolean rd = false, fights = false;
    private String error = "";

    public AutoTuneScreen(net.minecraft.client.gui.screens.Screen parent) { this.parent = parent; }

    private static class Flat extends GuiButton {
        boolean on, toggle;
        Flat(int id, int x, int y, int w, int h, String t) { super(id, x, y, w, h, t); }
        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            hovered = enabled && Ui.in(mx, my, xPosition, yPosition, width, height);
            int bg = (toggle && on) ? 0xE02A5C9E : hovered ? 0xE02A2A32 : 0xD0181A1E;
            Ui.rect(xPosition, yPosition, width, height, bg);
            Ui.outline(xPosition, yPosition, width, height, on ? 0x66FFFFFF : 0x33FFFFFF);
            String t = toggle ? (on ? "[x] " : "[ ] ") + displayString : displayString;
            drawCenteredString(mc.fontRendererObj, t, xPosition + width / 2, yPosition + (height - 8) / 2, hovered ? 0xFFFFFF55 : 0xFFF2F2F6);
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int w = Math.min(320, width - 30), x = width / 2 - w / 2, y = height / 2 - 6;
        Flat a = new Flat(10, x, y, w, 20, "Also try a lower render distance");
        a.toggle = true; a.on = rd;
        Flat b = new Flat(11, x, y + 24, w, 20, "Also try fight looks (particles, shadows, items...)");
        b.toggle = true; b.on = fights;
        buttonList.add(a);
        buttonList.add(b);
        int bw = (w - 4) / 2;
        buttonList.add(new Flat(1, x, y + 56, bw, 20, "Start Auto-Tune"));
        buttonList.add(new Flat(2, x + bw + 4, y + 56, bw, 20, "Cancel"));
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        if (b.id == 10) { rd = !rd; initGui(); }
        else if (b.id == 11) { fights = !fights; initGui(); }
        else if (b.id == 1) {
            String err = AutoTune.begin(rd, fights);
            if (err != null) error = err;
        } else if (b.id == 2) mc.displayGuiScreen(parent);
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
    }

    private static final String[] LINES = {
            "Tries your video settings one by one and measures each with Smooth Score.",
            "It keeps only the ones that make the game smoother on this PC.",
            "Your settings are saved first: Undo Auto-Tune puts them all back.",
            "Takes a few minutes. Stand still somewhere normal and don't open menus."};

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        int w = Math.min(340, width - 20);
        java.util.List<String> text = new java.util.ArrayList<String>();
        for (String l : LINES) text.addAll(fontRendererObj.listFormattedStringToWidth(l, w));
        String warn = "It never changes these unless you tick them:";
        // everything sits above the first box; on a small screen the text moves up
        int top = Math.max(4, height / 2 - 6 - 14 - (text.size() + 1) * 10 - 16);
        drawCenteredString(fontRendererObj, "Auto-Tune", width / 2, top, 0xFFFFFFFF);
        int y = top + 14;
        for (String l : text) { drawCenteredString(fontRendererObj, l, width / 2, y, 0xFFB8C4D4); y += 10; }
        drawCenteredString(fontRendererObj, warn, width / 2, y + 2, 0xFFE0C060);
        super.drawScreen(mx, my, pt);
        if (error.length() > 0) drawCenteredString(fontRendererObj, error, width / 2, height / 2 + 76, 0xFFFF7060);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
