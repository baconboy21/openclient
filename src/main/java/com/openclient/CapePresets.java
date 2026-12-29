package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Every cape Mojang / Minecraft has made, with its name. The pictures come inside the mod (no downloading) and are copied
 * to .minecraft/openclient/capepresets (you can also drop your own PNG there with the same file name).
 */
public final class CapePresets {
    public static class Preset {
        public final String group, name, file;
        public volatile int state = 0;               // 0 waiting, 1 loading, 2 ready, 3 not found
        public volatile BufferedImage pending;       // handed to the render thread
        public volatile String why = "";             // when it failed: the reason, in plain words
        public ResourceLocation tex;
        int[][] frames;                                  // moving capes: every picture, 192 x 96
        DynamicTexture live;
        int shown = 0;
        public String realId = null, realUrl = null;     // set for the capes you really own

        Preset(String group, String name, String file) {
            this.group = group;
            this.name = name;
            this.file = file;
        }

        public File cacheFile() { return new File(dir(), file); }
    }

    private static final String[][] DATA = {
            {"Account", "The Pan Cape", "The_Pan_Cape.png"},
            {"Account", "Migrator Cape", "Migrator_Cape.png"},
            {"Account", "One Vanilla Cape", "Vanilla_Cape.png"},
            {"Account", "Common Cape", "Common_Cape_BE.png"},
            {"Account", "Zombie Horse Cape", "Zombie_Horse_Cape.png"},
            {"Account", "Builder Cape", "Builder_Cape.png"},
            {"Account", "Crafter Cape", "Crafter_Cape.png"},
            {"Account", "Moonlight Trail Cape", "Moonlight_Trail_Cape.png"},
            {"Staff", "Classic Mojang Cape", "Classic_Mojang_Cape.png"},
            {"Staff", "Mojang Cape", "Mojang_Cape.png"},
            {"Staff", "Mojang Studios Cape", "Mojang_Studios_Cape.png"},
            {"Event", "MINECON 2011 Cape", "MINECON_2011_Cape.png"},
            {"Event", "MINECON 2012 Cape", "MINECON_2012_Cape.png"},
            {"Event", "MINECON 2013 Cape", "MINECON_2013_Cape.png"},
            {"Event", "MINECON 2015 Cape", "MINECON_2015_Cape.png"},
            {"Event", "MINECON 2016 Cape", "MINECON_2016_Cape.png"},
            {"Event", "MC Experience Cape", "Minecraft_Experience_Cape_JE.png"},
            {"Event", "Founder's Cape", "Founder's_Cape.png"},
            {"Event", "Cherry Blossom Cape", "Cherry_Blossom_Cape_JE.png"},
            {"Event", "Follower's Cape", "Follower's_Cape_JE.png"},
            {"Event", "Purple Heart Cape", "Purple_Heart_Cape_JE.png"},
            {"Event", "15th Anniversary Cape", "15th_Anniversary_Cape_JE.png"},
            {"Event", "MCC 15th Year Cape", "MCC_15th_Year_Cape_JE.png"},
            {"Event", "Mojang Office Cape", "Mojang_Office_Cape_JE.png"},
            {"Event", "Home Cape", "Home_Cape_JE.png"},
            {"Event", "Menace Cape", "Menace_Cape_JE.png"},
            {"Event", "Yearn Cape", "Yearn_Cape_BE.png"},
            {"Event", "Copper Cape", "Copper_Cape_JE.png"},
            {"Personal", "Millionth Customer Cape", "Millionth_Customer_Cape.png"},
            {"Personal", "dB Cape", "DannyBstyle's_Cape.png"},
            {"Personal", "Snowman Cape", "JulianClark's_Cape.png"},
            {"Personal", "Cheapsh0t's Cape", "Cheapsh0t's_Cape.png"},
            {"Personal", "Spade Cape", "MrMessiah's_Cape.png"},
            {"Personal", "Prismarine Cape", "Prismarine_Cape.png"},
            {"Personal", "Turtle Cape", "Turtle_Cape.png"},
            {"Personal", "Birthday Cape", "Birthday_Cape.png"},
            {"Personal", "Valentine Cape", "Valentine_Cape.png"},
            {"Personal", "Oxeye Cape", "OxeyeCape.png"},
            {"Competition", "Scrolls Champion Cape", "Scrolls_Champion_Cape.png"},
            {"Competition", "Cobalt Cape", "Cobalt_Cape.png"},
            {"Volunteer", "Translator Cape", "Translator_Cape.png"},
            {"Volunteer", "Moderator Cape", "Moderator_Cape.png"},
            {"Volunteer", "Realms MapMaker Cape", "Realms_MapMaker_Cape.png"},
            {"Temporary", "Christmas 2010 Cape", "Christmas_2010_Cape.png"},
            {"Temporary", "New Year 2011 Cape", "New_Years_2011_Cape.png"},
    };

