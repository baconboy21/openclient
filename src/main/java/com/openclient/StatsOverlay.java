package com.openclient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stats Overlay: a Cubelify-style list of everyone in your Bedwars game with their star, FKDR, win rate, finals and wins,
 * the scariest players on top. Stats come straight from Hypixel with YOUR own API key (nothing goes through anyone else).
 * It also holds the tab list ping numbers (see TabPing).
 */
public class StatsOverlay extends HudElement {
    /** One player's Bedwars numbers. */
    static final class Stats {
        int star = -1, finals, finalDeaths, wins, losses, beds;
        boolean nicked;
        long time;
        double fkdr() { return finals / (double) Math.max(1, finalDeaths); }
        double wlr() { return wins / (double) Math.max(1, losses); }
        double threat() { return nicked ? 1e9 : fkdr() * fkdr() * Math.max(1, star); }
    }

    private static final Map<UUID, Stats> cache = new ConcurrentHashMap<UUID, Stats>();
    private static final Set<UUID> queue = Collections.synchronizedSet(new LinkedHashSet<UUID>());
    private static final long KEEP = 6L * 60L * 60L * 1000L;        // remember stats for 6 hours (Hypixel asks mods to cache)
    private static volatile long pauseUntil = 0;
    private static volatile String problem = "";
    private static Thread worker;

    public StatsOverlay() {
        super("statsoverlay", "Stats Overlay", true, 0.01f, 0.12f);
        cat("Server");
        section("STATS LIST");
        bool("list", "Show the stats list in Bedwars", true);
        cycle("when", "When to show it", new String[]{"Waiting lobby, and while holding Tab", "Only while holding Tab", "Whole game"}, 0);
        bool("replacetab", "In Bedwars, show this instead of Hypixel's tab list", true);
        action("getkey", "You need your own free Hypixel key", "Get my key", new Runnable() {
            public void run() {
                Minecraft mc = Minecraft.getMinecraft();
                mc.displayGuiScreen(new HypixelKeyScreen(mc.currentScreen));
            }
        });
        text("apikey", "Your Hypixel API key (Name Tags and the other overlays use it too)", "");
        bool("cping", "Ping column", true);
        bool("cwins", "Wins column", true);
        bool("cbeds", "Beds broken column", false);
        num("max", "Most players shown", 4f, 24f, 1f, 16f);
        section("TAB LIST");
        bool("tabping", "Ping as a number in the tab list", true);
        bool("pingcolors", "Color the ping (green good, red bad)", true);
        bool("pingms", "Add \"ms\" after the ping (tab list and the Ping column)", false);
        bool("lobbystars", "Bed Wars stars in the tab list in lobbies", true);
        bool("center", "When it replaces the tab list, put it in the middle at the top (like the normal tab list)", true);
        bool("tabinfo", "FPS, CPS and Ping in the middle, right above the tab list", true);
        section("SETTINGS");
        textOptions();
        bgOptions();
        note = "Shows everyone in your Bedwars game with their star, FKDR (final kills per final death), WLR (wins per loss), "
                + "finals and wins. The scariest players are on top, nicked players show NICK. It needs YOUR OWN Hypixel API key: "
                + "go to developer.hypixel.net, log in, and press Create App > Personal API Key (it never runs out; the quick key "
                + "from Create API Key stops working after 3 days). Paste it above. Never share your key. Stats are kept for 6 hours "
                + "so Hypixel is not asked again and again. The tab list ping numbers are set here too. In lobbies it also puts each player's Bed Wars star in front of their name in the tab list: with your key everyone's star fills in over a minute or so, without a key only players who talked in chat get one. Nicked players show [?].";
    }

    // ---------------------------------------------------------------- where are we?

