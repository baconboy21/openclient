package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** The few things the 3.7 mods (Quick Play, Party List, Name Alert, Auto Profile, FPS Saver, Pack Switcher) need from Minecraft itself. */
final class Qol {
    private Qol() {}

    static String me() {
        try { return Minecraft.getMinecraft().getSession().getUsername(); } catch (Throwable t) { return ""; }
    }

    /** The small text above the hotbar. */
    static void bar(String s) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI != null) mc.ingameGUI.setRecordPlaying(s, false);
    }

    /** Sends a chat message or a command, like you typed it. */
    static void send(String s) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) mc.thePlayer.sendChatMessage(s);
    }

    static void ding(float vol, float pitch) {
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (!KillAudio.playVanilla("note.pling", vol, pitch) && mc.thePlayer != null) mc.thePlayer.playSound("note.pling", vol, pitch);
        } catch (Throwable ignored) {}
    }

    static boolean hypixel() { return QolMods.onHypixel(Minecraft.getMinecraft()); }
    static boolean inWorld() { return Minecraft.getMinecraft().theWorld != null && Minecraft.getMinecraft().thePlayer != null; }
    static boolean single() { return Minecraft.getMinecraft().isSingleplayer(); }
    /** No menu is open, or only the chat. */
    static boolean playing() {
        net.minecraft.client.gui.GuiScreen s = Minecraft.getMinecraft().currentScreen;
        return inWorld() && (s == null || s instanceof net.minecraft.client.gui.GuiChat);
    }

    /** One piece of a chat line: its text, and how to make a new piece that looks (and clicks) the same. */
    static IChatComponent light(IChatComponent msg, NameAlert.Painter p) {
        IChatComponent out = new ChatComponentText("");
        for (Iterator<IChatComponent> it = msg.iterator(); it.hasNext(); ) {
            IChatComponent c = it.next();
            String t = c.getUnformattedTextForChat();
            if (t.length() == 0) continue;
            for (String s : p.paint(t)) out.appendSibling(new ChatComponentText(s).setChatStyle(c.getChatStyle().createDeepCopy()));
        }
        return out;
    }

    // ---- texture packs

    /** Every pack in your folder: {id, name}. */
    static List<String[]> packs() {
        List<String[]> out = new ArrayList<String[]>();
        ResourcePackRepository r = Minecraft.getMinecraft().getResourcePackRepository();
        r.updateRepositoryEntriesAll();
        for (ResourcePackRepository.Entry e : r.getRepositoryEntriesAll()) out.add(new String[]{e.getResourcePackName(), e.getResourcePackName()});
        return out;
    }

    /** The packs that are on right now, the strongest one last. */
    static List<String> packsOn() {
        List<String> out = new ArrayList<String>();
        for (ResourcePackRepository.Entry e : Minecraft.getMinecraft().getResourcePackRepository().getRepositoryEntries()) out.add(e.getResourcePackName());
        return out;
    }

    /** Uses exactly these packs (the strongest one last), like pressing Done in the Resource Packs screen. */
    static void usePacks(List<String> ids) {
        Minecraft mc = Minecraft.getMinecraft();
        ResourcePackRepository r = mc.getResourcePackRepository();
        r.updateRepositoryEntriesAll();
        List<ResourcePackRepository.Entry> now = new ArrayList<ResourcePackRepository.Entry>();
        for (String id : ids) for (ResourcePackRepository.Entry e : r.getRepositoryEntriesAll()) if (e.getResourcePackName().equals(id)) now.add(e);
        r.setRepositories(now);
        mc.gameSettings.resourcePacks.clear();
        mc.gameSettings.incompatibleResourcePacks.clear();
        for (ResourcePackRepository.Entry e : now) {
            mc.gameSettings.resourcePacks.add(e.getResourcePackName());
            if (e.func_183027_f() != 1) mc.gameSettings.incompatibleResourcePacks.add(e.getResourcePackName());
        }
        mc.gameSettings.saveOptions();
        mc.refreshResources();
    }
}