    public static final List<Preset> LIST = new java.util.concurrent.CopyOnWriteArrayList<Preset>();
    private static boolean started = false;
    private static volatile int running = 0;
    public static volatile String status = "";

    static {
        for (String n : OwnCapes.NAMES) {
            LIST.add(new Preset("OpenClient", n + " (moving)", OwnCapes.id(n) + ".moving"));
            LIST.add(new Preset("OpenClient", n + " (still)", OwnCapes.id(n) + ".png"));
        }
        for (String[] d : DATA) LIST.add(new Preset(d[0], d[1], d[2]));
    }

    private CapePresets() {}

    // ------------------------------------------------------------------------------------ your own pictures
    static final String MINE = "My capes";

    /** Your own cape pictures. Everything in this folder shows up in the list. */
    static File mineDir() {
        File d = new File(Minecraft.getMinecraft().mcDataDir, "openclient/mycapes");
        d.mkdirs();
        return d;
    }

    static boolean mine(Preset p) { return p.file.startsWith("my/"); }

    /** Looks what is in your folder now (new pictures come in, deleted ones go away). */
    static synchronized void scanMine() {
        File[] all = mineDir().listFiles();
        java.util.Arrays.sort(all == null ? new File[0] : all);
        java.util.Set<String> here = new java.util.HashSet<String>();
        int at = 0;
        for (Preset p : LIST) if (mine(p)) at++;
        if (all != null) for (File f : all) {
            String n = f.getName(), low = n.toLowerCase(java.util.Locale.ROOT);
            if (!f.isFile() || !(low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".gif")) || here.size() >= 200) continue;
            here.add("my/" + n);
            if (byFile("my/" + n) == null) LIST.add(at++, new Preset(MINE, n.substring(0, n.lastIndexOf('.')), "my/" + n));
        }
        for (Preset p : LIST) if (mine(p) && !here.contains(p.file)) LIST.remove(p);
    }

    /** Puts a picture you picked into your folder and wears it. */
    static void addMine(File f) {
        String msg;
        try {
            String n = f.getName().replaceAll("[^A-Za-z0-9 ._()-]", "_");
            File to = new File(mineDir(), n);
            for (int i = 2; to.exists() && !to.getCanonicalFile().equals(f.getCanonicalFile()); i++) to = new File(mineDir(), n.substring(0, Math.max(0, n.lastIndexOf('.'))) + " " + i + n.substring(Math.max(0, n.lastIndexOf('.'))));
            if (!to.exists()) java.nio.file.Files.copy(f.toPath(), to.toPath());
            scanMine();
            Preset p = byFile("my/" + to.getName());
            if (p != null && loadMine(p)) { wear(p); msg = "Added to My capes. You are wearing it now."; }
            else { if (p != null) p.state = 3; msg = "That file is not a picture I can read."; }
        } catch (Throwable t) { msg = "Could not add that picture."; }
        realMsg = msg.equals(realMsg) ? msg + " " : msg;
    }

    private static File mineFile(Preset p) { return new File(mineDir(), p.file.substring(3)); }

    private static boolean strip(BufferedImage i) { return i.getHeight() > i.getWidth() / 2 && i.getWidth() % 64 == 0 && i.getHeight() % (i.getWidth() / 2) == 0 && i.getHeight() / (i.getWidth() / 2) >= 3; }

    private static boolean loadMine(Preset p) {
        try {
            BufferedImage i = ImageIO.read(mineFile(p));
            if (i == null) { p.why = "this file is not a picture"; return false; }
            if (strip(i)) i = i.getSubimage(0, 0, i.getWidth(), i.getWidth() / 2);
            p.pending = CapeTools.isCapeShape(i) ? CapeTools.limit(i, 1024) : CapeTools.autoFit(i, 8);
            p.state = 2;
            return true;
        } catch (Throwable t) { p.why = "could not read this picture"; return false; }
    }

    private static void wearMine(Preset p) {
        File f = mineFile(p);
        try {
            if (f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".gif") || strip(ImageIO.read(f))) { OpenClient.applyAnimCape(f); return; }
        } catch (Throwable ignored) {}
        OpenClient.applyCapeFile(f);
    }

    public static File dir() {
        File d = new File(Minecraft.getMinecraft().mcDataDir, "openclient/capepresets");
        d.mkdirs();
        return d;
    }

    public static int readyCount() {
        int n = 0;
        for (Preset p : LIST) if (p.state == 2) n++;
        return n;
    }

    public static boolean busy() { return running > 0; }

    /** Which cape file you wore last from the gallery (so its card can say so). */
    public static volatile String worn = "";

    private static final String UA = "OpenClient";

    /** Starts loading all the pictures (once per game start; call again to retry the ones that failed). */
    public static synchronized void start(final boolean retryMissing) {
        if (started && !retryMissing) return;
        started = true;
        final List<Preset> todo = new ArrayList<Preset>();
        for (Preset p : LIST) {
            if (p.state == 0 || (retryMissing && p.state == 3)) { p.state = 1; p.why = ""; todo.add(p); }
        }
        if (todo.isEmpty()) return;
        final File d = dir();
        running++;
        new Thread(new Runnable() {
            public void run() {
                StringBuilder log = new StringBuilder();
                try {
                    for (Preset p : todo) {
                        if (!loadLocal(p, d)) { p.state = 3; if (p.why.length() == 0) p.why = "picture missing: put " + p.file + " in the capepresets folder"; }
                    }
                } catch (Throwable t) {
                    log.append("crashed: ").append(t).append('\n');
                } finally {
                    for (Preset p : todo) {
                        if (p.state == 1) { p.state = 3; if (p.why.length() == 0) p.why = "took too long"; }
                        if (p.state == 3) log.append(p.file).append("  ->  ").append(p.why).append('\n');
                    }
                    try {
                        java.io.FileWriter w = new java.io.FileWriter(new File(d, "log.txt"));
                        w.write(readyCount() + " of " + LIST.size() + " ready\n" + log);
                        w.close();
                    } catch (Throwable ignored) {}
                    running--;
                    status = readyCount() + " of " + LIST.size() + " capes loaded";
                }
            }
        }, "OpenCapes").start();
    }

    /** Loads just one cape in the background (used by the title screen's cape button). Safe to call every frame. */
    public static void ensureOne(String file) {
        Preset found = null;
        for (Preset p : LIST) if (p.file.equals(file)) { found = p; break; }
        if (found == null) return;
        final Preset p = found;
        synchronized (CapePresets.class) {
            if (p.state != 0) return;
            p.state = 1;
        }
        new Thread(new Runnable() {
            public void run() {
                try {
                    File d = dir();
                    if (!loadLocal(p, d)) p.state = 3;
                } catch (Throwable t) {
                    p.state = 3;
                } finally {
                    if (p.state == 1) p.state = 3;
                }
            }
        }, "OpenCapeIcon").start();
    }

    public static Preset byFile(String file) {
        for (Preset p : LIST) if (p.file.equals(file)) return p;
        return null;
    }

    private static boolean loadLocal(Preset p, File d) {
        if (mine(p)) return loadMine(p);
        if (OwnCapes.own(p.file)) return OwnCapes.load(p, d);
        File f = new File(d, p.file);
        if (!f.isFile()) {
            // a few pictures come inside the mod itself
            java.io.InputStream in = null;
            try {
                in = CapePresets.class.getResourceAsStream("/assets/openclient/capes/" + p.file);
                if (in != null) {
                    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    out.close();
                }
            } catch (Exception ignored) {
            } finally {
                try { if (in != null) in.close(); } catch (Exception ignored) {}
            }
        }
        if (!f.isFile()) return false;
        try {
            BufferedImage img = fit(ImageIO.read(f));
            if (img != null) { p.pending = img; p.state = 2; return true; }
            p.why = "your file " + p.file + " is not a cape picture (it needs to be twice as wide as tall)";
        } catch (Exception e) {
            p.why = "could not read your file " + p.file;
        }
        return false;
    }

    static byte[] httpGet(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", UA);
        int code = c.getResponseCode();
        if (code != 200) throw new IOException("the site said " + code + " (" + new URL(url).getHost() + ")");
        InputStream in = c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    /** Makes sure the picture is in the usual cape layout (2:1). Returns null if it is some other kind of picture. */
    private static BufferedImage fit(BufferedImage i) {
        if (i == null) return null;
        int w = i.getWidth(), h = i.getHeight();
        if (w == h * 2 && w % 64 == 0) return i;
        if (w % 22 == 0 && h == w / 22 * 17) {                // only the cape part (22 x 17): put it back where it belongs
            int k = w / 22;
            BufferedImage o = new BufferedImage(64 * k, 32 * k, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = o.createGraphics();
            g.drawImage(i, k, k, null);
            g.dispose();
            return o;
        }
        if (w == h * 2 && w >= 32) {                          // odd sizes such as 46x22: stretch to 64 wide
            int k = Math.max(1, Math.round(w / 64f));
            BufferedImage o = new BufferedImage(64 * k, 32 * k, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = o.createGraphics();
            g.drawImage(i, 0, 0, 64 * k, 32 * k, null);
            g.dispose();
            return o;
        }
        return null;
    }

    /** Moving capes also move in the gallery. */
    public static void animate(Preset p) {
        if (p.frames == null || p.live == null) return;
        int i = (int) (System.currentTimeMillis() / 100L % p.frames.length);
        if (i == p.shown) return;
        p.shown = i;
        System.arraycopy(p.frames[i], 0, p.live.getTextureData(), 0, p.frames[i].length);
        p.live.updateDynamicTexture();
    }

    /** Render thread: turns a loaded picture into a texture. */
    public static void upload(Preset p) {
        BufferedImage img = p.pending;
        if (img == null) return;
        p.pending = null;
        try {
            p.live = new DynamicTexture(img);
            p.tex = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("ocpreset_" + p.file.hashCode(), p.live);
        } catch (Throwable t) {
            p.state = 3;
        }
    }

    // ------------------------------------------------------------------------------------ your real capes (Mojang account)
    public static final List<Preset> REAL = new java.util.concurrent.CopyOnWriteArrayList<Preset>();
    public static volatile String realStatus = "";
    public static volatile String realActive = "";
    public static volatile String realMsg = "";
    private static volatile boolean realBusy = false, realDone = false;

    static String MOJANG = "https://api.minecraftservices.com";

    static byte[] api(String method, String path, String body, String token) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(MOJANG + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("User-Agent", "OpenClient");
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            java.io.OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.close();
        }
        int code = c.getResponseCode();
        if (code >= 400) throw new IOException("Mojang answered " + code);
        InputStream in = c.getInputStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private static void realLog(String s) {
        try {
            java.io.FileWriter w = new java.io.FileWriter(new File(dir(), "real_log.txt"), true);
            w.write(new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()) + "  " + s + "\n");
            w.close();
        } catch (Throwable ignored) {}
    }

    /** Asks Mojang which capes your account owns (sent only to Mojang, with your own login). */
    public static synchronized void loadReal(final boolean force) {
        if (realBusy || (realDone && !force)) return;
        realBusy = true;
        realStatus = "looking up...";
        new Thread(new Runnable() {
            public void run() {
                try {
                    String token = Minecraft.getMinecraft().getSession().getToken();
                    realLog("looking up capes, login token length " + (token == null ? -1 : token.length()));
                    if (token == null || token.length() < 30) { realStatus = "sign in with a Microsoft account to see these"; realLog("no real login (offline account)"); return; }
                    String json = new String(api("GET", "/minecraft/profile", null, token), "UTF-8");
                    JsonObject o = new JsonParser().parse(json).getAsJsonObject();
                    JsonArray arr = o.has("capes") && o.get("capes").isJsonArray() ? o.getAsJsonArray("capes") : new JsonArray();
                    List<Preset> found = new ArrayList<Preset>();
                    String active = "";
                    for (JsonElement el : arr) {
                        JsonObject c = el.getAsJsonObject();
                        String id = c.get("id").getAsString();
                        String alias = c.has("alias") ? c.get("alias").getAsString() : "Cape";
                        String name = alias.toLowerCase().contains("cape") ? alias : alias + " Cape";
                        Preset p = new Preset("Real", name, "real_" + id + ".png");
                        p.realId = id;
                        p.realUrl = c.has("url") ? c.get("url").getAsString().replace("http://", "https://") : "";
                        if (c.has("state") && "ACTIVE".equalsIgnoreCase(c.get("state").getAsString())) active = id;
                        try {
                            BufferedImage bi = fit(ImageIO.read(new ByteArrayInputStream(httpGet(p.realUrl))));
                            if (bi != null) { p.pending = bi; p.state = 2; } else { p.state = 3; p.why = "bad picture"; }
                        } catch (Exception e) {
                            p.state = 3;
                            p.why = String.valueOf(e.getMessage());
                        }
                        found.add(p);
                    }
                    REAL.clear();
                    REAL.addAll(found);
                    realActive = active;
                    realStatus = found.isEmpty() ? "your account has no capes yet" : "";
                    realDone = true;
                    try { LauncherCapes.save(json.getBytes("UTF-8")); } catch (IOException ignored) {}      // the launcher shows them too
                    realLog("found " + found.size() + " capes, active=" + active + ", answer: " + json.replaceAll("\\s+", " ").substring(0, Math.min(400, json.length())));
                } catch (Throwable t) {
                    realLog("lookup failed: " + t);
                    realStatus = "could not load (" + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()) + ")";
                } finally {
                    realBusy = false;
                }
            }
        }, "OpenClient-realcapes").start();
    }

    /** Puts this real cape on your Mojang account (everyone sees it after the next join). */
    public static void equipReal(final Preset p) {
        if (p.realId == null || p.state != 2) return;
        realMsg = "Equipping the " + p.name + "...";
        new Thread(new Runnable() {
            public void run() {
                try {
                    String token = Minecraft.getMinecraft().getSession().getToken();
                    realLog("equipping " + p.realId);
                    byte[] now = api("PUT", "/minecraft/profile/capes/active", "{\"capeId\":\"" + p.realId + "\"}", token);
                    try { LauncherCapes.save(now); } catch (Throwable ignored) {}
                    realActive = p.realId;
                    realLog("equipped ok, texture ready: " + (p.tex != null));
                    if (p.tex != null) OpenClient.showRealCape(p.tex);
                    realMsg = "The " + p.name + " is now your real cape. Other players see it the next time you join a server.";
                } catch (Throwable t) {
                    realLog("equip failed: " + t);
                    realMsg = "Could not equip it (" + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()) + ").";
                }
            }
        }, "OpenClient-equipcape").start();
    }

    /** Wear this cape (the same as picking the picture yourself in Custom Cape). */
    public static void wear(Preset p) {
        if (p.state != 2) return;
        Registry.cape.setOn(true);
        if (mine(p)) wearMine(p); else if (OwnCapes.own(p.file)) OwnCapes.wear(p); else OpenClient.applyCapeFile(p.cacheFile());
        worn = p.file;
    }
}
