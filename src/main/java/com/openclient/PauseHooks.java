package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Adds a MODS button to the Esc (pause) screen, like Lunar. */
public class PauseHooks {
    private static final int MODS_ID = 9101;
    private static boolean replaced = false;

    private static int modsY(int height) { return height / 4 - 16; }   // just above "Back to Game"

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!(e.gui instanceof GuiIngameMenu)) return;
        // swap Forge's "Mod Options..." button for ours, in the same spot
        net.minecraft.client.gui.GuiButton old = null;
        for (Object o : e.buttonList) {
            net.minecraft.client.gui.GuiButton b = (net.minecraft.client.gui.GuiButton) o;
            if (b.displayString != null && b.displayString.toLowerCase().startsWith("mod options")) old = b;
        }
        if (old != null) {
            e.buttonList.remove(old);
            e.buttonList.add(new OpenButton(MODS_ID, old.xPosition, old.yPosition, old.width, old.height, "MODS"));
            replaced = true;
        } else {
            replaced = false;
            e.buttonList.add(new OpenButton(MODS_ID, e.gui.width / 2 - 100, modsY(e.gui.height), 200, 20, "MODS"));
        }
    }

    @SubscribeEvent
    public void onClick(GuiScreenEvent.ActionPerformedEvent.Pre e) {
        if (e.gui instanceof GuiIngameMenu && e.button.id == MODS_ID) {
            e.setCanceled(true);
            Minecraft.getMinecraft().displayGuiScreen(new ModMenu());
        }
    }

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (!(e.gui instanceof GuiIngameMenu)) return;
        // nothing extra to draw: OpenClient is free and open source, there is no key
    }
}
