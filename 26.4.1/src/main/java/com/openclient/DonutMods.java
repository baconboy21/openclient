package com.openclient;

import com.openclient.compat.EnumChatFormatting;
import com.openclient.compat.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Donut SMP mods: Money and Shards Tracker, AFK Timer, Combat Timer, Auction House Helper and TPA Alert.
 * They only do something while you are on donutsmp.net, and only read what the server already shows you.
 */
public final class DonutMods {
    private DonutMods() {}

    private static boolean on(Module m) { return m != null && m.isOn(); }

    /** True while you are connected to Donut SMP. */
    public static boolean onDonut() {
        String ip = G.serverAddress();
        return ip != null && ip.toLowerCase(Locale.ROOT).contains("donutsmp");
    }

    // ------------------------------------------------------------------ reading Donut's text

    private static final String SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    /** Plain lower-case text: no colors, and Donut's tiny capital letters (like ᴍᴏɴᴇʏ) turned into normal ones. */
    public static String plain(String s) {
        if (s == null) return "";
        String p = EnumChatFormatting.getTextWithoutFormattingCodes(s);
        if (p == null) p = s;
        StringBuilder b = new StringBuilder(p.length());
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            int k = SMALL.indexOf(c);
            b.append(k >= 0 && c != 'x' ? (char) ('a' + k) : Character.toLowerCase(c));
        }
        return b.toString();
    }

    private static final Pattern NUM = Pattern.compile("([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kmbt])?(?![a-z])");

    /** The last number in the text, with K / M / B / T understood (1.2M = 1200000). -1 if there is none. */
    public static double lastNumber(String plainLower) {
        Matcher m = NUM.matcher(plainLower);
        double v = -1;
        while (m.find()) {
            try {
                double d = Double.parseDouble(m.group(1).replace(",", ""));
                String suf = m.group(2);
                if (suf != null) d *= suf.equals("k") ? 1e3 : suf.equals("m") ? 1e6 : suf.equals("b") ? 1e9 : 1e12;
                v = d;
            } catch (NumberFormatException ignored) {}
        }
        return v;
    }

    /** Short money text like 1.25M. */
    public static String fmt(double v) {
        double a = Math.abs(v);
        String s;
        if (a >= 1e12) s = String.format(Locale.US, "%.2fT", a / 1e12);
        else if (a >= 1e9) s = String.format(Locale.US, "%.2fB", a / 1e9);
        else if (a >= 1e6) s = String.format(Locale.US, "%.2fM", a / 1e6);
        else if (a >= 1e3) s = String.format(Locale.US, "%.1fK", a / 1e3);
        else s = String.format(Locale.US, "%.0f", a);
        return (v < 0 ? "-" : "") + s;
    }

    // ------------------------------------------------------------------ Money and Shards Tracker

    private static double money = -1, shards = -1, startMoney = -1, startShards = -1;
    private static long startAt = 0L;
    private static String server = null;

    /** Reads your money and shards from the side scoreboard (every half second). */
    private static void readBoard() {
        List<String[]> sb = G.sidebar();
        if (sb == null) return;
        for (int i = 1; i < sb.size(); i++) {
            String p = plain(sb.get(i)[0]);
            String n = plain(sb.get(i)[1]);
            String both = p + " " + n;
            if (both.contains("shard")) { double v = lastNumber(both); if (v >= 0) shards = v; }
            else if (both.contains("money") || both.contains("balance") || both.contains("$")) { double v = lastNumber(both); if (v >= 0) money = v; }
        }
        if (startMoney < 0 && money >= 0) { startMoney = money; if (startAt == 0L) startAt = System.currentTimeMillis(); }
        if (startShards < 0 && shards >= 0) { startShards = shards; if (startAt == 0L) startAt = System.currentTimeMillis(); }
    }

    public static void resetSession() {
        startMoney = money; startShards = shards; startAt = System.currentTimeMillis();
    }

    public static class MoneyHud extends TextHud {
        public MoneyHud() {
            super("donutmoney", "Money Tracker", false, 0.01f, 0.48f);
            cat("Server");
            bool("money", "Show money", true);
            bool("shards", "Show shards", true);
            bool("perhour", "Show how much you make per hour", true);
            action("reset", "Start counting again from now", "Reset", new Runnable() { public void run() { resetSession(); } });
            note = "Only on Donut SMP. Reads your money and shards from the scoreboard and shows how much you earned since you joined (or pressed Reset), and how much that is per hour.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) {
                java.util.List<String> l = new java.util.ArrayList<String>();
                if (getB("money")) l.add("Money: $1.25M §a(+$340.0K)");
                if (getB("money") && getB("perhour")) l.add("Per hour: §a$1.10M");
                if (getB("shards")) l.add("Shards: 1,204 §a(+56)");
                return l;
            }
            if (!onDonut()) return list();
            java.util.List<String> l = new java.util.ArrayList<String>();
            double hours = Math.max(1.0 / 60, (System.currentTimeMillis() - startAt) / 3600000.0);
            if (getB("money") && money >= 0) {
                double d = money - Math.max(0, startMoney);
                l.add("Money: $" + fmt(money) + " " + (d >= 0 ? "§a(+$" : "§c(-$") + fmt(Math.abs(d)) + ")");
                if (getB("perhour")) l.add("Per hour: " + (d >= 0 ? "§a$" : "§c-$") + fmt(Math.abs(d / hours)));
            }
            if (getB("shards") && shards >= 0) {
                double d = shards - Math.max(0, startShards);
                l.add("Shards: " + String.format(Locale.US, "%,.0f", shards) + " " + (d >= 0 ? "§a(+" : "§c(") + String.format(Locale.US, "%,.0f", d) + ")");
            }
            return l;
        }
    }

    // ------------------------------------------------------------------ AFK Timer

    private static double lx, ly, lz;
    private static float lyaw, lpitch;
    private static long stillSince = 0L;
    private static double afkShardsStart = -1;

    private static void afkTick(net.minecraft.client.player.LocalPlayer p) {
        boolean moved = Math.abs(p.getX() - lx) > 0.01 || Math.abs(p.getY() - ly) > 0.01 || Math.abs(p.getZ() - lz) > 0.01
                || Math.abs(p.getYRot() - lyaw) > 0.5f || Math.abs(p.getXRot() - lpitch) > 0.5f;
        lx = p.getX(); ly = p.getY(); lz = p.getZ(); lyaw = p.getYRot(); lpitch = p.getXRot();
        long now = System.currentTimeMillis();
        if (moved || stillSince == 0L) { stillSince = now; afkShardsStart = shards; }
    }

    public static class AfkHud extends TextHud {
        public AfkHud() {
            super("donutafk", "AFK Timer", false, 0.01f, 0.56f);
            cat("Server");
            num("after", "Counts as AFK after (seconds)", 5f, 120f, 5f, 15f);
            bool("shards", "Show shards you got while AFK", true);
            note = "Only on Donut SMP. When you stand still (like in an AFK area), it shows how long you have been AFK and how many shards you got in that time.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return getB("shards") ? list("AFK: 12m 30s", "AFK shards: §a+25") : list("AFK: 12m 30s");
            if (!onDonut() || stillSince == 0L) return list();
            long t = System.currentTimeMillis() - stillSince;
            if (t < getF("after") * 1000L) return list();
            long s = t / 1000;
            String time = s >= 3600 ? (s / 3600) + "h " + (s % 3600 / 60) + "m" : (s / 60) + "m " + (s % 60) + "s";
            if (getB("shards") && shards >= 0 && afkShardsStart >= 0)
                return list("AFK: " + time, "AFK shards: §a+" + String.format(Locale.US, "%,.0f", Math.max(0, shards - afkShardsStart)));
            return list("AFK: " + time);
        }
    }

    // ------------------------------------------------------------------ Combat Timer

    private static long combatEnd = 0L;
    private static boolean inCombat = false;
    private static final Pattern SECS = Pattern.compile("(\\d{1,3})\\s*(?:s\\b|sec|second)");

    private static void tag(long ms) {
        combatEnd = Math.max(combatEnd, System.currentTimeMillis() + ms);
    }

    private static long length() { return (long) (Registry.donutCombat.getF("length") * 1000L); }

    /** You hit a player: you are in combat. */
    public static void onAttack(net.minecraft.world.entity.Entity target) {
        if (on(Registry.donutCombat) && onDonut() && target instanceof net.minecraft.world.entity.player.Player) tag(length());
    }

    private static int lastHurt = 0;

    private static void combatTick(net.minecraft.client.player.LocalPlayer p) {
        if (p.hurtTime > lastHurt && p.hurtTime > 0) {           // you just got hurt: was another player close?
            for (net.minecraft.world.entity.player.Player o : p.level().players()) {
                if (o != p && !o.isSpectator() && o.distanceToSqr(p) < 36) { tag(length()); break; }
            }
        }
        lastHurt = p.hurtTime;
        boolean now = System.currentTimeMillis() < combatEnd;
        if (inCombat && !now && Registry.donutCombat.getB("sound")) {
            KillAudio.pling(0.6f, 1.4f);
            net.minecraft.client.gui.components.toasts.SystemToast.addOrUpdate(Minecraft.real().gui.toastManager(), COMBAT,
                    Component.literal("§aOut of combat"), Component.literal("It's safe to log off now."));
        }
        inCombat = now;
    }

    private static final net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId COMBAT = new net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId(3000L);

    public static class CombatHud extends TextHud {
        public CombatHud() {
            super("donutcombat", "Combat Timer", false, 0.42f, 0.30f);
            cat("Server");
            num("length", "Combat time if the server does not say (seconds)", 5f, 60f, 1f, 15f);
            bool("sound", "Sound and popup when it's safe to log off", true);
            note = "Only on Donut SMP. A countdown while you are in combat, so you know when it's safe to log off. It follows the server's combat messages when there are any, and starts when you hit a player or a player hits you.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return list("Combat: §c12s");
            if (!onDonut()) return list();
            long left = combatEnd - System.currentTimeMillis();
            if (left <= 0) return list();
            return list("Combat: §c" + ((left + 999) / 1000) + "s");
        }
    }

    // ------------------------------------------------------------------ messages from the server

    /** Every server message, chat or the line above the hotbar: combat and TPA are read from here. */
    public static void onGameMessage(Component msg, boolean overlay) {
        if (msg == null || !onDonut()) return;
        String p = plain(msg.getString());
        if (on(Registry.donutCombat) && p.contains("combat")) {
            if (p.contains("no longer") || p.contains("out of combat") || p.contains("left combat") || p.contains("safely log") || p.contains("can now log")) {
                combatEnd = 0L;
            } else {
                Matcher m = SECS.matcher(p);
                if (m.find()) combatEnd = System.currentTimeMillis() + Long.parseLong(m.group(1)) * 1000L;
                else tag(length());
            }
        }
        if (!overlay && isTpa(p) && on(Registry.donutTpa)) {
            if (Registry.donutTpa.getB("sound")) {
                KillAudio.ui(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL, 0.8f, 1.2f);
                KillAudio.ui(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL, 0.8f, 1.6f);
            }
            if (Registry.donutTpa.getB("popup")) {
                String who = tpaName(msg.getString());
                net.minecraft.client.gui.components.toasts.SystemToast.addOrUpdate(Minecraft.real().gui.toastManager(), TPA,
                        Component.literal("§eTeleport request"), Component.literal(who == null ? "Someone wants to teleport" : who + " wants to teleport"));
            }
        }
    }

    private static final net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId TPA = new net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId(5000L);

    /** A teleport request someone sent you (not one you sent, and not "accepted" / "expired"). */
    private static boolean isTpa(String p) {
        if (!(p.contains("tpa") || p.contains("teleport"))) return false;
        if (!(p.contains("request") || p.contains("wants to") || p.contains("has requested") || p.contains("to you"))) return false;
        return !(p.contains("you sent") || p.contains("request sent") || p.contains("sent a request") || p.contains("expired")
                || p.contains("accepted") || p.contains("denied") || p.contains("cancel") || p.startsWith("you "));
    }

    private static String tpaName(String raw) {
        String p = EnumChatFormatting.getTextWithoutFormattingCodes(raw);
        if (p == null) return null;
        Matcher m = Pattern.compile("([A-Za-z0-9_]{3,16})").matcher(p);
        while (m.find()) {
            String w = m.group(1);
            if (G.tabPlayers().stream().anyMatch(i -> i.getProfile() != null && w.equalsIgnoreCase(i.getProfile().name()))) return w;
        }
        return null;
    }

    /** TPA Alert: the request in chat gets a bright [TPA] in front so you don't miss it. */
    public static Component decorate(Component msg) {
        if (msg == null || !on(Registry.donutTpa) || !Registry.donutTpa.getB("highlight") || !onDonut()) return msg;
        if (!isTpa(plain(msg.getString()))) return msg;
        return Component.literal("§e§l[TPA] §r").append(msg);
    }

    // ------------------------------------------------------------------ Auction House Helper

    private static boolean inAuction() {
        net.minecraft.client.gui.screens.Screen s = Minecraft.real().gui.screen();
        if (!(s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen)) return false;
        String t = plain(s.getTitle().getString());
        return t.contains("auction") || t.contains("/ah") || t.startsWith("ah ") || t.contains("orders");
    }

    /** In /ah: a stack's price also shows the price for one item. */
    public static void tooltip(net.minecraft.world.item.ItemStack st, List<Component> lines) {
        if (!on(Registry.donutAh) || !Registry.donutAh.getB("each") || st.getCount() <= 1 || !onDonut() || !inAuction()) return;
        double price = -1;
        for (Component c : lines) {
            String p = plain(c.getString());
            if (p.contains("$") || p.contains("price")) {
                double v = lastNumber(p);
                if (v > 0) { price = v; if (p.contains("price")) break; }
            }
        }
        if (price <= 0) return;
        lines.add(Component.literal("§7Each: §a$" + fmt(price / st.getCount())));
    }

    /** The key: searches /ah for the item in your hand. */
    private static void ahKey(net.minecraft.client.Minecraft mc) {
        Module m = Registry.donutAh;
        if (!on(m) || mc.gui.screen() != null || mc.player == null || !onDonut()) return;
        if (!Keys.pressed("donutah", m.getI("key"))) return;
        net.minecraft.world.item.ItemStack held = mc.player.getMainHandItem();
        if (held.isEmpty()) { Minecraft.getMinecraft().addChat("§b[OpenClient] §fHold an item to search the auction house for it."); return; }
        String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).getPath().replace('_', ' ');
        G.sendChat("/ah " + name);
    }

    // ------------------------------------------------------------------ tick

    private static int t = 0;

    public static void tick() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        String ip = G.serverAddress();
        if (ip == null ? server != null : !ip.equals(server)) {          // a new server: start counting again
            server = ip;
            money = shards = startMoney = startShards = -1;
            startAt = 0L;
            combatEnd = 0L;
            stillSince = 0L;
        }
        if (mc.player == null || !onDonut()) return;
        if ((t++ % 10) == 0 && (on(Registry.donutMoney) || on(Registry.donutAfk))) readBoard();
        afkTick(mc.player);
        if (on(Registry.donutCombat)) combatTick(mc.player);
        ahKey(mc);
    }
}
