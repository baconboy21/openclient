package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

/** A flat blue button in OpenClient style (used on the pause screen). */
public class OpenButton extends GuiButton {
    public OpenButton(int id, int x, int y, int w, int h, String text) {
        super(id, x, y, w, h, text);
    }

    @Override
    public void drawButton(Minecraft mc, int mx, int my) {
        if (!visible) return;
        hovered = Ui.in(mx, my, xPosition, yPosition, width, height);
        // same dark edge as Minecraft's buttons, so it lines up with the ones next to it
        Ui.rect(xPosition, yPosition, width, height, 0xFF000000);
        Ui.rect(xPosition + 1, yPosition + 1, width - 2, height - 2, hovered ? Ui.accentHot() : Ui.ACCENT);
        Ui.outline(xPosition + 1, yPosition + 1, width - 2, height - 2, 0x40FFFFFF);
        // the text starts a bit left of dead centre (where you asked for it)
        float tx = xPosition + width * 0.38f - 1f;          // one pixel left of where it was
        float ty = yPosition + (height - 8) / 2f;
        GlStateManager.enableBlend();
        mc.fontRendererObj.drawString(displayString, tx, ty, 0xFFFFFFFF, true);
    }
}
