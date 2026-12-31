package com.openclient;

import com.openclient.compat.Minecraft;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Party List: who is in your Hypixel party. It only reads the party messages Hypixel already shows you in chat
 * (joined, left, disconnected, /party list), it never asks the server for anything by itself.
 */
public final class Party {
    private Party() {}

    static final class Member {
        final String name;
        boolean leader, off;
        Member(String n) { name = n; }
    }

    private static final Map<String, Member> ALL = new LinkedHashMap<String, Member>();
    private static final String N = "(?:\\[[^\\]]+\\] )?(\\w{1,16})";
    private static final Pattern JOINED = Pattern.compile("^You have joined " + N + "'s? party!$");
    private static final Pattern WITH = Pattern.compile("^You'll be partying with: (.+)$");
    private static final Pattern ADD = Pattern.compile("^" + N + " joined the party\\.$");
    private static final Pattern[] GONE = {
            Pattern.compile("^" + N + " has left the party\\.$"),
            Pattern.compile("^" + N + " has been removed from the party\\.$"),
            Pattern.compile("^" + N + " was removed from (?:the|your) party because they disconnected\\.?$")};
    private static final Pattern KICKED = Pattern.compile("^Kicked (.+) because they were offline\\.$");
    private static final Pattern MOVED = Pattern.compile("^The party was transferred to " + N + "(?: by " + N + "| because " + N + " left)$");
    private static final Pattern PROMOTED = Pattern.compile("^" + N + " (?:has )?promoted " + N + " to Party Leader\\.?$");
    private static final Pattern OFF = Pattern.compile("^(?:The party leader, )?" + N + " has disconnected, they have .+ to rejoin.*$");
    private static final Pattern BACK = Pattern.compile("^(?:The party leader, )?" + N + " has rejoined\\.$");
    private static final Pattern LIST = Pattern.compile("^Party (Leader|Moderators|Members): .*$");
    private static final Pattern DOT = Pattern.compile("(?:\u00a7.)*(\\w{1,16})((?:\u00a7.| )+)\u25cf");
    private static final Pattern NAME = Pattern.compile(N);

    static synchronized void clear() { ALL.clear(); }
    static synchronized List<Member> members() { return new ArrayList<Member>(ALL.values()); }

    private static Member add(String n) {
        String k = n.toLowerCase(Locale.ROOT);
        Member m = ALL.get(k);
        if (m == null) { m = new Member(n); ALL.put(k, m); }
        return m;
    }

    private static void gone(String n) {
        ALL.remove(n.toLowerCase(Locale.ROOT));
        if (ALL.size() < 2) ALL.clear();                         // only you left: no party
    }

    private static void lead(String n) {
        for (Member m : ALL.values()) m.leader = false;
        add(n).leader = true;
    }

    /** Every chat line: plain text, and the same line with its color codes. */
    static synchronized void chat(String plain, String colored) {
        String t = plain == null ? "" : plain.trim();
        if (t.length() == 0 || t.indexOf("party") < 0 && t.indexOf("Party") < 0 && t.indexOf("rejoin") < 0 && !t.startsWith("Kicked ")) return;
        Matcher m;
        if ((m = JOINED.matcher(t)).matches()) { ALL.clear(); add(Qol.me()); lead(m.group(1)); return; }
        if ((m = WITH.matcher(t)).matches()) {
            for (String s : m.group(1).split(", ")) { Matcher n = NAME.matcher(s.trim()); if (n.matches()) add(n.group(1)); }
            return;
        }
        if ((m = ADD.matcher(t)).matches()) {
            if (ALL.isEmpty()) lead(Qol.me());                   // someone took your invite: it is your party
            add(m.group(1)).off = false;
            return;
        }
        for (Pattern p : GONE) if ((m = p.matcher(t)).matches()) { gone(m.group(1)); return; }
        if ((m = KICKED.matcher(t)).matches()) {
            for (String s : m.group(1).split(", ")) { Matcher n = NAME.matcher(s.trim()); if (n.matches()) gone(n.group(1)); }
            return;
        }
        if ((m = MOVED.matcher(t)).matches()) {
            lead(m.group(1));
            if (m.group(3) != null) gone(m.group(3));
            return;
        }
        if ((m = PROMOTED.matcher(t)).matches()) { lead(m.group(2)); return; }
        if ((m = OFF.matcher(t)).matches()) { if (!ALL.isEmpty()) add(m.group(1)).off = true; return; }
        if ((m = BACK.matcher(t)).matches()) { Member x = ALL.get(m.group(1).toLowerCase(Locale.ROOT)); if (x != null) x.off = false; return; }
        if (t.matches("^Party Members \\(\\d+\\)$")) { ALL.clear(); return; }          // /party list starts here
        if ((m = LIST.matcher(t)).matches()) {
            Matcher d = DOT.matcher(colored == null ? "" : colored);
            while (d.find()) {
                Member x = add(d.group(1));
                x.off = d.group(2).trim().endsWith("\u00a7c");
                if (m.group(1).equals("Leader")) lead(x.name);
            }
            return;
        }
        if (t.equals("You left the party.") || t.startsWith("You are not currently in a party") || t.startsWith("You are not in a party")
                || t.startsWith("You have been kicked from the party") || t.startsWith("The party was disbanded")
                || t.matches("^" + N + " has disbanded the party!$")) ALL.clear();
    }

    public static class Hud extends TextHud {
        public Hud() {
            super("partylist", "Party List", false, 0.01f, 0.62f);
            bool("title", "Show how many are in the party", true);
            bool("me", "Show yourself too", true);
            bool("off", "Show who is offline", true);
            action("ask", "Fill the list now (sends /party list)", "Refresh", new Runnable() {
                public void run() { if (Qol.inWorld() && Qol.hypixel()) Qol.send("/party list"); }
            });
            note = "Hypixel only. It fills itself in when people join or leave your party. If you were already in a party when you started the game, press Refresh once. Nothing shows when you are not in a party.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            List<Member> ms;
            if (preview && (!Qol.inWorld() || members().isEmpty())) {
                ms = new ArrayList<Member>();
                Member a = new Member(Qol.me()), b = new Member("Friend1"), c = new Member("Friend2");
                a.leader = true;
                c.off = true;
                ms.add(a); ms.add(b); ms.add(c);
            } else {
                if (!Qol.hypixel()) return null;
                ms = members();
            }
            if (ms.isEmpty()) return null;
            List<String> out = new ArrayList<String>();
            if (getB("title")) out.add("Party (" + ms.size() + ")");
            for (Member m : ms) {
                if (!getB("me") && m.name.equalsIgnoreCase(Qol.me())) continue;
                boolean off = m.off && getB("off");
                out.add((off ? "\u00a7c" : m.leader ? "\u00a76" : "") + m.name + (m.leader ? " \u00a77leader" : "") + (off ? " \u00a77offline" : ""));
            }
            return out;
        }
    }
}
