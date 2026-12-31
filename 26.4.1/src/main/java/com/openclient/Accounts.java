package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.openclient.compat.Minecraft;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Account switcher. The accounts live in your launcher (MultiMC or Prism, they do the Microsoft login safely), so this
 * only reads the NAMES from the launcher's account list, never the login tokens. Picking one restarts the game as that account.
 */
public final class Accounts {
    private static List<String> names = null;
    public static String problem = "";

    private Accounts() {}

    /** The folder Prism keeps its data in (the one with instances and accounts.json), or null. */
    private static File prismData() {
        try {
            File mcDir = Minecraft.getMinecraft().mcDataDir.getCanonicalFile();       // ...\\PrismLauncher\\instances\\<id>\\.minecraft
            File inst = mcDir.getParentFile();
            if (inst != null && inst.getParentFile() != null && "instances".equalsIgnoreCase(inst.getParentFile().getName())) {
                return inst.getParentFile().getParentFile();
            }
        } catch (Exception ignored) {}
        String ad = System.getenv("APPDATA");
        if (ad != null && new File(ad, "PrismLauncher").isDirectory()) return new File(ad, "PrismLauncher");
        return null;
    }

    private static String instanceId() {
        String id = System.getenv("INST_ID");
        if (id != null && id.length() > 0) return id;
        try {
            return Minecraft.getMinecraft().mcDataDir.getCanonicalFile().getParentFile().getName();
        } catch (Exception e) {
            return "";
        }
    }

    private static File prismExe() {
        List<File> c = new ArrayList<File>();
        String saved = Settings.getStr("accounts.prism", "");
        if (saved.length() > 0) c.add(new File(saved));
        File data = prismData();
        if (data != null) {
            c.add(new File(data, "MultiMC.exe"));                 // MultiMC keeps everything in one folder
            c.add(new File(data, "prismlauncher.exe"));
            if (data.getParentFile() != null) c.add(new File(data.getParentFile(), "prismlauncher.exe"));
        }
        String la = System.getenv("LOCALAPPDATA");
        if (la != null) c.add(new File(la, "Programs\\PrismLauncher\\prismlauncher.exe"));
        String pf = System.getenv("ProgramFiles");
        if (pf != null) c.add(new File(pf, "PrismLauncher\\prismlauncher.exe"));
        String pf86 = System.getenv("ProgramFiles(x86)");
        if (pf86 != null) c.add(new File(pf86, "PrismLauncher\\prismlauncher.exe"));
        for (File f : c) if (f.isFile()) return f;
        return null;
    }

    /** Names of the accounts Prism knows about. */
    public static synchronized List<String> list() {
        if (names != null) return names;
        List<String> l = new ArrayList<String>();
        problem = "";
        try {
            File data = prismData();
            File f = data == null ? null : new File(data, "accounts.json");
            if (f == null || !f.isFile()) {
                problem = "Could not find your launcher accounts.";
            } else {
                InputStreamReader in = new InputStreamReader(new FileInputStream(f), "UTF-8");
                JsonObject root;
                try { root = new JsonParser().parse(in).getAsJsonObject(); } finally { in.close(); }
                JsonArray arr = root.getAsJsonArray("accounts");
                if (arr != null) {
                    for (JsonElement e : arr) {
                        JsonObject o = e.getAsJsonObject();      // we only look at the profile name, nothing else
                        if (o.has("profile") && o.get("profile").isJsonObject() && o.getAsJsonObject("profile").has("name")) {
                            String n = o.getAsJsonObject("profile").get("name").getAsString();
                            if (n.matches("[A-Za-z0-9_]{1,16}") && !l.contains(n)) l.add(n);
                        }
                    }
                }
                if (l.isEmpty()) problem = "No accounts in the launcher yet.";
            }
        } catch (Throwable t) {
            problem = "Could not read your launcher accounts.";
        }
        names = l;
        return l;
    }

    public static synchronized void refresh() { names = null; }

    private static long looked = 0L;
    private static boolean can = false;

    /** The title screen asks this every frame, so the disk is only checked every few seconds. */
    public static boolean canSwitch() {
        long now = System.currentTimeMillis();
        if (now - looked > 5000L || now < looked) { looked = now; can = prismExe() != null && prismData() != null; }
        return can;
    }

    /** Opens the launcher (MultiMC or Prism) so you can add an account. */
    public static boolean openPrism() {
        File exe = prismExe();
        if (exe == null) return false;
        try {
            new ProcessBuilder(exe.getAbsolutePath()).start();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Restarts the game as another account. The launcher starts the same instance again once this one has closed. */
    public static boolean switchTo(String name) {
        File exe = prismExe();
        String inst = instanceId();
        if (exe == null || inst.length() == 0 || !name.matches("[A-Za-z0-9_]{1,16}") || !inst.matches("[A-Za-z0-9 ._\\-]+")) return false;
        try {
            File dir = new File(new File(Minecraft.getMinecraft().mcDataDir, "openclient"), "helper");     // our own folder, not TEMP
            dir.mkdirs();
            File bat = new File(dir, "switch.bat");
            String script = "@echo off\r\n"
                    + "ping 127.0.0.1 -n 6 >nul\r\n"
                    + "\"" + exe.getAbsolutePath() + "\" --launch \"" + inst + "\" --profile \"" + name + "\"\r\n"
                    + "del \"%~f0\"\r\n";
            FileOutputStream o = new FileOutputStream(bat);
            o.write(script.getBytes("UTF-8"));
            o.close();
            new ProcessBuilder("cmd.exe", "/c", "start", "", "/min", bat.getAbsolutePath()).start();
            Minecraft.getMinecraft().shutdown();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
