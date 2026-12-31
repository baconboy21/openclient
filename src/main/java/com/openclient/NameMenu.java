package com.openclient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Name Menu: right-click a name in chat for a small menu (stats, message, party, friend, copy), and their Bed Wars stats in a card.
 * It is drawn on top of the open chat, so what you typed stays there. One click sends one command, and only when you click it.
 * The stats come straight from Hypixel with your own key, from the same memory as the Stats Overlay, so nobody is asked about twice.
 */
final class NameMenu {
    private NameMenu() {}

    static String mojang = "https://api.mojang.com/users/profiles/minecraft/";
    static boolean everywhere = false;                          // only the tests turn this on: act like this is Hypixel

    private static final int BG = 0xF7121621, CARD = 0xFF1F2536, HOT = 0xFF323A52, LINE = 0xFF2B3349, TEXT = 0xFFE7EBF5, MUTED = 0xFF8A94AD;
    private static final int STATS = 0, MSG = 1, PARTY = 2, FRIEND = 3, NAME = 4, WHOLE = 5, KEY = 6;
    private static final String[] LABEL = {"See stats", "Message", "Party invite", "Add friend", "Copy name", "Copy message"};
    private static final int MW = 112, ROW = 17, CW = 240;

    private static int mode = 0;                                // 0 = closed, 1 = the menu, 2 = the card
    private static Object owner;                                // the chat it belongs to
    private static String name = "", shown = "", message = "";
    private static int x, y, at;                                // at: every click on a name counts up, so a slow answer can't land on somebody else
    private static List<Integer> items = new ArrayList<Integer>();
    private static volatile UUID id;
    private static volatile String trouble = "";

    static Module build() {
        Module m = new Module("namemenu", "Name Menu", "Server", true)
                .bool("stats", "Show \"See stats\"", true)
                .section("CARD")
                .cycle("opens", "Opens", new String[]{"Right side", "Next to the name", "Left side", "Middle"}, 0)
                .cycle("corners", "Corners", new String[]{"Round", "A little round", "Square"}, 0)
                .num("size", "Size (%)", 70f, 130f, 5f, 100f)
                .num("see", "See-through (%)", 0f, 90f, 5f, 0f)
                .bool("face", "Show their face", true)
                .bool("good", "Color FKDR and W/L", true)
                .section("COLORS")
                .col("bg", "Card", 0x121621)
                .col("box", "Boxes", 0x1F2536)
                .col("text", "Text", 0xE7EBF5)
                .bool("own", "My own button color", false)
                .col("btn", "Buttons", 0x3D5AFE)
                .section("STATS TO SHOW")
                .bool("s_fkdr", "FKDR", true).bool("s_wlr", "Win / Loss", true).bool("s_beds", "Beds broken", true)
                .bool("s_finals", "Final kills", true).bool("s_wins", "Wins", true).bool("s_losses", "Losses", true)
                .bool("s_kills", "Kills", false).bool("s_streak", "Winstreak", false)
                .section("BUTTONS TO SHOW")
                .bool("b_party", "Party invite", true).bool("b_msg", "Message", true)
                .bool("b_friend", "Add friend", true).bool("b_copy", "Copy name", false);
        final Module mm = m;
        m.opt("btn").showIf = new Module.ShowIf() { public boolean show() { return mm.getB("own"); } };
        m.note = "Open chat (T) and right-click somebody's name: see their Bed Wars stats, message them, invite them to your party, add them as a friend, or copy their name. "
                + "Right-click anywhere else in a message still copies it. Stats need your own free Hypixel key (the same one as the Stats Overlay). Works in lobbies and in games.";
        return m;
    }

    private static boolean on() { return Registry.nameMenu != null && Registry.nameMenu.isOn(); }
    private static boolean hypixel() { return everywhere || Qol.hypixel(); }

    /** Is something open right now? It closes by itself when the chat closes. */
    static boolean open() {
        if (mode != 0 && (owner != NameMc.screen() || !on())) mode = 0;
        return mode != 0;
    }

