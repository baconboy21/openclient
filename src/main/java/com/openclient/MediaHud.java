package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;

import java.awt.image.BufferedImage;

/** Now playing: song, artist, cover picture, a progress bar and play / pause / skip buttons. */
public class MediaHud extends HudElement {
    private static ResourceLocation artLoc;
    private static DynamicTexture artTex;
    private static int artCount = 0;

    public MediaHud() {
        super("media", "Media Player", false, 0.01f, 0.30f);
        cat("HUD");
        textOptions();
        bgOptions();
        bool("art", "Show cover picture", true);
        bool("buttons", "Show buttons (click them in chat or the pause menu)", true);
        bool("progress", "Show progress bar", true);
        bool("spotify", "Only show Spotify", false);
        bool("always", "Keep the box visible when nothing is playing (shows what is wrong)", true);
        key("kplay", "Key: play / pause", 0);
        key("knext", "Key: next song", 0);
        key("kprev", "Key: previous song", 0);
        section("LOBBY MUSIC");
        bool("lobbymusic", "Pause my music when a Hypixel game starts, play it again in the lobby", false);
        section("COLOR");
        col("barcol", "Progress bar color", 0x3D5AFE);
        section("SETTINGS");
    }

    private static String trim(HF f, String s, float max) {
        if (f.width(s) <= max) return s;
        while (s.length() > 1 && f.width(s + "...") > max) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private static String time(double sec) {
        int s = (int) sec;
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    private boolean visibleSong() {
        if (!MediaPlayer.active) return false;
        if (getB("spotify") && !MediaPlayer.app.toLowerCase().contains("spotify")) return false;
        return true;
    }

    @Override
    public void draw(Minecraft mc, boolean preview) {
        MediaPlayer.want();
        note = "Status: " + MediaPlayer.status + "  (a log is saved in .minecraft/openclient/media.log)";
        BufferedImage na = MediaPlayer.newArt;
        if (na != null) {
            MediaPlayer.newArt = null;
            try {
                if (artTex != null) { mc.getTextureManager().deleteTexture(artLoc); }
                artTex = new DynamicTexture(na);
                artLoc = mc.getTextureManager().getDynamicTextureLocation("ocmedia" + (artCount++), artTex);
            } catch (Throwable ignored) { artLoc = null; }
        } else if (MediaPlayer.artCleared) {
            artLoc = null;
        }

        boolean song = visibleSong();
        if (!song && !preview && !getB("always")) { w = 0; h = 0; return; }
        String title = song ? MediaPlayer.title : (preview ? "Song name" : "Nothing playing");
        String artist = song ? MediaPlayer.artist : (preview ? "Artist" : MediaPlayer.status);
        boolean playing = song ? MediaPlayer.playing : preview;
        double pos = song ? MediaPlayer.position() : (preview ? 62 : 0), dur = song ? MediaPlayer.dur : (preview ? 180 : 0);

        HF f = font();
        boolean art = getB("art"), btn = getB("buttons"), prog = getB("progress");
        w = 150;
        h = 6 + 36 + 4 + (prog ? 8 : 0) + (btn ? 14 : 0);
        if (!art) h = 6 + 24 + (prog ? 8 : 0) + (btn ? 14 : 0);
        drawBox(0, 0, w, h, getB("bg") ? bgColor() : 0);

        int tx = art ? 46 : 6;
        int y0 = 5;
        if (art) {
            if (artLoc != null && song) {
                mc.getTextureManager().bindTexture(artLoc);
                GlStateManager.color(1f, 1f, 1f, 1f);
                Gui.drawScaledCustomSizeModalRect(5, 5, 0f, 0f, 1, 1, 36, 36, 1f, 1f);
            } else {
                Ui.round(5, 5, 36, 36, 3f, 0xFF2A2A34);
                Icons.draw(Icons.named("music"), 13, 13, 20, 0xFF9A9AAA);
            }
        }
        float maxw = w - tx - 6;
        f.draw(trim(f, title, maxw), tx, y0, color(), getB("shadow"));
        f.draw(trim(f, artist, maxw), tx, y0 + f.height() + 2, 0xFFB0B0BC, getB("shadow"));
        int y = art ? 46 : 32;
        if (prog) {
            Gui.drawRect(6, y, w - 6, y + 2, 0x55FFFFFF);
            if (dur > 0) Gui.drawRect(6, y, 6 + (int) ((w - 12) * Math.min(1.0, pos / dur)), y + 2, color("barcol") | 0xFF000000);
            y += 6;
        }
        if (btn) {
            int cx = w / 2;
            Icons.draw(Icons.named("prev"), cx - 28, y, 12, 0xFFFFFFFF);
            Icons.draw(Icons.named(playing ? "pause" : "play"), cx - 6, y, 12, 0xFFFFFFFF);
            Icons.draw(Icons.named("next"), cx + 16, y, 12, 0xFFFFFFFF);
            f.draw(time(pos), 6, y, 0xFFB0B0BC, false);
            String d = time(dur);
            f.draw(d, w - 6 - f.width(d), y, 0xFFB0B0BC, false);
        }
    }

    /** Clicks on the buttons while a screen (chat, pause menu) is open. */
    public static class Clicks {
        @SubscribeEvent
        public void onMouse(GuiScreenEvent.MouseInputEvent.Pre e) {
            HudElement el = Registry.mediaHud;
            if (el == null || !el.isOn() || e.gui instanceof ModMenu || e.gui instanceof HudEditor) return;
            if (!el.getB("buttons") || !Mouse.getEventButtonState() || Mouse.getEventButton() != 0) return;
            Minecraft mc = Minecraft.getMinecraft();
            ScaledResolution sr = new ScaledResolution(mc);
            int mx = Mouse.getEventX() * sr.getScaledWidth() / mc.displayWidth;
            int my = sr.getScaledHeight() - Mouse.getEventY() * sr.getScaledHeight() / mc.displayHeight - 1;
            int[] b = Hud.bounds(el, sr);
            float s = el.scale();
            float lx = (mx - b[0]) / s, ly = (my - b[1]) / s;
            boolean prog = el.getB("progress");
            int y = (el.getB("art") ? 46 : 32) + (prog ? 6 : 0);
            if (ly < y - 2 || ly > y + 14 || lx < 0 || lx > el.w) return;
            int cx = el.w / 2;
            if (lx >= cx - 30 && lx < cx - 14) MediaPlayer.send("prev");
            else if (lx >= cx - 8 && lx < cx + 8) MediaPlayer.send("toggle");
            else if (lx >= cx + 14 && lx < cx + 30) MediaPlayer.send("next");
            else return;
            e.setCanceled(true);
        }
    }
}
