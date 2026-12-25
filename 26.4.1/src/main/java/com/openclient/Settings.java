package com.openclient;

import com.openclient.compat.Minecraft;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Properties;

/** Tiny key/value store saved to config/openclient.properties */
public class Settings {
    private static final Properties props = new Properties();
    private static File file;
    /** True when there was no settings file yet (the very first start). */
    public static boolean fresh = false;

    public static void load() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "config");
        dir.mkdirs();
        file = new File(dir, "openclient.properties");
        File tmp = new File(dir, "openclient.properties.new");
        if (!file.exists() && tmp.isFile()) tmp.renameTo(file);            // the game stopped right while saving: use the new copy
        if (!file.exists()) { fresh = true; return; }
        FileReader r = null;
        try {
            r = new FileReader(file);
            props.load(r);
        } catch (IOException ignored) {
        } finally {
            try { if (r != null) r.close(); } catch (IOException ignored) {}
        }
    }

    /**
     * Saves safely: writes a new file first and only then swaps it in, so a crash or power cut while saving
     * can never leave you with an empty or broken settings file.
     */
    public static synchronized void save() {
        if (file == null) return;
        File tmp = new File(file.getParentFile(), file.getName() + ".new");
        FileWriter w = null;
        try {
            w = new FileWriter(tmp);
            props.store(w, "OpenClient settings");
            w.close();
            w = null;
            try {
                java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicNotSupported) {
                java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (IOException ignored) {
        } finally {
            try { if (w != null) w.close(); } catch (IOException ignored) {}
        }
    }

    // ---- Auto Save Modules: every change is written to disk a moment after you make it
    private static volatile boolean dirty = false;
    private static volatile long changedAt = 0L;

    /** Called every game tick: saves if something changed and you stopped changing things for a moment. */
    public static void autoSaveTick() {
        if (!dirty || !getBool("autosave.on", true)) return;
        if (System.currentTimeMillis() - changedAt < 750L) return;      // wait until a slider stops moving
        save();
    }

    /** While set, these values are read instead of the real ones (small pictures of outfits you do not wear). Only while drawing. */
    static java.util.Map<String, String> pretend = null;

    private static String raw(String k) {
        java.util.Map<String, String> p = pretend;
        if (p != null) { String v = p.get(k); if (v != null) return v; }
        return props.getProperty(k);
    }

    public static boolean getBool(String k, boolean d) {
        String v = raw(k);
        return v == null ? d : Boolean.parseBoolean(v);
    }

    public static float getFloat(String k, float d) {
        String v = raw(k);
        if (v == null) return d;
        try { return Float.parseFloat(v); } catch (NumberFormatException e) { return d; }
    }

    public static String getStr(String k, String d) {
        String v = raw(k);
        return v == null ? d : v;
    }

    /** A copy of everything saved (used by presets). */
    public static java.util.Map<String, String> all() {
        java.util.Map<String, String> m = new java.util.TreeMap<String, String>();
        for (String k : props.stringPropertyNames()) m.put(k, props.getProperty(k));
        return m;
    }

    public static void remove(String k) { if (props.remove(k) != null) { dirty = true; changedAt = System.currentTimeMillis(); } }

    public static void set(String k, Object v) {
        String nv = String.valueOf(v);
        Object old = props.setProperty(k, nv);
        if (!nv.equals(old)) { dirty = true; changedAt = System.currentTimeMillis(); }
    }
}
