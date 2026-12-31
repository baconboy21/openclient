package com.openclient;

import net.minecraft.client.gui.screens.Screen;

import java.io.IOException;
import java.util.List;

/** Auto Profile: which profile goes with which game. */
final class AutoProfileScreen extends SmallScreen {
    private static final int TOP = 46;
    private int row = 24;
    private List<String> list;

    AutoProfileScreen(Screen parent) { super(parent, 330, 0); }

    @Override
    public void initGui() {
        row = Math.max(20, Math.min(24, (height - 96) / AutoProfile.IDS.length));
        ph = TOP + AutoProfile.IDS.length * row + 38;
        super.initGui();
        list = PresetStore.list();
        list.remove(AutoProfile.BASE);
    }

    private int by(int i) { return py + TOP + i * row; }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        panel("Auto Profile", list.isEmpty() ? "You have no profiles yet. Save one on the Profiles page first." : "Click to go to the next profile, right-click to go back.");
        UIFont f = UIFont.get(8);
        for (int i = 0; i < AutoProfile.IDS.length; i++) {
            f.draw(AutoProfile.NAMES[i], px + 14, by(i) + (19 - f.height()) / 2f, Theme.TEXT, false);
            String p = AutoProfile.picked(i);
            boolean has = p.length() > 0 && list.contains(p);
            button(px + pw - 164, by(i), 150, 19, has ? p : AutoProfile.BASE, has, mx, my);
        }
        button(px + 14, py + ph - 32, pw - 28, 21, "Done", true, mx, my);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn > 1) return;
        for (int i = 0; i < AutoProfile.IDS.length; i++) {
            if (!Ui.in(mx, my, px + pw - 164, by(i), 150, 19)) continue;
            int n = list.size() + 1, at = list.indexOf(AutoProfile.picked(i)) + 1;            // 0 = your normal setup
            at = (at + (btn == 0 ? 1 : n - 1)) % n;
            AutoProfile.pick(i, at == 0 ? "" : list.get(at - 1));
            if (at > 0) Registry.autoProfile.setOn(true);
            return;
        }
        if (btn == 0 && Ui.in(mx, my, px + 14, py + ph - 32, pw - 28, 21)) leave();
    }
}