    static void close() { mode = 0; }

    // ---------------------------------------------------------------- whose name is it?

    /** What is under the mouse: the line, the letter in it, the whole message, and the message with its color codes. */
    static final class Spot {
        String line = "", whole = "", colored = "";
        int col = 0;
    }

    private static final Pattern RANK = Pattern.compile("\\[(?:VIP|MVP|YOUTUBE|ADMIN|GM|OWNER|MOD|HELPER|MOJANG|EVENTS|MCP|PIG|INNIT|STAFF)\\+*\\] (\\w{2,16})(?!\\w)");
    private static final Pattern ANGLE = Pattern.compile("<(?:\\[[^\\]]*\\] ?)*(\\w{2,16})>");
    private static final Pattern CHANNEL = Pattern.compile("(?:^|\\s)(?:From|To|Party >|Guild >|Officer >|Co-op >|P >|G >|O >) (?:\\[[^\\]]+\\] )*(\\w{2,16})(?: \\[[^\\]]+\\])?:");
    private static final Pattern EVENT = Pattern.compile("(?:^|\\s)(?:Friend|Guild|F|G) > (\\w{2,16}) (?:joined|left)\\.");
    private static final Pattern STAR = Pattern.compile("^(?:\\S+ )?\\[\\d+\\S\\] (?:\\[[^\\]]+\\] )*(\\w{2,16}): ");
    private static final Pattern WORD = Pattern.compile("\\w{2,16}");
    private static final Pattern WITH_RANK = Pattern.compile("\\[[A-Za-z]+\\+*\\] (\\w{2,16})(?!\\w)");

    /** Every player name in a chat message. */
    static Set<String> names(String whole) {
        Set<String> out = new LinkedHashSet<String>();
        for (Pattern p : new Pattern[]{RANK, ANGLE, CHANNEL, EVENT, STAR}) { Matcher m = p.matcher(whole); while (m.find()) out.add(m.group(1)); }
        Matcher m = Pattern.compile("(?<!\\w)\\w{2,16}(?!\\w)").matcher(whole);
        while (m.find()) if (NameMc.id(m.group()) != null) out.add(m.group());       // somebody in the tab list
        return out;
    }

    /** The name under the mouse (a click on the rank in front of it counts too), or null. */
    static String nameAt(Spot s) {
        if (s == null || s.col < 0 || s.col >= s.line.length()) return null;
        Set<String> all = names(s.whole);
        Matcher r = WITH_RANK.matcher(s.line);
        while (r.find()) if (s.col >= r.start() && s.col < r.end(1) && all.contains(r.group(1))) return r.group(1);
        Matcher m = WORD.matcher(s.line);
        while (m.find()) if (s.col >= m.start() && s.col < m.end() && all.contains(m.group())) return m.group();
        return null;
    }

    /** The name with its rank and colors, the way chat shows it. */
    static String look(String colored, String n) {
        Matcher m = Pattern.compile("((?:\u00a7.)*\\[(?:\u00a7.|[A-Za-z+])+\\](?:\u00a7.| )+)?(?:\u00a7.)*" + Pattern.quote(n) + "(?!\\w)").matcher(colored);
        if (!m.find()) return "\u00a7f" + n;
        return NameAlert.codesAt(colored, m.start()) + m.group();
    }

    // ---------------------------------------------------------------- clicks

    /** A click while the chat is open. btn: 0 = left, 1 = right. True = it was for us. */
    static boolean click(int mx, int my, int btn) {
        if (!open()) return btn == 1 && tryOpen(mx, my);
        if (mode == 1) {
            for (int i = 0; i < items.size(); i++) if (Ui.in(mx, my, x + 3, rowY(i), MW - 6, ROW)) { if (btn == 0) act(items.get(i)); return true; }
            if (Ui.in(mx, my, x, y, MW, menuH())) return true;
        } else {
            Card c = look();
            int lx = Math.round((mx - x) / c.scale), ly = Math.round((my - y) / c.scale);
            if (btn == 0) for (int i = 0; i < c.buttons.length; i++) if (Ui.in(lx, ly, c.btnX(i), c.btnY(), c.btnW(), 20)) { button(c.buttons[i]); return true; }
            if (Ui.in(lx, ly, 0, 0, CW, c.h())) return true;
        }
        mode = 0;
        if (btn == 1) tryOpen(mx, my);
        return true;
    }

