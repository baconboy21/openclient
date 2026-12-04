package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Mouse;

/**
 * Like Lunar: in any inventory, point at an item and press a mouse button (like a side button) that is set to a hotbar slot
 * in Minecraft's Controls. The item swaps with that hotbar slot. Keyboard hotbar keys already work in the normal game.
 */
public class InvBinds {
    @SubscribeEvent
    public void onMouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        try {
            if (!(e.gui instanceof GuiContainer)) return;
            if (!Mouse.getEventButtonState()) return;
            int button = Mouse.getEventButton();
            if (button < 2) return;                      // left and right click stay normal
            Minecraft mc = Minecraft.getMinecraft();
            net.minecraft.client.settings.KeyBinding[] hb = mc.gameSettings.keyBindsHotbar;
            int hot = -1;
            for (int i = 0; i < hb.length; i++) if (hb[i].getKeyCode() == button - 100) { hot = i; break; }
            if (hot < 0) return;
            Slot s = ReflectionHelper.getPrivateValue(GuiContainer.class, (GuiContainer) e.gui, "theSlot", "field_147006_u");
            if (s == null || mc.thePlayer == null) return;
            mc.playerController.windowClick(((GuiContainer) e.gui).inventorySlots.windowId, s.slotNumber, hot, 2, mc.thePlayer);
            e.setCanceled(true);
        } catch (Throwable t) { /* leave the normal behavior */ }
    }
}
