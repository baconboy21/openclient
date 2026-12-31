package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.IOException;

/** Shows the Smooth Score result as the same picture that is saved to share. */
public class SmoothScoreScreen extends GuiScreen {
    private final SmoothScore.Result r;
    private DynamicTexture tex;
    private ResourceLocation loc;
    private int iw = 1280, ih = 720;

    public SmoothScoreScreen(SmoothScore.Result r) { this.r = r; }

    private static class Flat extends GuiButton {
        Flat(int id, int x, int y, int w, int h, String t) { super(id, x, y, w, h, t); }
        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            hovered = enabled && Ui.in(mx, my, xPosition, yPosition, width, height);
            Ui.rect(xPosition, yPosition, width, height, hovered ? 0xE02A5C9E : 0xD0181A1E);
            Ui.outline(xPosition, yPosition, width, height, 0x33FFFFFF);
            drawCenteredString(mc.fontRendererObj, displayString, xPosition + width / 2, yPosition + (height - 8) / 2, hovered ? 0xFFFFFF55 : 0xFFF2F2F6);
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        if (tex == null && r != null) {
            try {
                BufferedImage img = SmoothScore.picture(r, new java.text.SimpleDateFormat("MMM d, yyyy").format(new java.util.Date()));
                iw = img.getWidth(); ih = img.getHeight();
                tex = new DynamicTexture(img);
                loc = mc.getTextureManager().getDynamicTextureLocation("openclient_smooth_score", tex);
            } catch (Throwable t) {
                tex = null;
            }
        }
        int bw = 110, by = height - 26;
        buttonList.add(new Flat(1, width / 2 - bw - 4, by, bw, 20, "Run again"));
        buttonList.add(new Flat(2, width / 2 + 4, by, bw, 20, "Done"));
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        if (b.id == 1) SmoothScore.startFromMenu();
        else if (b.id == 2) mc.displayGuiScreen(null);
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        int maxW = width - 20, maxH = height - 54;
        int w = maxW, h = w * ih / iw;
        if (h > maxH) { h = maxH; w = h * iw / ih; }
        int x = (width - w) / 2, y = 8;
        if (loc != null) {
            mc.getTextureManager().bindTexture(loc);
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.enableBlend();
            Gui.drawScaledCustomSizeModalRect(x, y, 0, 0, iw, ih, w, h, iw, ih);
        } else if (r != null) {
            drawCenteredString(fontRendererObj, r.shortText(), width / 2, height / 2 - 10, 0xFFFFFFFF);
        }
        if (SmoothScore.lastPicture != null)
            drawCenteredString(fontRendererObj, "Saved with your screenshots: " + SmoothScore.lastPicture.getName(), width / 2, height - 39, 0xFF9FB3CC);
        super.drawScreen(mx, my, pt);
    }

    @Override
    public void onGuiClosed() {
        if (loc != null) mc.getTextureManager().deleteTexture(loc);
        loc = null;
        tex = null;
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
