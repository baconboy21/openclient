package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Mouse;

import java.util.List;

/**
 * Copy Chat: with chat open (T), right-click a message to copy it.
 * Shift + right-click copies it with its color codes (&a, &l ...).
 * Only touches your own clipboard. Nothing is sent anywhere.
 */
public class ChatCopy {
    private static String toast = "";
    private static long toastUntil = 0L;
    private static int toastX, toastY;

    private static Module mod() { return Registry.chatCopy; }

    @SubscribeEvent
    public void onMouse(GuiScreenEvent.MouseInputEvent.Pre e) {
        if (!(e.gui instanceof GuiChat)) return;
        if (Mouse.getEventButton() >= 0 && Mouse.getEventButtonState()) {          // Name Menu goes first
            int nx = Mouse.getEventX() * e.gui.width / Minecraft.getMinecraft().displayWidth, ny = e.gui.height - Mouse.getEventY() * e.gui.height / Minecraft.getMinecraft().displayHeight - 1;
            if (NameMenu.click(nx, ny, Mouse.getEventButton())) { e.setCanceled(true); return; }
        }
        Module m = mod();
        if (m == null || !m.isOn()) return;
        if (Mouse.getEventButton() != 1 || !Mouse.getEventButtonState()) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            String text = lineAt(mc, Mouse.getX(), Mouse.getY(), GuiScreen.isShiftKeyDown());
            if (text == null) return;
            if (m.getB("notime")) text = text.replaceFirst("^(&[0-9a-f])?[\\[(]?\\d{1,2}:\\d{2}(:\\d{2})?( ?[AP]M)?[\\])]?( [|>])? (&r)?", "");
            text = text.trim();
            if (text.isEmpty()) return;
            GuiScreen.setClipboardString(text);
            ScaledResolution sr = new ScaledResolution(mc);
            toastX = Mouse.getX() * sr.getScaledWidth() / mc.displayWidth;
            toastY = sr.getScaledHeight() - Mouse.getY() * sr.getScaledHeight() / mc.displayHeight - 1;
            toast = GuiScreen.isShiftKeyDown() ? "Copied with colors!" : "Copied!";
            toastUntil = System.currentTimeMillis() + 1200L;
            e.setCanceled(true);
        } catch (Throwable ignored) {
            // chat layout changed (other mods): just do nothing
        }
    }

    @SubscribeEvent
    public void onKey(GuiScreenEvent.KeyboardInputEvent.Pre e) {
        if (e.gui instanceof GuiChat && org.lwjgl.input.Keyboard.getEventKeyState() && org.lwjgl.input.Keyboard.getEventKey() == org.lwjgl.input.Keyboard.KEY_ESCAPE && NameMenu.escape()) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (e.gui instanceof GuiChat) NameMenu.draw(e.mouseX, e.mouseY);
        if (!(e.gui instanceof GuiChat) || System.currentTimeMillis() > toastUntil) return;
        Minecraft mc = Minecraft.getMinecraft();
        int w = mc.fontRendererObj.getStringWidth(toast) + 10;
        int x = toastX + 8, y = toastY - 16;
        if (x + w > e.gui.width - 2) x = e.gui.width - 2 - w;
        if (y < 2) y = 2;
        Ui.round(x, y, w, 14, 4, 0xE0101018);
        Ui.round(x, y + 12, w, 2, 1, Ui.ACCENT);
        mc.fontRendererObj.drawString(toast, x + 5, y + 3, 0xFFFFFFFF);
    }

    /** The full chat message under the mouse, or null. */
    private static String lineAt(Minecraft mc, int rawX, int rawY, boolean colors) {
        Object[] f = find(mc, rawX, rawY);
        if (f == null) return null;
        IChatComponent whole = (IChatComponent) f[1];
        if (colors) return whole.getFormattedText().replace('§', '&').replaceAll("(&r)+$", "");
        return plain(whole);
    }

    /** {the line under the mouse, the whole message it came from, how far in the line} (raw mouse position, like Minecraft's own link clicks), or null. */
    @SuppressWarnings("unchecked")
    static Object[] find(Minecraft mc, int rawX, int rawY) {
        GuiNewChat chat = mc.ingameGUI.getChatGUI();
        if (!chat.getChatOpen()) return null;
        List<ChatLine> drawn = (List<ChatLine>) ReflectionHelper.getPrivateValue(GuiNewChat.class, chat, "drawnChatLines", "field_146253_i");
        List<ChatLine> full = (List<ChatLine>) ReflectionHelper.getPrivateValue(GuiNewChat.class, chat, "chatLines", "field_146252_h");
        int scroll = ((Integer) ReflectionHelper.getPrivateValue(GuiNewChat.class, chat, "scrollPos", "field_146250_j")).intValue();

        // the same math Minecraft uses to find a clicked link
        int sf = new ScaledResolution(mc).getScaleFactor();
        float scale = chat.getChatScale();
        int x = MathHelper.floor_float((rawX / sf - 3) / scale);
        int y = MathHelper.floor_float((rawY / sf - 27) / scale);
        if (x < 0 || y < 0) return null;
        int fh = mc.fontRendererObj.FONT_HEIGHT;
        int lines = Math.min(chat.getLineCount(), drawn.size());
        if (x > MathHelper.floor_float(chat.getChatWidth() / scale) || y >= fh * lines + lines) return null;
        int idx = y / fh + scroll;
        if (idx < 0 || idx >= drawn.size()) return null;
        ChatLine hit = drawn.get(idx);

        // a long message is split over several drawn lines: find the whole message it came from
        String part = plain(hit.getChatComponent()).trim();
        IChatComponent whole = null;
        for (ChatLine c : full) {
            if (c.getUpdatedCounter() != hit.getUpdatedCounter()) continue;
            if (whole == null || plain(c.getChatComponent()).contains(part)) {
                whole = c.getChatComponent();
                if (plain(whole).contains(part)) break;
            }
        }
        if (whole == null) whole = hit.getChatComponent();
        return new Object[]{hit, whole, x};
    }

    static String plain(IChatComponent c) {
        String s = EnumChatFormatting.getTextWithoutFormattingCodes(c.getUnformattedText());
        return s == null ? "" : s;
    }
}
