package com.openclient;

import com.openclient.compat.Minecraft;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Presets: a saved copy of how your modules, colors and HUD positions are set. Files in .minecraft/openclient/presets. */
public final class PresetStore {
    private PresetStore() {}

    public static File dir() {
        File d = new File(Minecraft.getMinecraft().mcDataDir, "openclient/presets");
        d.mkdirs();
        return d;
    }

    /** Things that belong to you, not to "how it looks": they are never saved in or changed by a preset. */
    private static boolean skip(String k) {
        return k.startsWith("fav.") || k.startsWith("ui.") || k.equals("menu.size") || k.toLowerCase().startsWith("license");
    }

    public static String clean(String name) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-') sb.append(c);
        }
        return sb.toString().trim();
    }

    public static List<String> list() {
        List<String> out = new ArrayList<String>();
        File[] fs = dir().listFiles();
        if (fs != null) {
            for (File f : fs) {
                String n = f.getName();
                if (f.isFile() && n.endsWith(".properties")) out.add(n.substring(0, n.length() - ".properties".length()));
            }
        }
        Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public static boolean save(String name) {
        name = clean(name);
        if (name.length() == 0) return false;
        Properties p = new Properties();
        for (Map.Entry<String, String> e : Settings.all().entrySet()) if (!skip(e.getKey())) p.setProperty(e.getKey(), e.getValue());
        OutputStream out = null;
        try {
            out = new FileOutputStream(new File(dir(), name + ".properties"));
            p.store(out, "OpenClient preset: " + name);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { if (out != null) out.close(); } catch (Exception ignored) {}
        }
    }

    public static boolean load(String name) {
        File f = new File(dir(), clean(name) + ".properties");
        if (!f.isFile()) return false;
        Properties p = new Properties();
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            p.load(in);
        } catch (Exception e) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
        for (String k : new ArrayList<String>(Settings.all().keySet())) if (!skip(k)) Settings.remove(k);   // what the preset does not say goes back to normal
        for (String k : p.stringPropertyNames()) if (!skip(k)) Settings.set(k, p.getProperty(k));
        Settings.save();
        return true;
    }

    /** A new clean profile: the name you typed, or "Clean Profile 1", "Clean Profile 2" ... Loading it turns every mod off. */
    public static String newClean(String wanted) {
        String name = clean(wanted == null ? "" : wanted);
        if (name.length() > 24) name = name.substring(0, 24).trim();
        if (name.length() == 0) {                                   // no name typed: Clean Profile 1, 2, 3 ...
            int n = 1;
            while (new File(dir(), "Clean Profile " + n + ".properties").exists() && n < 999) n++;
            name = "Clean Profile " + n;
        } else {
            String base = name;
            for (int i = 2; new File(dir(), name + ".properties").exists() && i < 999; i++) name = base + " " + i;
        }
        OutputStream out = null;
        try {
            out = new FileOutputStream(new File(dir(), name + ".properties"));
            Properties p = new Properties();                          // every mod off (Discord Status and Auto Save stay on)
            for (Module m : Registry.ALL) {
                if (m == Registry.discordRpc || m == Registry.autoSave) continue;
                p.setProperty(m.id + ".on", "false");
            }
            p.store(out, "OpenClient preset: " + name + " (clean: every mod turned off)");
            return name;
        } catch (Exception e) {
            return null;
        } finally {
            try { if (out != null) out.close(); } catch (Exception ignored) {}
        }
    }

    public static void delete(String name) {
        new File(dir(), clean(name) + ".properties").delete();
    }

    // ---------------------------------------------------------------- sharing

    /** Private things that never go into a shared file (API keys, Discord IDs, your nickname). */
    /** Things that are about this one computer, never part of a default for everyone (the one-time OptiFine boost, the last crash seen). */
    private static boolean onlyThisPc(String k) { return k.equals("ui.fpsautoboost") || k.equals("ui.lastcrash"); }

    private static boolean privateKey(String k) {
        String l = k.toLowerCase();
        return l.startsWith("license") || l.startsWith("fav.") || l.contains("apikey") || l.contains("secret") || l.contains("clientid") || l.contains("appid")
                || l.startsWith("nick.") || l.endsWith(".file") || l.contains("logofile") || l.startsWith("emotewheel.");
    }

    /** Your Desktop folder (or the openclient folder if there is none). */
    public static File desktop() {
        File d = new File(System.getProperty("user.home"), "Desktop");
        if (d.isDirectory()) return d;
        File o = new File(Minecraft.getMinecraft().mcDataDir, "openclient");
        o.mkdirs();
        return o;
    }

    private static boolean writeShared(Properties src, File out, String title) {
        Properties p = new Properties();
        for (String k : src.stringPropertyNames()) if (!privateKey(k)) p.setProperty(k, src.getProperty(k));
        OutputStream os = null;
        try {
            os = new FileOutputStream(out);
            p.store(os, title);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { if (os != null) os.close(); } catch (Exception ignored) {}
        }
    }

    private static Properties read(File f) {
        Properties p = new Properties();
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            p.load(in);
            return p;
        } catch (Exception e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
    }

    /** Saves a profile as a file on your Desktop that you can send to a friend. Returns the file, or null. */
    public static File share(String name) {
        Properties p = read(new File(dir(), clean(name) + ".properties"));
        if (p == null) return null;
        File out = new File(desktop(), clean(name) + ".openclient");
        if (!writeShared(p, out, "OpenClient profile: " + clean(name) + " (open OpenClient > Profiles > Import to use it)")) return null;
        return out;
    }

    /** Saves how everything looks right now as default.openclient on your Desktop (every new player starts with it once it is built in). */
    public static File makeDefault() {
        Properties p = new Properties();
        for (Map.Entry<String, String> e : Settings.all().entrySet())
            if (!privateKey(e.getKey()) && !onlyThisPc(e.getKey())) p.setProperty(e.getKey(), e.getValue());
        File out = new File(desktop(), "default.openclient");
        return writeShared(p, out, "OpenClient default profile. Put this file in the openclient project folder and run build.bat.") ? out : null;
    }

    /** Adds a shared .openclient file to your profiles. Returns the new profile's name, or null. */
    public static String importFile(File f) {
        Properties p = read(f);
        if (p == null || p.isEmpty()) return null;
        String base = f.getName();
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        String name = clean(base);
        if (name.length() == 0) name = "Imported";
        if (name.length() > 24) name = name.substring(0, 24).trim();
        File out = new File(dir(), name + ".properties");
        for (int i = 2; out.exists() && i < 100; i++) out = new File(dir(), name + " " + i + ".properties");
        if (!writeShared(p, out, "OpenClient profile (imported)")) return null;
        String n = out.getName();
        return n.substring(0, n.length() - ".properties".length());
    }

    // ---------------------------------------------------------------- profile codes (no file, no server: the setup squeezed into text)

    private static final String CODE_START = "OC1:";

    /** True when this setting is still at the mod's normal value (no need to put it in a code). */
    private static boolean isDefault(String k, String v) {
        int dot = k.indexOf('.');
        if (dot <= 0) return false;
        String id = k.substring(0, dot), key = k.substring(dot + 1);
        for (Module m : Registry.ALL) {
            if (!m.id.equals(id)) continue;
            if (key.equals("on")) return v.equals(String.valueOf(m.defaultOn));
            Module.Opt o = m.opt(key);
            if (o == null) return false;
            try {
                switch (o.type) {
                    case Module.Opt.BOOL: return v.equals(String.valueOf(o.defBool));
                    case Module.Opt.NUM: case Module.Opt.CYCLE: case Module.Opt.KEY: return Math.abs(Float.parseFloat(v) - o.defNum) < 1e-4f;
                    case Module.Opt.TEXT: return v.equals(o.defText);
                    case Module.Opt.COLOR: return v.equalsIgnoreCase(String.format("#%06X", o.defColor));
                    default: return false;
                }
            } catch (Exception e) {
                return false;
            }
        }
        return false;
    }

    /** A profile as a short text code you can paste in Discord. Private things (keys, nickname, file paths) are left out. Null if it fails. */
    public static String toCode(String name) {
        Properties src = read(new File(dir(), clean(name) + ".properties"));
        if (src == null) return null;
        Properties p = new Properties();
        for (String k : src.stringPropertyNames()) {
            String v = src.getProperty(k);
            if (!privateKey(k) && !isDefault(k, v)) p.setProperty(k, v);
        }
        p.setProperty("__name", clean(name));
        try {
            java.io.StringWriter sw = new java.io.StringWriter();
            p.store(sw, null);
            StringBuilder body = new StringBuilder();
            for (String line : sw.toString().split("\n")) if (!line.startsWith("#") && line.trim().length() > 0) body.append(line.replace("\r", "")).append('\n');
            byte[] raw = body.toString().getBytes("UTF-8");
            java.util.zip.Deflater d = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION);
            d.setInput(raw);
            d.finish();
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (!d.finished()) bo.write(buf, 0, d.deflate(buf));
            d.end();
            return CODE_START + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bo.toByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    /** Adds a profile from a pasted code. Returns the new profile's name, or null if the text is not a profile code. */
    public static String importCode(String text) {
        if (text == null) return null;
        int at = text.indexOf(CODE_START);
        if (at < 0) return null;
        StringBuilder sb = new StringBuilder();                 // only the code itself, even if more text was copied with it
        for (int i = at + CODE_START.length(); i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_') sb.append(c);
            else break;
        }
        String t = sb.toString();
        try {
            byte[] packed = java.util.Base64.getUrlDecoder().decode(t);
            java.util.zip.Inflater inf = new java.util.zip.Inflater();
            inf.setInput(packed);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            while (!inf.finished()) {
                int n = inf.inflate(buf);
                if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
                bo.write(buf, 0, n);
                total += n;
                if (total > 512 * 1024) { inf.end(); return null; }       // way too big for a profile: not ours
            }
            inf.end();
            Properties p = new Properties();
            p.load(new java.io.StringReader(new String(bo.toByteArray(), "UTF-8")));
            String name = clean(p.getProperty("__name", "Shared"));
            p.remove("__name");
            if (p.isEmpty() && name.length() == 0) return null;
            if (name.length() == 0) name = "Shared";
            if (name.length() > 24) name = name.substring(0, 24).trim();
            File out = new File(dir(), name + ".properties");
            for (int i = 2; out.exists() && i < 100; i++) out = new File(dir(), name + " " + i + ".properties");
            if (!writeShared(p, out, "OpenClient profile (from a code)")) return null;
            String n = out.getName();
            return n.substring(0, n.length() - ".properties".length());
        } catch (Exception e) {
            return null;
        }
    }

    /** The very first time the game starts with OpenClient: use the built-in default profile, if there is one. */
    public static void applyBuiltInDefault() {
        InputStream in = PresetStore.class.getResourceAsStream("/assets/openclient/default.openclient");
        if (in == null) return;
        Properties p = new Properties();
        try {
            p.load(in);
        } catch (Exception e) {
            return;
        } finally {
            try { in.close(); } catch (Exception ignored) {}
        }
        for (String k : p.stringPropertyNames()) if (!privateKey(k) && !onlyThisPc(k)) Settings.set(k, p.getProperty(k));
        Settings.save();
        System.out.println("[OpenClient] first start: default profile loaded (" + p.size() + " settings)");
    }
}
