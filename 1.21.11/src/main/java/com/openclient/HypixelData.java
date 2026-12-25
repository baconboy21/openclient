package com.openclient;

import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Player stats for the Duels and SkyWars overlays, straight from Hypixel with YOUR OWN key (the Stats Overlay key).
 * One question at a time (see HypixelApi), kept for 6 hours. Nothing goes anywhere else.
 */
public final class HypixelData {
    private HypixelData() {}

    /** A player's "stats" object (null = not looked up yet), or NICK when Hypixel has no such player. */
    public static final JsonObject NICK = new JsonObject();
    private static final Map<UUID, JsonObject> stats = new ConcurrentHashMap<UUID, JsonObject>();
    private static final Map<UUID, Long> when = new ConcurrentHashMap<UUID, Long>();
    private static final Set<UUID> queue = Collections.synchronizedSet(new LinkedHashSet<UUID>());
    private static final long KEEP = 6L * 60L * 60L * 1000L;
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
                        if (!HypixelApi.allowed(true)) { Thread.sleep(300); continue; }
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
                        Thread.sleep(150);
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
            HypixelApi.Answer a = HypixelApi.player(id, key);
            if (a.code != 200) {
                if (a.code != 429) HypixelApi.rest(a.code == 403 ? 60000L : 4000L);
                queue.add(id);
                return;
            }
            JsonObject o = a.json;
            JsonObject s;
            if (!o.has("player") || o.get("player").isJsonNull()) s = NICK;
            else {
                JsonObject p = o.getAsJsonObject("player");
                s = p.has("stats") && p.get("stats").isJsonObject() ? p.getAsJsonObject("stats") : new JsonObject();
            }
            stats.put(id, s);
            when.put(id, System.currentTimeMillis());
        } catch (Exception e) {
            HypixelApi.rest(4000L);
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
