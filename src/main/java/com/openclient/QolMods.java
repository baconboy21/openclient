package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.Display;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Small quality-of-life mods: background FPS limit, chat timestamps, compact chat, Auto GG, no achievement popups. */
public class QolMods {
    // ---- background FPS limit
    private boolean lowered = false;
    private int savedLimit = 0;

    // ---- compact chat
    private static final int ID_BASE = 0x4F430000;   // our own chat line ids, far away from the game's
    private int nextId = 0;
    private int lastId = 0;
    private String lastText = null;
    private int lastCount = 0;

    // ---- auto gg
    private long ggAt = 0L;
    private long lastGg = 0L;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();

        // background FPS limit
        boolean want = Registry.unfocusedFps != null && Registry.unfocusedFps.isOn() && !Display.isActive();
        if (want && !lowered) {
            savedLimit = mc.gameSettings.limitFramerate;
            lowered = true;
        }
        if (want) {
            mc.gameSettings.limitFramerate = Math.max(5, Math.round(Registry.unfocusedFps.getF("limit")));
        } else if (lowered) {
            mc.gameSettings.limitFramerate = savedLimit;
            lowered = false;
        }

        try { QuickPlay.key(); PackSwitch.key(); AutoProfile.tick(); } catch (Throwable t) { Knives.logOnce("3.7 mods", t); }
        smallChat(mc);
        applyChat(mc);

        // no achievement popups
        if (Registry.noAchieve != null && Registry.noAchieve.isOn() && mc.guiAchievement != null) {
            try { mc.guiAchievement.clearAchievements(); } catch (Throwable ignored) {}
        }

