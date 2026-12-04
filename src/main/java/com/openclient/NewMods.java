package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Target panel, lobby chat cleanup, bow distance and TNT Tag countdown ticks. */
public class NewMods {
    private static final Pattern HP = Pattern.compile("^(?:\\[[^\\]]+\\]\\s*)?(\\w{1,16}) is on [\\d.]+ ?(?:HP|❤)!?$");

    private int lastLevel = -1;

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type == 2) return;
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(e.message.getUnformattedText());
        if (plain == null) return;
        if (Registry.trapHud != null && Registry.trapHud.isOn()) TrapHud.onChat(plain);
        Bedwars.learnFromChat(plain);
        Module hu = Registry.hypixelUtils;
        if (hu != null && hu.isOn()) {
            if (hu.getB("joins") && (plain.endsWith("joined the lobby!") || plain.endsWith("slid into the lobby!")
                    || plain.matches("^.* has (joined|quit) ?(\\(\\d+/\\d+\\))?!?$"))) { e.setCanceled(true); return; }
            if (hu.getB("tickets") && plain.contains("Ticket Machine")) { e.setCanceled(true); return; }
        }
        Module bw = Registry.bedwarsExtras;
        if (bw != null && bw.isOn() && bw.getB("bowdist")) {
            Matcher m = HP.matcher(plain.trim());
            Minecraft mc = Minecraft.getMinecraft();
            if (m.find() && mc.theWorld != null && mc.thePlayer != null) {
                for (EntityPlayer p : mc.theWorld.playerEntities) {
                    if (p.getName().equalsIgnoreCase(m.group(1))) {
                        double d = mc.thePlayer.getDistanceToEntity(p);
                        e.message = e.message.createCopy().appendSibling(
                                new ChatComponentText(EnumChatFormatting.GRAY + " (" + (int) d + "m)"));
                        break;
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (Registry.resourceHud != null && Registry.resourceHud.isOn()) ResourceHud.tick(mc);
        Bedwars.tickTab(mc);
    }
}
