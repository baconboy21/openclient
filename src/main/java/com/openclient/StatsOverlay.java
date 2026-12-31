package com.openclient;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;

import java.io.BufferedReader;
import java.io.InputStreamReader;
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
        int star = -1, finals, finalDeaths, wins, losses, beds, kills = -1, streak = -1;      // -1 = not known
        boolean nicked;
        long time;
        double fkdr() { return finals / (double) Math.max(1, finalDeaths); }
        double wlr() { return wins / (double) Math.max(1, losses); }
        double threat() { return nicked ? 1e9 : fkdr() * fkdr() * Math.max(1, star); }
    }

    private static final Map<UUID, Stats> cache = new ConcurrentHashMap<UUID, Stats>();
    private static final Set<UUID> queue = Collections.synchronizedSet(new LinkedHashSet<UUID>());         // people in your game: always first
    private static final Set<UUID> later = Collections.synchronizedSet(new LinkedHashSet<UUID>());         // stars in a lobby: only when there is room
    private static final long KEEP = 6L * 60L * 60L * 1000L;        // remember stats for 6 hours (Hypixel asks mods to cache)
    private static volatile String badKey = "";                       // which key was refused: a new one is tried right away
    private static volatile long keyBad = 0;                           // your key was refused: try again after this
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
        bool("chp", "Health column (while the game is on)", true);
        cycle("hpmode", "Health scale", new String[]{"20 (default, HP)", "10 (hearts)"}, 0);
        bool("cping", "Ping column", true);
        bool("cwins", "Wins column", true);
        bool("cbeds", "Beds broken column", false);
        num("max", "Most players shown", 4f, 24f, 1f, 16f);
        section("TAB LIST");
        bool("tabping", "Ping as a number in the tab list", true);
        bool("pingcolors", "Color the ping (green good, red bad)", true);
        bool("pingms", "Add \"ms\" after the ping (tab list and the Ping column)", false);
        bool("lobbystars", "Bed Wars stars in the tab list in lobbies", true);
        section("SETTINGS");
        textOptions();
        bgOptions();
        note = "Shows everyone in your Bedwars game with their star, FKDR (final kills per final death), WLR (wins per loss), "
                + "finals and wins. In 2s, 3s and 4s everyone is grouped by team with your team on top and your name first. In 1s it starts with you, then the teams next to you in Hypixel's color order. Nicked players show NICK. It needs YOUR OWN Hypixel API key: "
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
        int hp = -1;              // health out of 20, -1 = not known
        Stats s;
        boolean me;
        int team = -1;            // place in TEAMS, -1 = not known
    }

    // Hypixel's color order, which is also the order used for "who is next to me"
    private static final String[] TEAMS = {"Red", "Blue", "Green", "Yellow", "Aqua", "White", "Pink", "Gray"};
    private static final String CODES = "c9aebfd8";
    private static final Map<UUID, Integer> teams = new ConcurrentHashMap<UUID, Integer>();      // this game only, so somebody who died stays with their team
    private static Object teamsWorld;
    private static int biggest = 0;                                                            // most players seen in one team (1 = solo)

    /** The Bed Wars team from the color in front of a name in the tab list, or -1. */
    private static int teamOf(NetworkPlayerInfo i) {
        UUID id = i.getGameProfile().getId();
        ScorePlayerTeam t = i.getPlayerTeam();
        String p = t == null ? null : t.getColorPrefix();
        if (p != null) for (int k = 0; k + 1 < p.length(); k++) {
            if (p.charAt(k) != '\u00a7') continue;
            int n = CODES.indexOf(Character.toLowerCase(p.charAt(k + 1)));
            if (n >= 0) { teams.put(id, n); return n; }
        }
        Integer old = teams.get(id);
        return old == null ? -1 : old;
    }

    /** How many teams this game has: 4 in 3s and 4s, 8 in 1s and 2s (the sidebar lists them all). */
    private static int teamCount(Minecraft mc) {
        for (String l : sidebarLines(mc)) if (l.matches(".*\\b(Aqua|White|Pink|Gray):.*")) return 8;
        return 4;
    }

    /** 0 = your own team, then the team on each side of you, then the ones farther away. */
    private static int away(int team, int mine, int count) {
        if (team < 0) return 100;
        if (mine < 0 || mine >= count || team >= count) return 10 + team;
        int d = (team - mine + count) % count;
        return d == 0 ? 0 : d * 2 > count ? (count - d) * 2 : d * 2 + 1;
    }

    private static void sort(List<Row> rows, final int mine, final int count) {
        Collections.sort(rows, new Comparator<Row>() {
            public int compare(Row a, Row b) {
                int c = Integer.compare(away(a.team, mine, count), away(b.team, mine, count));
                if (c == 0 && a.me != b.me) return a.me ? -1 : 1;                 // you are always the first name
                return c != 0 ? c : Double.compare(b.s == null ? -1 : b.s.threat(), a.s == null ? -1 : a.s.threat());
            }
        });
    }

    /** Somebody's health out of 20, the way the server shows it in its own tab list or under their name. -1 = not known. */
    private static int health(Minecraft mc, String name, boolean me) {
        try {
            if (me) return (int) Math.ceil(mc.thePlayer.getHealth() + mc.thePlayer.getAbsorptionAmount());
            Scoreboard sb = mc.theWorld.getScoreboard();
            for (int slot = 0; slot <= 2; slot += 2) {                    // 0 = the tab list, 2 = under the name
                ScoreObjective o = sb.getObjectiveInDisplaySlot(slot);
                if (o != null && sb.entityHasObjective(name, o)) return Math.max(0, sb.getValueFromObjective(name, o).getScorePoints());
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    /** 20 or 9.5, green when full and red when low. */
    static String hpText(int hp, boolean hearts) {
        if (hp < 0) return "\u00a78-";
        String c = hp > 20 ? "\u00a76" : hp > 14 ? "\u00a7a" : hp > 9 ? "\u00a7e" : hp > 0 ? "\u00a7c" : "\u00a78";
        return c + (!hearts ? String.valueOf(hp) : hp % 2 == 0 ? String.valueOf(hp / 2) : hp / 2 + ".5");
    }

    /** The little red heart from Minecraft (half or empty when somebody is low). */
    private static void heart(Minecraft mc, float x, float y, float size, int hp) {
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.translate(x, y, 0f);
        net.minecraft.client.renderer.GlStateManager.scale(size / 9f, size / 9f, 1f);
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        net.minecraft.client.renderer.GlStateManager.color(1f, 1f, 1f, 1f);
        mc.getTextureManager().bindTexture(net.minecraft.client.gui.Gui.icons);
        net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(0, 0, 16, 0, 9, 9, 256f, 256f);
        if (hp > 0) net.minecraft.client.gui.Gui.drawModalRectWithCustomSizedTexture(0, 0, hp > 20 ? 160 : hp > 9 ? 52 : 61, 0, 9, 9, 256f, 256f);
        net.minecraft.client.renderer.GlStateManager.popMatrix();
    }

    @Override
    public void draw(Minecraft mc, boolean preview) {
        List<Row> rows = new ArrayList<Row>();
        String msg = null;
        boolean groups = false;
        int mine = -1;
        if (preview) {
            rows = sample();
            groups = true;
            mine = 1;
            sort(rows, mine, 4);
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
            int missing = 0;
            later.clear();                                                       // your game goes first
            if (teamsWorld != mc.theWorld || at != 2) { if (teamsWorld != mc.theWorld) queue.clear(); teamsWorld = mc.theWorld; teams.clear(); biggest = 0; }
            for (NetworkPlayerInfo i : mc.getNetHandler().getPlayerInfoMap()) {
                if (i.getGameProfile() == null || i.getGameProfile().getId() == null) continue;
                UUID id = i.getGameProfile().getId();
                if (id.version() == 2) continue;                                     // Hypixel's fake tab entries (NPCs)
                Row r = new Row();
                r.name = mc.ingameGUI.getTabList().getPlayerName(i).trim();
                r.ping = i.getResponseTime();
                r.s = lookup(id, key, true);
                if (r.s == null) missing++;
                r.me = mc.thePlayer != null && id.equals(mc.thePlayer.getUniqueID());
                if (at == 2) {
                    r.hp = health(mc, i.getGameProfile().getName(), r.me);
                    r.team = teamOf(i);
                    if (r.me) mine = r.team;
                }
                rows.add(r);
            }
            long wait = missing > 0 && !key.isEmpty() ? HypixelApi.wait(true) : 0;
            if (msg == null && wait > 1500L) msg = "The last " + missing + " load in " + (wait + 999L) / 1000L + "s";
            int[] size = new int[TEAMS.length];
            for (Row r : rows) if (r.team >= 0) biggest = Math.max(biggest, ++size[r.team]);
            groups = biggest > 1;
            sort(rows, mine, teamCount(mc));
            int max = (int) getF("max");
            if (rows.size() > max) rows = rows.subList(0, max);
        }

        HF f = font();
        boolean sh = getB("shadow");
        int tc = color();
        boolean cPing = getB("cping"), cWins = getB("cwins"), cBeds = getB("cbeds");
        boolean hearts = getI("hpmode") == 1, cHp = getB("chp") && (preview || whereNow == 2);
        // columns: star | name | (Health) | FKDR | WLR | Finals | (Wins) | (Beds) | (Ping)
        List<String> head = new ArrayList<String>();
        head.add("§7Star"); head.add("§7Player"); head.add("§7FKDR"); head.add("§7WLR"); head.add("§7Finals");
        if (cWins) head.add("§7Wins");
        if (cBeds) head.add("§7Beds");
        if (cPing) head.add("§7Ping");
        if (cHp) head.add(2, hearts ? "\u00a77Hearts" : "\u00a77HP");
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
            if (cHp) c.add(2, hpText(r.hp, hearts));
            cells.add(c);
        }
        int cols = head.size();
        float[] cw = new float[cols];
        for (int i = 0; i < cols; i++) cw[i] = f.width(head.get(i));
        for (List<String> c : cells) for (int i = 0; i < cols; i++) cw[i] = Math.max(cw[i], f.width(c.get(i)) + (cHp && i == 2 ? f.height() + 1 : 0));     // room for the heart
        float gap = 8;
        float total = 0;
        for (float v : cw) total += v;
        total += gap * (cols - 1);
        float fh = f.height();
        int rowH = (int) fh + 3;
        int heads = 0;
        if (groups) for (int i = 0; i < rows.size(); i++) if (i == 0 || rows.get(i).team != rows.get(i - 1).team) heads++;
        float msgW = msg != null ? f.width(msg) : 0;
        w = (int) Math.max(total, msgW) + 10;
        h = 6 + rowH * (1 + heads + Math.max(1, cells.size())) + (msg != null ? rowH : 0);
        int fullW = w, fullH = h;
        float fit = 1f;                                             // a full 4v4v4v4 never runs off the bottom of the screen
        if (!preview) fit = Math.min(1f, (new net.minecraft.client.gui.ScaledResolution(mc).getScaledHeight() - 14) / Math.max(0.1f, getF("scale")) / h);
        net.minecraft.client.renderer.GlStateManager.pushMatrix();
        net.minecraft.client.renderer.GlStateManager.scale(fit, fit, 1f);
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        float y = 4;
        if (msg != null) { f.draw("§e" + msg, 5, y, tc, sh); y += rowH; }
        float x = 5;
        for (int i = 0; i < cols; i++) { f.draw(head.get(i), x, y, tc, sh); x += cw[i] + gap; }
        y += rowH;
        if (cells.isEmpty()) f.draw("§7Nobody here yet.", 5, y, tc, sh);
        for (int n = 0; n < cells.size(); n++) {
            List<String> c = cells.get(n);
            int team = rows.get(n).team;
            if (groups && (n == 0 || team != rows.get(n - 1).team)) {
                f.draw(team < 0 ? "\u00a77\u00a7lNo team" : "\u00a7" + CODES.charAt(team) + "\u00a7l" + TEAMS[team], 5, y, tc, sh);
                y += rowH;
            }
            x = 5;
            for (int i = 0; i < cols; i++) {
                String t = c.get(i);
                boolean right = i >= 2;                                     // numbers line up on the right of their column
                float hw = cHp && i == 2 ? f.height() + 1 : 0;
                f.draw(t, right ? x + cw[i] - hw - f.width(t) : x, y, tc, sh);
                if (hw > 0) heart(mc, x + cw[i] - f.height(), y - 0.5f, f.height(), rows.get(n).hp);
                x += cw[i] + gap;
            }
            y += rowH;
        }
        net.minecraft.client.renderer.GlStateManager.popMatrix();
        w = Math.round(fullW * fit);
        h = Math.round(fullH * fit);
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
            r.hp = new int[]{20, 13, 7, 24}[l.size()];
            r.team = l.size() < 2 ? 1 : 0;
            l.add(r);
        }
        Row nick = new Row();
        nick.name = "§7Sneaky_Nick";
        nick.s = new Stats();
        nick.s.nicked = true;
        nick.ping = 44;
        nick.hp = 17;
        nick.team = 1;
        l.add(1, nick);
        return l;
    }

    // ---------------------------------------------------------------- asking Hypixel (one at a time, your own key)

    /** game: somebody in your game (goes first), otherwise a star in a lobby. Gives what we know right now. */
    /** Name Menu: one player you asked for, from the same memory. Null while it is on its way. */
    static Stats of(UUID id) { return id.version() != 4 ? null : lookup(id, apiKey(), true); }
    /** Why your key does not work, or nothing. */
    static String trouble() { return badKey.equals(apiKey()) ? problem : ""; }

    private static Stats lookup(UUID id, String key, boolean game) {
        load();
        Stats s = cache.get(id);
        if (s != null && System.currentTimeMillis() - s.time < KEEP) return s;
        if (key.isEmpty()) return s;
        Set<UUID> q = game ? queue : later;
        if (q.size() < 100) q.add(id);
        startWorker(key);
        return s;
    }

    /** Name tags: the star of somebody near you from the same memory (so nobody is asked about twice), or -1. */
    static int star(UUID id, String key) {
        if (id.version() != 4) return -1;                                      // NPCs
        Stats s = lookup(id, key, whereCached(Minecraft.getMinecraft()) != 0);
        return s == null || s.nicked ? -1 : s.star;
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

    private static UUID next(Set<UUID> q) {
        synchronized (q) {
            if (q.isEmpty()) return null;
            UUID id = q.iterator().next();
            q.remove(id);
            return id;
        }
    }

    private static void work() {
        long idleSince = System.currentTimeMillis();
        while (true) {
            try {
                long now = System.currentTimeMillis();
                boolean game = true;
                UUID id = null;
                if (now >= keyBad || !workerKey.equals(badKey)) {
                    if (HypixelApi.allowed(true)) id = next(queue);
                    if (id == null && queue.isEmpty() && HypixelApi.allowed(false)) { game = false; id = next(later); }
                }
                if (id == null) {
                    save();
                    if (queue.isEmpty() && now - idleSince > 60000L) return;       // nothing to do for a minute: stop
                    Thread.sleep(150);
                    continue;
                }
                idleSince = now;
                Stats have = cache.get(id);
                if (have != null && now - have.time < KEEP) continue;
                fetch(id, workerKey, game);
                Thread.sleep(game ? 40 : 450);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static void fetch(UUID id, String key, boolean game) {
        try {
            HypixelApi.Answer a = HypixelApi.player(id, key);
            if (a.code == 403) { problem = "your API key does not work. Quick keys run out after 3 days: press Get my key for one that never runs out"; badKey = key; keyBad = System.currentTimeMillis() + 60000L; return; }
            if (a.code != 200) {
                if (a.code != 429) HypixelApi.rest(4000L);
                if (game) queue.add(id);                                          // again as soon as we may
                return;
            }
            problem = "";
            JsonObject o = a.json;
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
                    s.kills = num(bw, "kills_bedwars");
                    if (bw.has("winstreak")) s.streak = num(bw, "winstreak");              // players can hide it
                } else s.star = 0;
            }
            cache.put(id, s);
            changed = true;
        } catch (Exception e) {
            HypixelApi.rest(4000L);
            if (game) queue.add(id);
        }
    }

    // ---------------------------------------------------------------- remembered between starts, so people you met in the last hours load right away
    private static volatile boolean changed = false;
    private static boolean loaded = false;
    private static long savedAt = 0;

    private static java.io.File file() { return new java.io.File(Minecraft.getMinecraft().mcDataDir, "openclient/stats-memory.txt"); }

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            java.io.File f = file();
            if (!f.exists()) return;
            BufferedReader r = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
            String line;
            long now = System.currentTimeMillis();
            while ((line = r.readLine()) != null) {
                try {
                    String[] p = line.split(" ");
                    Stats s = new Stats();
                    s.time = Long.parseLong(p[1]);
                    if (now - s.time > KEEP || s.time > now) continue;
                    s.nicked = p[2].equals("1");
                    s.star = Integer.parseInt(p[3]); s.finals = Integer.parseInt(p[4]); s.finalDeaths = Integer.parseInt(p[5]);
                    s.wins = Integer.parseInt(p[6]); s.losses = Integer.parseInt(p[7]); s.beds = Integer.parseInt(p[8]);
                    if (p.length > 10) { s.kills = Integer.parseInt(p[9]); s.streak = Integer.parseInt(p[10]); }
                    UUID id = UUID.fromString(p[0]);
                    if (!cache.containsKey(id)) cache.put(id, s);
                } catch (Exception ignored) {}
            }
            r.close();
        } catch (Exception ignored) {}
    }

    private static void save() {
        long now = System.currentTimeMillis();
        if (!changed || now - savedAt < 15000L) return;
        changed = false;
        savedAt = now;
        try {
            java.io.File f = file();
            f.getParentFile().mkdirs();
            java.io.PrintWriter w = new java.io.PrintWriter(f, "UTF-8");
            for (Map.Entry<UUID, Stats> e : cache.entrySet()) {
                Stats s = e.getValue();
                if (now - s.time > KEEP) continue;
                w.println(e.getKey() + " " + s.time + " " + (s.nicked ? 1 : 0) + " " + s.star + " " + s.finals + " " + s.finalDeaths + " " + s.wins + " " + s.losses + " " + s.beds + " " + s.kills + " " + s.streak);
            }
            w.close();
        } catch (Exception ignored) {}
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
        Stats s = lookup(gp.getId(), m.key(), false);
        if (s != null && s.nicked) return "\u00a77[?] ";
        if (s != null && s.star >= 0) return Bedwars.format(s.star) + " ";
        int k = Bedwars.known(gp.getId());
        return k >= 0 ? Bedwars.format(k) + " " : "";
    }

    private static String wideFor = "";
    private static float wide = 0f;

    /** How wide the example list in Edit HUD is. You place that one, but the real list can be narrower or wider. */
    private float exampleWidth(Minecraft mc) {
        String k = getB("cping") + "" + getB("cwins") + getB("cbeds") + getB("bold") + getB("pingms");
        if (!k.equals(wideFor)) {
            wideFor = k;
            int ow = w, oh = h;
            net.minecraft.client.renderer.GlStateManager.colorMask(false, false, false, false);
            try { draw(mc, true); wide = w; } finally { net.minecraft.client.renderer.GlStateManager.colorMask(true, true, true, true); w = ow; h = oh; }
        }
        return wide * scale();
    }

    /** Your own place, with Tab too. In the middle it stays in the middle, however wide the list gets. */
    @Override
    public int[] fixedPos(net.minecraft.client.gui.ScaledResolution sr, int bw, int bh) {
        Minecraft mc = Minecraft.getMinecraft();
        int sw = sr.getScaledWidth();
        if (Settings.getStr(id + ".x", null) == null) return new int[]{(sw - bw) / 2, 10};               // never moved: the middle at the top
        if (mc.currentScreen instanceof HudEditor) return null;                                           // here you see the example itself
        int x = (int) (getX() * sw), y = Math.min((int) (getY() * sr.getScaledHeight()), Math.max(2, sr.getScaledHeight() - bh - 2));     // a long list moves up a bit so it all fits
        float ex = exampleWidth(mc), mid = x + ex / 2f;
        if (Math.abs(mid - sw / 2f) <= sw * 0.04f) x = (sw - bw) / 2;
        else if (mid > sw * 0.6f) x = Math.round(x + ex - bw);                                             // on the right side: the right edge stays
        return new int[]{Math.max(2, Math.min(sw - bw - 2, x)), y};
    }

    static boolean tabPingOn() {
        Module m = Registry.statsOverlay;
        return m != null && m.isOn() && m.getB("tabping");
    }
}
