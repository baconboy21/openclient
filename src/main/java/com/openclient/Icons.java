package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/** The little pictures on the mod cards. All of them live in one image (icons.png, 8 cells across, 64 px each). */
public final class Icons {
    public static final ResourceLocation ATLAS = new ResourceLocation("openclient", "textures/gui/icons.png");
    private static final String[] NAMES = {"cube", "list", "gauge", "mouse", "compass", "wifi", "chip", "hourglass", "sun", "bolt",
            "arrows", "food", "layers", "runner", "flask", "stack", "shield", "keyboard", "progress", "uparrow", "clock", "chat",
            "magnifier", "eye", "angle", "bulb", "dashedcube", "moon", "cloud", "crosshair", "tag", "cape", "drop", "cubeoutline",
            "ceiling", "gear", "sneak", "puzzle", "info", "bars", "grid", "shirt", "search", "close", "minus", "move",
            "reset", "back", "cursor", "play", "pause", "next", "prev", "music", "sword", "stickman",
            "pencil", "user", "palette", "sparkle", "sliders", "doc", "heart", "forward",
            "fire", "pixelsword"};
    private static final Map<String, Integer> BY_NAME = new HashMap<String, Integer>();
    private static final Map<String, Integer> BY_MODULE = new HashMap<String, Integer>();

