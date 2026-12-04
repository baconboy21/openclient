package com.openclient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.EnumChatFormatting;

import java.io.BufferedReader;
import java.io.OutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds a player's Bedwars star: first from the tab list, then (if you give an API key) from Hypixel. */
public final class Bedwars {
    private static final Pattern STAR = Pattern.compile("\\[(\\d{1,4})[^\\]\\s]{0,2}\\]");
    private static final Map<UUID, Integer> cache = new ConcurrentHashMap<UUID, Integer>();
    private static final Set<UUID> asked = new LinkedHashSet<UUID>();
    private static final Map<UUID, Long> tried = new java.util.HashMap<UUID, Long>();
    private static long lastRequest = 0;
    private static volatile boolean busy = false;
    private static volatile long pauseUntil = 0;       // after a rate-limit answer, wait

    private Bedwars() {}

    /** Star we already know for this player (from the tab list or chat), or -1. Never asks Hypixel. */
    static int known(UUID id) {
        Integer c = id == null ? null : cache.get(id);
        return c == null ? -1 : c.intValue();
    }

    public static void clear() {
        cache.clear();
        tried.clear();
        synchronized (asked) { asked.clear(); }
    }

    /** Star number, or -1 if not known (yet). */
    public static int star(UUID id, NetworkPlayerInfo info, String apiKey) {
        Integer c = cache.get(id);
        if (c != null) return c;
        long nowMs = System.currentTimeMillis();
        Long last = tried.get(id);
        if (last != null && nowMs - last < 2000L) return -1;      // looked a moment ago and found nothing: don't redo it every frame (this made big lobbies lag)
        if (tried.size() > 400) tried.clear();
        tried.put(id, nowMs);
        if (info != null) {
            try {
                String tab = Minecraft.getMinecraft().ingameGUI.getTabList().getPlayerName(info);
                String plain = EnumChatFormatting.getTextWithoutFormattingCodes(tab);
                Matcher m = plain == null ? null : STAR.matcher(plain);
                if (m != null && m.find()) {
                    int v = Integer.parseInt(m.group(1));
                    cache.put(id, v);
                    return v;
                }
            } catch (Exception ignored) {}
        }
        if (apiKey != null && apiKey.length() > 0) requestDirect(id, apiKey);   // only with YOUR key, straight to Hypixel
        return -1;
    }


    private static final Pattern CHAT = Pattern.compile("^\\[(\\d{1,4})[^\\]\\s]{0,2}\\]\\s*(?:\\[[^\\]]+\\]\\s*)*(\\w{3,16})\\b");
    private static int tabTick = 0;

