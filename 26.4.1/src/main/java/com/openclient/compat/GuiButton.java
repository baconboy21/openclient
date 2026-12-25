package com.openclient.compat;

/** Stand-in for 1.8.9's GuiButton (just its box and text; OpenClient's screens draw their own buttons). */
public class GuiButton extends Gui {
    public int id, xPosition, yPosition, width = 200, height = 20;
    public String displayString;
    public boolean enabled = true, visible = true;
    protected boolean hovered;

    public GuiButton(int id, int x, int y, String text) { this(id, x, y, 200, 20, text); }

    public GuiButton(int id, int x, int y, int w, int h, String text) {
        this.id = id; xPosition = x; yPosition = y; width = w; height = h; displayString = text;
    }

    public boolean isMouseOver() { return hovered; }

    public boolean mousePressed(Minecraft mc, int mx, int my) {
        return enabled && visible && mx >= xPosition && my >= yPosition && mx < xPosition + width && my < yPosition + height;
    }

    public void drawButton(Minecraft mc, int mx, int my) {
        if (!visible) return;
        hovered = mx >= xPosition && my >= yPosition && mx < xPosition + width && my < yPosition + height;
        drawRect(xPosition, yPosition, xPosition + width, yPosition + height, hovered ? 0xC0505070 : 0xA0303040);
        int tw = mc.fontRendererObj.getStringWidth(displayString);
        mc.fontRendererObj.drawStringWithShadow(displayString, xPosition + (width - tw) / 2f, yPosition + (height - 8) / 2f, enabled ? 0xFFFFFFFF : 0xFFA0A0A0);
    }
}
