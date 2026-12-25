package com.openclient;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.openclient.compat.Minecraft;

import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Shows "Playing OpenClient" and a running timer on your Discord profile (only when you turn it on).
 * Talks to the Discord app on the same computer through its local pipe (Windows). Nothing is sent to us.
 */
public final class DiscordRpc {
    private static Thread thread;
    private static final long START = System.currentTimeMillis() / 1000L;

    private DiscordRpc() {}

    public static synchronized void start() {
        if (thread != null) return;
        thread = new Thread(new Runnable() {
            public void run() { loop(); }
        }, "OpenClient-Discord");
        thread.setDaemon(true);
        thread.start();
    }

    /** The OpenClient app on Discord (its name there is what your profile shows after "Playing"). */
    public static final String DEFAULT_APP = "1576741984901533887";
    /** The old app ID. If a saved setting still has it, use the new one instead. */
    private static final String OLD_APP = "1569167545532158082";

    /** The Discord app ID (Preferences > Discord Status). Empty box = the normal OpenClient app. */
    private static String appId() {
        Module m = Registry.discordRpc;
        String id = m == null ? "" : m.getS("appid").trim().replaceAll("[^0-9]", "");
        return id.length() > 5 && !id.equals(OLD_APP) ? id : DEFAULT_APP;
    }

    private static boolean wanted() {
        Module m = Registry.discordRpc;
        return m != null && appId().length() > 5;   // always on: there is no switch for it
    }

    private static void loop() {
        while (true) {
            RandomAccessFile pipe = null;
            try {
                String id = appId();
                if (!wanted()) { Thread.sleep(10000); continue; }
                pipe = open();
                if (pipe == null) { Thread.sleep(20000); continue; }
                JsonObject hello = new JsonObject();
                hello.addProperty("v", 1);
                hello.addProperty("client_id", id);
                write(pipe, 0, hello.toString());
                read(pipe);
                int n = 0;
                while (wanted() && id.equals(appId())) {
                    write(pipe, 1, activity(n++));
                    read(pipe);
                    Thread.sleep(15000);
                }
                write(pipe, 1, clear(n++));
            } catch (Throwable t) {
                // Discord closed or not installed: try again later
            } finally {
                try { if (pipe != null) pipe.close(); } catch (Exception ignored) {}
            }
            try { Thread.sleep(15000); } catch (InterruptedException e) { return; }
        }
    }

    private static RandomAccessFile open() {
        for (int i = 0; i < 10; i++) {
            try {
                return new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static String pid() {
        try {
            String n = java.lang.management.ManagementFactory.getRuntimeMXBean().getName();
            return n.substring(0, n.indexOf('@'));
        } catch (Exception e) { return "0"; }
    }

    private static String activity(int nonce) {
        Minecraft mc = Minecraft.getMinecraft();
        JsonObject act = new JsonObject();
        act.addProperty("details", "Playing OpenClient " + OpenClient.MC);
        String state = "In the menu";
        if (mc.theWorld != null) {
            state = "In game";
            if (G.serverAddress() != null) state = "Multiplayer";   // the server address is never shared
            else state = "Singleplayer";
        }
        if (mc.theWorld != null && Extras.afk()) state = "AFK";
        act.addProperty("state", state);
        JsonObject ts = new JsonObject();
        ts.addProperty("start", START);
        act.add("timestamps", ts);
        JsonObject args = new JsonObject();
        args.addProperty("pid", Integer.parseInt(pid()));
        args.add("activity", act);
        JsonObject o = new JsonObject();
        o.addProperty("cmd", "SET_ACTIVITY");
        o.add("args", args);
        o.addProperty("nonce", "s" + nonce);
        return o.toString();
    }

    private static String clear(int nonce) {
        JsonObject args = new JsonObject();
        args.addProperty("pid", Integer.parseInt(pid()));
        JsonObject o = new JsonObject();
        o.addProperty("cmd", "SET_ACTIVITY");
        o.add("args", args);
        o.addProperty("nonce", "c" + nonce);
        return o.toString();
    }

    private static void write(RandomAccessFile f, int op, String json) throws Exception {
        byte[] d = json.getBytes("UTF-8");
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
        if (len < 0 || len > 65536) throw new java.io.IOException("bad frame");
        byte[] d = new byte[len];
        f.readFully(d);
        return new String(d, "UTF-8");
    }
}