    /** Escape closes the menu first, and not the chat. */
    static boolean escape() { if (!open()) return false; mode = 0; return true; }

    private static boolean tryOpen(int mx, int my) {
        if (!on()) return false;
        Spot s;
        String n;
        try { s = NameMc.spot(mx, my); n = nameAt(s); } catch (Throwable t) { Knives.logOnce("name menu", t); return false; }
        if (n == null) return false;
        at++;
        name = n;
        shown = look(s.colored, n);
        message = s.whole.trim();
        id = NameMc.id(n);
        trouble = "";
        boolean me = n.equalsIgnoreCase(Qol.me()), hyp = hypixel();
        items = new ArrayList<Integer>();
        if (hyp && Registry.nameMenu.getB("stats")) items.add(STATS);
        if (!me) items.add(MSG);
        if (!me && hyp) { items.add(PARTY); items.add(FRIEND); }
        items.add(NAME);
        items.add(WHOLE);
        owner = NameMc.screen();
        mode = 1;
        x = Math.max(2, Math.min(NameMc.width() - MW - 2, mx + 2));
        y = Math.max(2, Math.min(NameMc.height() - menuH() - 16, my - menuH() + 6));
        return true;
    }

    private static void act(int what) {
        if (what == STATS) { showCard(); return; }
        mode = 0;
        if (what == MSG) NameMc.type("/msg " + name + " ");
        else if (what == PARTY) Qol.send("/party invite " + name);
        else if (what == FRIEND) Qol.send("/friend add " + name);
        else if (what == NAME) { NameMc.copy(name); Qol.bar("\u00a7fCopied \u00a7b" + name); }
        else if (what == WHOLE) { NameMc.copy(message); Qol.bar("\u00a7fCopied the message"); }
    }

    private static void showCard() {
        mode = 2;
        Card c = look();
        int w = Math.round(CW * c.scale), h = Math.round(c.h() * c.scale), where = Registry.nameMenu.getI("opens");
        x = where == 0 ? NameMc.width() - w - 8 : where == 1 ? x + 40 : where == 2 ? 8 : (NameMc.width() - w) / 2;
        y = where == 1 ? y - 20 : where == 3 ? (NameMc.height() - h) / 2 : NameMc.height() - h - 48;
        x = Math.max(4, Math.min(NameMc.width() - w - 4, x));
        y = Math.max(4, Math.min(NameMc.height() - h - 18, y));
        if (id == null) findId();
    }

    /** Somebody who isn't in the tab list: Mojang knows the id that belongs to a name. */
    private static void findId() {
        final int mine = at;
        final String n = name;
        Thread t = new Thread(new Runnable() {
            public void run() {
                String why = "";
                UUID u = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(mojang + n).openConnection();
                    c.setConnectTimeout(5000);
                    c.setReadTimeout(5000);
                    int code = c.getResponseCode();
                    if (code == 404 || code == 204) why = "nick";
                    else if (code != 200) why = "Mojang is busy. Try again in a moment.";
                    else {
                        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                        StringBuilder b = new StringBuilder();
                        for (String l; (l = r.readLine()) != null; ) b.append(l);
                        r.close();
                        JsonObject o = new JsonParser().parse(b.toString()).getAsJsonObject();
                        String i = o.get("id").getAsString();
                        u = UUID.fromString(i.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
                    }
                } catch (Throwable e) { why = "Couldn't look them up. Check your internet."; }
                if (mine != at) return;                          // you clicked somebody else already
                id = u;
                trouble = why;
            }
        }, "OpenClient-Name");
        t.setDaemon(true);
        t.start();
    }

