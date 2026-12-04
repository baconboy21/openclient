package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows who is in your Discord voice channel (names + profile pictures) on the game screen.
 * Talks to the Discord app on this computer through its local pipe, using your own Discord app
 * (Discord only lets an app's owner and its testers read voice channels).
 */
public class DiscordOverlay extends HudElement {
    private static final class Member {
        boolean muted, deaf;
        String id, name, avatar;
    }

    private volatile List<Member> members = Collections.emptyList();
    private volatile String channel = "";
    private volatile String why = "";
    private volatile long lastAsk = 0L;
    private final Set<String> speaking = Collections.synchronizedSet(new HashSet<String>());
    private volatile String chanId = "";
    private String subChan = "";
    private ResourceLocation ringTex;
    private volatile String status = "!Starting Discord overlay...";
    private Thread thread;

    private final Map<String, ResourceLocation> tex = new HashMap<String, ResourceLocation>();
    private final Map<String, BufferedImage> ready = new ConcurrentHashMap<String, BufferedImage>();
    private final Set<String> asked = Collections.synchronizedSet(new HashSet<String>());

    public DiscordOverlay() {
        super("discordoverlay", "Discord Overlay", false, 0.01f, 0.35f);
        cat("Visual");
        bool("names", "Show names", true);
        bool("pfps", "Show profile pictures", true);
        bool("chan", "Show channel name", true);
        bool("mute", "Show muted / deafened", true);
        num("size", "Picture size", 8f, 32f, 1f, 14f);
        section("GENERAL");
        bool("rainbow", "Rainbow text", false);
        section("SETTINGS");
        textOptions();
        bgOptions();
        section("DISCORD SETUP (one time)");
        action("guide", "Step-by-step setup (about 2 minutes)", "Set it up", new Runnable() {
            public void run() {
                Minecraft mc = Minecraft.getMinecraft();
                mc.displayGuiScreen(new DiscordSetupScreen(mc.currentScreen));
            }
        });
        text("clientid", "Discord app ID", "");
        text("secret", "Discord app client secret", "");
        note = "Press Set it up for an easy guide. Discord only lets the owner of a Discord app see voice channels, "
                + "so everyone makes their own free app once (about 2 minutes). Never share your secret. "
                + "No setup at all: turn on Discord's own overlay in Discord Settings > Game Overlay.";
    }

    /** What the overlay is doing right now ("" = connected, starts with "!" = a message). */
    public String statusText() { return status; }

    /** New app ID or secret saved: try logging in again right away. */
    public void poke() { lastAsk = 0L; why = ""; }

    // ---------------------------------------------------------------- drawing

    public void draw(Minecraft mc, boolean preview) {
        List<Member> list;
        String head = null;
        if (preview) {
            list = new ArrayList<Member>();
            String[] n = {"Steve", "Alex", "Notch", "Herobrine"};
            for (String s : n) { Member m = new Member(); m.id = "p" + s; m.name = s; m.muted = s.equals("Alex") || s.equals("Herobrine"); m.deaf = s.equals("Herobrine"); list.add(m); }
            head = "Voice Chat";
        } else {
            ensureThread();
            list = members;
            if (list.isEmpty() && !status.startsWith("!")) { w = 0; h = 0; return; }
            // not set up yet: say nothing during play (the hint only shows in Edit HUD and in its settings)
            if (list.isEmpty() && (getS("clientid").trim().isEmpty() || getS("secret").trim().isEmpty())) { w = 0; h = 0; return; }
            if (getB("chan") && channel.length() > 0) head = channel;
        }
        HF f = font();
        boolean sh = getB("shadow"), showN = getB("names"), showP = getB("pfps");
        int tc = color();
        int sz = (int) getF("size");
        float fh = f.height();
        int rowH = (int) Math.max(sz, fh) + 5;

        if (list.isEmpty()) {            // a setup / error message
            String s = status.startsWith("!") ? status.substring(1) : status;
            w = (int) f.width(s) + 10;
            h = (int) fh + 8;
            if (getB("bg")) drawBox(0, 0, w, h, bgColor());
            f.draw(s, 5, 4, tc, sh);
            return;
        }
        float mw = head != null ? f.width(head) : 0f;
        for (Member m : list) mw = Math.max(mw, (showN ? f.width(m.name) : 0f) + (showP ? sz + 4 : 0) + (getB("mute") && m.muted ? 13 : 0));
        if (!showN && !showP) { w = 0; h = 0; return; }
        w = (int) mw + 10;
        int y = 4;
        h = 8 + list.size() * rowH + (head != null ? (int) fh + 3 : 0);
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        if (head != null) { f.draw(head, 5, y, tc, sh); y += (int) fh + 3; }
        for (Member m : list) {
            int x = 5;
            if (showP) {
                int ay = y + (rowH - 3 - sz) / 2;
                drawAvatar(mc, m, x, ay, sz, preview);
                if (preview ? m.name.equals("Notch") : speaking.contains(m.id)) drawRing(mc, x, ay, sz);
                x += sz + 4;
            }
            if (showN) f.draw(m.name, x, y + (rowH - 3 - fh) / 2f, tc, sh);
            if (getB("mute") && m.muted) {
                float tx = x + (showN ? f.width(m.name) + 4 : 0);
                drawStateIcon((int) tx, y + (rowH - 3 - 9) / 2, m.deaf);
            }
            y += rowH;
        }
    }

    private static final String[] MIC = {
        "..XXX..", "..XXX..", "..XXX..", "X.XXX.X", "X.XXX.X", ".XXXXX.", "...X...", "..XXX.." };
    private static final String[] PHONES = {
        "..XXXXX..", ".X.....X.", "X.......X", "X.......X", "XX.....XX", "XX.....XX", "XX.....XX" };

    /** Small pixel icon: microphone (muted) or headphones (deafened) with a red slash. */
    private static void drawStateIcon(int x, int y, boolean deaf) {
        String[] g = deaf ? PHONES : MIC;
        for (int r = 0; r < g.length; r++)
            for (int c = 0; c < g[r].length(); c++)
                if (g[r].charAt(c) == 'X') Gui.drawRect(x + c, y + r, x + c + 1, y + r + 1, 0xFFC8C8C8);
        int n = g.length;
        for (int i = -1; i <= n; i++) {
            int sx = x + i, sy = y + i;
            Gui.drawRect(sx, sy, sx + 2, sy + 1, 0xFFE04040);
            Gui.drawRect(sx + 1, sy, sx + 2, sy + 2, 0xFFE04040);
        }
    }

    /** Green ring around the avatar of whoever is talking, like Discord. */
    private void drawRing(Minecraft mc, int x, int y, int sz) {
        if (ringTex == null) {
            try {
                BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = img.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(new java.awt.Color(0x3B, 0xA5, 0x5D));
                g.fill(new Ellipse2D.Float(0, 0, 64, 64));
                g.setComposite(java.awt.AlphaComposite.Clear);
                g.fill(new Ellipse2D.Float(8, 8, 48, 48));
                g.dispose();
                ringTex = mc.getTextureManager().getDynamicTextureLocation("ocdcring", new DynamicTexture(img));
            } catch (Throwable t) { return; }
        }
        mc.getTextureManager().bindTexture(ringTex);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x - 2, y - 2, 0f, 0f, 64, 64, sz + 4, sz + 4, 64f, 64f);
    }

    private void drawAvatar(Minecraft mc, Member m, int x, int y, int sz, boolean preview) {
        if (preview) {
            int c = 0xFF000000 | (0x404040 + (Math.abs(m.name.hashCode()) % 0xB0B0B0));
            Gui.drawRect(x, y, x + sz, y + sz, c);
            return;
        }
        String key = m.id + "/" + m.avatar;
        BufferedImage img = ready.remove(key);
        if (img != null) {
            try {
                tex.put(key, mc.getTextureManager().getDynamicTextureLocation("ocdc", new DynamicTexture(img)));
            } catch (Throwable ignored) {}
        }
        ResourceLocation rl = tex.get(key);
        if (rl == null) {
            Gui.drawRect(x, y, x + sz, y + sz, 0xFF36393F);
            fetch(m, key);
            return;
        }
        mc.getTextureManager().bindTexture(rl);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x, y, 0f, 0f, 64, 64, sz, sz, 64f, 64f);
    }

    private void fetch(final Member m, final String key) {
        if (!asked.add(key)) return;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    String url;
                    if (m.avatar != null && m.avatar.length() > 0)
                        url = "https://cdn.discordapp.com/avatars/" + m.id + "/" + m.avatar + ".png?size=64";
                    else
                        url = "https://cdn.discordapp.com/embed/avatars/" + ((Long.parseLong(m.id) >> 22) % 6) + ".png";
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setRequestProperty("User-Agent", "DiscordBot (https://openclient, 1.0)");
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    InputStream in = c.getInputStream();
                    BufferedImage src = ImageIO.read(in);
                    in.close();
                    if (src == null) return;
                    BufferedImage out = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = out.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.setClip(new Ellipse2D.Float(0, 0, 64, 64));
                    g.drawImage(src, 0, 0, 64, 64, null);
                    g.dispose();
                    ready.put(key, out);
                } catch (Throwable t) {
                    asked.remove(key);   // try again later
                    try { Thread.sleep(5000); } catch (InterruptedException ignored) {}
                }
            }
        }, "OpenClient-DiscordAvatar");
        t.setDaemon(true);
        t.start();
    }

    // ---------------------------------------------------------------- Discord link

    private synchronized void ensureThread() {
        if (thread != null && thread.isAlive()) return;
        thread = new Thread(new Runnable() {
            public void run() { loop(); }
        }, "OpenClient-DiscordVoice");
        thread.setDaemon(true);
        thread.start();
    }

    private void loop() {
        while (true) {
            RandomAccessFile pipe = null;
            try {
                if (!isOn()) { Thread.sleep(3000); continue; }
                String id = getS("clientid").trim(), secret = getS("secret").trim();
                if (id.length() == 0 || secret.length() == 0) {
                    members = Collections.emptyList();
                    status = "!Discord overlay: open its settings for the one-time setup";
                    Thread.sleep(3000);
                    continue;
                }
                status = "!Looking for Discord...";
                pipe = open();
                if (pipe == null) { members = Collections.emptyList(); status = "!Discord is not open"; Thread.sleep(5000); continue; }
                JsonObject hello = new JsonObject();
                hello.addProperty("v", 1);
                hello.addProperty("client_id", id);
                write(pipe, 0, hello.toString());
                read(pipe);

                status = "!Connecting to Discord...";
                if (!authenticate(pipe, id, secret)) {
                    members = Collections.emptyList();
                    status = "!Discord login failed: " + (why.length() > 0 ? why : "check the app ID and secret");
                    Thread.sleep(8000);
                    continue;
                }
                status = "";
                subChan = "";
                int n = 0;
                while (isOn()) {
                    JsonObject r = request(pipe, "GET_SELECTED_VOICE_CHANNEL", new JsonObject(), "v" + (n++));
                    parseChannel(r);
                    String cid = chanId;
                    if (!cid.equals(subChan)) {
                        speaking.clear();
                        subChan = cid;
                        if (cid.length() > 0) {
                            JsonObject sa = new JsonObject();
                            sa.addProperty("channel_id", cid);
                            try {
                                request(pipe, "SUBSCRIBE", sa, "s1" + (n++), "SPEAKING_START");
                                request(pipe, "SUBSCRIBE", sa, "s2" + (n++), "SPEAKING_STOP");
                            } catch (java.io.IOException ignored) {}
                        }
                    }
                    Thread.sleep(300);
                }
            } catch (Throwable t) {
                members = Collections.emptyList();
                if (status.length() == 0) status = "!Discord disconnected, reconnecting...";
            } finally {
                try { if (pipe != null) pipe.close(); } catch (Exception ignored) {}
            }
            try { Thread.sleep(5000); } catch (InterruptedException e) { return; }
        }
    }

    private void handleEvent(JsonObject r) {
        try {
            if (!r.has("evt") || r.get("evt").isJsonNull() || !r.has("data") || !r.get("data").isJsonObject()) return;
            String e = r.get("evt").getAsString();
            JsonObject d = r.getAsJsonObject("data");
            if (!d.has("user_id")) return;
            String uid = d.get("user_id").getAsString();
            if ("SPEAKING_START".equals(e)) speaking.add(uid);
            else if ("SPEAKING_STOP".equals(e)) speaking.remove(uid);
        } catch (Throwable ignored) {}
    }

    private static boolean flag(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() && o.get(k).getAsBoolean();
    }

    private void parseChannel(JsonObject r) {
        JsonElement d = r.get("data");
        if (d == null || d.isJsonNull() || !d.isJsonObject()) { members = Collections.emptyList(); channel = ""; chanId = ""; return; }
        JsonObject o = d.getAsJsonObject();
        chanId = o.has("channel_id") && !o.get("channel_id").isJsonNull() ? o.get("channel_id").getAsString()
                : (o.has("id") && !o.get("id").isJsonNull() ? o.get("id").getAsString() : "");
        channel = o.has("name") && !o.get("name").isJsonNull() ? o.get("name").getAsString() : "";
        List<Member> out = new ArrayList<Member>();
        JsonArray vs = o.has("voice_states") ? o.getAsJsonArray("voice_states") : new JsonArray();
        for (JsonElement e : vs) {
            JsonObject st = e.getAsJsonObject();
            JsonObject u = st.getAsJsonObject("user");
            Member m = new Member();
            m.id = u.get("id").getAsString();
            m.avatar = u.has("avatar") && !u.get("avatar").isJsonNull() ? u.get("avatar").getAsString() : null;
            String nm = null;
            if (st.has("nick") && !st.get("nick").isJsonNull()) nm = st.get("nick").getAsString();
            if ((nm == null || nm.length() == 0) && u.has("global_name") && !u.get("global_name").isJsonNull()) nm = u.get("global_name").getAsString();
            if (nm == null || nm.length() == 0) nm = u.get("username").getAsString();
            m.name = nm;
            try {
                JsonObject vs2 = st.has("voice_state") && st.get("voice_state").isJsonObject() ? st.getAsJsonObject("voice_state") : new JsonObject();
                m.deaf = flag(vs2, "deaf") || flag(vs2, "self_deaf");
                m.muted = m.deaf || flag(vs2, "mute") || flag(vs2, "self_mute") || flag(st, "mute");
            } catch (Throwable ignored) {}
            out.add(m);
        }
        members = out;
    }

    // ---- login: reuse a saved token, refresh it, or ask the user to press Authorize in Discord

    private File tokenFile() {
        return new File(new File(Minecraft.getMinecraft().mcDataDir, "openclient"), "discord_voice.json");
    }

    private JsonObject loadToken() {
        try {
            File f = tokenFile();
            if (!f.exists()) return null;
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
            try { return new JsonParser().parse(br).getAsJsonObject(); } finally { br.close(); }
        } catch (Throwable t) { return null; }
    }

    private void saveToken(JsonObject t) {
        try {
            File f = tokenFile();
            f.getParentFile().mkdirs();
            java.io.Writer w2 = new java.io.OutputStreamWriter(new java.io.FileOutputStream(f), "UTF-8");
            try { w2.write(t.toString()); } finally { w2.close(); }
        } catch (Throwable ignored) {}
    }

    private static String cut(String m) {
        m = m.replace("\n", " ");
        return m.length() > 80 ? m.substring(0, 80) : m;
    }

    private boolean authenticate(RandomAccessFile pipe, String id, String secret) throws Exception {
        JsonObject tok = loadToken();
        boolean sameApp = tok != null && id.equals(tok.has("app") ? tok.get("app").getAsString() : "");
        if (sameApp && tok.has("access_token") && authWith(pipe, tok.get("access_token").getAsString())) return true;
        if (sameApp && tok.has("refresh_token")) {
            JsonObject nt = tokenRequest(id, secret, "refresh_token", tok.get("refresh_token").getAsString(), true);
            if (nt != null && nt.has("access_token")) {
                nt.addProperty("app", id);
                saveToken(nt);
                if (authWith(pipe, nt.get("access_token").getAsString())) return true;
            }
        }
        if (System.currentTimeMillis() - lastAsk < 60000L) { if (why.length() == 0) why = "waiting before asking again"; return false; }
        lastAsk = System.currentTimeMillis();
        why = "";
        status = "!Press Authorize in the Discord window";
        JsonObject args = new JsonObject();
        args.addProperty("client_id", id);
        JsonArray sc = new JsonArray();
        sc.add(new com.google.gson.JsonPrimitive("rpc"));
        sc.add(new com.google.gson.JsonPrimitive("identify"));
        args.add("scopes", sc);
        JsonObject r = request(pipe, "AUTHORIZE", args, "a");
        if (isError(r) || !r.has("data") || r.get("data").isJsonNull()) {
            String m = "Discord refused the Authorize step";
            try { if (r.has("data") && r.get("data").isJsonObject() && r.getAsJsonObject("data").has("message")) m = r.getAsJsonObject("data").get("message").getAsString(); } catch (Throwable ignored) {}
            why = cut(m);
            return false;
        }
        String code = r.getAsJsonObject("data").get("code").getAsString();
        JsonObject nt = tokenRequest(id, secret, "authorization_code", code, false);
        if (nt == null || !nt.has("access_token")) { if (why.length() == 0) why = "token step failed"; return false; }
        nt.addProperty("app", id);
        saveToken(nt);
        boolean okAuth = authWith(pipe, nt.get("access_token").getAsString());
        if (!okAuth) why = "Discord rejected the token";
        return okAuth;
    }

    private boolean authWith(RandomAccessFile pipe, String token) throws Exception {
        JsonObject args = new JsonObject();
        args.addProperty("access_token", token);
        JsonObject r = request(pipe, "AUTHENTICATE", args, "t");
        return !isError(r);
    }

    private static boolean isError(JsonObject r) {
        return r.has("evt") && !r.get("evt").isJsonNull() && "ERROR".equals(r.get("evt").getAsString());
    }

    private JsonObject tokenRequest(String id, String secret, String grant, String value, boolean refresh) {
        try {
            StringBuilder b = new StringBuilder();
            b.append("client_id=").append(java.net.URLEncoder.encode(id, "UTF-8"));
            b.append("&client_secret=").append(java.net.URLEncoder.encode(secret, "UTF-8"));
            b.append("&grant_type=").append(grant);
            b.append(refresh ? "&refresh_token=" : "&code=").append(java.net.URLEncoder.encode(value, "UTF-8"));
            if (!refresh) b.append("&redirect_uri=").append(java.net.URLEncoder.encode("http://localhost", "UTF-8"));
            HttpURLConnection c = (HttpURLConnection) new URL("https://discord.com/api/oauth2/token").openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            c.setRequestProperty("User-Agent", "DiscordBot (https://openclient, 1.0)");
            OutputStream os = c.getOutputStream();
            os.write(b.toString().getBytes("UTF-8"));
            os.close();
            if (c.getResponseCode() / 100 != 2) {
                String body = "";
                try {
                    java.io.BufferedReader er = new java.io.BufferedReader(new java.io.InputStreamReader(c.getErrorStream(), "UTF-8"));
                    body = er.readLine(); er.close();
                } catch (Throwable ignored) {}
                why = cut("token HTTP " + c.getResponseCode() + " " + (body == null ? "" : body));
                return null;
            }
            InputStream in = c.getInputStream();
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(in, "UTF-8"));
            try { return new JsonParser().parse(br).getAsJsonObject(); } finally { br.close(); }
        } catch (Throwable t) {
            return null;
        }
    }

    // ---- pipe plumbing (same format as the Rich Presence code)

    private static RandomAccessFile open() {
        for (int i = 0; i < 10; i++) {
            try {
                return new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
            } catch (Exception ignored) {}
        }
        return null;
    }

    /** Sends a command and waits for the reply with the same nonce (ignores other messages). */
    private JsonObject request(RandomAccessFile pipe, String cmd, JsonObject args, String nonce) throws Exception {
        return request(pipe, cmd, args, nonce, null);
    }

    private JsonObject request(RandomAccessFile pipe, String cmd, JsonObject args, String nonce, String evt) throws Exception {
        JsonObject o = new JsonObject();
        o.addProperty("cmd", cmd);
        if (evt != null) o.addProperty("evt", evt);
        o.add("args", args);
        o.addProperty("nonce", nonce);
        write(pipe, 1, o.toString());
        for (int i = 0; i < 20; i++) {
            JsonObject r = new JsonParser().parse(read(pipe)).getAsJsonObject();
            handleEvent(r);
            if (r.has("nonce") && !r.get("nonce").isJsonNull() && nonce.equals(r.get("nonce").getAsString())) return r;
        }
        throw new java.io.IOException("no reply");
    }

    private static void write(RandomAccessFile f, int op, String json) throws Exception {
        byte[] d = json.getBytes(Charset.forName("UTF-8"));
        ByteBuffer b = ByteBuffer.allocate(8 + d.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(op).putInt(d.length).put(d);
        f.write(b.array());
    }

    private static String read(RandomAccessFile f) throws Exception {
        byte[] h = new byte[8];
        f.readFully(h);
        ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
        b.getInt();
        int len = b.getInt();
        if (len < 0 || len > 1 << 20) throw new java.io.IOException("bad frame");
        byte[] d = new byte[len];
        f.readFully(d);
        return new String(d, Charset.forName("UTF-8"));
    }
}
