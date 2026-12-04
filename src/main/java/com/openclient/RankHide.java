package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Hides the rank and/or the star in the TAB LIST only, and only while you are inside a game (not in a lobby). Name color stays. Only you see it. */
public class RankHide {
    private static final Pattern BR = Pattern.compile("((?:\u00a7[0-9a-fk-or])*)\\[([^\\]]*)\\]((?:\u00a7[0-9a-fk-or])*) ?");
    private static final Pattern RANK_WORD = Pattern.compile("(VIP|MVP|YOUTUBE|ADMIN|MOD|HELPER|OWNER|GM|PIG|SLOTH|EVENTS|MCP|BUILD TEAM)\\+*");
    private static final Pattern STAR_WORD = Pattern.compile("\\d{1,4}.{0,2}");
    private static final Pattern CODE = Pattern.compile("\u00a7[0-9a-f]");
    private static final String[] GAME_LINES = {"Map:", "Players:", "Mode:", "Kills:", "Opponent", "Next Event", "Beds Broken", "Time Left",
            "Teams Left", "Alive", "Bed Destruction", "Game End", "Starting in", "Waiting", "Diamond I", "Emerald I", "Gold I", "Round", "Final Kills"};

    private final Map<UUID, IChatComponent> mine = new HashMap<UUID, IChatComponent>();
    private static boolean inGame = false;
    private static long checkedAt = 0L;
    private int tickN = 0;

    public static boolean hideRank() {
        return Registry.ranks != null && Registry.ranks.isOn() && Registry.ranks.getB("hiderank") && inGame();
    }

    public static boolean hideStar() {
        return Registry.stars != null && Registry.stars.isOn() && Registry.stars.getB("hidestar") && inGame();
    }

    public static boolean any() { return hideRank() || hideStar(); }

    /** Best guess for "inside a game": the side scoreboard shows game lines (map, players, next event...) and no lobby "Level:" line. */
    public static boolean inGame() {
        long now = System.currentTimeMillis();
        if (now - checkedAt < 500L) return inGame;
        checkedAt = now;
        boolean g = false;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.theWorld != null && mc.thePlayer != null) {
                Scoreboard sb = mc.theWorld.getScoreboard();
                ScoreObjective o = sb == null ? null : sb.getObjectiveInDisplaySlot(1);
                if (o != null) {
                    Collection<Score> scores = sb.getSortedScores(o);
                    boolean lobby = false;
                    for (Score sc : scores) {
                        String line = ScorePlayerTeam.formatPlayerName(sb.getPlayersTeam(sc.getPlayerName()), sc.getPlayerName());
                        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(line);
                        if (plain == null) continue;
                        if (plain.contains("Level:") || plain.contains("Lobby")) lobby = true;
                        for (String k : GAME_LINES) if (plain.contains(k)) g = true;
                    }
                    if (lobby) g = false;
                }
            }
        } catch (Throwable t) {
            g = false;
        }
        inGame = g;
        return g;
    }

    /** Removes rank and/or star brackets from the text. The name keeps the rank's color. Other brackets stay. */
    public static String strip(String s, boolean rank, boolean star) {
        if (s == null || s.indexOf('[') < 0 || (!rank && !star)) return s;
        Matcher m = BR.matcher(s);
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
            if (isRank && keep.length() == 0) {                     // no color after the bracket: use the rank's own color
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

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.getNetHandler() == null) { mine.clear(); return; }
        boolean hr = hideRank(), hs = hideStar();
        boolean hide = hr || hs;
        if (!hide && mine.isEmpty()) return;
        if (hide && (++tickN % 10) != 0) return;           // half a second is plenty; every tick was wasted work in busy lobbies
        UUID me = mc.thePlayer.getUniqueID();
        boolean selfBusy = Registry.nick() != null || SelfName.active();
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            UUID id = info.getGameProfile().getId();
            boolean self = id.equals(me);
            if (self && selfBusy) continue;                          // your own entry is built by SelfName
            IChatComponent ours = mine.get(id);
            IChatComponent cur = info.getDisplayName();
            if (!hide) {
                if (ours != null) { if (cur == ours) info.setDisplayName(null); mine.remove(id); }
                continue;
            }
            String base = (cur != null && cur != ours) ? cur.getFormattedText()
                    : ScorePlayerTeam.formatPlayerName(info.getPlayerTeam(), info.getGameProfile().getName());
            String stripped = strip(base, hr, hs);
            if (stripped.equals(base)) {
                if (ours != null && cur == ours) info.setDisplayName(null);
                mine.remove(id);
                continue;
            }
            if (ours != null && cur == ours && ours.getFormattedText().equals(stripped)) continue;
            IChatComponent next = new ChatComponentText(stripped);
            info.setDisplayName(next);
            mine.put(id, next);
        }
    }
}
