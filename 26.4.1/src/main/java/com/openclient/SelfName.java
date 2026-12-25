package com.openclient;

import com.openclient.compat.EnumChatFormatting;
import com.openclient.compat.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds YOUR name with a chosen star and rank: [star] [rank] name. Used by the name tag, chat and tab list.
 * Also hides ranks / stars in the tab list while you are inside a game (Ranks and Change Hypixel Stars). Only you see it.
 */
public final class SelfName {
    private static final Pattern BR = Pattern.compile("(?:§[0-9a-fk-or])*\\[[^\\]]*\\](?:§[0-9a-fk-or])*\\s?");
    private static final Pattern BR2 = Pattern.compile("((?:§[0-9a-fk-or])*)\\[([^\\]]*)\\]((?:§[0-9a-fk-or])*) ?");
    private static final Pattern RANK_WORD = Pattern.compile("(VIP|MVP|YOUTUBE|ADMIN|MOD|HELPER|OWNER|GM|PIG|SLOTH|EVENTS|MCP|BUILD TEAM)\\+*");
    private static final Pattern STAR_WORD = Pattern.compile("\\d{1,4}.{0,2}");
    private static final Pattern CODE = Pattern.compile("§[0-9a-f]");
    private static final String[] GAME_LINES = {"Map:", "Players:", "Mode:", "Kills:", "Opponent", "Next Event", "Beds Broken", "Time Left",
            "Teams Left", "Alive", "Bed Destruction", "Game End", "Starting in", "Waiting", "Diamond I", "Emerald I", "Gold I", "Round", "Final Kills"};
    private static boolean inGame = false;
    private static long checkedAt = 0L;

    private SelfName() {}

    public static boolean active() { return Ranks.tag().length() > 0 || Stars.text().length() > 0; }

    private static String real() {
        try { return Minecraft.real().getUser().getName(); } catch (Throwable t) { return null; }
    }

    // ------------------------------------------------------------------ hide in game

    public static boolean hideRank() { return Registry.ranks != null && Registry.ranks.isOn() && Registry.ranks.getB("hiderank") && inGame(); }

    public static boolean hideStar() { return Registry.stars != null && Registry.stars.isOn() && Registry.stars.getB("hidestar") && inGame(); }

    /** Best guess for "inside a game": the side scoreboard shows game lines (map, players, next event...) and no lobby "Level:" line. */
    public static boolean inGame() {
        long now = System.currentTimeMillis();
        if (now - checkedAt < 500L) return inGame;
        checkedAt = now;
        boolean g = false;
        try {
            List<String[]> sb = G.sidebar();
            if (sb != null) {
                boolean lobby = false;
                for (String[] row : sb) {
                    String plain = EnumChatFormatting.getTextWithoutFormattingCodes(row[0]);
                    if (plain == null) continue;
                    if (plain.contains("Level:") || plain.contains("Lobby")) lobby = true;
                    for (String k : GAME_LINES) if (plain.contains(k)) g = true;
                }
                if (lobby) g = false;
            }
        } catch (Throwable t) { g = false; }
        inGame = g;
        return g;
    }

    /** Removes rank and/or star brackets from the text. The name keeps the rank's color. Other brackets stay. */
    public static String strip(String s, boolean rank, boolean star) {
        if (s == null || s.indexOf('[') < 0 || (!rank && !star)) return s;
        Matcher m = BR2.matcher(s);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (m.find()) {
            String plain = EnumChatFormatting.getTextWithoutFormattingCodes(m.group(2));
            if (plain == null) continue;
            plain = plain.trim();
            boolean isRank = RANK_WORD.matcher(plain).matches();
            boolean isStar = !isRank && STAR_WORD.matcher(plain).matches();
            if (!((isRank && rank) || (isStar && star))) continue;
            out.append(s, last, m.start());
            String keep = m.group(3);
            if (isRank && keep.length() == 0) {
                Matcher c = CODE.matcher(m.group());
                String lastCode = "";
                while (c.find()) lastCode = c.group();
                keep = lastCode;
            }
            out.append(isRank ? keep : "");
            last = m.end();
        }
        out.append(s.substring(last));
        return out.toString();
    }

    // ------------------------------------------------------------------ building your name

    private static boolean isStar(String bracket) {
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(bracket);
        return plain != null && plain.trim().matches("\\[\\d{1,4}.{0,2}\\]");
    }

