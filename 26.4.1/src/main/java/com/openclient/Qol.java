package com.openclient;

import com.openclient.compat.Minecraft;
import com.openclient.compat.Old;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The few things the 3.7 mods (Quick Play, Party List, Name Alert, Auto Profile, FPS Saver, Pack Switcher) need from Minecraft itself. */
final class Qol {
    private Qol() {}

    static String me() {
        try { return Minecraft.real().getUser().getName(); } catch (Throwable t) { return ""; }
    }

    /** The small text above the hotbar. */
    static void bar(String s) { Old.actionBar(s); }

    /** Sends a chat message or a command, like you typed it. */
    static void send(String s) { G.sendChat(s); }

    static void ding(float vol, float pitch) {
        try { KillAudio.ui(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING, vol, pitch); } catch (Throwable ignored) {}
    }

    static boolean hypixel() { return QolMods.onHypixel(); }
    static boolean inWorld() { return G.inGame(); }
    static boolean single() { return G.singleplayer(); }
    /** No menu is open, or only the chat. */
    static boolean playing() {
        net.minecraft.client.gui.screens.Screen s = Minecraft.real().gui.screen();
        return inWorld() && (s == null || s instanceof net.minecraft.client.gui.screens.ChatScreen);
    }

    /** One piece of a chat line: its text, and how to make a new piece that looks (and clicks) the same. */
    static Component light(Component msg, NameAlert.Painter p) {
        MutableComponent out = Component.empty();
        msg.visitUnbounded((style, t) -> {
            for (String s : p.paint(t)) out.append(Component.literal(s).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    // ---- texture packs

    /** Every pack in your folder: {id, name}. */
    static List<String[]> packs() {
        List<String[]> out = new ArrayList<String[]>();
        PackRepository r = Minecraft.real().getResourcePackRepository();
        r.reload();
        for (Pack p : r.getAvailablePacks()) if (yours(p)) out.add(new String[]{p.getId(), p.getTitle().getString()});
        return out;
    }

    /** Packs you added yourself (not Minecraft's, a mod's or the server's). */
    private static boolean yours(Pack p) { return p.getId().startsWith("file/"); }

    /** The packs that are on right now, the strongest one last. */
    static List<String> packsOn() { return new ArrayList<String>(Minecraft.real().getResourcePackRepository().getSelectedIds()); }

    /** Uses exactly these packs (the strongest one last), like pressing Done in the Resource Packs screen. */
    static void usePacks(List<String> ids) {
        PackRepository r = Minecraft.real().getResourcePackRepository();
        r.setSelected(ids);
        Minecraft.real().options.updateResourcePacks(r);
    }
}
