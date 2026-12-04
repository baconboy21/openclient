package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Hurt Cam: makes the screen shake you get when you take damage smaller, or turns it off. */
public class HurtCam {
    @SubscribeEvent
    public void onRender(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Module m = Registry.hurtCam;
        if (m == null || !m.isOn()) return;
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (p == null || p.hurtTime <= 0) return;
        float s = m.getF("strength");
        // the game tilts the screen by (hurtTime / maxHurtTime) to the 4th power: a bigger maxHurtTime means a smaller shake
        p.maxHurtTime = s <= 0.02f ? 100000 : Math.max(10, Math.round(10f / (float) Math.pow(s, 0.25)));
    }
}
