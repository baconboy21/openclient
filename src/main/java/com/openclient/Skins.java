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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Skin changer. You type a Minecraft name or pick a picture; the skin is kept in a list (.minecraft/openclient/skins).
 * "Wear for everyone" changes your real Minecraft skin, so everybody sees it and it stays. "Only me" changes it just on your screen.
 */
public final class Skins {
    public static class Entry {
        public String file, name;
        public boolean slim;
        public long time;
    }

    public static final List<Entry> history = new java.util.concurrent.CopyOnWriteArrayList<Entry>();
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

    /** Looks up a player by name in the background, saves the skin in the list and shows it. */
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
                    byte[] png = get(skinUrl.replace("http://", "https://"));
                    if (png == null) { status = "Could not download the skin."; return; }
                    BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
                    if (img == null) { status = "That skin file was broken."; return; }
                    picked = addToHistory(real, slim, png);
                    status = "Got " + real + "'s skin.";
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
                e.slim = slim;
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

    // ------------------------------------------------------------------ your real skin (everyone sees it)
    // Uses the login Minecraft is already running with, and sends it only to Mojang's own server.

    /** A skin the screen should show next (found by name, or picked on your PC). */
    public static volatile Entry picked = null;
    private static volatile String realFile = "";
    private static volatile boolean realAsked = false;

    /** Something to tell the player, in plain words. */
    private static final class Say extends IOException { final boolean later; Say(String s) { this(s, true); } Say(String s, boolean later) { super(s); this.later = later; } }

    /** Is this the skin everybody sees right now? */
    public static boolean isReal(Entry e) { return e.file.equals(realFile); }

    private static String token() throws Say {
        String t = Minecraft.getMinecraft().getSession().getToken();
        if (t == null || t.length() < 30) throw new Say("Sign in with your Microsoft account first.");
        return t;
    }

    private static JsonObject api(String method, String path, String type, byte[] body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.minecraftservices.com" + path).openConnection();
        c.setRequestMethod(method);
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(8000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Authorization", "Bearer " + token());
        c.setRequestProperty("User-Agent", "OpenClient");
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", type);
            java.io.OutputStream os = c.getOutputStream();
            os.write(body);
            os.close();
        }
        int code = c.getResponseCode();
        if (code == 401 || code == 403) throw new Say("Your login ran out. Restart Minecraft and try again.");
        if (code == 429) throw new Say("Too many skin changes. Wait a minute, then try again.");
        if (code == 400) throw new Say("Minecraft didn't accept that skin picture.", false);
        if (code != 200) throw new Say("Minecraft's skin server has a problem (" + code + "). Try again later.");
        InputStream in = c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new JsonParser().parse(new String(out.toByteArray(), "UTF-8")).getAsJsonObject();
    }

    private static JsonObject active(JsonObject profile) {
        if (profile.has("skins") && profile.get("skins").isJsonArray()) for (JsonElement s : profile.getAsJsonArray("skins")) {
            JsonObject o = s.getAsJsonObject();
            if (o.has("state") && "ACTIVE".equalsIgnoreCase(o.get("state").getAsString())) return o;
        }
        return null;
    }

    /** Finds your real skin and keeps it in the list, so you can always go back to it. */
    private static void keepReal() throws IOException {
        JsonObject p = api("GET", "/minecraft/profile", null, null), s = active(p);
        if (s == null || !s.has("url")) { realFile = ""; return; }
        String url = s.get("url").getAsString().replace("http://", "https://");
        load();
        String f = Settings.getStr("skin.realfile", "");
        boolean slim = s.has("variant") && "SLIM".equalsIgnoreCase(s.get("variant").getAsString());
        if (url.equals(Settings.getStr("skin.realurl", ""))) for (Entry e : history) if (e.file.equals(f) && e.slim == slim && new File(dir(), f).exists()) { realFile = f; return; }
        byte[] png = get(url);
        BufferedImage img = png == null ? null : ImageIO.read(new ByteArrayInputStream(png));
        if (img == null) throw new Say("Couldn't save your old skin, so nothing was changed. Try again.");
        Entry e = null;
        for (Entry h : history) if (h.slim == slim && samePicture(h, img)) { e = h; break; }
        if (e == null) e = addToHistory(p.get("name").getAsString(), slim, png);
        realFile = e.file;
        remember(url, e.file);
    }

