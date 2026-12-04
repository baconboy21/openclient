package com.openclient;

import net.minecraft.client.Minecraft;

/** Called from the patched Minecraft.getLimitFramerate() while no world is loaded (title screen and menus). */
public class FpsHook {
    public static int menuLimit() {
        try {
            System.setProperty("openclient.fps.called", "1");
            Module m = Registry.menuFps;
            if (m == null) return Minecraft.getMinecraft().gameSettings.limitFramerate;
            if (!m.isOn()) return 30;                          // switched off: the normal Minecraft 30
            if (m.getB("unlimited")) return 1000;              // above the game's maximum = no limit at all
            return Math.max(10, Math.round(m.getF("limit")));
        } catch (Throwable t) {
            return 30;
        }
    }
}
