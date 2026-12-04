package com.openclient;

import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Builds YOUR name with a chosen star and rank: [star] [rank] name. Used by the name tag, chat and tab list. */
final class SelfName {
    private static final Pattern BR = Pattern.compile("(?:\u00a7[0-9a-fk-or])*\\[[^\\]]*\\](?:\u00a7[0-9a-fk-or])*\\s?");
    private static IChatComponent mine;          // the tab entry we set last
    private static String serverTab;             // what the server itself put in the tab list for you

    private SelfName() {}

    static boolean active() { return Ranks.tag().length() > 0 || Stars.text().length() > 0; }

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

    /** formatted = the name as the game shows it (team prefix and all); shown = the name to put in it (real name or nickname). */
    static String apply(String formatted, String real, String shown, boolean keepPrefix) {
        return apply(formatted, real, shown, keepPrefix, Stars.text(), false, false);
    }

    /** For the tab list: respects the "Show it in the tab list" star option. */
    static String applyTab(String formatted, String real, String shown, boolean keepPrefix) {
        return apply(formatted, real, shown, keepPrefix, RankHide.hideStar() ? "" : Stars.textTab(), RankHide.hideRank(), RankHide.hideStar());
    }

    private static String apply(String formatted, String real, String shown, boolean keepPrefix, String star, boolean hideTag, boolean hideStar) {
        String tag = Ranks.tag();
        int idx = formatted.lastIndexOf(real);
        String pre = idx < 0 ? "" : formatted.substring(0, idx);
        String post = idx < 0 ? "" : formatted.substring(idx + real.length());
        if (idx < 0) { pre = ""; post = ""; }
        pre = clean(pre, star.length() > 0, tag.length() > 0);
        if (!keepPrefix && tag.length() == 0) pre = "";
        pre = RankHide.strip(pre, hideTag && tag.length() == 0, hideStar);
        if (tag.length() > 0) {                                     // the rank decides the name color, like Hypixel
            pre = pre.replaceAll("\u00a7[0-9a-fr]", "");
            shown = shown.replaceAll("\u00a7[0-9a-fr]", "");
            post = post.replaceAll("^(?:\u00a7[0-9a-fr])+", "");
        }
        StringBuilder sb = new StringBuilder();
        if (star.length() > 0) sb.append(star).append(' ');
        if (tag.length() > 0) sb.append(hideTag ? "" : tag + " ").append(Ranks.nameColor());
        sb.append(pre).append(shown).append(post);
        return sb.toString();
    }

    /** The base text of your tab entry: what the server set, else the team-colored name. */
    static String tabBase(NetworkPlayerInfo info, String real) {
        IChatComponent d = info.getDisplayName();
        if (d != null && d != mine) serverTab = d.getFormattedText();
        if (serverTab != null && serverTab.contains(real)) return serverTab;
        return ScorePlayerTeam.formatPlayerName(info.getPlayerTeam(), real);
    }

    static void setTab(NetworkPlayerInfo info, String text) {
        mine = new ChatComponentText(text);
        info.setDisplayName(mine);
    }

    static void clearTab(NetworkPlayerInfo info) {
        if (info.getDisplayName() == mine) info.setDisplayName(null);
        mine = null;
    }
}