    /** The lines of the sidebar scoreboard, plain text (no colors, no hidden symbols). */
    private static List<String> sidebar(Minecraft mc) {
        List<String> out = new ArrayList<String>();
        try {
            Scoreboard sb = mc.theWorld.getScoreboard();
            ScoreObjective obj = sb.getObjectiveInDisplaySlot(1);
            if (obj == null) return out;
            out.add(clean(obj.getDisplayName()));
            Collection<Score> scores = sb.getSortedScores(obj);
            for (Score s : scores) {
                ScorePlayerTeam t = sb.getPlayersTeam(s.getPlayerName());
                out.add(clean(ScorePlayerTeam.formatPlayerName(t, s.getPlayerName())));
            }
        } catch (Throwable ignored) {}
        return out;
    }

    private static String clean(String s) {
        String p = EnumChatFormatting.getTextWithoutFormattingCodes(s == null ? "" : s);
        return p == null ? "" : p.replaceAll("[^\\x20-\\x7E]", "").trim();
    }

    /** 0 = not Bedwars (or the main lobby), 1 = waiting lobby before the game, 2 = in the game. */
    private static int where(Minecraft mc) {
        if (mc.theWorld == null) return 0;
        List<String> l = sidebar(mc);
        if (l.isEmpty() || !l.get(0).toUpperCase().contains("BED WARS")) return 0;
        for (String s : l) {
            if (s.startsWith("Players:") || s.contains("Waiting") || s.startsWith("Starting in")) return 1;
        }
        for (String s : l) {
            if (s.matches(".*\\b(Red|Blue|Green|Yellow|Aqua|White|Pink|Gray):.*")) return 2;
        }
        return 0;
    }

    private static int whereNow = 0;
    private static long whereAt = 0;
    private static Object whereWorld;

    /** Bed Wars: 0 = not in it, 1 = waiting lobby, 2 = playing. Checked at most once a second. */
    static int bedwarsState(Minecraft mc) { return whereCached(mc); }

