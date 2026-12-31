package com.openclient;

import net.minecraft.client.gui.screens.Screen;
import com.openclient.compat.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Pack Switcher: tick the packs the key goes through. */
final class PackSwitchScreen extends SmallScreen {
    private static final int ROW = 22, TOP = 46;
    private int rows = 8;
    private List<String[]> list = new ArrayList<String[]>();
    private List<String> ticked = new ArrayList<String>();
    private int scroll = 0;

    PackSwitchScreen(Screen parent) { super(parent, 330, 0); }

    @Override
    public void initGui() {
        rows = Math.max(3, Math.min(8, (height - 96) / ROW));
        ph = TOP + rows * ROW + 38;
        super.initGui();
        list = new ArrayList<String[]>();
        list.add(new String[]{PackSwitch.NONE, "Default (no pack)"});
        try { list.addAll(Qol.packs()); } catch (Throwable ignored) {}
        ticked = PackSwitch.ticked();
    }

    private int by(int i) { return py + TOP + i * ROW; }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        int key = Registry.packSwitch.getI("key");
        panel("Pack Switcher", key == 0 ? "Tick your packs here, then set a key in the settings." : "Tick your packs. Your key: " + Keys.name(key));
        UIFont f = UIFont.get(8);
        for (int i = 0; i < rows && i + scroll < list.size(); i++) {
            String[] p = list.get(i + scroll);
            boolean on = ticked.contains(p[0]), hv = Ui.in(mx, my, px + 14, by(i), pw - 28, ROW - 3);
            Ui.round(px + 14, by(i), pw - 28, ROW - 3, 5, hv ? Theme.CARD_HOT : Theme.CARD);
            Ui.round(px + 20, by(i) + 5, 9, 9, 3, on ? Ui.ACCENT : Theme.FIELD_HOT);
            if (on) UIFont.get(7).drawCentered(String.valueOf(ticked.indexOf(p[0]) + 1), px + 24.5f, by(i) + 9.5f - UIFont.get(7).height() / 2f, 0xFFFFFFFF, false);
            String n = PackSwitch.nice(p[1]);
            while (f.width(n) > pw - 64 && n.length() > 4) n = n.substring(0, n.length() - 4).trim() + "...";
            f.draw(n, px + 36, by(i) + (ROW - 3 - f.height()) / 2f, Theme.TEXT, false);
        }
        if (list.size() > rows) {
            float h = rows * ROW - 3, th = Math.max(14f, h * rows / list.size());
            Ui.round(px + pw - 9, by(0) + (h - th) * scroll / (list.size() - rows), 3, th, 1.5f, Ui.ACCENT);
        }
        button(px + 14, py + ph - 32, pw - 28, 21, "Done", true, mx, my);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int w = Mouse.getEventDWheel();
        if (w != 0) scroll = Math.max(0, Math.min(Math.max(0, list.size() - rows), scroll + (w < 0 ? 1 : -1)));
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn != 0) return;
        for (int i = 0; i < rows && i + scroll < list.size(); i++)
            if (Ui.in(mx, my, px + 14, by(i), pw - 28, ROW - 3)) { PackSwitch.tick(list.get(i + scroll)[0]); ticked = PackSwitch.ticked(); return; }
        if (Ui.in(mx, my, px + 14, py + ph - 32, pw - 28, 21)) leave();
    }
}