    private static boolean noKey() { return StatsOverlay.apiKey().isEmpty() || StatsOverlay.trouble().length() > 0; }

    /** what: MSG, PARTY, FRIEND, NAME, or KEY = get a Hypixel key. */
    private static void button(int what) {
        if (what == KEY) { mode = 0; NameMc.keyScreen(); return; }
        act(what);
    }

    // ---------------------------------------------------------------- drawing

    private static int menuH() { return 17 + items.size() * ROW + 4; }
    private static int rowY(int i) { return y + 17 + i * ROW; }

    private static StatsOverlay.Stats stats() { return id == null ? null : StatsOverlay.of(id); }

    private static String cut(UIFont f, String s, float w) { while (f.width(s) > w && s.length() > 4) s = s.substring(0, s.length() - 1); return s; }

    private static void box(int w, int h) {
        Ui.round(x - 1, y - 1, w + 2, h + 2, 7, LINE);
        Ui.round(x, y, w, h, 6, BG);
    }

    static void draw(int mx, int my) {
        if (!open()) return;
        try { if (mode == 1) menu(mx, my); else card(mx, my); } catch (Throwable t) { mode = 0; Knives.logOnce("name menu", t); }
    }

    private static void menu(int mx, int my) {
        box(MW, menuH());
        UIFont f = UIFont.get(7);
        f.draw(cut(f, name, MW - 14), x + 8, y + 6, MUTED, false);
        for (int i = 0; i < items.size(); i++) {
            boolean hv = Ui.in(mx, my, x + 3, rowY(i), MW - 6, ROW);
            if (hv) Ui.round(x + 3, rowY(i), MW - 6, ROW, 4, Ui.ACCENT);
            UIFont t = UIFont.get(8);
            t.draw(LABEL[items.get(i)], x + 9, rowY(i) + (ROW - t.height()) / 2f, hv ? 0xFFFFFFFF : TEXT, false);
        }
    }

    /** Hypixel's star colors, one for every hundred stars. */
    private static String starColor(int s) { return "\u00a7" + (s >= 1000 ? "6" : "7f6b234d95".substring(s / 100, s / 100 + 1)); }
    /** Red, gold, yellow and green, a bit darker on a light card so you can still read them. */
    private static int ratio(double r, Card c) {
        int k = r >= 10 ? 0xFFFF5555 : r >= 5 ? 0xFFFFAA00 : r >= 3 ? 0xFFFFFF55 : r >= 1 ? 0xFF55FF55 : c.text;
        return r < 1 || !Registry.nameMenu.getB("good") ? c.text : light(c.box) ? mix(k, 0xFF000000, 0.45f) : k;
    }
    private static boolean light(int c) { return ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10 > 140; }
    private static int mix(int a, int b, float k) {
        int o = 0xFF;
        for (int s = 16; s >= 0; s -= 8) o = o << 8 | Math.round((a >> s & 255) * (1 - k) + (b >> s & 255) * k);
        return o;
    }

    private static final String[] S_KEY = {"s_fkdr", "s_wlr", "s_beds", "s_finals", "s_wins", "s_losses", "s_kills", "s_streak"};
    private static final String[] S_NAME = {"FKDR", "Win / Loss", "Beds broken", "Final kills", "Wins", "Losses", "Kills", "Winstreak"};

    /** How the card looks and what is on it right now. Everything inside is measured from its own corner, before the size setting. */
    private static final class Card {
        final Module m = Registry.nameMenu;
        float scale = m.getF("size") / 100f;
        final float solid = 1f - m.getF("see") / 100f;
        final int text = m.color("text"), bg = m.color("bg"), box = m.color("box"), muted = mix(text, bg, 0.42f);
        final int btn = m.getB("own") ? m.color("btn") : Ui.ACCENT, r = m.getI("corners") == 0 ? 6 : m.getI("corners") == 1 ? 3 : 0;
        String who = "", colored = "", under = "", say, more = "";
        StatsOverlay.Stats s;
        boolean sample;
        int[] stats = {}, buttons = {};

