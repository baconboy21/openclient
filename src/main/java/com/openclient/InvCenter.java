package com.openclient;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

/**
 * Keeps the inventory in the middle. The game slides it 60 pixels right when you have a potion effect (it makes room for its own effect list).
 * Like Lunar, we keep the window centered and do not draw the game's effect list (the Potions HUD shows your effects).
 */
public class InvCenter {
    @SubscribeEvent
    public void pre(GuiScreenEvent.DrawScreenEvent.Pre e) { fix(e.gui); }

    @SubscribeEvent
    public void init(GuiScreenEvent.InitGuiEvent.Post e) { fix(e.gui); }

    private static void fix(Object gui) {
        try {
            if (!(gui instanceof InventoryEffectRenderer)) return;
            ReflectionHelper.setPrivateValue(InventoryEffectRenderer.class, (InventoryEffectRenderer) gui, Boolean.FALSE, "hasActivePotionEffects", "field_147045_u");
            int xs = ((Integer) ReflectionHelper.getPrivateValue(GuiContainer.class, (GuiContainer) gui, "xSize", "field_146999_f")).intValue();
            ReflectionHelper.setPrivateValue(GuiContainer.class, (GuiContainer) gui, Integer.valueOf((((GuiContainer) gui).width - xs) / 2), "guiLeft", "field_147003_i");
        } catch (Throwable t) { /* leave as is */ }
    }
}
