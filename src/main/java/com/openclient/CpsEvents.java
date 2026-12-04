package com.openclient;

import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Counts every mouse click the game gets. Checking "is the button down" once per frame missed fast clicks (macros, drag clicking). */
public class CpsEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onMouse(MouseEvent e) {
        if (e.buttonstate && (e.button == 0 || e.button == 1)) Elements.click(e.button);
    }
}
