package com.openclient.compat;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

import java.io.File;

/**
 * Stand-in for 1.8.9's Minecraft object, so the old code (mc.thePlayer, mc.currentScreen, mc.displayWidth...)
 * keeps working. The fields are copied from the real game every tick and every frame (refresh()).
 * real() gives the real 1.21.11 Minecraft for anything new.
 */
public final class Minecraft {
    private static final Minecraft INSTANCE = new Minecraft();

    public LocalPlayer thePlayer;
    public ClientLevel theWorld;
    public Screen currentScreen;
    public int displayWidth = 854, displayHeight = 480;
    public final FontRenderer fontRendererObj = FontRenderer.INSTANCE;
    public File mcDataDir;
    public final GameSettings gameSettings = new GameSettings();
    private final TextureManager textures = new TextureManager();
    private final Session session = new Session();

    private Minecraft() {}

    public static Minecraft getMinecraft() {
        if (INSTANCE.mcDataDir == null) {
            INSTANCE.mcDataDir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().toFile();
            INSTANCE.refresh();
        }
        return INSTANCE;
    }

    public static net.minecraft.client.Minecraft real() { return net.minecraft.client.Minecraft.getInstance(); }

    /** Copies the live values from the real game. */
    public void refresh() {
        net.minecraft.client.Minecraft mc = real();
        if (mc == null) return;
        thePlayer = mc.player;
        theWorld = mc.level;
        currentScreen = mc.gui == null ? null : mc.gui.screen();
        if (mc.getWindow() != null) {
            displayWidth = Math.max(1, mc.getWindow().getWidth());
            displayHeight = Math.max(1, mc.getWindow().getHeight());
        }

    }

    /** GUI scale (screen pixels per GUI pixel). */
    public static int guiScale() {
        net.minecraft.client.Minecraft mc = real();
        return mc == null || mc.getWindow() == null ? 2 : Math.max(1, (int) Math.round(mc.getWindow().getGuiScale()));
    }

    public void displayGuiScreen(Screen s) {
        real().gui.setScreen(s);
        currentScreen = real().gui.screen();
    }

    public boolean inGameHasFocus() { return real().gui.screen() == null && real().isWindowActive(); }

    public boolean isFullScreen() { return (Boolean) real().options.fullscreen().get(); }

    public void toggleFullscreen() { real().options.fullscreen().set(!isFullScreen()); }

    /** Runs this on the game's own thread (like 1.8.9's addScheduledTask). */
    public void execute(Runnable r) { real().execute(r); }

    /** Shows a message in your chat (only you see it). */
    public void addChat(String s) {
        if (real().player != null) real().player.sendSystemMessage(net.minecraft.network.chat.Component.literal(s));
    }

    /** Closes the game. */
    public void shutdown() { real().stop(); }

    public TextureManager getTextureManager() { return textures; }

    public Session getSession() { return session; }

    public boolean isSingleplayer() { return real().hasSingleplayerServer(); }

    public static int getDebugFPS() { return real().getFps(); }

    public static long getSystemTime() { return System.currentTimeMillis(); }

    /** The player's name and id. */
    public static final class Session {
        public String getUsername() { return real().getUser().getName(); }
        public java.util.UUID getId() { return real().getUser().getProfileId(); }
        /** Your account id without dashes. */
        public String getPlayerID() { java.util.UUID u = real().getUser().getProfileId(); return u == null ? "" : u.toString().replace("-", ""); }
        public String getToken() { return real().getUser().getAccessToken(); }
    }

    /** The few game settings the old code reads; everything else lives in real().options. */
    public static final class GameSettings {
        public net.minecraft.client.Options real() { return Minecraft.real().options; }
        public boolean hideGUI() { return Minecraft.real().gui.hud.isHidden(); }
        /** 0 = first person, 1 = behind, 2 = in front. */
        public int thirdPersonView() {
            net.minecraft.client.CameraType t = Minecraft.real().options.getCameraType();
            return t.isFirstPerson() ? 0 : (t.isMirrored() ? 2 : 1);
        }
    }
}
