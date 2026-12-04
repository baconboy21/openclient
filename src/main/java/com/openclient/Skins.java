package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.ImageBufferDownload;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Skin changer. You type a Minecraft name, the client gets that skin from Mojang, saves it in a history
 * (.minecraft/openclient/skins) and wears it. Only you (and other OpenClient users on the title screen) see it.
 */
public final class Skins {
    public static class Entry {
        public String file, name;
        public boolean slim;
        public long time;
    }

    public static final List<Entry> history = new ArrayList<Entry>();
    public static volatile String status = "";
    public static volatile boolean busy = false;

    private static boolean loaded = false;
    private static ResourceLocation wearing = null;
    private static boolean wearingSlim = false;
    private static String wearingFile = "";
    private static boolean restored = false;
    private static int serial = 0;
    private static final Map<String, ResourceLocation> thumbs = new HashMap<String, ResourceLocation>();

    private Skins() {}

    // ------------------------------------------------------------------ files

    public static File dir() {
        File d = new File(Minecraft.getMinecraft().mcDataDir, "openclient/skins");
        d.mkdirs();
        return d;
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        history.clear();
        File idx = new File(dir(), "history.txt");
        if (!idx.exists()) return;
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(idx), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                String[] a = line.split("\\|");
                if (a.length < 4) continue;
                Entry e = new Entry();
                e.file = a[0];
                e.name = a[1];
                e.slim = a[2].equals("1");
                try { e.time = Long.parseLong(a[3]); } catch (NumberFormatException ex) { e.time = 0; }
                if (new File(dir(), e.file).exists()) history.add(e);
            }
            br.close();
        } catch (IOException ignored) {}
    }

    private static synchronized void save() {
        try {
            java.io.Writer w = new java.io.OutputStreamWriter(new FileOutputStream(new File(dir(), "history.txt")), "UTF-8");
            for (Entry e : history) w.write(e.file + "|" + e.name.replace('|', '_') + "|" + (e.slim ? "1" : "0") + "|" + e.time + "\n");
            w.close();
        } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------ network

    private static byte[] get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "OpenClient");
        int code = c.getResponseCode();
        if (code == 204 || code == 404) return null;
        if (code != 200) throw new IOException("HTTP " + code);
        InputStream in = c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    /** Looks up a player by name in the background, saves the skin in the history and wears it. */
    public static void lookup(final String rawName) {
        final String name = rawName == null ? "" : rawName.trim();
        if (busy) return;
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            status = "That is not a Minecraft name.";
            return;
        }
        busy = true;
        status = "Looking up " + name + "...";
        new Thread(new Runnable() {
            public void run() {
                try {
                    byte[] p = get("https://api.mojang.com/users/profiles/minecraft/" + name);
                    if (p == null) { status = "No player called " + name + "."; return; }
                    JsonObject pj = new JsonParser().parse(new String(p, "UTF-8")).getAsJsonObject();
                    String id = pj.get("id").getAsString();
                    String real = pj.get("name").getAsString();
                    byte[] prof = get("https://sessionserver.mojang.com/session/minecraft/profile/" + id);
                    if (prof == null) { status = "Mojang has no profile for " + real + "."; return; }
                    JsonObject o = new JsonParser().parse(new String(prof, "UTF-8")).getAsJsonObject();
                    String skinUrl = null;
                    boolean slim = false;
                    JsonArray props = o.getAsJsonArray("properties");
                    if (props != null) {
                        for (JsonElement pe : props) {
                            JsonObject po = pe.getAsJsonObject();
                            if (!"textures".equals(po.get("name").getAsString())) continue;
                            String dec = new String(java.util.Base64.getDecoder().decode(po.get("value").getAsString()), "UTF-8");
                            JsonObject tj = new JsonParser().parse(dec).getAsJsonObject().getAsJsonObject("textures");
                            if (tj != null && tj.has("SKIN")) {
                                JsonObject s = tj.getAsJsonObject("SKIN");
                                skinUrl = s.get("url").getAsString();
                                if (s.has("metadata") && s.getAsJsonObject("metadata").has("model")) {
                                    slim = "slim".equals(s.getAsJsonObject("metadata").get("model").getAsString());
                                }
                            }
                        }
                    }
                    if (skinUrl == null) { status = real + " has no custom skin."; return; }
                    byte[] png = get(skinUrl);
                    if (png == null) { status = "Could not download the skin."; return; }
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
                    if (img == null) { status = "That skin file was broken."; return; }
                    final Entry e = addToHistory(real, slim, png);
                    status = "Got " + real + "'s skin.";
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        public void run() { wear(e); }
                    });
                } catch (Throwable t) {
                    status = "Could not reach Mojang (" + t.getClass().getSimpleName() + ").";
                } finally {
                    busy = false;
                }
            }
        }, "OpenSkinLookup").start();
    }

    private static synchronized Entry addToHistory(String name, boolean slim, byte[] png) throws IOException {
        load();
        // same skin again: just move it to the top
        for (int i = 0; i < history.size(); i++) {
            Entry e = history.get(i);
            if (!e.name.equalsIgnoreCase(name)) continue;
            File f = new File(dir(), e.file);
            if (f.exists() && sameBytes(f, png)) {
                history.remove(i);
                e.time = System.currentTimeMillis();
                history.add(0, e);
                save();
                return e;
            }
        }
        Entry e = new Entry();
        e.name = name;
        e.slim = slim;
        e.time = System.currentTimeMillis();
        e.file = name + "_" + e.time + ".png";
        FileOutputStream fo = new FileOutputStream(new File(dir(), e.file));
        fo.write(png);
        fo.close();
        history.add(0, e);
        save();
        return e;
    }

    private static boolean sameBytes(File f, byte[] b) {
        try {
            if (f.length() != b.length) return false;
            FileInputStream in = new FileInputStream(f);
            byte[] a = new byte[b.length];
            int off = 0, n;
            while (off < a.length && (n = in.read(a, off, a.length - off)) > 0) off += n;
            in.close();
            return java.util.Arrays.equals(a, b);
        } catch (IOException e) {
            return false;
        }
    }

    public static synchronized void remove(Entry e) {
        history.remove(e);
        new File(dir(), e.file).delete();
        thumbs.remove(e.file);
        if (e.file.equals(wearingFile)) reset();
        save();
    }

    // ------------------------------------------------------------------ wearing

    private static BufferedImage read(Entry e) throws IOException {
        return ImageIO.read(new File(dir(), e.file));
    }

    /** Puts a skin from the history on your character. Call on the game thread. */
    public static void wear(Entry e) {
        Minecraft mc = Minecraft.getMinecraft();
        try {
            BufferedImage img = read(e);
            if (img == null) { status = "That skin file is broken."; return; }
            wearing = mc.getTextureManager().getDynamicTextureLocation("ocskin" + (serial++),
                    new DynamicTexture(new ImageBufferDownload().parseUserSkin(img)));
            wearingSlim = e.slim;
            wearingFile = e.file;
            Settings.set("skin.file", e.file);
            Settings.save();
            status = "Wearing " + e.name + "'s skin.";
            apply(mc);
        } catch (Throwable t) {
            status = "Could not use that skin.";
        }
    }

    /** Go back to your real skin. */
    public static void reset() {
        wearing = null;
        wearingFile = "";
        Settings.set("skin.file", "");
        Settings.save();
        status = "Back to your real skin (rejoin the server to see it).";
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null && mc.getNetHandler() != null) {
            NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
            if (info != null) {
                // asking Mojang again for the real skin
                setField(info, new String[]{"playerTexturesLoaded", "field_178864_h"}, Boolean.FALSE);
                setField(info, new String[]{"locationSkin", "field_178865_e"}, null);
            }
        }
    }

    public static boolean wearingSomething() {
        restoreSaved();
        return wearing != null && Registry.skinMod != null && Registry.skinMod.isOn();
    }

    public static ResourceLocation current() { return wearingSomething() ? wearing : null; }

    public static boolean currentSlim() { return wearingSlim; }

    public static String currentFile() { return wearingFile; }

    private static void restoreSaved() {
        if (restored) return;
        restored = true;
        try {
            load();
            String f = Settings.getStr("skin.file", "");
            if (f.length() == 0) return;
            for (Entry e : history) {
                if (e.file.equals(f)) {
                    Minecraft mc = Minecraft.getMinecraft();
                    BufferedImage img = read(e);
                    if (img == null) return;
                    wearing = mc.getTextureManager().getDynamicTextureLocation("ocskin" + (serial++),
                            new DynamicTexture(new ImageBufferDownload().parseUserSkin(img)));
                    wearingSlim = e.slim;
                    wearingFile = e.file;
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean setField(Object o, String[] names, Object v) {
        for (String n : names) {
            try {
                Field f = o.getClass().getDeclaredField(n);
                f.setAccessible(true);
                f.set(o, v);
                return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    /** Called every tick in the game: keeps your own player wearing the chosen skin. */
    public static void tick(Minecraft mc) {
        if (mc.thePlayer == null || mc.getNetHandler() == null) return;
        if (!wearingSomething()) return;
        apply(mc);
    }

    private static void apply(Minecraft mc) {
        if (wearing == null || mc.thePlayer == null || mc.getNetHandler() == null) return;
        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        if (info == null) return;
        if (wearing.equals(mc.thePlayer.getLocationSkin()) && wearingSlim == "slim".equals(mc.thePlayer.getSkinType())) return;
        boolean ok = setField(info, new String[]{"locationSkin", "field_178865_e"}, wearing);
        if (!ok) {   // fall back: the first ResourceLocation field is the skin
            for (Field f : NetworkPlayerInfo.class.getDeclaredFields()) {
                if (f.getType() == ResourceLocation.class) {
                    try { f.setAccessible(true); f.set(info, wearing); } catch (Throwable ignored) {}
                    break;
                }
            }
        }
        setField(info, new String[]{"skinType", "field_178863_a"}, wearingSlim ? "slim" : "default");
        setField(info, new String[]{"playerTexturesLoaded", "field_178864_h"}, Boolean.TRUE);
    }

    // ------------------------------------------------------------------ pictures for the list

    /** A texture for a history entry (for the little face in the list). */
    public static ResourceLocation thumb(Entry e) {
        ResourceLocation r = thumbs.get(e.file);
        if (r != null) return r;
        try {
            BufferedImage img = read(e);
            if (img == null) return null;
            r = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("octhumb" + (serial++),
                    new DynamicTexture(new ImageBufferDownload().parseUserSkin(img)));
            thumbs.put(e.file, r);
            return r;
        } catch (Throwable t) {
            return null;
        }
    }
}
