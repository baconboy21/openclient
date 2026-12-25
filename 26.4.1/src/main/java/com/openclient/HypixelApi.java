package com.openclient;

import com.openclient.compat.Old;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.UUID;

/**
 * The one place that asks Hypixel about players, with YOUR OWN key. Hypixel lets a key ask about 300 times every 5 minutes.
 * Everything counts together here, and at least half is always kept for the people in your game: stars in a lobby can never
 * use it all up. When it is empty we wait exactly as long as Hypixel says and not longer.
 */
final class HypixelApi {
    private HypixelApi() {}

    static String url = "https://api.hypixel.net/v2/player?uuid=";
    private static int limit = 300, left = 300;
    private static long resetAt = 0, blocked = 0;

    /** What came back: code 200 = fine (json is set). */
    static final class Answer { int code; JsonObject json; }

    /** May we ask now? game = somebody in your game, otherwise it is only nice to have (a star in a lobby). */
    static synchronized boolean allowed(boolean game) {
        long now = System.currentTimeMillis();
        if (now < blocked) return false;
        if (resetAt > 0 && now >= resetAt) { left = limit; resetAt = 0; }
        return left > (game ? 1 : limit / 2);
    }

    /** Milliseconds until people in your game load again, 0 = right now. */
    static synchronized long wait(boolean game) {
        if (allowed(game)) return 0;
        long now = System.currentTimeMillis();
        return Math.max(1, Math.max(blocked, left <= 1 ? resetAt : 0) - now);
    }

    /** Asks about one player. Call it off the game thread. */
    static Answer player(UUID id, String key) throws Exception {
        synchronized (HypixelApi.class) {
            left--;
            if (resetAt == 0) resetAt = System.currentTimeMillis() + 300000L;      // until Hypixel tells us
        }
        HttpURLConnection c = (HttpURLConnection) new URL(url + id.toString().replace("-", "")).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(8000);
        c.setRequestProperty("API-Key", key);
        c.setRequestProperty("User-Agent", "OpenClient");
        Answer a = new Answer();
        a.code = c.getResponseCode();
        count(a.code, number(c, "RateLimit-Limit"), number(c, "RateLimit-Remaining"), number(c, "RateLimit-Reset"));
        if (a.code != 200) return a;
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        a.json = new JsonParser().parse(sb.toString()).getAsJsonObject();
        return a;
    }

    private static synchronized void count(int code, int max, int remaining, int reset) {
        long now = System.currentTimeMillis();
        if (max > 0) limit = max;
        if (remaining >= 0) left = remaining;
        if (reset >= 0) resetAt = now + Math.min(600, reset) * 1000L + 250L;
        if (code == 429) blocked = now + (reset > 0 ? Math.min(600, reset) * 1000L + 250L : 10000L);
    }

    /** Hypixel can't be reached or had a problem: a short break, then on. */
    static synchronized void rest(long ms) { blocked = Math.max(blocked, System.currentTimeMillis() + ms); }

    private static int number(HttpURLConnection c, String name) {
        try { return Integer.parseInt(c.getHeaderField(name).trim()); } catch (Exception e) { return -1; }
    }
}
