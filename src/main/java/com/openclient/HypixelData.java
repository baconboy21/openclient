package com.openclient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Player stats for the Duels and SkyWars overlays, straight from Hypixel with YOUR OWN key (the Stats Overlay key).
 * One question at a time, kept for 6 hours, and it slows down before Hypixel has to ask. Nothing goes anywhere else.
 */
public final class HypixelData {
    private HypixelData() {}

    /** A player's "stats" object (null = not looked up yet), or NICK when Hypixel has no such player. */
    public static final JsonObject NICK = new JsonObject();
    private static final Map<UUID, JsonObject> stats = new ConcurrentHashMap<UUID, JsonObject>();
    private static final Map<UUID, Long> when = new ConcurrentHashMap<UUID, Long>();
    private static final Set<UUID> queue = Collections.synchronizedSet(new LinkedHashSet<UUID>());
    private static final long KEEP = 6L * 60L * 60L * 1000L;
    private static volatile long pauseUntil = 0;
    private static volatile String key = "";
    private static Thread worker;

    /** The stats object for this player, asking Hypixel in the background if needed. */
    public static JsonObject get(UUID id) {
        if (id == null) return null;
        JsonObject s = stats.get(id);
        Long t = when.get(id);
        if (s != null && t != null && System.currentTimeMillis() - t < KEEP) return s;
        String k = StatsOverlay.apiKey();
        if (k.isEmpty()) return s;
        key = k;
        if (queue.size() < 30) queue.add(id);
        start();
        return s;
    }

    public static boolean hasKey() { return !StatsOverlay.apiKey().isEmpty(); }

    private static synchronized void start() {
        if (worker != null && worker.isAlive()) return;
        worker = new Thread(new Runnable() {
            public void run() {
                long idle = System.currentTimeMillis();
                while (true) {
                    try {
                        long now = System.currentTimeMillis();
                        if (now < pauseUntil) { Thread.sleep(500); continue; }
                        UUID next = null;
                        synchronized (queue) {
                            if (!queue.isEmpty()) { next = queue.iterator().next(); queue.remove(next); }
                        }
                        if (next == null) {
                            if (now - idle > 60000L) return;
                            Thread.sleep(300);
                            continue;
                        }
                        idle = now;
                        Long t = when.get(next);
                        if (t != null && now - t < KEEP) continue;
                        fetch(next);
                        Thread.sleep(450);
                    } catch (InterruptedException e) {
                        return;
                    } catch (Throwable ignored) {}
                }
            }
        }, "OpenClient-HypixelData");
        worker.setDaemon(true);
        worker.start();
    }

    private static void fetch(UUID id) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("https://api.hypixel.net/v2/player?uuid=" + id.toString().replace("-", "")).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(12000);
            c.setRequestProperty("API-Key", key);
            c.setRequestProperty("User-Agent", "OpenClient");
            int code = c.getResponseCode();
            try {
                int left = Integer.parseInt(c.getHeaderField("RateLimit-Remaining"));
                int reset = Integer.parseInt(c.getHeaderField("RateLimit-Reset"));
                if (left <= 2) pauseUntil = System.currentTimeMillis() + Math.max(1, reset) * 1000L;
            } catch (Exception ignored) {}
            if (code == 429) { pauseUntil = System.currentTimeMillis() + 60000L; queue.add(id); return; }
            if (code != 200) { pauseUntil = System.currentTimeMillis() + (code == 403 ? 60000L : 15000L); return; }
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            JsonObject o = new JsonParser().parse(sb.toString()).getAsJsonObject();
            JsonObject s;
            if (!o.has("player") || o.get("player").isJsonNull()) s = NICK;
            else {
                JsonObject p = o.getAsJsonObject("player");
                s = p.has("stats") && p.get("stats").isJsonObject() ? p.getAsJsonObject("stats") : new JsonObject();
            }
            stats.put(id, s);
            when.put(id, System.currentTimeMillis());
        } catch (Exception e) {
            pauseUntil = System.currentTimeMillis() + 15000L;
        }
    }

    /** A number inside stats.<game>.<field> (0 when missing). */
    public static int num(JsonObject s, String game, String field) {
        try {
            if (s == null || !s.has(game)) return 0;
            JsonObject g = s.getAsJsonObject(game);
            return g.has(field) ? g.get(field).getAsInt() : 0;
        } catch (Exception e) { return 0; }
    }

    public static boolean has(JsonObject s, String game, String field) {
        try { return s != null && s.has(game) && s.getAsJsonObject(game).has(field); } catch (Exception e) { return false; }
    }

    /** SkyWars level from experience (Hypixel's table, then 10,000 xp per level after 12). */
    public static int skywarsLevel(int xp) {
        int[] t = {0, 20, 70, 150, 250, 500, 1000, 2000, 3500, 6000, 10000, 15000};
        if (xp >= 15000) return (xp - 15000) / 10000 + 12;
        for (int i = 1; i < t.length; i++) if (xp < t[i]) return i;
        return 12;
    }
}
