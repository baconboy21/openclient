package com.openclient;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.openclient.compat.EnumChatFormatting;
import com.openclient.compat.FontRenderer;
import com.openclient.compat.Gui;
import com.openclient.compat.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * Hypixel Skyblock mods: Health and Mana Bars, Item Prices, Slayer Timer and Dungeon Timer.
 * They only read what the server already shows you (the line above the hotbar, the scoreboard, chat and name tags).
 * Item Prices also asks Hypixel's own public price list (api.hypixel.net). Nothing about you is sent.
 */
public final class SkyblockMods {
    private SkyblockMods() {}

    private static boolean on(Module m) { return m != null && m.isOn(); }

    private static boolean onSky = false;
    /** The scoreboard on the right, plain text without colors, from top to bottom. */
    private static List<String> board = new ArrayList<String>();
    /** Only for the test: act like this is Hypixel. */
    static boolean pretend = false;

    /** True while you are in Hypixel Skyblock. */
    public static boolean onSkyblock() { return onSky; }

    private static String clean(String s) {
        String p = EnumChatFormatting.getTextWithoutFormattingCodes(s == null ? "" : s);
        return p == null ? "" : p;
    }

    /** Only letters, numbers and normal signs: Hypixel hides little pictures inside its scoreboard lines. */
    private static String ascii(String s) {
        String p = clean(s);
        StringBuilder b = new StringBuilder(p.length());
        for (int i = 0; i < p.length(); i++) { char c = p.charAt(i); if (c >= 32 && c < 127) b.append(c); }
        return b.toString().trim();
    }

    private static void readBoard() {
        List<String[]> sb = pretend || QolMods.onHypixel() ? G.sidebar() : null;
        boolean was = onSky;
        String title = sb == null || sb.isEmpty() ? "" : ascii(sb.get(0)[0]).toUpperCase(Locale.ROOT);
        onSky = title.contains("SKYBLOCK") || title.contains("SKIBLOCK");
        List<String> l = new ArrayList<String>();
        if (onSky) for (int i = 1; i < sb.size(); i++) l.add(ascii(sb.get(i)[0]));
        board = l;
        if (was && !onSky) { hp = mana = def = -1; resetSlayer(); resetDungeon(); }
    }

    static String time(long ms) {
        long s = Math.max(0, ms) / 1000;
        return s >= 3600 ? (s / 3600) + "h " + (s % 3600 / 60) + "m " + (s % 60) + "s" : s >= 60 ? (s / 60) + "m " + (s % 60) + "s" : s + "s";
    }

    private static long num(String s) {
        try { return Long.parseLong(s.replace(",", "")); } catch (NumberFormatException e) { return -1; }
    }

    // ------------------------------------------------------------------ Health and Mana Bars

    private static long hp = -1, hpMax = 1, mana = -1, manaMax = 1, over = 0, def = -1;
    private static float hpShown = 1f, manaShown = 1f;
    private static long barFrame = 0L;

    // Hypixel uses the old signs (heart, flower, pencil) or its own small pictures (private letters) for them
    private static final Pattern HEALTH = Pattern.compile("([\\d,]+)/([\\d,]+)\\s?[\u2764\uE010](?:\\+[\\d,]+[\u2581-\u2588])?");
    private static final Pattern MANA = Pattern.compile("([\\d,]+)/([\\d,]+)[\u270E\uE003](?:\\s?Mana)?(?:\\s?([\\d,]+)[\u02AC\uE017])?");
    private static final Pattern DEF = Pattern.compile("([\\d,]+)[\u2748\uE008](?:\\s?Defense)?");

    private static void readBar(String p) {
        Matcher m = HEALTH.matcher(p);
        if (m.find()) { long a = num(m.group(1)), b = num(m.group(2)); if (a >= 0 && b > 0) { hp = a; hpMax = b; } }
        m = DEF.matcher(p);
        def = m.find() ? num(m.group(1)) : def;
        m = MANA.matcher(p);
        if (m.find()) {
            long a = num(m.group(1)), b = num(m.group(2));
            if (a >= 0 && b > 0) { mana = a; manaMax = b; over = m.group(3) == null ? 0 : Math.max(0, num(m.group(3))); }
        }
    }