    private static void remember(final String url, final String file) {
        onGame(new Runnable() { public void run() { Settings.set("skin.realurl", url); Settings.set("skin.realfile", file); Settings.save(); } });
    }

    private static boolean samePicture(Entry e, BufferedImage b) {
        try {
            BufferedImage a = read(e);
            if (a == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
            for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                if (p != q && (p >>> 24 != 0 || q >>> 24 != 0) && (p & 0xFFFFFF) != (q & 0xFFFFFF)) return false;
            }
            return true;
        } catch (IOException ex) { return false; }
    }

    /** Called when the screen opens: marks the skin everybody sees. */
    public static void findReal() {
        if (realAsked) return;
        realAsked = true;
        new Thread(new Runnable() {
            public void run() {
                try { keepReal(); }
                catch (Say s) { if (status.isEmpty()) status = s.getMessage(); realAsked = false; }
                catch (Throwable t) { realAsked = false; }
            }
        }, "OpenSkinReal").start();
    }

    private static void change(final Entry e) throws IOException {
        byte[] png = java.nio.file.Files.readAllBytes(new File(dir(), e.file).toPath());
        keepReal();
        if (isReal(e)) return;                              // it already is your real skin
        String b = "OpenClient" + Long.toHexString(System.nanoTime());
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(("--" + b + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (e.slim ? "slim" : "classic") + "\r\n--" + b
                + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes("UTF-8"));
        o.write(png);
        o.write(("\r\n--" + b + "--\r\n").getBytes("UTF-8"));
        JsonObject s = active(api("POST", "/minecraft/profile/skins", "multipart/form-data; boundary=" + b, o.toByteArray()));
        realFile = e.file;
        if (s != null && s.has("url")) remember(s.get("url").getAsString().replace("http://", "https://"), e.file);
        onGame(new Runnable() { public void run() { put(e, false); status = "Done! Others see it after you rejoin."; } });
    }

    /**
     * The OpenClient Launcher can't change skins by itself, because it has no login. When you pick a skin there and press Play,
     * it leaves the picture in our folder, and the game changes it here. Then we write down how it went.
     */
    public static void fromLauncher() {
        final File want = new File(dir(), "wear.json"), pic = new File(dir(), "wear.png"), done = new File(dir(), "worn.json");
        if (!want.exists() || !pic.exists() || busy) return;
        busy = true;
        new Thread(new Runnable() {
            public void run() {
                String id = "", how = "";
                boolean again = true;
                try {
                    JsonObject o = new JsonParser().parse(new String(java.nio.file.Files.readAllBytes(want.toPath()), "UTF-8")).getAsJsonObject();
                    id = o.get("id").getAsString();
                    for (int i = 0; i < 60; i++) { try { token(); break; } catch (Say s) { break; } catch (Throwable early) { Thread.sleep(500L); } }
                    String n = o.get("name").getAsString().replaceAll("[^A-Za-z0-9_ -]", "").trim();
                    Entry e = addToHistory(n.isEmpty() ? "My skin" : n.length() > 24 ? n.substring(0, 24) : n, o.get("slim").getAsBoolean(), java.nio.file.Files.readAllBytes(pic.toPath()));
                    change(e);
                    how = "ok";
                    again = false;
                } catch (Say s) {
                    how = s.getMessage();
                    again = s.later;
                    status = how;
                } catch (Throwable t) {
                    how = "Couldn't reach Minecraft's skin server.";
                } finally {
                    busy = false;
                }
                try {
                    JsonObject o = new JsonObject();
                    o.addProperty("id", id);
                    o.addProperty("result", how);
                    java.nio.file.Files.write(done.toPath(), o.toString().getBytes("UTF-8"));
                    if (!again) { want.delete(); pic.delete(); }
                } catch (IOException ignored) {}
                System.out.println("[OpenClient] skin from the launcher: " + how);
            }
        }, "OpenSkinLauncher").start();
    }

    /** Changes your real Minecraft skin. Your old one is saved first. */
    public static void wearForEveryone(final Entry e) {
        if (busy) return;
        busy = true;
        status = "Changing your skin...";
        new Thread(new Runnable() {
            public void run() {
                try {
                    change(e);
                } catch (Say s) {
                    status = s.getMessage();
                } catch (Throwable t) {
                    status = "Couldn't reach Minecraft's skin server. Check your internet.";
                } finally {
                    busy = false;
                }
            }
        }, "OpenSkinReal").start();
    }

    /** Slim or classic arms. */
    public static void setSlim(Entry e, boolean slim) {
        e.slim = slim;
        if (isReal(e)) realFile = "";                       // the arms are different now, so it isn't what others see yet
        save();
        if (e.file.equals(wearingFile)) put(e, true);
    }

    /** A skin picture from your PC. */
    public static void chooseFile() {
        new Thread(new Runnable() {
            public void run() {
                try { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
                javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
                fc.setDialogTitle("Choose a skin (64x64 PNG)");
                fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Minecraft skins", "png"));
                if (fc.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) addFile(fc.getSelectedFile());
            }
        }, "OpenClient file picker").start();
    }

    static void addFile(File f) {
        try {
            if (f.length() > 200000) { status = "That file is too big for a skin."; return; }
            byte[] png = java.nio.file.Files.readAllBytes(f.toPath());
            BufferedImage img = png.length > 8 && (png[0] & 255) == 0x89 && png[1] == 'P' ? ImageIO.read(new ByteArrayInputStream(png)) : null;
            if (img == null) { status = "That isn't a PNG picture."; return; }
            if (img.getWidth() != 64 || img.getHeight() != 64 && img.getHeight() != 32) { status = "Skins are 64x64. Yours is " + img.getWidth() + "x" + img.getHeight() + "."; return; }
            boolean slim = img.getHeight() == 64 && img.getColorModel().hasAlpha();
            for (int y = 20; slim && y < 32; y++) if (img.getRGB(54, y) >>> 24 != 0 || img.getRGB(55, y) >>> 24 != 0) slim = false;
            String n = f.getName().replaceAll("(?i)\\.png$", "").replaceAll("[^A-Za-z0-9_ -]", "").trim();
            if (n.isEmpty()) n = "My skin";
            picked = addToHistory(n.length() > 24 ? n.substring(0, 24) : n, slim, png);
            status = "Added " + picked.name + ".";
        } catch (Throwable t) {
            status = "Couldn't open that file.";
        }
    }

    /** The picture of a skin, for the 3D preview. */
    public static BufferedImage picture(Entry e) { try { return read(e); } catch (IOException ex) { return null; } }

    // ------------------------------------------------------------------ wearing

    private static BufferedImage read(Entry e) throws IOException {
        return ImageIO.read(new File(dir(), e.file));
    }

    /** Puts a skin from the history on your character. Call on the game thread. */
    public static void wear(Entry e) { put(e, true); }

    private static void onGame(Runnable r) { Minecraft.getMinecraft().addScheduledTask(r); }

    /** keep: remember it as your "Only me" skin. */
    private static void put(Entry e, boolean keep) {
        restored = true;
        if (Registry.skinMod != null && !Registry.skinMod.isOn()) Registry.skinMod.setOn(true);
        Minecraft mc = Minecraft.getMinecraft();
        try {
            BufferedImage img = read(e);
            if (img == null) { status = "That skin file is broken."; return; }
            wearing = mc.getTextureManager().getDynamicTextureLocation("ocskin" + (serial++),
                    new DynamicTexture(new ImageBufferDownload().parseUserSkin(img)));
            wearingSlim = e.slim;
            wearingFile = keep ? e.file : "";
            Settings.set("skin.file", wearingFile);
            Settings.save();
            if (keep) status = "Wearing " + e.name + ". Only you see it.";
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
