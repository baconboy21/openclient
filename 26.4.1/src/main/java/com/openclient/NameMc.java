package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.Minecraft;
import com.openclient.compat.ResourceLocation;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.lang.reflect.Field;
import java.util.UUID;

/** What Name Menu needs from Minecraft itself. */
final class NameMc {
    private NameMc() {}

    private static net.minecraft.client.Minecraft mc() { return Minecraft.real(); }
    private static Screen now() { return mc().gui.screen(); }

    static Object screen() { Screen s = now(); return s instanceof ChatScreen ? s : null; }
    static int width() { return now().width; }
    static int height() { return now().height; }

    private static PlayerInfo info(String name) {
        for (PlayerInfo i : G.tabPlayers()) if (i.getProfile() != null && name.equals(i.getProfile().name())) return i;
        return null;
    }

    /** The id of somebody in the tab list, or null. */
    static UUID id(String name) { return G.infoId(info(name)); }

    static NameMenu.Spot spot(int mx, int my) throws Exception {
        Object chat = mc().gui.hud.getChat();
        if (!(chat instanceof OcChat)) return null;
        Object[] f = ChatCopy.find(mx, my, ((OcChat) chat).oc$all());
        if (f == null) return null;
        final NameMenu.Spot s = new NameMenu.Spot();
        final double x = (Double) f[2];
        final StringBuilder b = new StringBuilder();
        final float[] w = {0f};
        s.col = -1;
        ((net.minecraft.client.multiplayer.chat.GuiMessage.Line) f[0]).content().accept((i, style, cp) -> {
            w[0] += mc().font.width(FormattedCharSequence.codepoint(cp, style));
            if (s.col < 0 && w[0] > x) s.col = b.length();
            b.appendCodePoint(cp);
            return true;
        });
        s.line = b.toString();
        s.colored = G.legacy((Component) f[1]);
        s.whole = s.colored.replaceAll("\u00a7.", "");
        return s;
    }

    static void type(String text) {
        Screen s = now();
        if (!(s instanceof ChatScreen)) return;
        for (Field f : ChatScreen.class.getDeclaredFields()) if (f.getType() == EditBox.class) try { f.setAccessible(true); EditBox e = (EditBox) f.get(s); e.setValue(text); s.setFocused(e); return; } catch (Throwable ignored) {}
    }

    static void copy(String s) { mc().keyboardHandler.setClipboard(s); }

    static void keyScreen() { Minecraft.getMinecraft().displayGuiScreen(new HypixelKeyScreen(now())); }

    /** Draws from here on at this spot and size, until pop(). */
    static void push(float x, float y, float s) { GlStateManager.pushMatrix(); GlStateManager.translate(x, y, 0f); GlStateManager.scale(s, s, 1f); }
    static void pop() { GlStateManager.popMatrix(); }

    /** Steve, for the preview. */
    static void steve(int x, int y, int size) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation("textures/entity/player/wide/steve.png"));
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x, y, 8f, 8f, 8, 8, size, size, 64f, 64f);
        Gui.drawScaledCustomSizeModalRect(x, y, 40f, 8f, 8, 8, size, size, 64f, 64f);
    }

    /** Their skin's face. False when we don't have it. */
    static boolean face(String name, int x, int y, int size) {
        PlayerInfo i = info(name);
        if (i == null) return false;
        Minecraft.getMinecraft().getTextureManager().bindTexture(new ResourceLocation(i.getSkin().body().texturePath()));
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x, y, 8f, 8f, 8, 8, size, size, 64f, 64f);
        Gui.drawScaledCustomSizeModalRect(x, y, 40f, 8f, 8, 8, size, size, 64f, 64f);
        return true;
    }
}
