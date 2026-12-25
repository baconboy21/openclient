package com.openclient;

import com.openclient.compat.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Optional;

/** Nickname: only YOU see your name changed (chat, tab list, scoreboard). Nothing is sent to the server. */
public final class Nick {
    private Nick() {}

    /** Your nickname with & colors turned into Minecraft colors, or null when the mod is off or the box is empty. */
    private static String nick() {
        Module m = Registry.nickMod;
        if (m == null || !m.isOn()) return null;
        String n = m.getS("name").trim();
        if (n.isEmpty()) return null;
        return n.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1") + "§r";
    }

    private static String real() {
        try { return Minecraft.real().getUser().getName(); } catch (Throwable t) { return null; }
    }

    /** For text with § colors (the scoreboard). */
    public static String apply(String s) {
        String n = nick(), r = real();
        if (s == null || n == null || r == null || r.isEmpty() || !s.contains(r)) return s;
        return s.replace(r, n);
    }

    /** For chat and the tab list: keeps the colors and click/hover parts of the message. */
    public static Component apply(Component c) {
        final String n = nick(), r = real();
        if (c == null || n == null || r == null || r.isEmpty() || !c.getString().contains(r)) return c;
        final MutableComponent out = Component.empty();
        c.visit((Style style, String part) -> {
            if (part.isEmpty()) return Optional.empty();
            int at;
            String rest = part;
            while ((at = rest.indexOf(r)) >= 0) {
                if (at > 0) out.append(Component.literal(rest.substring(0, at)).withStyle(style));
                out.append(Component.literal(n).withStyle(style));
                rest = rest.substring(at + r.length());
            }
            if (!rest.isEmpty()) out.append(Component.literal(rest).withStyle(style));
            return Optional.empty();
        }, java.util.Optional.empty(), Style.EMPTY);
        return out;
    }
}
