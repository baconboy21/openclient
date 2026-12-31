package com.openclient;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Name Alert: a ding, and your name lights up, when somebody says it in chat. Your own messages and game messages (kills, joins) do not count. */
final class NameAlert {
    private NameAlert() {}

    /** Cuts one piece of a chat line up, with your name lit. */
    interface Painter { List<String> paint(String text); }

    static final String[] COLORS = {"Yellow", "Gold", "Aqua", "Green", "Light purple", "Red"};
    private static final String CODES = "e6bad" + "c";
    private static long lastDing = 0L;

    static Module build() {
        Module m = new Module("namealert", "Name Alert", "Misc", false)
                .bool("sound", "Play a ding", true)
                .num("volume", "Ding volume (%)", 10f, 100f, 5f, 60f)
                .bool("light", "Light up your name", true)
                .cycle("color", "Color", COLORS, 0)
                .bool("party", "Party and guild chat too", true)
                .text("words", "More words (split with commas, like a nickname)", "");
        m.note = "A ding and a lit up name when somebody says your name in chat. It never goes off for your own messages, or for kill and join messages. Works on any server.";
        return m;
    }

    private static String patFor = null;
    private static Pattern pat = null;

    /** Your names and your extra words, as whole words only ("Alex" does not go off for "Alexander"). */
    private static Pattern words() {
        String nick = Registry.nick();
        String all = Qol.me() + "," + (nick == null ? "" : nick) + "," + Registry.nameAlert.getS("words");
        if (all.equals(patFor)) return pat;
        patFor = all;
        StringBuilder b = new StringBuilder();
        for (String s : all.split(",")) {
            s = s.replaceAll("\u00a7.", "").trim();
            if (s.length() < 2) continue;
            if (b.length() > 0) b.append('|');
            b.append(Pattern.quote(s));
        }
        pat = b.length() == 0 ? null : Pattern.compile("(?:(?<![A-Za-z0-9_])|(?<=\u00a7.))(?:" + b + ")(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
        return pat;
    }

    private static final Pattern SKIP = Pattern.compile("^(To |Party (Leader|Members|Moderators)|ONLINE|Online|Team |Winner|Friends? \\().*");

    /** Did somebody else say it? */
    static boolean said(String plain) {
        Module m = Registry.nameAlert;
        if (m == null || !m.isOn() || plain == null) return false;
        Pattern p = words();
        String t = plain.trim();
        if (p == null || !p.matcher(t).find()) return false;
        String who, what;
        int gt = t.startsWith("<") ? t.indexOf("> ") : -1;
        if (gt > 0) { who = t.substring(1, gt); what = t.substring(gt + 2); }
        else {
            int c = t.indexOf(": ");
            if (c < 0) return false;                               // a game message, nobody is talking
            who = t.substring(0, c);
            what = t.substring(c + 2);
        }
        if (who.length() > 70 || SKIP.matcher(who).matches() || p.matcher(who).find()) return false;     // a list, or you said it yourself
        if (!m.getB("party") && who.matches("^(Party|Guild|Officer|Co-op|P|G) >.*")) return false;
        return p.matcher(what).find();
    }

    static void ding() {
        Module m = Registry.nameAlert;
        long now = System.currentTimeMillis();
        if (!m.getB("sound") || now - lastDing < 700L) return;
        lastDing = now;
        Qol.ding(m.getF("volume") / 100f, 1.6f);
    }

    static final Painter PAINTER = new Painter() {
        public List<String> paint(String t) {
            List<String> out = new ArrayList<String>();
            Matcher m = words().matcher(t);
            int at = 0;
            String look = "\u00a7" + CODES.charAt(Math.max(0, Math.min(CODES.length() - 1, Registry.nameAlert.getI("color")))) + "\u00a7l";
            while (m.find()) {
                if (m.start() > at) out.add(codesAt(t, at) + t.substring(at, m.start()));
                out.add(look + m.group());
                at = m.end();
            }
            if (at < t.length()) out.add(codesAt(t, at) + t.substring(at));
            return out;
        }
    };

    /** The color codes that count at this spot, because every new piece starts without them. */
    static String codesAt(String t, int at) {
        String c = "";
        for (int i = 0; i + 1 < at; i++) {
            if (t.charAt(i) != '\u00a7') continue;
            char k = Character.toLowerCase(t.charAt(i + 1));
            if ("0123456789abcdef".indexOf(k) >= 0) c = "\u00a7" + k;
            else if (k == 'r') c = "\u00a7r";
            else c += "\u00a7" + k;
            i++;
        }
        return c;
    }
}