    /** The line above the hotbar: takes out the parts our bars already show. Colors and pictures of the rest stay. */
    public static Component modify(Component msg, boolean overlay) {
        if (!overlay || msg == null || !onSky) return msg;
        String raw = msg.getString();
        boolean bars = on(Registry.skyBars);
        if (!bars) return msg;
        if (raw.indexOf('\u00A7') >= 0) msg = unfold(msg);          // old color codes inside the text: make them real colors first
        String p = msg.getString();
        readBar(p);
        if (!Registry.skyBars.getB("hidetext")) return msg;
        boolean[] cut = new boolean[p.length()];
        boolean any = false;
        List<Pattern> ps = new ArrayList<Pattern>();
        if (Registry.skyBars.getB("health")) ps.add(HEALTH);
        if (Registry.skyBars.getB("mana")) ps.add(MANA);
        if (Registry.skyBars.getB("defense")) ps.add(DEF);
        for (Pattern q : ps) {
            Matcher m = q.matcher(p);
            while (m.find()) { any = true; for (int i = m.start(); i < m.end(); i++) cut[i] = true; }
        }
        if (!any) return msg;
        // spaces that are left over at the start, the end, or in a long row
        int run = 0; boolean seen = false;
        for (int i = 0; i < cut.length; i++) {
            if (cut[i]) continue;
            if (p.charAt(i) == ' ') { run++; if (!seen || run > 5) cut[i] = true; }
            else { run = 0; seen = true; }
        }
        for (int i = cut.length - 1; i >= 0; i--) { if (cut[i]) continue; if (p.charAt(i) == ' ') cut[i] = true; else break; }
        final MutableComponent out = Component.empty();
        final int[] at = {0};
        msg.visit((Style st, String part) -> {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < part.length(); i++) if (!cut[at[0] + i]) b.append(part.charAt(i));
            at[0] += part.length();
            if (b.length() > 0) out.append(Component.literal(b.toString()).setStyle(st));
            return Optional.empty();
        }, Optional.empty(), Style.EMPTY);
        return out;
    }

    /** Text with old color codes in it, turned into real colored pieces. */
    private static Component unfold(Component c) {
        final MutableComponent out = Component.empty();
        c.visit((Style st, String part) -> {
            Style now = st;
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < part.length(); i++) {
                char ch = part.charAt(i);
                if (ch == '\u00A7' && i + 1 < part.length()) {
                    net.minecraft.ChatFormatting f = net.minecraft.ChatFormatting.getByCode(part.charAt(++i));
                    if (b.length() > 0) { out.append(Component.literal(b.toString()).setStyle(now)); b.setLength(0); }
                    if (f != null) now = now.applyLegacyFormat(f);
                } else b.append(ch);
            }
            if (b.length() > 0) out.append(Component.literal(b.toString()).setStyle(now));
            return Optional.empty();
        }, Optional.empty(), Style.EMPTY);
        return out;
    }

    public static class BarsHud extends HudElement {
        public BarsHud() {
            super("skybars", "Health and Mana Bars", false, 0.40f, 0.54f);
            cat("Server");
            bool("health", "Show the health bar", true);
            bool("mana", "Show the mana bar", true);
            bool("defense", "Show your defense", true);
            bool("numbers", "Show the numbers", true);
            bool("hidetext", "Hide those numbers above the hotbar", true);
            num("length", "How long the bars are", 60f, 200f, 5f, 110f);
            num("low", "Health bar blinks below (%)", 0f, 60f, 5f, 25f);
            section("COLOR");
            col("hpcol", "Health color", 0xE5383B);
            col("manacol", "Mana color", 0x3A86FF);
            col("overcol", "Extra mana color", 0x2EC4B6);
            section("SETTINGS");
            note = "Only in Hypixel Skyblock. Turns the health, defense and mana numbers above your hotbar into bars you can move and recolor. Golden health is the extra health you get from some items.";
        }

        /** In the middle of the screen at every size, until you drag it somewhere else. */
        @Override
        public float getX() {
            if (Settings.getStr(id + ".x", null) != null) return super.getX();
            float sw = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth();
            return Math.max(0f, (1f - getF("length") * scale() / Math.max(1f, sw)) / 2f);
        }

        public void draw(Minecraft mc, boolean preview) {
            boolean live = onSky && hp >= 0;
            if (!live && !preview) { w = 0; h = 0; return; }
            long a = live ? hp : 1240, am = live ? hpMax : 1600, b = live && mana >= 0 ? mana : 420, bm = live && mana >= 0 ? manaMax : 600, ov = live ? over : 0, d = live ? def : 312;
            int len = Math.round(getF("length")), y = 0;
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - barFrame) / 1e9f), k = 1f - (float) Math.exp(-dt * 10f);
            barFrame = now;
            hpShown += (Math.min(1f, a / (float) am) - hpShown) * k;
            manaShown += (Math.min(1f, b / (float) bm) - manaShown) * k;
            FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
            if (getB("health")) {
                int col = 0xFF000000 | color("hpcol");
                boolean low = a * 100f / am < getF("low");
                if (low && (System.currentTimeMillis() / 250) % 2 == 0) col = 0xFFFFFFFF;
                if (a > am) col = 0xFFFFC533;                              // extra (golden) health
                bar(fr, 0, y, len, hpShown, 0f, col, 0, getB("numbers") ? String.format(Locale.US, "%,d / %,d", a, am) : null);
                y += 13;
            }
            if (getB("mana")) {
                bar(fr, 0, y, len, manaShown, ov > 0 ? Math.min(1f, ov / (float) bm) : 0f, 0xFF000000 | color("manacol"), 0xFF000000 | color("overcol"),
                        getB("numbers") ? String.format(Locale.US, "%,d / %,d", b, bm) + (ov > 0 ? String.format(Locale.US, " +%,d", ov) : "") : null);
                y += 13;
            }
            if (getB("defense") && d >= 0) {
                String s = String.format(Locale.US, "Defense: %,d", d);
                fr.drawString(s, (len - fr.getStringWidth(s)) / 2f, y + 1, 0xFF55FF55, true);
                y += 11;
            }
            w = len;
            h = Math.max(10, y - 1);
        }

        private void bar(FontRenderer fr, int x, int y, int len, float f, float f2, int col, int col2, String text) {
            if (getB("bg")) Ui.round(x, y, len, 11, 3f, 0xB0101014);
            float in = len - 2;
            if (f > 0.01f) Ui.round(x + 1, y + 1, Math.max(4f, in * f), 9, 2.5f, col);
            if (f2 > 0f) Ui.round(x + 1, y + 7, Math.max(4f, in * f2), 3, 1.2f, col2);
            if (text != null) fr.drawString(text, x + (len - fr.getStringWidth(text)) / 2f, y + 2, 0xFFFFFFFF, true);
        }
    }

    // ------------------------------------------------------------------ Item Prices

    /** Item name on Hypixel -> {what you pay to buy one right now, what you get for selling one right now}. */
    private static volatile Map<String, double[]> bazaar = new HashMap<String, double[]>();
    private static volatile Map<String, Double> npc = new HashMap<String, Double>();
    private static volatile boolean loading = false;
    private static long bazaarAt = 0L, npcAt = 0L;

    static void pricesForTest(String id, double buy, double sell, double shop) {
        Map<String, double[]> m = new HashMap<String, double[]>(bazaar); m.put(id, new double[]{buy, sell}); bazaar = m;
        Map<String, Double> n = new HashMap<String, Double>(npc); n.put(id, shop); npc = n;
    }
    static int priceCount() { return bazaar.size() * 10000 + npc.size(); }

    private static JsonReader ask(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "OpenClient");
        c.setRequestProperty("Accept-Encoding", "gzip");
        if (c.getResponseCode() != 200) throw new java.io.IOException("Hypixel said " + c.getResponseCode());
        InputStream in = c.getInputStream();
        if ("gzip".equalsIgnoreCase(c.getContentEncoding())) in = new GZIPInputStream(in);
        return new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    /** The bazaar list is big, so it is read piece by piece and only the two prices are kept. */
    private static Map<String, double[]> loadBazaar() throws Exception {
        Map<String, double[]> out = new HashMap<String, double[]>();
        try (JsonReader r = ask("https://api.hypixel.net/v2/skyblock/bazaar")) {
            r.beginObject();
            while (r.hasNext()) {
                if (!"products".equals(r.nextName())) { r.skipValue(); continue; }
                r.beginObject();
                while (r.hasNext()) {
                    String id = r.nextName();
                    double buy = 0, sell = 0;
                    r.beginObject();
                    while (r.hasNext()) {
                        if (!"quick_status".equals(r.nextName())) { r.skipValue(); continue; }
                        r.beginObject();
                        while (r.hasNext()) {
                            String n = r.nextName();
                            if ("buyPrice".equals(n)) buy = r.nextDouble();
                            else if ("sellPrice".equals(n)) sell = r.nextDouble();
                            else r.skipValue();
                        }
                        r.endObject();
                    }
                    r.endObject();
                    out.put(id, new double[]{buy, sell});
                }
                r.endObject();
            }
            r.endObject();
        }
        return out;
    }

    private static Map<String, Double> loadNpc() throws Exception {
        Map<String, Double> out = new HashMap<String, Double>();
        try (JsonReader r = ask("https://api.hypixel.net/v2/resources/skyblock/items")) {
            r.beginObject();
            while (r.hasNext()) {
                if (!"items".equals(r.nextName())) { r.skipValue(); continue; }
                r.beginArray();
                while (r.hasNext()) {
                    String id = null;
                    double v = -1;
                    r.beginObject();
                    while (r.hasNext()) {
                        String n = r.nextName();
                        if ("id".equals(n) && r.peek() == JsonToken.STRING) id = r.nextString();
                        else if ("npc_sell_price".equals(n) && r.peek() == JsonToken.NUMBER) v = r.nextDouble();
                        else r.skipValue();
                    }
                    r.endObject();
                    if (id != null && v > 0) out.put(id, v);
                }
                r.endArray();
            }
            r.endObject();
        }
        return out;
    }

    /** Asks for fresh prices every 2 minutes, only while you are in Skyblock with Item Prices on. */
    private static void prices() {
        long now = System.currentTimeMillis();
        final boolean b = Registry.skyPrices.getB("bazaar") && now - bazaarAt > 120000L;
        final boolean n = Registry.skyPrices.getB("npc") && npc.isEmpty() && now - npcAt > 120000L;
        if (loading || !(b || n)) return;
        loading = true;
        if (b) bazaarAt = now;
        if (n) npcAt = now;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    if (b) try { bazaar = loadBazaar(); } catch (Throwable e) { System.out.println("[OpenClient] no bazaar prices: " + e); }
                    if (n) try { npc = loadNpc(); } catch (Throwable e) { System.out.println("[OpenClient] no shop prices: " + e); }
                } finally { loading = false; }
            }
        }, "OpenClient Skyblock prices");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** Hypixel's own name for an item, the way its price list writes it. Null when it isn't a Skyblock item. */
    static String skyId(ItemStack st) {
        net.minecraft.world.item.component.CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        if (cd == null || cd.isEmpty()) return null;
        CompoundTag t = cd.copyTag();
        String id = t.getStringOr("id", "");
        if (id.isEmpty()) { t = t.getCompoundOrEmpty("ExtraAttributes"); id = t.getStringOr("id", ""); }
        if (id.isEmpty()) return null;
        if (id.equals("ENCHANTED_BOOK")) {
            CompoundTag e = t.getCompoundOrEmpty("enchantments");
            if (e.keySet().size() != 1) return id;                     // more than one on the book: no single price
            String k = e.keySet().iterator().next();
            return "ENCHANTMENT_" + k.toUpperCase(Locale.ROOT) + "_" + e.getIntOr(k, 1);
        }
        return id.replace(':', '-').equals(id) ? id : bazaar.containsKey(id) ? id : id.replace(':', '-');
    }

    private static String coins(double v) {
        return v >= 100000 ? DonutMods.fmt(v) : v >= 100 ? String.format(Locale.US, "%,.0f", v) : String.format(Locale.US, "%,.1f", v);
    }

    private static Component line(String label, double each, int count) {
        return Component.literal("\u00A77" + label + ": \u00A76" + coins(each * count) + " coins" + (count > 1 ? " \u00A78(" + coins(each) + " each)" : ""));
    }

    public static void tooltip(ItemStack st, List<Component> lines) {
        Module m = Registry.skyPrices;
        if (!on(m) || !onSky || st.isEmpty()) return;
        String id = skyId(st);
        if (id == null) return;
        int n = st.getCount();
        double[] b = m.getB("bazaar") ? bazaar.get(id) : null;
        Double s = m.getB("npc") ? npc.get(id) : null;
        if (b == null && s == null) return;
        lines.add(Component.empty());
        if (b != null && b[0] > 0) lines.add(line("Bazaar buy", b[0], n));
        if (b != null && b[1] > 0) lines.add(line("Bazaar sell", b[1], n));
        if (s != null) lines.add(line("Shop sell", s, n));
    }

    // ------------------------------------------------------------------ Slayer Timer

    private static final Pattern BOSS = Pattern.compile("(Revenant Horror|Atoned Horror|Tarantula Broodfather|Conjoined Brood|Sven Packmaster|Voidgloom Seraph|Inferno Demonlord|Riftstalker Bloodfiend|Bloodfiend)(?:\\s+(V|IV|III|II|I))?");
    private static final Pattern BOSS_HP = Pattern.compile("([\\d.,]+[kKmMbB]?)[\u2764\uE010]");
    private static String quest = null, questLeft = null, bossHp = null;
    private static long questAt = 0L, bossAt = 0L, lastKill = 0L, bestKill = 0L, doneAt = 0L;
    private static int kills = 0;

    private static void resetSlayer() { quest = questLeft = bossHp = null; questAt = bossAt = doneAt = 0L; }

    private static void slayerTick(net.minecraft.client.Minecraft mc) {
        String q = null, left = null;
        boolean boss = false, slain = false;
        for (int i = 0; i < board.size(); i++) {
            String l = board.get(i);
            Matcher m = BOSS.matcher(l);
            if (m.find() && i > 0 && board.get(i - 1).contains("Slayer Quest")) {
                q = m.group();
                if (i + 1 < board.size()) {
                    left = board.get(i + 1);
                    boss = left.contains("Slay the boss");
                    slain = left.contains("Boss slain");
                }
            }
        }
        long now = System.currentTimeMillis();
        if (q == null) { if (quest != null && now - doneAt > 5000L) resetSlayer(); return; }
        if (!q.equals(quest)) { quest = q; questAt = now; bossAt = 0L; }
        questLeft = boss || slain ? null : left;
        if (boss && bossAt == 0L && now - doneAt > 3000L) {
            bossAt = now;
            if (Registry.skySlayer.getB("sound")) KillAudio.pling(1f, 0.8f);
        }
        if (slain) killed();
        bossHp = null;
        if (bossAt != 0L && Registry.skySlayer.getB("hp") && mc.level != null) {
            String me = "Spawned by: " + mc.getUser().getName();
            ArmorStand mine = null;
            List<ArmorStand> near = mc.level.getEntitiesOfClass(ArmorStand.class, mc.player.getBoundingBox().inflate(40));
            for (ArmorStand a : near) if (a.hasCustomName() && clean(a.getCustomName().getString()).contains(me)) { mine = a; break; }
            if (mine != null) for (ArmorStand a : near) {
                if (!a.hasCustomName() || a.distanceToSqr(mine) > 6) continue;
                String t = clean(a.getCustomName().getString());
                Matcher m = BOSS_HP.matcher(t);
                if (BOSS.matcher(t).find() && m.find()) { bossHp = m.group(1); break; }
            }
        }
    }

    private static void killed() {
        if (bossAt == 0L) return;
        long now = System.currentTimeMillis();
        lastKill = now - bossAt;
        if (bestKill == 0L || lastKill < bestKill) bestKill = lastKill;
        kills++;
        doneAt = now;
        bossAt = 0L;
        questAt = now;
        bossHp = null;
        if (Registry.skySlayer.getB("chat")) Minecraft.getMinecraft().addChat("\u00A7b[OpenClient] \u00A7fBoss killed in \u00A7a" + exact(lastKill) + (lastKill == bestKill && kills > 1 ? " \u00A76(your best!)" : ""));
    }

    private static String exact(long ms) { return ms >= 60000 ? (ms / 60000) + "m " + String.format(Locale.US, "%.1fs", ms % 60000 / 1000.0) : String.format(Locale.US, "%.1fs", ms / 1000.0); }

    public static class SlayerHud extends TextHud {
        public SlayerHud() {
            super("skyslayer", "Slayer Timer", false, 0.01f, 0.48f);
            cat("Server");
            bool("hp", "Show your boss's health", true);
            bool("last", "Show your last and best kill", true);
            bool("count", "Show bosses killed", true);
            bool("sound", "Play a sound when the boss spawns", true);
            bool("chat", "Write the kill time in chat", true);
            action("reset", "Start counting again", "Reset", new Runnable() { public void run() { kills = 0; lastKill = bestKill = 0L; } });
            note = "Only in Hypixel Skyblock. Shows how long your slayer quest takes, starts a clock when your boss spawns, and tells you how fast you killed it.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            List<String> l = new ArrayList<String>();
            if (preview && (!onSky || quest == null)) {
                l.add("\u00A7cRevenant Horror IV");
                l.add("Boss: \u00A7e12.4s");
                if (getB("hp")) l.add("Health: \u00A7c1.2M");
                if (getB("last")) l.add("Last: 24.1s \u00A77(best 19.8s)");
                if (getB("count")) l.add("Killed: 7");
                return l;
            }
            if (!onSky || quest == null) return l;
            long now = System.currentTimeMillis();
            l.add("\u00A7c" + quest);
            if (bossAt != 0L) {
                l.add("Boss: \u00A7e" + exact(now - bossAt));
                if (getB("hp") && bossHp != null) l.add("Health: \u00A7c" + bossHp);
            } else {
                l.add("Quest: \u00A7e" + time(now - questAt));
                if (questLeft != null && questLeft.contains("/")) l.add(questLeft);
            }
            if (getB("last") && lastKill > 0) l.add("Last: " + exact(lastKill) + " \u00A77(best " + exact(bestKill) + ")");
            if (getB("count") && kills > 0) l.add("Killed: " + kills);
            return l;
        }
    }

    // ------------------------------------------------------------------ Dungeon Timer

    private static final Pattern FLOOR = Pattern.compile("The Catacombs \\(([A-Z]\\d?)\\)");
    private static final Pattern CLEARED = Pattern.compile("Cleared: (\\d+)%");
    private static final Pattern ELAPSED = Pattern.compile("Time Elapsed: (?:(\\d+)h ?)?(?:(\\d+)m ?)?(\\d+)s");
    private static final Pattern SECRETS = Pattern.compile("Secrets Found: ([\\d.]+%?)");
    private static final Pattern CRYPTS = Pattern.compile("Crypts: (\\d+)");
    private static final Pattern DEATHS = Pattern.compile("Team Deaths: (\\d+)");
    private static String floor = null, secrets = null, crypts = null, deaths = null;
    private static int cleared = -1;
    private static long runAt = 0L, bloodOpen = 0L, bloodDone = 0L, bossIn = 0L, runEnd = 0L;

    private static void resetDungeon() {
        floor = secrets = crypts = deaths = null; cleared = -1;
        runAt = bloodOpen = bloodDone = bossIn = runEnd = 0L;
    }

    private static void dungeonTick() {
        String f = null;
        for (String l : board) {
            Matcher m = FLOOR.matcher(l);
            if (m.find()) f = m.group(1);
            m = CLEARED.matcher(l);
            if (m.find()) cleared = Integer.parseInt(m.group(1));
            m = ELAPSED.matcher(l);
            if (m.find() && runEnd == 0L) {                         // the game's own clock: also right when you join late
                long s = (m.group(1) == null ? 0 : Long.parseLong(m.group(1)) * 3600) + (m.group(2) == null ? 0 : Long.parseLong(m.group(2)) * 60) + Long.parseLong(m.group(3));
                long real = System.currentTimeMillis() - s * 1000L;
                if (s > 0 && (runAt == 0L || Math.abs(real - runAt) > 2500L)) runAt = real;
            }
        }
        if (f == null) { if (floor != null) resetDungeon(); return; }
        if (!f.equals(floor)) { long keep = runAt; resetDungeon(); floor = f; runAt = keep; }
        for (net.minecraft.client.multiplayer.PlayerInfo i : G.tabPlayers()) {
            if (i.getTabListDisplayName() == null) continue;
            String t = ascii(i.getTabListDisplayName().getString());
            Matcher m = SECRETS.matcher(t);
            if (m.find()) { if (secrets == null || m.group(1).endsWith("%")) secrets = m.group(1); }
            m = CRYPTS.matcher(t);
            if (m.find()) crypts = m.group(1);
            m = DEATHS.matcher(t);
            if (m.find()) deaths = m.group(1);
        }
    }

    private static void dungeonChat(String p) {
        long now = System.currentTimeMillis();
        if (p.startsWith("Starting in 1 second")) { String f = floor; resetDungeon(); floor = f; runAt = now + 1000L; return; }
        if (floor == null || runAt == 0L) return;
        if (bloodOpen == 0L && (p.contains("The BLOOD DOOR has been opened") || p.startsWith("[BOSS] The Watcher:"))) bloodOpen = now;
        else if (bloodDone == 0L && p.startsWith("[BOSS] The Watcher: You have proven yourself")) bloodDone = now;
        else if (bossIn == 0L && p.startsWith("[BOSS] ") && !p.startsWith("[BOSS] The Watcher")) { bossIn = now; if (Registry.skyDungeon.getB("sound")) KillAudio.pling(1f, 1.2f); }
        else if (runEnd == 0L && p.contains("> EXTRA STATS <")) runEnd = now;
    }

    public static class DungeonHud extends TextHud {
        public DungeonHud() {
            super("skydungeon", "Dungeon Timer", false, 0.01f, 0.30f);
            cat("Server");
            bool("splits", "Show blood room and boss times", true);
            bool("cleared", "Show how much is cleared", true);
            bool("secrets", "Show secrets found", true);
            bool("crypts", "Show crypts and deaths", true);
            bool("sound", "Play a sound when the boss starts", false);
            note = "Only in Hypixel Skyblock dungeons. A clock for the whole run, with the time you opened the blood room, cleared it and reached the boss, plus how much is cleared and how many secrets were found.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            List<String> l = new ArrayList<String>();
            if (preview && (!onSky || floor == null)) {
                l.add("\u00A7cFloor F7");
                l.add("Time: \u00A7e6m 12s");
                if (getB("splits")) { l.add("Blood open: 1m 4s"); l.add("Blood done: 2m 31s"); l.add("Boss: 4m 50s"); }
                if (getB("cleared")) l.add("Cleared: \u00A7a92%");
                if (getB("secrets")) l.add("Secrets: \u00A7b61.5%");
                if (getB("crypts")) { l.add("Crypts: 5"); l.add("Deaths: 0"); }
                return l;
            }
            if (!onSky || floor == null) return l;
            long now = runEnd != 0L ? runEnd : System.currentTimeMillis();
            l.add("\u00A7c" + (floor.equals("E") ? "Entrance" : floor.startsWith("M") ? "Master " + floor : "Floor " + floor));
            l.add("Time: \u00A7e" + (runAt == 0L ? "not started" : time(now - runAt)) + (runEnd != 0L ? " \u00A7a(done)" : ""));
            if (getB("splits")) {
                if (bloodOpen != 0L) l.add("Blood open: " + time(bloodOpen - runAt));
                if (bloodDone != 0L) l.add("Blood done: " + time(bloodDone - runAt));
                if (bossIn != 0L) l.add("Boss: " + time(bossIn - runAt));
            }
            if (getB("cleared") && cleared >= 0) l.add("Cleared: \u00A7a" + cleared + "%");
            if (getB("secrets") && secrets != null) l.add("Secrets: \u00A7b" + secrets);
            if (getB("crypts")) {
                if (crypts != null) l.add("Crypts: " + crypts);
                if (deaths != null) l.add("Deaths: " + deaths);
            }
            return l;
        }
    }

    // ------------------------------------------------------------------ messages and tick

    public static void onGameMessage(Component msg, boolean overlay) {
        if (msg == null || overlay || !onSky) return;
        String p = clean(msg.getString()).trim();
        if (on(Registry.skySlayer)) {
            if (p.startsWith("SLAYER QUEST STARTED!")) { questAt = System.currentTimeMillis(); bossAt = 0L; }
            else if (p.startsWith("NICE! SLAYER BOSS SLAIN!") || p.startsWith("SLAYER QUEST COMPLETE!")) killed();
            else if (p.startsWith("SLAYER QUEST FAILED!") || p.startsWith("Your Slayer Quest has been cancelled")) { resetSlayer(); doneAt = System.currentTimeMillis(); }
        }
        if (on(Registry.skyDungeon)) dungeonChat(p);
    }

    private static int t = 0;

    public static void tick() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.player == null) { if (onSky) { onSky = false; board = new ArrayList<String>(); resetSlayer(); resetDungeon(); hp = mana = def = -1; } return; }
        if ((t++ % 5) != 0) return;                                    // 4 times a second is plenty
        if (!(on(Registry.skyBars) || on(Registry.skyPrices) || on(Registry.skySlayer) || on(Registry.skyDungeon))) { onSky = false; return; }
        readBoard();
        if (!onSky) return;
        if (on(Registry.skySlayer)) slayerTick(mc);
        if (on(Registry.skyDungeon)) dungeonTick();
        if (on(Registry.skyPrices)) prices();
    }
}