    /** Drops the old star / rank brackets we are replacing from the front part of a name. */
    static String clean(String pre, boolean dropStar, boolean dropRank) {
        Matcher m = BR.matcher(pre);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (m.find()) {
            boolean star = isStar(m.group());
            if ((star && dropStar) || (!star && dropRank)) {
                out.append(pre, last, m.start());
                last = m.end();
            }
        }
        out.append(pre.substring(last));
        return out.toString();
    }

    static String apply(String formatted, String real, String shown, boolean keepPrefix) {
        return apply(formatted, real, shown, keepPrefix, Stars.text(), false, false);
    }

    static String applyTab(String formatted, String real, String shown, boolean keepPrefix) {
        boolean hs = hideStar();
        return apply(formatted, real, shown, keepPrefix, hs ? "" : Stars.textTab(), hideRank(), hs);
    }

    private static String apply(String formatted, String real, String shown, boolean keepPrefix, String star, boolean hideTag, boolean hideStar) {
        String tag = Ranks.tag();
        int idx = formatted.lastIndexOf(real);
        String pre = idx < 0 ? "" : formatted.substring(0, idx);
        String post = idx < 0 ? "" : formatted.substring(idx + real.length());
        pre = clean(pre, star.length() > 0, tag.length() > 0);
        if (!keepPrefix && tag.length() == 0) pre = "";
        pre = strip(pre, hideTag && tag.length() == 0, hideStar);
        if (tag.length() > 0) {                                     // the rank decides the name color, like Hypixel
            pre = pre.replaceAll("§[0-9a-fr]", "");
            shown = shown.replaceAll("§[0-9a-fr]", "");
            post = post.replaceAll("^(?:§[0-9a-fr])+", "");
        }
        StringBuilder sb = new StringBuilder();
        if (star.length() > 0) sb.append(star).append(' ');
        if (tag.length() > 0) sb.append(hideTag ? "" : tag + " ").append(Ranks.nameColor());
        sb.append(pre).append(shown).append(post);
        return sb.toString();
    }

    // ------------------------------------------------------------------ hooks

    /** Tab list: your own line gets your star and rank; other lines lose rank / star while in a game (if you chose that). */
    public static Component tab(net.minecraft.client.multiplayer.PlayerInfo info, Component name) {
        String r = real();
        boolean self = r != null && info.getProfile() != null && r.equals(info.getProfile().name());
        if (self && active()) return Component.literal(applyTab(G.legacy(name), r, r, true));
        boolean hr = hideRank(), hs = hideStar();
        if (!hr && !hs) return name;
        String base = G.legacy(name);
        String st = strip(base, hr, hs);
        return st.equals(base) ? name : Component.literal(st);
    }

    /** Your own chat messages: "[star] [RANK] name:" with your chosen star and rank. */
    public static Component chat(Component msg) {
        if (msg == null || Registry.ranks == null || Registry.stars == null) return msg;
        if (!Registry.ranks.getB("chat") && Ranks.tag().length() > 0 && Stars.text().length() == 0) return msg;
        if (!active()) return msg;
        String name = real();
        if (name == null || !msg.getString().contains(name)) return msg;
        String text = G.legacy(msg);
        Pattern p = Pattern.compile("^((?:(?:§[0-9a-fk-or])*\\[[^\\]]*\\](?:§[0-9a-fk-or])* ?)*)((?:§[0-9a-fk-or])*)"
                + Pattern.quote(name) + "(?=(?:§[0-9a-fk-or])*:)");
        Matcher mt = p.matcher(text);
        if (!mt.find()) return msg;
        String tag = Registry.ranks.getB("chat") ? Ranks.tag() : "";
        String star = Stars.text();
        String pre = clean(mt.group(1), star.length() > 0, tag.length() > 0);
        String col = tag.length() > 0 ? Ranks.nameColor() : mt.group(2);
        return Component.literal((star.length() > 0 ? star + " " : "") + (tag.length() > 0 ? tag + " " : "") + pre + col + name + text.substring(mt.end()));
    }

    /** The green number above the hotbar shows your star (Change Hypixel Stars, "Also show it as the level number"). */
    public static int xpLevel(int real) {
        Module m = Registry.stars;
        if (m == null || !m.isOn() || !m.getB("xp")) return real;
        int c = Stars.count();
        return c < 0 ? real : c;
    }
}
