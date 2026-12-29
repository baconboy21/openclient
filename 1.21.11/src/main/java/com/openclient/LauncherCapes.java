package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.openclient.compat.Minecraft;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Real capes for the OpenClient Launcher. The launcher has no login, so it can't ask Mojang which capes you own and it can't
 * change your cape. The game does both: it writes the list (names and pictures) into openclient/realcapes, and when you picked
 * a cape in the launcher it puts it on here. Your login is only ever sent to Mojang and is never written down.
 */
final class LauncherCapes {
    private LauncherCapes() {}

    private static File dir() {
        File d = new File(Minecraft.getMinecraft().mcDataDir, "openclient/realcapes");
        d.mkdirs();
        return d;
    }

    private static String user() { return Minecraft.getMinecraft().getSession().getUsername(); }

    /** Written next to the real file first, so the launcher never reads half a file. */
    private static void put(String name, byte[] b) throws IOException {
        File t = new File(dir(), name + ".new");
        Files.write(t.toPath(), b);
        Files.move(t.toPath(), new File(dir(), name).toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    /** Once per game start. */
    static void start() {
        new Thread(new Runnable() {
            public void run() {
                String token = null;
                for (int i = 0; i < 60 && token == null; i++) {
                    try { token = Minecraft.getMinecraft().getSession().getToken(); } catch (Throwable early) { try { Thread.sleep(500L); } catch (InterruptedException e) { return; } }
                }
                boolean real = token != null && token.length() >= 30;
                byte[] profile = null;
                try { profile = change(real ? token : null); } catch (Throwable t) { System.out.println("[OpenClient] real cape from the launcher: " + t); }
                if (!real) return;
                try { save(profile != null && profile.length > 20 ? profile : CapePresets.api("GET", "/minecraft/profile", null, token)); }
                catch (Throwable t) { System.out.println("[OpenClient] real capes: " + t.getMessage()); }
            }
        }, "OpenClient-launchercapes").start();
    }

    /** Puts on (or takes off) the cape you picked in the launcher. Returns Mojang's answer, or null when nothing was changed. */
    private static byte[] change(String token) throws IOException {
        File want = new File(dir(), "wear.json");
        if (!want.exists()) return null;
        JsonObject o = new JsonParser().parse(new String(Files.readAllBytes(want.toPath()), "UTF-8")).getAsJsonObject();
        String id = o.get("id").getAsString(), cape = o.get("cape").getAsString(), who = o.get("account").getAsString(), how;
        if (!who.isEmpty() && !who.equalsIgnoreCase(user())) return null;               // picked for another account
        boolean again = true;
        byte[] profile = null;
        if (token == null) how = "Sign in with your Microsoft account first.";
        else if (!cape.isEmpty() && !cape.matches("[0-9a-fA-F-]{8,64}")) { how = "That cape doesn't exist."; again = false; }
        else try {
            profile = cape.isEmpty() ? CapePresets.api("DELETE", "/minecraft/profile/capes/active", null, token)
                    : CapePresets.api("PUT", "/minecraft/profile/capes/active", "{\"capeId\":\"" + cape + "\"}", token);
            how = "ok";
            again = false;
        } catch (IOException e) {
            String m = String.valueOf(e.getMessage());
            if (m.endsWith("401") || m.endsWith("403")) how = "Your login ran out. Restart Minecraft and try again.";
            else if (m.endsWith("429")) how = "Too many changes. Wait a minute, then try again.";
            else if (m.endsWith("400") || m.endsWith("404")) { how = "Your account doesn't have that cape."; again = false; }
            else how = "Couldn't reach Mojang.";
        }
        JsonObject done = new JsonObject();
        done.addProperty("id", id);
        done.addProperty("result", how);
        put("worn.json", done.toString().getBytes("UTF-8"));
        if (!again) want.delete();
        System.out.println("[OpenClient] real cape from the launcher: " + how);
        return profile;
    }

    /** Writes down which capes this account owns, from Mojang's answer. */
    static void save(byte[] profile) throws IOException {
        JsonObject p = new JsonParser().parse(new String(profile, "UTF-8")).getAsJsonObject();
        if (!p.has("name")) return;
        JsonArray list = new JsonArray();
        String active = "";
        if (p.has("capes") && p.get("capes").isJsonArray()) for (JsonElement el : p.getAsJsonArray("capes")) {
            JsonObject c = el.getAsJsonObject();
            String id = c.get("id").getAsString();
            if (!id.matches("[0-9a-fA-F-]{8,64}") || !c.has("url")) continue;
            if (!new File(dir(), id + ".png").exists()) {
                try { put(id + ".png", CapePresets.httpGet(c.get("url").getAsString().replace("http://", "https://"))); } catch (IOException e) { continue; }
            }
            if (c.has("state") && "ACTIVE".equalsIgnoreCase(c.get("state").getAsString())) active = id;
            JsonObject o = new JsonObject();
            o.addProperty("id", id);
            o.addProperty("name", c.has("alias") ? c.get("alias").getAsString() : "Cape");
            list.add(o);
        }
        JsonObject o = new JsonObject();
        o.addProperty("name", p.get("name").getAsString());
        o.addProperty("active", active);
        o.add("capes", list);
        put(p.get("name").getAsString().toLowerCase(java.util.Locale.ROOT) + ".json", o.toString().getBytes("UTF-8"));
    }
}
