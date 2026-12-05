package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.Minecraft;

/**
 * Parts of OpenClient that are not in the 1.21.11 version yet. Their switches and options are already in the
 * menu (so a profile from the 1.8.9 version keeps every setting), they just do nothing until they are added.
 */
public final class Soon {
    private Soon() {}

    public static final String NOTE = "Coming soon to the 1.21.11 version. Your settings for it are kept.";

    /** HUD pieces that are not done yet: a small box with their name, only in the HUD editor. */
    public static void draw(HudElement el, boolean preview) {
        if (!preview || !(Minecraft.getMinecraft().currentScreen instanceof HudEditor)) { el.w = 0; el.h = 0; return; }
        String t = el.name + " (soon)";
        int tw = Minecraft.getMinecraft().fontRendererObj.getStringWidth(t);
        el.w = tw + 10;
        el.h = 14;
        Gui.drawRect(0, 0, el.w, el.h, 0x70000000);
        Minecraft.getMinecraft().fontRendererObj.drawString(t, 5, 3, 0xFFBBBBBB, false);
    }

    /** A screen that is not done yet. */
    public static class Screen extends com.openclient.compat.GuiScreen {
        private final net.minecraft.client.gui.screens.Screen back;
        private final String title;

        public Screen(String title, net.minecraft.client.gui.screens.Screen back) { this.title = title; this.back = back; }

        @Override public boolean doesGuiPauseGame() { return false; }

        @Override
        public void drawScreen(int mx, int my, float pt) {
            drawDefaultBackground();
            Ui.round(width / 2f - 130, height / 2f - 40, 260, 80, 8, Theme.BG);
            UIFont.get(14).drawCentered(title, width / 2f, height / 2f - 26, Theme.TITLE, false);
            UIFont.get(9).drawCentered("Coming soon to the 1.21.11 version.", width / 2f, height / 2f - 4, Theme.MUTED, false);
            UIFont.get(9).drawCentered("Click anywhere or press Esc to go back.", width / 2f, height / 2f + 12, Theme.MUTED, false);
        }

        @Override protected void mouseClicked(int mx, int my, int b) { mc.displayGuiScreen(back); }

        @Override protected void keyTyped(char c, int k) { if (k == com.openclient.compat.Keyboard.KEY_ESCAPE) mc.displayGuiScreen(back); }
    }

    /** Opens the "coming soon" screen for a feature, from whatever screen is open now. */
    public static void open(String title) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen(new Screen(title, mc.currentScreen));
    }
}