        void fill(StatsOverlay.Stats st, boolean me, boolean key) {
            s = st;
            List<Integer> l = new ArrayList<Integer>();
            for (int i = 0; i < S_KEY.length; i++) if (m.getB(S_KEY[i])) l.add(i);
            stats = array(l);
            l.clear();
            if (key) l.add(KEY);
            if (!me) {
                if (!key && m.getB("b_party")) l.add(PARTY);
                if (m.getB("b_msg")) l.add(MSG);
                if (m.getB("b_friend")) l.add(FRIEND);
            }
            if (m.getB("b_copy")) l.add(NAME);
            buttons = array(l);
        }
        private int[] array(List<Integer> l) { int[] a = new int[l.size()]; for (int i = 0; i < a.length; i++) a[i] = l.get(i); return a; }

        int rows() { return (stats.length + 2) / 3; }
        int inside() { return say != null ? Math.max(75, rows() * 40 - 5) : Math.max(0, rows() * 40 - 5); }
        int btnY() { return 47 + inside() + (inside() > 0 ? 9 : 0); }
        int h() { return btnY() + (buttons.length > 0 ? 25 : 0) + 16; }
        int btnW() { return (CW - 20 - 5 * (buttons.length - 1)) / Math.max(1, buttons.length); }
        int btnX(int i) { return 10 + i * (btnW() + 5); }

        void round(float x, float y, float w, float h, float r, int c) {
            c = c & 0xFFFFFF | Math.round((c >>> 24) * solid) << 24;
            if (this.r == 0) Ui.rect(Math.round(x), Math.round(y), Math.round(w), Math.round(h), c); else Ui.round(x, y, w, h, Math.min(r, this.r + 1), c);
        }

        void draw(int mx, int my) {
            UIFont big = UIFont.get(10), f = UIFont.get(8), small = UIFont.get(7);
            int h = h(), left = m.getB("face") ? 46 : 12;
            round(-1, -1, CW + 2, h + 2, 7, mix(bg, text, 0.13f));
            round(0, 0, CW, h, 6, bg);
            if (left == 46) {
                if (sample) NameMc.steve(10, 10, 28);
                else if (!NameMc.face(who, 10, 10, 28)) {
                    round(10, 10, 28, 28, 5, box);
                    UIFont.get(14).drawCentered(who.length() == 0 ? "?" : who.substring(0, 1).toUpperCase(Locale.ROOT), 24, 24 - UIFont.get(14).height() / 2f, muted, false);
                }
            }
            String t = colored;
            if (big.width(t) > CW - left - 10) t = cut(big, "\u00a7f" + who, CW - left - 10);
            big.draw(t, left, 13, 0xFFFFFFFF, light(bg));
            f.draw(under, left, 27, muted, light(bg));
            if (say != null) {
                round(10, 47, CW - 20, inside(), 6, box);
                int c = 47 + inside() / 2;
                f.drawCentered(say, CW / 2f, c - (more.length() > 0 ? 12 : 5), text, false);
                if (more.length() > 0) small.drawCentered(more, CW / 2f, c + 3, muted, false);
            } else {
                String[] v = {two(s.fkdr()), two(s.wlr()), num(s.beds), num(s.finals), num(s.wins), num(s.losses), num(s.kills), num(s.streak)};
                for (int i = 0; i < stats.length; i++) {
                    int row = i / 3, in = Math.min(3, stats.length - row * 3), w = (CW - 20 - 5 * (in - 1)) / in, bx = 10 + i % 3 * (w + 5), by = 47 + row * 40, k = stats[i];
                    round(bx, by, w, 35, 5, box);
                    small.draw(S_NAME[k], bx + 7, by + 7, muted, false);
                    big.draw(v[k], bx + 7, by + 19, k == 0 ? ratio(s.fkdr(), this) : k == 1 ? ratio(s.wlr(), this) : text, false);
                }
            }
            for (int i = 0; i < buttons.length; i++) {
                boolean hv = Ui.in(mx, my, btnX(i), btnY(), btnW(), 20);
                int c = i == 0 ? btn : mix(box, text, 0.13f);
                if (hv) c = mix(c, light(c) ? 0xFF000000 : 0xFFFFFFFF, 0.12f);
                round(btnX(i), btnY(), btnW(), 20, 5, c);
                UIFont b = buttons.length > 3 ? small : f;
                b.drawCentered(buttons[i] == KEY ? "Get my key" : LABEL[buttons[i]], btnX(i) + btnW() / 2f, btnY() + (20 - b.height()) / 2f, i == 0 ? light(c) ? 0xFF10131C : 0xFFFFFFFF : text, false);
            }
            small.drawCentered("Straight from Hypixel, with your own key", CW / 2f, h - 14, muted, false);
        }
    }

