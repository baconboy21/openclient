package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import net.minecraft.util.ResourceLocation;

import java.util.UUID;

/** What Name Menu needs from Minecraft itself. */
final class NameMc {
    private NameMc() {}

    static Object screen() { GuiScreen s = Minecraft.getMinecraft().currentScreen; return s instanceof GuiChat ? s : null; }
    static int width() { return Minecraft.getMinecraft().currentScreen.width; }
    static int height() { return Minecraft.getMinecraft().currentScreen.height; }

    private static NetworkPlayerInfo info(String name) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getNetHandler() == null) return null;
        for (NetworkPlayerInfo i : mc.getNetHandler().getPlayerInfoMap())
            if (i.getGameProfile() != null && name.equals(i.getGameProfile().getName())) return i;
        return null;
    }

    /** The id of somebody in the tab list, or null. */
    static UUID id(String name) { NetworkPlayerInfo i = info(name); return i == null ? null : i.getGameProfile().getId(); }

    static NameMenu.Spot spot(int mx, int my) {
        Minecraft mc = Minecraft.getMinecraft();
        Object[] f = ChatCopy.find(mc, mx * mc.displayWidth / width(), (height() - my) * mc.displayHeight / height() - 1);
        if (f == null) return null;
        NameMenu.Spot s = new NameMenu.Spot();
        String line = ((ChatLine) f[0]).getChatComponent().getFormattedText();
        IChatComponent whole = (IChatComponent) f[1];
        int x = (Integer) f[2], n = 0;
        s.col = -1;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            if (line.charAt(i) == '\u00a7' && i + 1 < line.length()) { i++; continue; }
            b.append(line.charAt(i));
            if (s.col < 0 && mc.fontRendererObj.getStringWidth(line.substring(0, i + 1)) > x) s.col = n;
            n++;
        }
        s.line = b.toString();
        s.whole = ChatCopy.plain(whole);
        s.colored = whole.getFormattedText();
        return s;
    }

    static void type(String text) {
        GuiScreen s = Minecraft.getMinecraft().currentScreen;
        if (!(s instanceof GuiChat)) return;
        GuiTextField t = ReflectionHelper.getPrivateValue(GuiChat.class, (GuiChat) s, "inputField", "field_146415_a");
        t.setText(text);
    }

    static void copy(String s) { GuiScreen.setClipboardString(s); }

    static void keyScreen() { Minecraft mc = Minecraft.getMinecraft(); mc.displayGuiScreen(new HypixelKeyScreen(mc.currentScreen)); }

    /** Draws from here on at this spot and size, until pop(). */
    static void push(float x, float y, float s) { GlStateManager.pushMatrix(); GlStateManager.translate(x, y, 0f); GlStateManager.scale(s, s, 1f); }
    static void pop() { GlStateManager.popMatrix(); }

    /** Steve, for the preview. */
    static void steve(int x, int y, int size) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation("textures/entity/steve.png"));
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x, y, 8f, 8f, 8, 8, size, size, 64f, 64f);
        Gui.drawScaledCustomSizeModalRect(x, y, 40f, 8f, 8, 8, size, size, 64f, 64f);
    }

    /** Their skin's face. False when we don't have it. */
    static boolean face(String name, int x, int y, int size) {
        NetworkPlayerInfo i = info(name);
        if (i == null) return false;
        Minecraft.getMinecraft().getTextureManager().bindTexture(i.getLocationSkin());
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x, y, 8f, 8f, 8, 8, size, size, 64f, 64f);
        Gui.drawScaledCustomSizeModalRect(x, y, 40f, 8f, 8, 8, size, size, 64f, 64f);
        return true;
    }
}
