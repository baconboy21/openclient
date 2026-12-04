package com.openclient;

import net.minecraft.client.Minecraft;

/** Called by the patched first-person item drawing. Returns the swing progress to use instead of 0.0. */
public class OldAnimHook {
    public static float swing(float pt) {
        try {
            Module m = Registry.oldAnim;
            if (m == null || !m.isOn() || !m.getB("swinguse")) return 0f;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer == null) return 0f;
            return mc.thePlayer.getSwingProgress(pt);
        } catch (Throwable t) { return 0f; }
    }
}
