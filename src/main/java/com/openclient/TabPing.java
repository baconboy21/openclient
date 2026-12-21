package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.lang.reflect.Field;

/**
 * Tab list ping numbers (a setting in Stats Overlay): shows "45" (in color) instead of the little signal bars.
 * Minecraft's tab list is swapped once for our own copy that only draws the ping differently.
 */
public class TabPing {
    private boolean swapped = false, gaveUp = false;

    /** Our tab list: everything is Minecraft's, only the ping spot is drawn as a number. */
    static final class Tab extends GuiPlayerTabOverlay {
        Tab(Minecraft mc, GuiIngame g) { super(mc, g); }

        private boolean drawing = false;      // true only while Minecraft draws the tab list
        private String pad = "";

        @Override
        public void renderPlayerlist(int width, net.minecraft.scoreboard.Scoreboard sb, net.minecraft.scoreboard.ScoreObjective obj) {
            pad = "";
            if (StatsOverlay.tabPingOn()) {
                // a ping number ("120" or "120ms") is wider than Minecraft's little bars: give every row that much
                // extra room, so the numbers never run into the names and the whole list stays centered
                Minecraft mc = Minecraft.getMinecraft();
                int need = mc.fontRendererObj.getStringWidth(Registry.statsOverlay.getB("pingms") ? "999ms" : "999") - 10;
                int sp = Math.max(0, (need + 3) / 4 + 1);
                StringBuilder b = new StringBuilder("\u00a7r");
                for (int i = 0; i < sp; i++) b.append(' ');
                pad = b.toString();
            }
            drawing = true;
            try { super.renderPlayerlist(width, sb, obj); } finally { drawing = false; }
        }

        @Override
        public String getPlayerName(NetworkPlayerInfo info) {
            String n = super.getPlayerName(info);
            try {
                String star = StatsOverlay.lobbyStar(Minecraft.getMinecraft(), info, n);
                if (!star.isEmpty()) n = star + n;
            } catch (Throwable ignored) {}
            return drawing ? n + pad : n;
        }

        @Override
        protected void drawPing(int width, int x, int y, NetworkPlayerInfo info) {
            Module m = Registry.statsOverlay;
            if (!StatsOverlay.tabPingOn()) { super.drawPing(width, x, y, info); return; }
            Minecraft mc = Minecraft.getMinecraft();
            int ping = info.getResponseTime();
            String s = ping <= 0 ? "?" : String.valueOf(ping);
            if (m.getB("pingms") && ping > 0) s += "ms";
            int col = 0xFFAAAAAA;
            if (m.getB("pingcolors") && ping > 0) {
                col = Palette.ping(ping);
            }
            int tw = mc.fontRendererObj.getStringWidth(s);
            GlStateManager.enableBlend();
            mc.fontRendererObj.drawStringWithShadow(s, x + width - tw, y, col);
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    /** Swaps the tab list once the game screen exists (it is made after mods load). */
    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (swapped || gaveUp || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI == null) return;
        try {
            Field f = find(GuiIngame.class, "overlayPlayerList", "field_175196_v");
            f.setAccessible(true);
            Field mods = Field.class.getDeclaredField("modifiers");          // the field is final: allow setting it
            mods.setAccessible(true);
            mods.setInt(f, f.getModifiers() & ~java.lang.reflect.Modifier.FINAL);
            Object old = f.get(mc.ingameGUI);
            if (old instanceof Tab) { swapped = true; return; }
            Tab t = new Tab(mc, mc.ingameGUI);
            if (old instanceof GuiPlayerTabOverlay) {                           // keep a header / footer a server already sent
                copy(old, t, "header", "field_175256_i");
                copy(old, t, "footer", "field_175255_h");
            }
            f.set(mc.ingameGUI, t);
            swapped = true;
        } catch (Throwable t) {
            gaveUp = true;                                                      // leave Minecraft's tab list alone
            System.out.println("[OpenClient] tab ping: could not swap the tab list: " + t);
        }
    }

    private static Field find(Class<?> c, String dev, String srg) throws NoSuchFieldException {
        try { return c.getDeclaredField(srg); } catch (NoSuchFieldException e) { return c.getDeclaredField(dev); }
    }

    private static void copy(Object from, Object to, String dev, String srg) {
        try {
            Field f = find(GuiPlayerTabOverlay.class, dev, srg);
            f.setAccessible(true);
            f.set(to, f.get(from));
        } catch (Throwable ignored) {}
    }
}
