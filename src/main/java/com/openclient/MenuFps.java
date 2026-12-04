package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Minecraft's 30 FPS limit on the title screen only applies while a screen is open and no world is loaded.
 * Right after a frame is drawn we put the screen "away" for a moment (and set the limit we want), and we put it back
 * before the game uses it again. This works even when the early hook (coremod) is not active.
 */
public class MenuFps {
    private GuiScreen away = null;
    private int savedLimit = -1;
    private int w = 0, h = 0;

    private void back(Minecraft mc) {
        if (away != null) {
            if (mc.currentScreen == null) {
                mc.currentScreen = away;
                try {
                    ScaledResolution sr = new ScaledResolution(mc);
                    if (sr.getScaledWidth() != w || sr.getScaledHeight() != h) away.setWorldAndResolution(mc, sr.getScaledWidth(), sr.getScaledHeight());
                } catch (Throwable ignored) {}
            }
            away = null;
        }
        if (savedLimit >= 0) {
            mc.gameSettings.limitFramerate = savedLimit;
            savedLimit = -1;
        }
    }

    @SubscribeEvent
    public void onRender(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (e.phase == TickEvent.Phase.START) { back(mc); return; }
            Module m = Registry.menuFps;
            if (m == null || !m.isOn() || mc.theWorld != null || mc.currentScreen == null) return;
            ScaledResolution sr = new ScaledResolution(mc);
            w = sr.getScaledWidth();
            h = sr.getScaledHeight();
            away = mc.currentScreen;
            savedLimit = mc.gameSettings.limitFramerate;
            mc.currentScreen = null;
            mc.gameSettings.limitFramerate = m.getB("unlimited") ? 260 : Math.min(260, Math.max(10, Math.round(m.getF("limit"))));
        } catch (Throwable t) {
            try { back(mc); } catch (Throwable ignored) {}
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.START) {
            try { back(Minecraft.getMinecraft()); } catch (Throwable ignored) {}
        }
    }
}