        // auto gg (sent a moment after the game ends)
        if (ggAt != 0L && System.currentTimeMillis() >= ggAt) {
            ggAt = 0L;
            if (mc.thePlayer != null && Registry.autoGg.isOn()) {
                String msg = Registry.autoGg.getS("msg").trim();
                if (msg.length() > 0) mc.thePlayer.sendChatMessage(msg);
            }
        }
    }

    /** Runs last, after every other chat mod, so it sees the final message. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onChat(ClientChatReceivedEvent e) {
        if (e.message == null || e.type == 2) return;          // 2 = the small text above the hotbar
        Minecraft mc = Minecraft.getMinecraft();
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(e.message.getUnformattedText());
        if (plain == null) plain = "";

        try { Party.chat(plain, e.message.getFormattedText()); } catch (Throwable ignored) {}
        try { if (NameAlert.said(plain)) { NameAlert.ding(); if (Registry.nameAlert.getB("light")) e.message = Qol.light(e.message, NameAlert.PAINTER); } } catch (Throwable ignored) {}

        // auto gg on Hypixel game end
        if (Registry.autoGg != null && Registry.autoGg.isOn() && onHypixel(mc)) {
            String t = plain.trim();
            if ((t.equals("Reward Summary") || t.startsWith("1st Killer -") || t.startsWith("Winner -") || t.startsWith("Winners -"))
                    && System.currentTimeMillis() - lastGg > 15000L) {
                lastGg = System.currentTimeMillis();
                ggAt = lastGg + (long) (Registry.autoGg.getF("delay") * 1000f);
            }
        }

        boolean stamp = Registry.chatTime != null && Registry.chatTime.isOn();
        boolean stack = Registry.chat != null && Registry.chat.isOn() && Registry.chat.getB("compact") && mc.ingameGUI != null;
        if (!stamp && !stack) { lastText = null; return; }

        IChatComponent msg = e.message;
        if (stack) {
            boolean same = plain.length() > 0 && plain.equals(lastText);
            if (same) lastCount++;
            else {
                lastText = plain;
                lastCount = 1;
                lastId = ID_BASE + (nextId++ % 4096);
            }
            if (lastCount > 1) {
                msg = msg.createCopy();
                msg.appendSibling(new ChatComponentText(" §7(x" + lastCount + ")"));
            }
        }
        if (stamp) msg = withTime(msg);
        if (stack) {
            e.setCanceled(true);
            mc.ingameGUI.getChatGUI().printChatMessageWithOptionalDeletion(msg, lastId);   // same id = the old copy is replaced
        } else {
            e.message = msg;
        }
    }

    // ---- Chat Settings: Minecraft's own chat options, set from the module
    private int chatTick = 0;

    /** Chat text size for new players and a Clean Profile: half of normal, like the HUD (it can go down to 25% in Chat Settings). */
    private static final float SMALL_CHAT = 0.5f;

    /** Once, after the first start or after loading a Clean Profile. Chat Settings may be off, so this sets Minecraft's own chat option. */
    private static void smallChat(Minecraft mc) {
        if (!Settings.getBool("chat.small", false) || mc.gameSettings == null) return;
        Settings.remove("chat.small");
        mc.gameSettings.chatScale = SMALL_CHAT;
        Settings.set("chat.scale", SMALL_CHAT * 100f);
        try { if (mc.ingameGUI != null) mc.ingameGUI.getChatGUI().refreshChat(); } catch (Throwable ignored) {}
        try { mc.gameSettings.saveOptions(); } catch (Throwable ignored) {}
        Settings.save();
    }

    private void applyChat(Minecraft mc) {
        Module m = Registry.chat;
        if (m == null || !m.isOn() || (chatTick++ % 5) != 0) return;
        net.minecraft.client.settings.GameSettings gs = mc.gameSettings;
        if (Settings.getStr("chat.width", "").length() == 0) seedChat(gs);     // the first time: start from your current chat
        float scale = m.getF("scale") / 100f;
        float width = (m.getF("width") - 40f) / 280f;
        float hOpen = (m.getF("hopen") - 20f) / 160f;
        float hClosed = (m.getF("hclosed") - 20f) / 160f;
        float opacity = m.getF("opacity") / 100f;
        boolean colors = m.getB("colors");
        if (near(gs.chatScale, scale) && near(gs.chatWidth, width) && near(gs.chatHeightFocused, hOpen)
                && near(gs.chatHeightUnfocused, hClosed) && near(gs.chatOpacity, opacity) && gs.chatColours == colors) return;
        gs.chatScale = scale;
        gs.chatWidth = width;
        gs.chatHeightFocused = hOpen;
        gs.chatHeightUnfocused = hClosed;
        gs.chatOpacity = opacity;
        gs.chatColours = colors;
        try { if (mc.ingameGUI != null) mc.ingameGUI.getChatGUI().refreshChat(); } catch (Throwable ignored) {}
        try { gs.saveOptions(); } catch (Throwable ignored) {}
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) < 0.004f; }

    private static void seedChat(net.minecraft.client.settings.GameSettings gs) {
        Settings.set("chat.scale", Math.round(gs.chatScale * 20f) * 5f);
        Settings.set("chat.width", Math.round((gs.chatWidth * 280f + 40f) / 10f) * 10f);
        Settings.set("chat.hopen", Math.round((gs.chatHeightFocused * 160f + 20f) / 10f) * 10f);
        Settings.set("chat.hclosed", Math.round((gs.chatHeightUnfocused * 160f + 20f) / 10f) * 10f);
        Settings.set("chat.opacity", Math.max(10f, Math.round(gs.chatOpacity * 20f) * 5f));
        Settings.set("chat.colors", gs.chatColours);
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

    private static IChatComponent withTime(IChatComponent msg) {
        IChatComponent out = new ChatComponentText(stampText(stampNow()));
        out.appendSibling(msg);
        return out;
    }

    static boolean onHypixel(Minecraft mc) {
        return mc.getCurrentServerData() != null && mc.getCurrentServerData().serverIP != null
                && mc.getCurrentServerData().serverIP.toLowerCase(Locale.US).contains("hypixel");
    }
}
