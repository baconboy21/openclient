package com.openclient;

import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Makes "Open resource pack folder" and OptiFine's "Shaders Folder" work when the game's folder has a space in its name.
 * Minecraft 1.8.9 hands Windows one long line of text for this. With Forge on, Java splits that line at every space,
 * so Windows looks for a folder that doesn't exist. Here the whole path is given at once.
 */
public class FolderButtons {
    private static final int PACKS_ID = 2, SHADERS_ID = 201;

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onClick(GuiScreenEvent.ActionPerformedEvent.Pre e) {
        if (e.gui == null || e.button == null) return;
        File dir = null;
        if (e.gui instanceof GuiScreenResourcePacks && e.button.id == PACKS_ID) dir = Minecraft.getMinecraft().getResourcePackRepository().getDirResourcepacks();
        else if (e.button.id == SHADERS_ID && e.gui.getClass().getName().equals("net.optifine.shaders.gui.GuiShaders")) dir = new File(Minecraft.getMinecraft().mcDataDir, "shaderpacks");
        if (dir == null) return;
        e.button.playPressSound(Minecraft.getMinecraft().getSoundHandler());
        e.setCanceled(true);
        open(dir);
    }

    /** Opens a folder on the computer. It runs on the side, so the game never waits for it. */
    static void open(final File folder) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                File d = folder.getAbsoluteFile();
                try { d = d.getCanonicalFile(); } catch (Throwable ignored) {}
                if (!d.exists()) d.mkdirs();
                try { java.awt.Desktop.getDesktop().open(d); }
                catch (Throwable first) {
                    try { new ProcessBuilder("explorer.exe", d.getPath()).start(); }
                    catch (Throwable second) { System.out.println("[OpenClient] Couldn't open " + d + ": " + second); }
                }
            }
        }, "OpenClient folder");
        t.setDaemon(true);
        t.start();
    }
}
