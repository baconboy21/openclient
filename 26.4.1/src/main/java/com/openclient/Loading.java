package com.openclient;

import com.openclient.compat.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;

/** Puts the loading screens where Minecraft shows its own: joining a server, opening a world, changing worlds. */
public final class Loading {
    private Loading() {}
    private static long started = 0, last = 0;
    private static float shown = 0f;
    private static boolean joining = false;

    static boolean on() { return Registry.loadScreen != null && Registry.loadScreen.isOn(); }

    /** The bar never jumps back: it slides to where it should be. */
    private static float to(float goal) {
        long now = System.currentTimeMillis();
        if (now - last > 4000L) { started = now; shown = 0f; joining = false; LoadScreen.nextTip(); }
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        shown = Math.max(shown, shown + (goal - shown) * (1f - (float) Math.exp(-dt * 7f)));
        return shown;
    }

    /** Called before Minecraft draws a screen. True = ours was drawn instead. */
    public static boolean draw(Screen s, GuiGraphicsExtractor g, int mx, int my) {
        boolean con = s instanceof ConnectScreen, ter = s instanceof LevelLoadingScreen, msg = s instanceof GenericMessageScreen || s instanceof ProgressScreen;
        if (!con && !ter && !msg) return false;
        Smooth.drawn();
        if (!on()) return false;
        com.openclient.compat.Gfx.begin(g);
        try {
            net.minecraft.client.Minecraft mc = Minecraft.real();
            float wait = (System.currentTimeMillis() - started) / 1000f;
            net.minecraft.client.multiplayer.ServerData sd = mc.getCurrentServer();
            boolean local = mc.hasSingleplayerServer() || mc.isLocalServer();
            float done = con ? to(0.6f * (1f - (float) Math.exp(-wait / 1.6f))) : to(joining ? 1f : 0.96f * (1f - (float) Math.exp(-wait / 1.8f)));   // nobody says how far it is, so this is a guess that slows down
            if (con) joining = true;
            boolean leaving = msg && !con && s.getTitle().getString().toLowerCase().contains("sav");
            String title = leaving ? "Leaving the world" : con || joining ? "Joining " + (sd == null || sd.ip == null ? "the server" : sd.ip) : local || msg ? "Loading your world" : "Changing worlds";
            LoadScreen.paint(Minecraft.getMinecraft(), g.guiWidth(), g.guiHeight(), done, title, "", Registry.loadScreen.getI("style"));
            if (con) for (AbstractWidget b : net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(s)) {      // Cancel: out of the way, in the corner
                b.setWidth(74); b.setHeight(20); b.setX(s.width - 84); b.setY(10);
                boolean hot = b.isMouseOver(mx, my);
                Ui.round(b.getX(), b.getY(), 74, 20, 6, hot ? 0xE0232C4A : 0xB00A0F22);
                String t = b.getMessage().getString();
                com.openclient.compat.FontRenderer f = Minecraft.getMinecraft().fontRendererObj;
                f.drawString(t, b.getX() + (74 - f.getStringWidth(t)) / 2f, b.getY() + 6, 0xFFFFFFFF, true);
            }
            return true;
        } catch (Throwable t) {
            Knives.logOnce("loading screen", t);
            return false;
        } finally {
            com.openclient.compat.Gfx.end();
        }
    }
}
