package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Ranks: puts a Hypixel-style rank tag in front of YOUR name (name tag and your own chat messages). Only you see it. */
public class Ranks {
    public static final String[] RANKS = {"None", "VIP", "VIP+", "MVP", "MVP+", "MVP++"};
    public static final String[] PLUS_NAMES = {"Red", "Gold", "Green", "Yellow", "Light Purple", "White", "Blue",
            "Dark Green", "Dark Red", "Dark Aqua", "Dark Purple", "Dark Gray", "Black", "Dark Blue"};
    private static final char[] PLUS_CODES = {'c', '6', 'a', 'e', 'd', 'f', '9', '2', '4', '3', '5', '8', '0', '1'};

    /** The tag, like "§b[MVP§c+§b]". Empty when no rank is chosen. */
    public static String tag() {
        Module m = Registry.ranks;
        return m == null || !m.isOn() ? "" : look();
    }

    /** The same, also while the mod is off (for its preview). */
    static String look() {
        Module m = Registry.ranks;
        int r = m.getI("rank");
        char plus = PLUS_CODES[Math.max(0, Math.min(PLUS_CODES.length - 1, m.getI("plus")))];
        switch (r) {
            case 1: return "§a[VIP]";
            case 2: return "§a[VIP§6+§a]";
            case 3: return "§b[MVP]";
            case 4: return "§b[MVP§" + plus + "+§b]";
            case 5: {
                char b = m.getI("bracket") == 1 ? 'b' : '6';
                return "§" + b + "[MVP§" + plus + "++§" + b + "]";
            }
            default: return "";
        }
    }

    /** Color of the name itself, matching Hypixel for that rank. */
    static String nameColor() {
        Module m = Registry.ranks;
        int r = m.getI("rank");
        if (r == 1 || r == 2) return "§a";
        if (r == 3 || r == 4) return "§b";
        return m.getI("bracket") == 1 ? "§b" : "§6";
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type != 0 && e.type != 1) return;
        if (!Registry.ranks.getB("chat") && Ranks.tag().length() > 0 && Stars.text().length() == 0) return;
        if (!SelfName.active()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || e.message == null) return;
        String name = mc.thePlayer.getName();
        String text = e.message.getFormattedText();
        // "[star] [RANK] name:" (any old tags in front, any colors) -> our star + rank + name
        Pattern p = Pattern.compile("^((?:(?:\u00a7[0-9a-fk-or])*\\[[^\\]]*\\](?:\u00a7[0-9a-fk-or])* ?)*)((?:\u00a7[0-9a-fk-or])*)"
                + Pattern.quote(name) + "(?=(?:\u00a7[0-9a-fk-or])*:)");
        Matcher mt = p.matcher(text);
        if (!mt.find()) return;
        boolean rankInChat = Registry.ranks.getB("chat");
        String tag = rankInChat ? Ranks.tag() : "";
        String star = Stars.text();
        String pre = SelfName.clean(mt.group(1), star.length() > 0, tag.length() > 0);
        String col = tag.length() > 0 ? nameColor() : mt.group(2);
        e.message = new ChatComponentText((star.length() > 0 ? star + " " : "") + (tag.length() > 0 ? tag + " " : "") + pre + col + name + text.substring(mt.end()));
    }
}