    /** where(), but worked out at most once a second (reading the scoreboard every frame wastes FPS). */
    private static int whereCached(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - whereAt > 1000L || whereWorld != mc.theWorld) {
            whereNow = where(mc);
            whereAt = now;
            whereWorld = mc.theWorld;
        }
        return whereNow;
    }

    /** Your Hypixel key from the Stats Overlay ("" when none), for the other game overlays. */
    static String apiKey() {
        StatsOverlay m = (StatsOverlay) Registry.statsOverlay;
        return m == null ? "" : m.key();
    }

    private static List<String> sideCache = new ArrayList<String>(), sideRawCache = new ArrayList<String>();
    private static long sideAt = 0;
    private static Object sideWorld;

    /** The sidebar lines, plain text, worked out at most twice a second (title first). */
    static List<String> sidebarLines(Minecraft mc) { refreshSide(mc); return sideCache; }

    /** The same lines with their color codes kept (Bridge counts the colored goal dots). */
    static List<String> sidebarRaw(Minecraft mc) { refreshSide(mc); return sideRawCache; }

    private static void refreshSide(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - sideAt < 500L && sideWorld == mc.theWorld) return;
        sideAt = now;
        sideWorld = mc.theWorld;
        sideCache = mc.theWorld == null ? new ArrayList<String>() : sidebar(mc);
        List<String> raw = new ArrayList<String>();
        try {
            if (mc.theWorld != null) {
                Scoreboard sb = mc.theWorld.getScoreboard();
                ScoreObjective obj = sb.getObjectiveInDisplaySlot(1);
                if (obj != null) {
                    raw.add(obj.getDisplayName());
                    for (Score s : sb.getSortedScores(obj)) raw.add(ScorePlayerTeam.formatPlayerName(sb.getPlayersTeam(s.getPlayerName()), s.getPlayerName()));
                }
            }
        } catch (Throwable ignored) {}
        sideRawCache = raw;
    }

    private String key() {
        return shareKey().replaceAll("[^0-9a-fA-F-]", "");
    }

    private static String synced = null;   // the key both boxes had last time we looked

    /**
     * One Hypixel key for everything: the Stats Overlay box and the Name Tags box always hold the same key.
     * Whichever box you typed in last wins, and the other one is filled in to match.
     */
    static String shareKey() {
        Module s = Registry.statsOverlay, n = Registry.nametags;
        String a = s == null ? "" : s.getS("apikey").trim();
        String b = n == null ? "" : n.getS("apikey").trim();
        if (a.equals(b)) { synced = a; return a; }
        String use;
        if (synced == null) use = a.isEmpty() ? b : a;          // first look after starting the game
        else if (!b.equals(synced) && a.equals(synced)) use = b; // you changed the Name Tags box
        else use = a;                                            // you changed the Stats Overlay box
        if (s != null && !a.equals(use)) s.setOpt(s.opt("apikey"), use);
        if (n != null && !b.equals(use)) n.setOpt(n.opt("apikey"), use);
        synced = use;
        return use;
    }

    // ---------------------------------------------------------------- drawing

    private static final class Row {
        String name;
        int ping;
        Stats s;
    }

    @Override
    public void draw(Minecraft mc, boolean preview) {
        List<Row> rows = new ArrayList<Row>();
        String msg = null;
        if (preview) {
            rows = sample();
        } else {
            if (!getB("list")) { w = 0; h = 0; return; }
            int at = whereCached(mc);
            boolean tab = Keys.down(mc.gameSettings.keyBindPlayerList.getKeyCode()) && mc.currentScreen == null;   // works for mouse buttons too
            int when = getI("when");
            boolean show = at != 0 && (when == 2 || tab || (when == 0 && at == 1));
            if (!show) { w = 0; h = 0; return; }
            String key = key();
            if (key.isEmpty() && !tab) { w = 0; h = 0; return; }             // no key yet: only show the hint while holding Tab
            if (key.isEmpty()) msg = "Stats Overlay needs your own Hypixel key: open its settings and press Get my key";
            else if (problem.length() > 0) msg = "Stats Overlay: " + problem;
            for (NetworkPlayerInfo i : mc.getNetHandler().getPlayerInfoMap()) {
                if (i.getGameProfile() == null || i.getGameProfile().getId() == null) continue;
                UUID id = i.getGameProfile().getId();
                if (id.version() == 2) continue;                                     // Hypixel's fake tab entries (NPCs)
                Row r = new Row();
                r.name = mc.ingameGUI.getTabList().getPlayerName(i).trim();
                r.ping = i.getResponseTime();
                r.s = lookup(id, key);
                rows.add(r);
            }
            Collections.sort(rows, new Comparator<Row>() {
                public int compare(Row a, Row b) {
                    double ta = a.s == null ? -1 : a.s.threat(), tb = b.s == null ? -1 : b.s.threat();
                    return Double.compare(tb, ta);
                }
            });
            int max = (int) getF("max");
            if (rows.size() > max) rows = rows.subList(0, max);
        }

        HF f = font();
        boolean sh = getB("shadow");
        int tc = color();
        boolean cPing = getB("cping"), cWins = getB("cwins"), cBeds = getB("cbeds");
        // columns: star | name | FKDR | WLR | Finals | (Wins) | (Beds) | (Ping)
        List<String> head = new ArrayList<String>();
        head.add("§7Star"); head.add("§7Player"); head.add("§7FKDR"); head.add("§7WLR"); head.add("§7Finals");
        if (cWins) head.add("§7Wins");
        if (cBeds) head.add("§7Beds");
        if (cPing) head.add("§7Ping");
        List<List<String>> cells = new ArrayList<List<String>>();
        for (Row r : rows) {
            List<String> c = new ArrayList<String>();
            Stats s = r.s;
            String nm = r.name == null ? "?" : r.name;
            if (f.width(nm) > 110) nm = Minecraft.getMinecraft().fontRendererObj.trimStringToWidth(nm, 104) + "§r..";
            if (s == null) {
                c.add("§8..."); c.add(nm); c.add("§8..."); c.add("§8..."); c.add("§8...");
                if (cWins) c.add("§8...");
                if (cBeds) c.add("§8...");
            } else if (s.nicked) {
                c.add("§c§lNICK"); c.add(nm); c.add("§c?"); c.add("§c?"); c.add("§c?");
                if (cWins) c.add("§c?");
                if (cBeds) c.add("§c?");
            } else {
                c.add(s.star >= 0 ? Bedwars.format(s.star) : "§7[?]");
                c.add(nm);
                c.add(ratioColor(s.fkdr(), 1, 3, 5, 10, 20) + two(s.fkdr()));
                c.add(ratioColor(s.wlr(), 0.5, 1, 2, 4, 8) + two(s.wlr()));
                c.add(countColor(s.finals, 1000, 5000, 10000, 20000, 40000) + s.finals);
                if (cWins) c.add(countColor(s.wins, 300, 1500, 3000, 6000, 12000) + s.wins);
                if (cBeds) c.add(countColor(s.beds, 500, 2500, 5000, 10000, 20000) + s.beds);
            }
            if (cPing) c.add(r.ping <= 0 ? "§8?" : pingColor(r.ping) + r.ping + (getB("pingms") ? "ms" : ""));
            cells.add(c);
        }
        int cols = head.size();
        float[] cw = new float[cols];
        for (int i = 0; i < cols; i++) cw[i] = f.width(head.get(i));
        for (List<String> c : cells) for (int i = 0; i < cols; i++) cw[i] = Math.max(cw[i], f.width(c.get(i)));
        float gap = 8;
        float total = 0;
        for (float v : cw) total += v;
        total += gap * (cols - 1);
        float fh = f.height();
        int rowH = (int) fh + 3;
        float msgW = msg != null ? f.width(msg) : 0;
        w = (int) Math.max(total, msgW) + 10;
        h = 6 + rowH * (1 + Math.max(1, cells.size())) + (msg != null ? rowH : 0);
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        float y = 4;
        if (msg != null) { f.draw("§e" + msg, 5, y, tc, sh); y += rowH; }
        float x = 5;
        for (int i = 0; i < cols; i++) { f.draw(head.get(i), x, y, tc, sh); x += cw[i] + gap; }
        y += rowH;
        if (cells.isEmpty()) f.draw("§7Nobody here yet.", 5, y, tc, sh);
        for (List<String> c : cells) {
            x = 5;
            for (int i = 0; i < cols; i++) {
                String t = c.get(i);
                boolean right = i >= 2;                                     // numbers line up on the right of their column
                f.draw(t, right ? x + cw[i] - f.width(t) : x, y, tc, sh);
                x += cw[i] + gap;
            }
            y += rowH;
        }
    }

    private static String two(double v) {
        return v >= 100 ? String.valueOf((int) Math.round(v)) : String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    /** Gray, white, yellow, gold, red, pink as the number gets scarier. */
    private static String ratioColor(double v, double a, double b, double c, double d, double e) {
        return v < a ? "§7" : v < b ? "§f" : v < c ? "§e" : v < d ? "§6" : v < e ? "§c" : "§d";
    }

    private static String countColor(int v, int a, int b, int c, int d, int e) {
        return v < a ? "§7" : v < b ? "§f" : v < c ? "§e" : v < d ? "§6" : v < e ? "§c" : "§d";
    }

    static String pingColor(int ping) {
        return Palette.pingCode(ping);
    }

    private static List<Row> sample() {
        List<Row> l = new ArrayList<Row>();
        Object[][] d = {{"§6[MVP§c+§6] Herobrine", 1240, 9200, 610, 3100, 900, 31},
                {"§b[MVP] Alex", 412, 2100, 300, 820, 410, 58},
                {"§a[VIP] Steve", 96, 160, 140, 45, 60, 112}, {"§7Notch", 12, 8, 30, 3, 9, 240}};
        for (Object[] o : d) {
            Row r = new Row();
            r.name = (String) o[0];
            Stats s = new Stats();
            s.star = (Integer) o[1]; s.finals = (Integer) o[2]; s.finalDeaths = (Integer) o[3];
            s.wins = (Integer) o[4]; s.losses = (Integer) o[5];
            r.s = s;
            r.ping = (Integer) o[6];
            l.add(r);
        }
        Row nick = new Row();
        nick.name = "§7Sneaky_Nick";
        nick.s = new Stats();
        nick.s.nicked = true;
        nick.ping = 44;
        l.add(1, nick);
        return l;
    }

    // ---------------------------------------------------------------- asking Hypixel (one at a time, your own key)

    private static Stats lookup(UUID id, String key) {
        Stats s = cache.get(id);
        if (s != null && System.currentTimeMillis() - s.time < KEEP) return s;
        if (key.isEmpty()) return s;
        if (queue.size() < 40) queue.add(id);
        startWorker(key);
        return s;
    }

    private static synchronized void startWorker(final String key) {
        workerKey = key;
        if (worker != null && worker.isAlive()) return;
        worker = new Thread(new Runnable() {
            public void run() { work(); }
        }, "OpenClient-Stats");
        worker.setDaemon(true);
        worker.start();
    }

    private static volatile String workerKey = "";

    private static void work() {
        long idleSince = System.currentTimeMillis();
        while (true) {
            try {
                long now = System.currentTimeMillis();
                if (now < pauseUntil) { Thread.sleep(500); continue; }
                UUID next = null;
                synchronized (queue) {
                    if (!queue.isEmpty()) { next = queue.iterator().next(); queue.remove(next); }
                }
                if (next == null) {
                    if (now - idleSince > 60000L) return;                      // nothing to do for a minute: stop
                    Thread.sleep(300);
                    continue;
                }
                idleSince = now;
                Stats have = cache.get(next);
                if (have != null && now - have.time < KEEP) continue;
                fetch(next, workerKey);
                Thread.sleep(450);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static void fetch(UUID id, String key) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL("https://api.hypixel.net/v2/player?uuid=" + id.toString().replace("-", "")).openConnection();
            c.setConnectTimeout(6000);
            c.setReadTimeout(12000);
            c.setRequestProperty("API-Key", key);
            c.setRequestProperty("User-Agent", "OpenClient");
            int code = c.getResponseCode();
            // slow down before Hypixel has to tell us to
            try {
                int left = Integer.parseInt(c.getHeaderField("RateLimit-Remaining"));
                int reset = Integer.parseInt(c.getHeaderField("RateLimit-Reset"));
                if (left <= 2) pauseUntil = System.currentTimeMillis() + Math.max(1, reset) * 1000L;
            } catch (Exception ignored) {}
            if (code == 403) { problem = "your API key does not work. Quick keys run out after 3 days: press Get my key for one that never runs out"; pauseUntil = System.currentTimeMillis() + 60000L; return; }
            if (code == 429) { problem = "Hypixel says slow down, waiting a bit"; pauseUntil = System.currentTimeMillis() + 60000L; queue.add(id); return; }
            if (code != 200) { pauseUntil = System.currentTimeMillis() + 15000L; return; }
            problem = "";
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            JsonObject o = new JsonParser().parse(sb.toString()).getAsJsonObject();
            Stats s = new Stats();
            s.time = System.currentTimeMillis();
            if (!o.has("player") || o.get("player").isJsonNull()) {
                s.nicked = true;                                                  // no such player on Hypixel: a nick
            } else {
                JsonObject p = o.getAsJsonObject("player");
                JsonObject bw = null;
                try { bw = p.getAsJsonObject("stats").getAsJsonObject("Bedwars"); } catch (Exception ignored) {}
                if (bw != null) {
                    if (bw.has("Experience")) s.star = Bedwars.level(bw.get("Experience").getAsLong());
                    s.finals = num(bw, "final_kills_bedwars");
                    s.finalDeaths = num(bw, "final_deaths_bedwars");
                    s.wins = num(bw, "wins_bedwars");
                    s.losses = num(bw, "losses_bedwars");
                    s.beds = num(bw, "beds_broken_bedwars");
                } else s.star = 0;
            }
            cache.put(id, s);
        } catch (Exception e) {
            pauseUntil = System.currentTimeMillis() + 15000L;
        }
    }

    private static int num(JsonObject o, String k) {
        try { return o.has(k) ? o.get(k).getAsInt() : 0; } catch (Exception e) { return 0; }
    }

    // ---------------------------------------------------------------- tab list ping settings (used by TabPing)
    /** In Bedwars, holding Tab shows only our stats list: Minecraft / Hypixel's tab list is hidden completely. */
    static boolean hidesTab(Minecraft mc) {
        StatsOverlay m = (StatsOverlay) Registry.statsOverlay;
        if (m == null || !m.isOn() || !m.getB("list") || !m.getB("replacetab")) return false;
        return whereCached(mc) != 0;                              // in Bedwars ours always wins, key or not
    }

    private static final java.util.regex.Pattern HAS_STAR = java.util.regex.Pattern.compile("\\[\\d{1,4}[^\\]\\s]{0,2}\\]");

    /**
     * Lobby tab list: the player's Bed Wars star to put in front of their name, or "" if we don't know it.
     * With your key it comes from Hypixel (6 hour memory, a few at a time); without one only from what chat showed us.
     */
    static String lobbyStar(Minecraft mc, NetworkPlayerInfo info, String shownName) {
        StatsOverlay m = (StatsOverlay) Registry.statsOverlay;
        if (m == null || !m.isOn() || !m.getB("lobbystars") || info == null) return "";
        if (!QolMods.onHypixel(mc) || whereCached(mc) != 0) return "";      // Bed Wars games have the stats list instead
        com.mojang.authlib.GameProfile gp = info.getGameProfile();
        if (gp == null || gp.getId() == null || gp.getId().version() != 4) return "";   // NPCs and fake tab lines
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(shownName);
        if (plain != null && HAS_STAR.matcher(plain).find()) return "";     // Hypixel already shows a star there
        Stats s = lookup(gp.getId(), m.key());
        if (s != null && s.nicked) return "\u00a77[?] ";
        if (s != null && s.star >= 0) return Bedwars.format(s.star) + " ";
        int k = Bedwars.known(gp.getId());
        return k >= 0 ? Bedwars.format(k) + " " : "";
    }

    private static boolean tabHeld(Minecraft mc) {
        return mc.currentScreen == null && Keys.down(mc.gameSettings.keyBindPlayerList.getKeyCode());
    }

    /** While it stands in for the tab list, it sits in the middle at the top, exactly where the tab list would be. */
    @Override
    public int[] fixedPos(net.minecraft.client.gui.ScaledResolution sr, int bw, int bh) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!getB("center") || mc.theWorld == null || !tabHeld(mc) || !hidesTab(mc)) return null;
        return new int[]{(sr.getScaledWidth() - bw) / 2, getB("tabinfo") ? 11 : 10};
    }

    /** "FPS 240 | CPS 8 | Ping 31ms", centered right above the tab list while you hold Tab. */
    static void drawTabInfo(Minecraft mc) {
        StatsOverlay m = (StatsOverlay) Registry.statsOverlay;
        if (m == null || !m.isOn() || !m.getB("tabinfo") || mc.thePlayer == null || !tabHeld(mc)) return;
        boolean tabShows = hidesTab(mc) || !mc.isIntegratedServerRunning() || mc.thePlayer.sendQueue.getPlayerInfoMap().size() > 1;
        if (!tabShows) return;
        int ping = 0;
        NetworkPlayerInfo me = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        if (me != null) ping = me.getResponseTime();
        String s = "\u00a77FPS \u00a7f" + Minecraft.getDebugFPS()
                + "  \u00a78|  \u00a77CPS \u00a7f" + Elements.leftCps()
                + "  \u00a78|  \u00a77Ping " + (ping > 0 ? pingColor(ping) + ping + "ms" : "\u00a78?");
        net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
        net.minecraft.client.gui.FontRenderer fr = mc.fontRendererObj;
        int tw = fr.getStringWidth(s);
        int x = (sr.getScaledWidth() - tw) / 2;
        net.minecraft.client.gui.Gui.drawRect(x - 3, 0, x + tw + 3, 9, 0x80000000);
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        fr.drawStringWithShadow(s, x, 1, 0xFFFFFFFF);
        net.minecraft.client.renderer.GlStateManager.color(1f, 1f, 1f, 1f);
    }

    static boolean tabPingOn() {
        Module m = Registry.statsOverlay;
        return m != null && m.isOn() && m.getB("tabping");
    }
}
