package com.openclient.compat;

/** Stand-in for 1.8.9's Gui drawing helpers. */
public class Gui {
    protected float zLevel = 0f;

    public static void drawRect(int left, int top, int right, int bottom, int color) {
        Gfx.fill(left, top, right, bottom, color);
    }

    /** Draws part of the picture picked with bindTexture, stretched to width x height. */
    public static void drawScaledCustomSizeModalRect(int x, int y, float u, float v, int uWidth, int vHeight, int width, int height, float tileWidth, float tileHeight) {
        Gfx.blit(Gfx.bound, x, y, u, v, width, height, uWidth, vHeight, (int) tileWidth, (int) tileHeight, Gfx.tintColor());
    }

    public static void drawModalRectWithCustomSizedTexture(int x, int y, float u, float v, int width, int height, float textureWidth, float textureHeight) {
        Gfx.blit(Gfx.bound, x, y, u, v, width, height, width, height, (int) textureWidth, (int) textureHeight, Gfx.tintColor());
    }

    public void drawTexturedModalRect(int x, int y, int u, int v, int width, int height) {
        Gfx.blit(Gfx.bound, x, y, u, v, width, height, width, height, 256, 256, Gfx.tintColor());
    }

    public void drawTexturedModalRect(float x, float y, int u, int v, int width, int height) {
        Gfx.blitF(Gfx.bound, x, y, width, height, u, v, width, height, 256, 256, Gfx.tintColor());
    }

    /** Top-to-bottom color fade. */
    public static void drawGradientRectStatic(int left, int top, int right, int bottom, int startColor, int endColor) {
        if (Gfx.g != null) Gfx.g.fillGradient(left, top, right, bottom, startColor, endColor);
    }

    protected void drawGradientRect(int left, int top, int right, int bottom, int startColor, int endColor) {
        drawGradientRectStatic(left, top, right, bottom, startColor, endColor);
    }

    protected void drawHorizontalLine(int startX, int endX, int y, int color) {
        if (endX < startX) { int t = startX; startX = endX; endX = t; }
        drawRect(startX, y, endX + 1, y + 1, color);
    }

    protected void drawVerticalLine(int x, int startY, int endY, int color) {
        if (endY < startY) { int t = startY; startY = endY; endY = t; }
        drawRect(x, startY + 1, x + 1, endY, color);
    }

    public void drawCenteredString(FontRenderer fr, String text, int x, int y, int color) {
        fr.drawStringWithShadow(text, (float) (x - fr.getStringWidth(text) / 2), (float) y, color);
    }

    public void drawString(FontRenderer fr, String text, int x, int y, int color) {
        fr.drawStringWithShadow(text, (float) x, (float) y, color);
    }
}