    /** The card for the person you clicked. */
    private static Card look() {
        Card c = new Card();
        StatsOverlay.Stats s = stats();
        boolean nick = trouble.equals("nick") || s != null && s.nicked || id != null && id.version() != 4;
        c.who = name;
        c.colored = shown;
        c.under = nick ? "Nicked" : s != null ? "Bed Wars " + starColor(s.star) + Math.max(0, s.star) + "\u272b" : "Bed Wars";
        if (nick) { c.say = "This is a nickname."; c.more = "Hypixel doesn't share who it really is."; }
        else if (s == null && StatsOverlay.apiKey().isEmpty()) { c.say = "Stats need your own free Hypixel key."; c.more = "It takes a minute, and you only do it once."; }
        else if (trouble.length() > 0) c.say = trouble;
        else if (s == null) {
            if (StatsOverlay.trouble().length() > 0) { c.say = "Your Hypixel key doesn't work anymore."; c.more = "Quick keys run out after 3 days."; }
            else c.say = "Looking" + "...".substring(0, 1 + (int) (System.currentTimeMillis() / 400 % 3));
        }
        c.fill(s, name.equalsIgnoreCase(Qol.me()), s == null && noKey() && !nick);
        c.scale = Math.min(c.scale, Math.min((NameMc.width() - 8f) / CW, (NameMc.height() - 24f) / c.h()));          // never bigger than the window
        return c;
    }

    private static void card(int mx, int my) {
        Card c = look();
        NameMc.push(x, y, c.scale);
        try { c.draw(Math.round((mx - x) / c.scale), Math.round((my - y) / c.scale)); } finally { NameMc.pop(); }
    }

    /** The live preview in Chat Settings: a made-up player in this box. */
    static void preview(int px, int py, int pw, int ph) {
        Card c = new Card();
        StatsOverlay.Stats s = new StatsOverlay.Stats();
        s.star = 312; s.finals = 9870; s.finalDeaths = 2344; s.wins = 2345; s.losses = 1117; s.beds = 3412; s.kills = 12480; s.streak = 14;
        c.who = "Example_Player";
        c.colored = "\u00a7b[MVP\u00a7c+\u00a7b] Example_Player";
        c.under = "Bed Wars " + starColor(s.star) + s.star + "\u272b";
        c.sample = true;
        c.fill(s, false, false);
        float k = Math.min(pw / (CW + 4f), ph / (c.h() + 4f)) * (0.82f + 0.3f * (c.scale - 0.7f));              // as big as fits, and the size setting still shows
        NameMc.push(px + (pw - CW * k) / 2f, py + (ph - c.h() * k) / 2f, k);
        try { c.draw(-1, -1); } finally { NameMc.pop(); }
    }

    private static String two(double d) { return String.format(Locale.US, "%.2f", d); }
    private static String num(int n) { return n < 0 ? "?" : String.format(Locale.US, "%,d", n); }
}
