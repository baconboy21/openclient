package com.openclient;

import com.openclient.compat.Minecraft;

import java.lang.reflect.Field;
import java.util.List;

/** Copy Chat: right-click a chat message (with chat open) to copy it. Shift + right-click keeps the color codes. */
public final class ChatCopy {
    private ChatCopy() {}

    private static Field linesField, scrollField;

    /** The chat's wrapped lines (newest first). Found by type, so it works on any version names. */
    private static List<?> lines(Object chat) throws Exception {
        if (linesField == null) {
            for (Field f : chat.getClass().getDeclaredFields()) {
                if (!List.class.isAssignableFrom(f.getType()) || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                List<?> l = (List<?>) f.get(chat);
                if (l != null && !l.isEmpty() && l.get(0) instanceof net.minecraft.client.multiplayer.chat.GuiMessage.Line) { linesField = f; break; }
            }
            if (linesField == null) return null;
        }
        return (List<?>) linesField.get(chat);
    }

    private static int scroll(Object chat) {
        try {
            if (scrollField == null) {
                for (Field f : chat.getClass().getDeclaredFields()) {
                    if (f.getType() == int.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); scrollField = f; break; }
                }
            }
            return scrollField == null ? 0 : scrollField.getInt(chat);
        } catch (Throwable t) { return 0; }
    }

    /** Right-click in the chat screen. True = a message was copied. */
    public static boolean click(double mx, double my, java.util.List<net.minecraft.client.multiplayer.chat.GuiMessage> all) {
        Module m = Registry.chatCopy;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (m == null || !m.isOn() || all == null || all.isEmpty()) return false;
        try {
            net.minecraft.client.gui.components.ChatComponent chat = mc.gui.hud.getChat();
            List<?> lines = lines(chat);
            if (lines == null || lines.isEmpty()) return false;
            double scale = mc.options.chatScale().get();
            int lineH = (int) (9.0 * (mc.options.chatLineSpacing().get() + 1.0));
            double x = mx / scale - 4.0;
            double y = (mc.getWindow().getGuiScaledHeight() - my - 40.0) / (scale * lineH);
            if (x < 0 || y < 0 || x > Math.floor(Math.floor(mc.options.chatWidth().get() * 280.0 + 40.0) / scale)) return false;
            int shown = Math.min(chat.getLinesPerPage(), lines.size());
            if (y >= shown) return false;
            int idx = (int) Math.floor(y) + scroll(chat);
            if (idx < 0 || idx >= lines.size()) return false;
            int msg = -1;                                        // which message this wrapped line belongs to
            for (int i = 0; i <= idx; i++)
                if (((net.minecraft.client.multiplayer.chat.GuiMessage.Line) lines.get(i)).endOfEntry()) msg++;
            if (msg < 0 || msg >= all.size()) return false;
            String text = G.legacy(all.get(msg).content());
            boolean colors = com.openclient.compat.GuiScreen.isShiftKeyDown();
            text = colors ? text.replace("§r", "").replace('§', '&') : text.replaceAll("§.", "");
            if (m.getB("notime")) text = text.replaceFirst("^(&.)*[\\[(]?\\d{1,2}:\\d{2}(:\\d{2})?( ?[AP]M)?[\\])]?( \\||  ?>)? ", "");
            mc.keyboardHandler.setClipboard(text.trim());
            Minecraft.getMinecraft().addChat("§b[OpenClient] §fCopied" + (colors ? " with colors" : "") + ".");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
