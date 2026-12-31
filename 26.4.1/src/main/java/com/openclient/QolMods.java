package com.openclient;

import com.openclient.compat.EnumChatFormatting;
import net.minecraft.network.chat.Component;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Small quality-of-life mods: background FPS limit, chat timestamps, compact chat, chat settings, Auto GG, no achievement popups. */
public final class QolMods {
    private QolMods() {}

    // ---- background FPS limit
    private static boolean lowered = false;
    private static int savedLimit = 0;

    // ---- compact chat
    private static String lastText = null;
    private static int lastCount = 0;

    // ---- auto gg
    private static long ggAt = 0L, lastGg = 0L;
    private static int chatTick = 0;

    /** Every game tick (from OpenClient). */
    public static void tick() {
        net.minecraft.client.Minecraft mc = G.mc();
        net.minecraft.client.Options o = mc.options;

        // background FPS limit
        boolean want = Registry.unfocusedFps != null && Registry.unfocusedFps.isOn() && !mc.isWindowActive();
        if (want && !lowered) { savedLimit = o.framerateLimit().get(); lowered = true; }
        if (want) {
            int lim = Math.max(10, Math.round(Registry.unfocusedFps.getF("limit")));
            if (o.framerateLimit().get() != lim) o.framerateLimit().set(lim);
        } else if (lowered) {
            o.framerateLimit().set(savedLimit);
            lowered = false;
        }

        smallChat(mc);
        applyChat(mc);


        // auto gg (sent a moment after the game ends)
        if (ggAt != 0L && System.currentTimeMillis() >= ggAt) {
            ggAt = 0L;
            if (mc.player != null && Registry.autoGg.isOn()) {
                String msg = Registry.autoGg.getS("msg").trim();
                if (msg.length() > 0) G.sendChat(msg);
            }
        }
    }

    /**
     * Every chat line, just before it is shown (from the chat mixin). Gives back the line to really show.
     * removeLast: called when the line before was the same one (Compact Chat), so the old copy goes away.
     */
    public static Component onChat(Component msg, Runnable removeLast) {
        if (msg == null) return null;
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(msg.getString());
        if (plain == null) plain = "";
        try { GameEvents.onChat(plain); } catch (Throwable ignored) {}
        try { if (Registry.trapHud != null && Registry.trapHud.isOn()) TrapHud.onChat(plain); } catch (Throwable ignored) {}
        try { Bedwars.learnFromChat(plain); } catch (Throwable ignored) {}
        try { Party.chat(plain, G.legacy(msg)); } catch (Throwable ignored) {}
        msg = bowDistance(msg, plain);
        try { if (NameAlert.said(plain)) { NameAlert.ding(); if (Registry.nameAlert.getB("light")) msg = Qol.light(msg, NameAlert.PAINTER); } } catch (Throwable ignored) {}

        // auto gg on Hypixel game end
        if (Registry.autoGg != null && Registry.autoGg.isOn() && onHypixel()) {
            String t = plain.trim();
            if ((t.equals("Reward Summary") || t.startsWith("1st Killer -") || t.startsWith("Winner -") || t.startsWith("Winners -"))
                    && System.currentTimeMillis() - lastGg > 15000L) {
                lastGg = System.currentTimeMillis();
                ggAt = lastGg + (long) (Registry.autoGg.getF("delay") * 1000f);
            }
        }

        boolean stamp = Registry.chatTime != null && Registry.chatTime.isOn();
        boolean stack = Registry.chat != null && Registry.chat.isOn() && Registry.chat.getB("compact");
        if (!stack) lastText = null;
        Component out = msg;
        if (stack) {
            boolean same = plain.length() > 0 && plain.equals(lastText);
            if (same) {
                lastCount++;
                try { removeLast.run(); } catch (Throwable ignored) {}
                out = msg.copy().append(Component.literal(" \u00a77(x" + lastCount + ")"));
            } else {
                lastText = plain;
                lastCount = 1;
            }
        }
        if (stamp) out = Component.literal(stampText(stampNow())).append(out);
        return out;
    }