    static {
        for (int i = 0; i < NAMES.length; i++) BY_NAME.put(NAMES[i], i);
        String[][] m = {
                {"quickplay", "play"}, {"partylist", "user"}, {"namemenu", "user"}, {"namealert", "chat"}, {"autoprofile", "layers"}, {"fpssaver", "gauge"}, {"freshaim", "mouse"}, {"packswitch", "arrows"}, {"dropprotect", "shield"}, {"scoreboard", "list"}, {"fps", "gauge"}, {"cps", "cursor"}, {"coords", "compass"}, {"ping", "wifi"},
                {"mem", "chip"}, {"playtime", "hourglass"}, {"day", "sun"}, {"combo", "bolt"}, {"reach", "arrows"},
                {"saturation", "food"}, {"pack", "layers"}, {"togglestate", "runner"}, {"potions", "flask"},
                {"itemcounter", "stack"}, {"armor", "shield"}, {"keystrokes", "keyboard"}, {"breakprogress", "progress"},
                {"jumpreset", "uparrow"}, {"clock", "clock"}, {"cpu", "chip"}, {"togglesprint", "runner"},
                {"togglesneak", "sneak"}, {"zoom", "magnifier"}, {"freelook", "eye"}, {"fovchanger", "angle"},
                {"targethud", "crosshair"}, {"discordoverlay", "chat"}, {"hypixelutils", "chat"}, {"bedwarsextras", "tag"}, {"traphud", "tag"}, {"resourcehud", "tag"}, {"hurtcam", "crosshair"}, {"fullbright", "bulb"}, {"hitboxes", "dashedcube"}, {"timechanger", "moon"}, {"fog", "cloud"},
                {"crosshair", "crosshair"}, {"nick", "tag"}, {"cape", "cape"}, {"nametags", "tag"}, {"hitcolor", "drop"},
                {"media", "music"}, {"discord", "chat"}, {"outline", "cubeoutline"}, {"heightlimit", "ceiling"},
                {"capepresets", "cape"}, {"g_capes", "cape"}, {"headless", "eye"}, {"skinchanger", "shirt"}, {"custommodel", "cube"}, {"menusky", "cloud"}, {"gamesky", "cloud"}, {"menufps", "gauge"}, {"hidearmor", "shield"}, {"cooldowns", "hourglass"}, {"motionblur", "arrows"}, {"colorsat", "drop"}, {"itemphysics", "cube"}, {"oldanim", "arrows"}, {"smoothf5", "arrows"}, {"celestialweather", "moon"}, {"tiktok", "play"}, {"cosmetics", "sliders"}, {"wings", "cape"}, {"customsword", "sword"}, {"hats", "sparkle"}, {"masks", "eye"}, {"pets", "heart"}, {"auras", "sparkle"}, {"trails", "arrows"}, {"ghost", "eye"}, {"ranks", "cape"}, {"stars", "tag"}, {"smoothsneak", "arrows"}, {"fpsboost", "gauge"}, {"rawinput", "arrows"}, {"memsaver", "cube"}, {"hotbarlock", "gear"},
                {"emotes", "stickman"}, {"perfboost", "bolt"}, {"discordrpc", "chat"}, {"unfocusedfps", "gauge"}, {"chattime", "clock"}, {"chat", "chat"}, {"hudborders", "layers"}, {"handswitch", "arrows"}, {"bossbar", "eye"}, {"statsoverlay", "bars"}, {"menupic", "palette"}, {"serverbtn", "play"},
                {"autogg", "chat"}, {"chatcopy", "doc"}, {"killsound", "music"}, {"autowho", "search"}, {"sessionstats", "bars"}, {"hotbarnums", "list"}, {"photomode", "eye"}, {"lowfire", "fire"}, {"combosound", "music"}, {"wtap", "runner"}, {"pausemenu", "pause"}, {"simplef3", "info"}, {"skipfront", "eye"}, {"f5crosshair", "crosshair"}, {"questreminder", "doc"}, {"chatmacros", "keyboard"},
                {"autocopy", "layers"}, {"benchmark", "gauge"}, {"soundmixer", "music"}, {"pvplooks", "pixelsword"}, {"blockcounter", "cube"}, {"afkstatus", "hourglass"}, {"borderless", "move"},
                {"colorblind", "eye"}, {"reducemotion", "pause"}, {"mousetrail", "mouse"}, {"g_chat", "chat"}, {"g_sounds", "music"}, {"g_shots", "grid"}, {"g_f5", "eye"}, {"g_hand", "sword"}, {"g_hypixel", "tag"},
                {"g_sky", "cloud"}, {"g_hits", "heart"}, {"g_popups", "eye"}, {"g_sprint", "runner"}, {"g_name", "tag"}, {"g_discord", "user"},
                {"g_access", "bulb"}, {"updatecheck", "bolt"}, {"hitparticles", "sparkle"}, {"killfx", "sparkle"}, {"killstreak", "fire"}, {"spawnfx", "bolt"}, {"blockglow", "cube"}, {"shottrails", "arrows"}, {"hudthemes", "palette"}, {"hitfx", "bolt"}, {"glasshud", "layers"}, {"outfits", "shirt"}, {"setup", "sparkle"}, {"polyglass", "layers"}, {"winfx", "heart"}, {"respawnbeep", "music"}, {"bedsounds", "music"}, {"crashreports", "doc"}, {"duelsstats", "sword"},
                {"skywarsoverlay", "bars"}, {"bridgegoals", "tag"}, {"itempos", "move"}, {"gallery", "grid"}, {"noachieve", "eye"}, {"textui", "list"}, {"elytra", "cape"}, {"enchants", "flask"}};
        for (String[] p : m) BY_MODULE.put(p[0], BY_NAME.get(p[1]));
    }

    private Icons() {}

    public static int forModule(String id) {
        Integer i = BY_MODULE.get(id);
        return i == null ? 0 : i.intValue();
    }

    public static int named(String name) {
        Integer i = BY_NAME.get(name);
        return i == null ? 0 : i.intValue();
    }

    /** The same, but it can sit between two whole numbers (the big icons on the cards must be exactly in the middle). */
    public static void drawAt(int idx, float x, float y, float size, int argb) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        GlStateManager.scale(size / 64f, size / 64f, 1f);
        draw(idx, 0, 0, 64, argb);
        GlStateManager.popMatrix();
    }

    /** Draws icon number idx as a size x size square, tinted with argb. */
    public static void draw(int idx, int x, int y, int size, int argb) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(ATLAS);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(((argb >> 16) & 255) / 255f, ((argb >> 8) & 255) / 255f, (argb & 255) / 255f,
                ((argb >>> 24) & 255) / 255f);
        Gui.drawScaledCustomSizeModalRect(x, y, (idx % 8) * 64, (idx / 8) * 64, 64, 64, size, size, 512f, 576f);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }
}