    /** Chat lines that start with a star ("[123*] [MVP+] Name: hi") teach us that player's star. */
    public static void learnFromChat(String plain) {
        try {
            Matcher m = CHAT.matcher(plain.trim());
            if (!m.find()) return;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.getNetHandler() == null) return;
            String name = m.group(2);
            for (NetworkPlayerInfo i : mc.getNetHandler().getPlayerInfoMap()) {
                if (i.getGameProfile() != null && name.equalsIgnoreCase(i.getGameProfile().getName())) {
                    cache.put(i.getGameProfile().getId(), Integer.parseInt(m.group(1)));
                    return;
                }
            }
        } catch (Exception ignored) {}
    }

    /** Every few seconds: read every star the tab list shows. */
    public static void tickTab(Minecraft mc) {
        if (++tabTick < 60) return;
        tabTick = 0;
        try {
            if (mc.getNetHandler() == null) return;
            for (NetworkPlayerInfo i : mc.getNetHandler().getPlayerInfoMap()) {
                if (i.getGameProfile() == null || cache.containsKey(i.getGameProfile().getId())) continue;
                String plain = EnumChatFormatting.getTextWithoutFormattingCodes(mc.ingameGUI.getTabList().getPlayerName(i));
                Matcher m = plain == null ? null : STAR.matcher(plain);
                if (m != null && m.find()) cache.put(i.getGameProfile().getId(), Integer.parseInt(m.group(1)));
            }
        } catch (Exception ignored) {}
    }

    /** Asks Hypixel directly with the player's own API key. */
    private static void requestDirect(final UUID id, final String key) {
        synchronized (asked) {
            if (asked.contains(id)) return;
            if (busy || System.currentTimeMillis() < pauseUntil) return;
            if (System.currentTimeMillis() - lastRequest < 400) return;
            asked.add(id);
        }
        busy = true;
        lastRequest = System.currentTimeMillis();
        new Thread(new Runnable() {
            public void run() {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL("https://api.hypixel.net/v2/player?uuid=" + id.toString().replace("-", "")).openConnection();
                    c.setConnectTimeout(6000);
                    c.setReadTimeout(12000);
                    c.setRequestProperty("API-Key", key);
                    c.setRequestProperty("User-Agent", "OpenClient");
                    int code = c.getResponseCode();
                    if (code != 200) {
                        pauseUntil = System.currentTimeMillis() + (code == 429 ? 60000L : 30000L);
                        synchronized (asked) { asked.remove(id); }
                        return;
                    }
                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    r.close();
                    JsonObject o = new JsonParser().parse(sb.toString()).getAsJsonObject();
                    long exp = -1;
                    try {
                        JsonObject bw = o.getAsJsonObject("player").getAsJsonObject("stats").getAsJsonObject("Bedwars");
                        if (bw.has("Experience")) exp = bw.get("Experience").getAsLong();
                    } catch (Exception ignored) {}
                    cache.put(id, exp < 0 ? -2 : level(exp));
                } catch (Exception e) {
                    pauseUntil = System.currentTimeMillis() + 30000L;
                    synchronized (asked) { asked.remove(id); }
                } finally {
                    busy = false;
                }
            }
        }).start();
    }

    /** Hypixel's Bedwars level from experience. */
    static int level(long exp) {
        int level = (int) (100 * (exp / 487000L));
        exp = exp % 487000L;
        if (exp < 500) return level;
        level++;
        if (exp < 1500) return level;
        level++;
        if (exp < 3500) return level;
        level++;
        if (exp < 7000) return level;
        level++;
        exp -= 7000;
        return level + (int) (exp / 5000L);
    }

    private static final String[] LOW = {"7", "f", "6", "b", "2", "3", "4", "d", "9", "5"};   // 0-99 ... 900-999
    /** 1000+ : {open bracket, 4 digit colors, symbol color, symbol, close bracket}. 3100 and up are our best guess. */
    private static final String[][] HIGH = {
            {"c", "6eab", "d", "\u272b", "5"},          // 1000
            {"7", "ffff", "7", "\u272a", "7"},          // 1100
            {"7", "eeee", "6", "\u272a", "7"},
            {"7", "bbbb", "3", "\u272a", "7"},
            {"7", "aaaa", "2", "\u272a", "7"},
            {"7", "3333", "9", "\u272a", "7"},
            {"7", "cccc", "4", "\u272a", "7"},
            {"7", "dddd", "5", "\u272a", "7"},
            {"7", "9999", "1", "\u272a", "7"},
            {"7", "5555", "8", "\u272a", "7"},          // 1900
            {"8", "7ff7", "8", "\u272a", "8"},          // 2000
            {"f", "fee6", "6", "\u269d", "6"},          // 2100
            {"6", "6ffb", "3", "\u269d", "3"},
            {"5", "5dd6", "e", "\u269d", "e"},
            {"b", "bff7", "8", "\u269d", "8"},
            {"f", "faa2", "2", "\u269d", "2"},
            {"4", "4ccd", "5", "\u269d", "5"},
            {"e", "eff8", "8", "\u269d", "8"},
            {"a", "a226", "6", "\u269d", "6"},
            {"b", "b391", "1", "\u269d", "1"},          // 2900
            {"e", "e66c", "c", "\u269d", "4"}};         // 3000

    private static final String RING = "9cad5e6b3d2";

    /** Colored "[123\u272b]" text, like Hypixel's prestige colors (Bedwars level up to 5000). */
    public static String format(int star) { return format(star, true); }

    /** Same, with or without the [ ] brackets (the scoreboard "Level:" line has none). */
    public static String format(int star, boolean br) {
        String d = String.valueOf(star);
        if (star < 1000) return "\u00a7" + LOW[star / 100] + (br ? "[" : "") + d + "\u272b" + (br ? "]" : "") + "\u00a7r";
        int t = Math.min(star / 100, 50);
        String[] sp;
        if (t <= 30) sp = HIGH[t - 10];
        else {                                           // 3100-5000: guessed colors (a repeating palette), symbol \u2725
            String a = String.valueOf(RING.charAt((t - 31) % RING.length())), b = String.valueOf(RING.charAt((t - 28) % RING.length())),
                    c = String.valueOf(RING.charAt((t - 25) % RING.length()));
            sp = new String[]{a, a + a + b + c, c, "\u2725", c};
        }
        StringBuilder sb = new StringBuilder();
        sb.append('\u00a7').append(sp[0]); if (br) sb.append('[');
        for (int i = 0; i < d.length(); i++) sb.append('\u00a7').append(sp[1].charAt(Math.min(i, 3))).append(d.charAt(i));
        sb.append('\u00a7').append(sp[2]).append(sp[3]); if (br) sb.append('\u00a7').append(sp[4]).append(']'); sb.append("\u00a7r");
        return sb.toString();
    }
}
