package com.openclient;

import com.openclient.compat.*;

/** The Game Sky status line for the options page (the sky itself is GameSky). */
public final class SkyHook {
    private SkyHook() {}
    public static String status() { return GameSky.active() ? "on" : (Registry.gameSky != null && Registry.gameSky.isOn() ? "on (only in the Overworld)" : "off"); }
}