    private static final java.util.regex.Pattern HP = java.util.regex.Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)?(\\w{1,16}) is on [\\d.]+ ?(?:HP|\u2764)!?$");

    /** Bed Wars Extras: "Name is on 12 HP!" gets how far away they are. */
    private static Component bowDistance(Component msg, String plain) {
        Module bw = Registry.bedwarsExtras;
        if (bw == null || !bw.isOn() || !bw.getB("bowdist")) return msg;
        java.util.regex.Matcher m = HP.matcher(plain.trim());
        net.minecraft.client.Minecraft mc = G.mc();
        if (!m.find() || mc.level == null || mc.player == null) return msg;
        for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
            if (p.getScoreboardName().equalsIgnoreCase(m.group(1))) {
                return msg.copy().append(Component.literal(" \u00a77(" + (int) mc.player.distanceTo(p) + "m)"));
            }
        }
        return msg;
    }

    /** Hide Popups: true = this popup box is not shown (achievements, new recipes, tutorial hints). */
    public static boolean hideToast(Object t) {
        Module m = Registry.noAchieve;
        if (m == null || !m.isOn() || t == null) return false;
        if (t instanceof net.minecraft.client.gui.components.toasts.AdvancementToast) return true;
        if (t instanceof net.minecraft.client.gui.components.toasts.RecipeToast) return m.getB("recipes");
        if (t instanceof net.minecraft.client.gui.components.toasts.TutorialToast) return m.getB("tutorial");
        return false;
    }

    /** Hypixel Utilities: lines that are hidden completely (lobby join messages, Ticket Machine). */
    public static boolean hide(Component msg) {
        Module hu = Registry.hypixelUtils;
        if (msg == null || hu == null || !hu.isOn()) return false;
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(msg.getString());
        if (plain == null) return false;
        if (hu.getB("joins") && (plain.endsWith("joined the lobby!") || plain.endsWith("slid into the lobby!")
                || plain.matches("^.* has (joined|quit) ?(\\(\\d+/\\d+\\))?!?$"))) return true;
        return hu.getB("tickets") && plain.contains("Ticket Machine");
    }

    // ---- Chat Settings: Minecraft's own chat options, set from the module
    private static void applyChat(net.minecraft.client.Minecraft mc) {
        Module m = Registry.chat;
        double big = bigChat();
        if (big != bigWas) {                                  // over 100%: Minecraft's own option stops at 100, so ChatComponentMixin makes it bigger
            bigWas = big;
            try { mc.gui.hud.getChat().rescaleChat(); } catch (Throwable ignored) {}
        }
        if (m == null || !m.isOn() || (chatTick++ % 5) != 0) return;
        net.minecraft.client.Options o = mc.options;
        if (Settings.getStr("chat.width", "").length() == 0) seedChat(o);     // the first time: start from your current chat
        double scale = Math.min(1.0, m.getF("scale") / 100f);
        double width = (m.getF("width") - 40f) / 280f;
        double hOpen = (m.getF("hopen") - 20f) / 160f;
        double hClosed = (m.getF("hclosed") - 20f) / 160f;
        double opacity = m.getF("opacity") / 100f;
        boolean colors = m.getB("colors");
        if (near(o.chatScale().get(), scale) && near(o.chatWidth().get(), width) && near(o.chatHeightFocused().get(), hOpen)
                && near(o.chatHeightUnfocused().get(), hClosed) && near(o.chatOpacity().get(), opacity) && o.chatColors().get() == colors) return;
        o.chatScale().set(scale);
        o.chatWidth().set(width);
        o.chatHeightFocused().set(hOpen);
        o.chatHeightUnfocused().set(hClosed);
        o.chatOpacity().set(opacity);
        o.chatColors().set(colors);
        try { mc.gui.hud.getChat().rescaleChat(); } catch (Throwable ignored) {}
        try { o.save(); } catch (Throwable ignored) {}
    }

    private static double bigWas = 0;

    /** Chat text size when it is over 100% (1.5 = 150%), or 0 for Minecraft's own size. */
    public static double bigChat() {
        Module m = Registry.chat;
        if (m == null || !m.isOn()) return 0;
        double s = m.getF("scale") / 100.0;
        return s > 1.001 ? s : 0;
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.004; }

    private static void seedChat(net.minecraft.client.Options o) {
        Settings.set("chat.scale", Math.round(o.chatScale().get() * 20f) * 5f);
        Settings.set("chat.width", Math.round((o.chatWidth().get() * 280f + 40f) / 10f) * 10f);
        Settings.set("chat.hopen", Math.round((o.chatHeightFocused().get() * 160f + 20f) / 10f) * 10f);
        Settings.set("chat.hclosed", Math.round((o.chatHeightUnfocused().get() * 160f + 20f) / 10f) * 10f);
        Settings.set("chat.opacity", Math.max(10f, Math.round(o.chatOpacity().get() * 20f) * 5f));
        Settings.set("chat.colors", o.chatColors().get());
    }

    /** "Back to the normal Minecraft chat". */
    public static void resetChat() {
        Settings.set("chat.scale", 100f);
        Settings.set("chat.width", 320f);
        Settings.set("chat.hopen", 180f);
        Settings.set("chat.hclosed", 90f);
        Settings.set("chat.opacity", 100f);
        Settings.set("chat.colors", true);
    }

    /** Chat Timestamps: how the time looks and its color. */
    public static final String[] STAMP_LOOKS = {"[14:05]", "14:05 |", "(14:05)", "14:05 >", "14:05"};
    public static final String[] STAMP_COLOR_NAMES = {"Gray", "Dark gray", "White", "Yellow", "Gold", "Aqua", "Green", "Light purple", "Red", "Blue"};
    private static final String STAMP_CODES = "78fe6bad c9".replace(" ", "");

    /** The time in front of a message, like "§7[14:05] §r". */
    public static String stampText(String time) {
        Module m = Registry.chatTime;
        int look = m == null ? 0 : m.getI("look"), col = m == null ? 0 : m.getI("color");
        String t = look == 0 ? "[" + time + "]" : look == 1 ? time + " |" : look == 2 ? "(" + time + ")" : look == 3 ? time + " >" : time;
        return "\u00a7" + STAMP_CODES.charAt(Math.max(0, Math.min(STAMP_CODES.length() - 1, col))) + t + " \u00a7r";
    }

    /** The time right now, as Chat Timestamps is set up ("14:05", "2:05 PM", with seconds or not). */
    public static String stampNow() {
        Module m = Registry.chatTime;
        boolean twelve = m.getI("format") == 1, secs = m.getB("seconds");
        String pattern = (twelve ? "h:mm" : "HH:mm") + (secs ? ":ss" : "") + (twelve ? " a" : "");
        return new SimpleDateFormat(pattern, Locale.US).format(new Date());
    }

    static boolean onHypixel() {
        String ip = G.serverAddress();
        return ip != null && ip.toLowerCase(Locale.US).contains("hypixel");
    }

    /** Once, after the first start or after loading a Clean Profile: chat text half as big, like the HUD. */
    private static void smallChat(Object mc) {
        if (!Settings.getBool("chat.small", false)) return;
        Settings.remove("chat.small");
        net.minecraft.client.Options o = net.minecraft.client.Minecraft.getInstance().options;
        o.chatScale().set(0.5);
        Settings.set("chat.scale", 50f);
        try { o.save(); } catch (Throwable ignored) {}
        Settings.save();
    }
}
