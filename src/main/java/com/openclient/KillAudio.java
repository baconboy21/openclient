package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundManager;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import paulscode.sound.SoundSystem;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Sounds for Kill Sounds and Combo Sound: Minecraft's own sounds, or your own sound file.
 * Your file is copied into .minecraft/openclient (as killsound.ogg, combosound.wav ...) so it keeps working even if you
 * move or delete the original. .ogg plays through Minecraft's sound engine, .wav through Java's. Nothing is uploaded.
 */
public final class KillAudio {
    private KillAudio() {}

    public static final String[] CHOICES = {"Ding (XP orb)", "Level up", "My own sound"};
    public static final String[] COMBO_CHOICES = {"Note block", "Ding (XP orb)", "My own sound"};
    private static int serial = 0;
    private static final java.util.ArrayDeque<Object[]> playing = new java.util.ArrayDeque<Object[]>();   // {source name, start time}
    private static final Map<String, String> baseNotes = new HashMap<String, String>();

    /** Remember a module's normal note, so short messages can be added under it. */
    public static void note(Module m) { baseNotes.put(m.id, m.note); }

    /** Old versions had Pling and Arrow hit too: move old Kill Sounds picks to the new list once. */
    public static void migrate() {
        if (Settings.getBool("killsound.v2", false)) return;
        String old = Settings.getStr("killsound.sound", "");
        if (old.length() > 0) {
            int o;
            try { o = (int) Float.parseFloat(old); } catch (Exception e) { o = 0; }
            Settings.set("killsound.sound", o == 2 ? 1 : 0);          // Level up stays, Pling and Arrow hit become Ding
        }
        Settings.set("killsound.v2", true);
    }

    private static Module module(String id) {
        for (Module m : Registry.ALL) if (m.id.equals(id)) return m;
        return null;
    }

    /** Shows a short message under that module's settings (and in chat when you are in a world). */
    private static void say(final String slot, final String s) {
        final Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(new Runnable() {
            public void run() {
                Module m = module(slot);
                if (m != null && baseNotes.containsKey(slot)) m.note = baseNotes.get(slot) + " " + s;
                if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText("§b[OpenClient] §f" + s));
            }
        });
    }

    private static File folder() { return new File(Minecraft.getMinecraft().mcDataDir, "openclient"); }

    /** Lets you pick a .ogg or .wav file for this module ("killsound" or "combosound") and copies it in. */
    public static void choose(final String slot) {
        new Thread(new Runnable() {
            public void run() {
                try { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
                javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
                fc.setDialogTitle("Choose your sound (.ogg or .wav)");
                fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Sound (.ogg, .wav)", "ogg", "wav"));
                if (fc.showOpenDialog(null) != javax.swing.JFileChooser.APPROVE_OPTION) return;
                File src = fc.getSelectedFile();
                String n = src.getName().toLowerCase();
                String ext = n.endsWith(".wav") ? "wav" : n.endsWith(".ogg") ? "ogg" : "";
                if (ext.isEmpty()) { say(slot, "Only .ogg and .wav work. Turn an .mp3 into .ogg first (free online converters do it)."); return; }
                if (src.length() > 5L * 1024L * 1024L) { say(slot, "That file is too big. Use a short sound (under 5 MB)."); return; }
                try {
                    File dir = folder();
                    dir.mkdirs();
                    for (String e : new String[]{"ogg", "wav"}) new File(dir, slot + "." + e).delete();
                    final File dst = new File(dir, slot + "." + ext);
                    Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        public void run() {
                            Module m = module(slot);
                            Settings.set(slot + ".file", dst.getName());
                            if (m != null && m.opt("sound") != null) m.setOpt(m.opt("sound"), m.opt("sound").choices.length - 1);
                        }
                    });
                    say(slot, "Your sound is ready. Press Test to hear it.");
                } catch (Exception e) {
                    say(slot, "Couldn't copy that file.");
                }
            }
        }, "OpenClient sound picker").start();
    }

    /** Kill Sounds: plays the picked sound. */
    public static void play(Module m) {
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || mc.thePlayer == null) return;
        float vol = m.getF("volume") / 100f;
        int pick = m.getI("sound");
        if (pick == CHOICES.length - 1 && own(m.id, vol, 1f)) return;
        mc.thePlayer.playSound(pick == 1 ? "random.levelup" : "random.orb", vol, 1f);
    }

    /** Combo Sound: plays the picked sound, a little higher for every hit in the combo. */
    public static void playCombo(Module m, int combo) {
        Minecraft mc = Minecraft.getMinecraft();
        if (m == null || mc.thePlayer == null) return;
        float vol = m.getF("volume") / 100f;
        float pitch = m.getB("rise") ? Math.min(2f, 0.7f + 0.1f * combo) : 1f;
        int pick = m.getI("sound");
        if (pick == COMBO_CHOICES.length - 1 && own(m.id, vol, pitch)) return;
        if (pick == 1) mc.thePlayer.playSound("random.orb", vol, pitch);
        else if (!playVanilla("note.harp", vol, pitch)) mc.thePlayer.playSound("note.harp", vol, pitch);
    }

    private static java.lang.reflect.Method urlFor;

    /**
     * Plays one of Minecraft's own sounds at your Master volume. Note block sounds normally follow the
     * "Jukebox/Note Blocks" slider, which many people turn all the way down, so they were silent.
     */
    public static boolean playVanilla(String name, float vol, float pitch) {
        Minecraft mc = Minecraft.getMinecraft();
        float v = Math.max(0f, Math.min(1f, vol * mc.gameSettings.getSoundLevel(SoundCategory.MASTER)));
        if (v <= 0f) return true;
        try {
            net.minecraft.client.audio.SoundEventAccessorComposite ev = mc.getSoundHandler().getSound(new net.minecraft.util.ResourceLocation(name));
            if (ev == null) return false;
            net.minecraft.client.audio.SoundPoolEntry e = ev.cloneEntry();
            if (e == null) return false;
            if (urlFor == null) {                            // SoundManager's own "where is this sound file" helper
                for (java.lang.reflect.Method m : SoundManager.class.getDeclaredMethods()) {
                    Class<?>[] ps = m.getParameterTypes();
                    if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getReturnType() == java.net.URL.class
                            && ps.length == 1 && ps[0] == net.minecraft.util.ResourceLocation.class) { m.setAccessible(true); urlFor = m; }
                }
                if (urlFor == null) return false;
            }
            java.net.URL url = (java.net.URL) urlFor.invoke(null, e.getSoundPoolEntryLocation());
            SoundManager sm = (SoundManager) ReflectionHelper.getPrivateValue(SoundHandler.class, mc.getSoundHandler(), "sndManager", "field_147694_f");
            SoundSystem ss = (SoundSystem) ReflectionHelper.getPrivateValue(SoundManager.class, sm, "sndSystem", "field_148620_e");
            long now = System.currentTimeMillis();
            while (!playing.isEmpty() && now - (Long) playing.peekFirst()[1] > 15000L) ss.removeSource((String) playing.pollFirst()[0]);
            String id = "ocsnd" + (serial++);
            playing.addLast(new Object[]{id, now});
            ss.newSource(false, id, url, e.getSoundPoolEntryLocation().toString(), false, 0f, 0f, 0f, 0, 0f);
            ss.setVolume(id, Math.min(1f, v * (float) e.getVolume()));
            ss.setPitch(id, Math.max(0.5f, Math.min(2f, pitch * (float) e.getPitch())));
            ss.play(id);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Your own file for this module, or false when there is none (then the normal sound plays). */
    private static boolean own(String slot, float vol, float pitch) {
        File f = new File(folder(), Settings.getStr(slot + ".file", slot + ".ogg"));
        return f.isFile() && playFile(Minecraft.getMinecraft(), slot, f, vol, pitch);
    }

    private static boolean playFile(Minecraft mc, String slot, File f, float vol, float pitch) {
        float master = mc.gameSettings.getSoundLevel(SoundCategory.MASTER);
        float v = Math.max(0f, Math.min(1f, vol * master));
        if (v <= 0f) return true;
        try {
            if (f.getName().endsWith(".ogg")) {
                SoundManager sm = (SoundManager) ReflectionHelper.getPrivateValue(SoundHandler.class, mc.getSoundHandler(), "sndManager", "field_147694_f");
                SoundSystem ss = (SoundSystem) ReflectionHelper.getPrivateValue(SoundManager.class, sm, "sndSystem", "field_148620_e");
                long now = System.currentTimeMillis();
                while (!playing.isEmpty() && now - (Long) playing.peekFirst()[1] > 15000L) ss.removeSource((String) playing.pollFirst()[0]);   // tidy up finished sounds
                String id = "ocsnd" + (serial++);
                playing.addLast(new Object[]{id, now});
                ss.newSource(false, id, f.toURI().toURL(), id + ".ogg", false, 0f, 0f, 0f, 0, 0f);   // no 3D: same in both ears
                ss.setVolume(id, v);
                ss.setPitch(id, pitch);
                ss.play(id);
                return true;
            }
            final javax.sound.sampled.AudioInputStream in = javax.sound.sampled.AudioSystem.getAudioInputStream(f);
            final javax.sound.sampled.Clip clip = javax.sound.sampled.AudioSystem.getClip();
            clip.open(in);
            try {
                javax.sound.sampled.FloatControl g = (javax.sound.sampled.FloatControl) clip.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
                g.setValue(Math.max(g.getMinimum(), (float) (20.0 * Math.log10(v))));
            } catch (Exception ignored) {}
            clip.addLineListener(new javax.sound.sampled.LineListener() {
                public void update(javax.sound.sampled.LineEvent e) {
                    if (e.getType() == javax.sound.sampled.LineEvent.Type.STOP) { clip.close(); try { in.close(); } catch (Exception ignored) {} }
                }
            });
            clip.start();
            return true;
        } catch (Throwable t) {
            say(slot, "Couldn't play your sound file (try another .ogg or .wav).");
            return false;
        }
    }
}
