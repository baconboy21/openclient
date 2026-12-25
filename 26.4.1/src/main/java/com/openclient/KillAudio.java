package com.openclient;

import com.openclient.compat.FileChooser;
import com.openclient.compat.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/** Kill Sounds and Combo Sound: Minecraft sounds or your own .ogg / .wav file. Played only on your PC. */
public final class KillAudio {
    public static final String[] CHOICES = {"Ding (XP orb)", "Level up", "My own sound"};
    public static final String[] COMBO_CHOICES = {"Note block", "Ding (XP orb)", "My own sound"};

    private KillAudio() {}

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
        mc.execute(() -> {
            Module m = module(slot);
            if (m != null && baseNotes.containsKey(slot)) m.note = baseNotes.get(slot) + " " + s;
            mc.addChat("\u00a7b[OpenClient] \u00a7f" + s);
        });
    }

    private static File folder() { return new File(Minecraft.getMinecraft().mcDataDir, "openclient"); }

    /** Lets you pick a .ogg or .wav file for this module ("killsound" or "combosound") and copies it in. */
    public static void choose(final String slot) {
        new Thread(() -> {
            FileChooser fc = new FileChooser();
            fc.setDialogTitle("Choose your sound (.ogg or .wav)");
            fc.setFileFilter(new FileChooser.Filter("Sound (.ogg, .wav)", "ogg", "wav"));
            if (fc.showOpenDialog(null) != FileChooser.APPROVE_OPTION) return;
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
                Minecraft.getMinecraft().execute(() -> {
                    Module m = module(slot);
                    Settings.set(slot + ".file", dst.getName());
                    if (m != null && m.opt("sound") != null) m.setOpt(m.opt("sound"), m.opt("sound").choices.length - 1);
                });
                say(slot, "Your sound is ready. Press Test to hear it.");
            } catch (Exception e) {
                say(slot, "Couldn't copy that file.");
            }
        }, "OpenClient sound picker").start();
    }

    public static void ui(net.minecraft.sounds.SoundEvent e, float vol, float pitch) {
        G.mc().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(e), pitch, vol));
    }

    public static void ui(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> e, float vol, float pitch) {
        ui(e.value(), vol, pitch);
    }

    /** Kill Sounds: plays the picked sound. */
    public static void play(Module m) {
        if (m == null) return;
        float vol = m.getF("volume") / 100f;
        int pick = m.getI("sound");
        if (pick == CHOICES.length - 1 && own(m.id, vol, 1f)) return;
        ui(pick == 1 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.EXPERIENCE_ORB_PICKUP, vol, 1f);
    }

    /** Combo Sound: plays the picked sound, a little higher for every hit in the combo. */
    public static void playCombo(Module m, int combo) {
        if (m == null) return;
        float vol = m.getF("volume") / 100f;
        float pitch = m.getB("rise") ? Math.min(2f, 0.7f + 0.1f * combo) : 1f;
        int pick = m.getI("sound");
        if (pick == COMBO_CHOICES.length - 1 && own(m.id, vol, pitch)) return;
        if (pick == 1) ui(SoundEvents.EXPERIENCE_ORB_PICKUP, vol, pitch);
        else ui(SoundEvents.NOTE_BLOCK_HARP, vol, pitch);
    }

    /** A note block "pling" (Respawn Beep). */
    /** One of Minecraft's own sounds at your Master volume. */
    static void playVanilla(String id, float vol, float pitch) {
        net.minecraft.client.Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(net.minecraft.resources.Identifier.withDefaultNamespace(id), SoundSource.MASTER, vol, pitch,
                net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom(), false, 0, net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }

    public static void pling(float vol, float pitch) { ui(SoundEvents.NOTE_BLOCK_PLING, vol, pitch); }

    /** A quiet click (W-Tap Trainer). */
    public static void click(float vol, float pitch) { ui(SoundEvents.UI_BUTTON_CLICK, vol, pitch); }

    /** Your own file for this module, or false when there is none (then the normal sound plays). */
    private static boolean own(String slot, float vol, float pitch) {
        File f = new File(folder(), Settings.getStr(slot + ".file", slot + ".ogg"));
        return f.isFile() && playFile(slot, f, vol, pitch);
    }

    private static boolean playFile(final String slot, final File f, float vol, final float pitch) {
        float master = G.mc().options.getSoundSourceVolume(SoundSource.MASTER);
        final float v = Math.max(0f, Math.min(1f, vol * master));
        if (v <= 0f) return true;
        new Thread(() -> {
            try {
                javax.sound.sampled.AudioInputStream in;
                if (f.getName().endsWith(".ogg")) {
                    // .ogg is unpacked with the Vorbis decoder that comes with Minecraft, then played like a .wav
                    byte[] pcm;
                    int ch, rate;
                    try (org.lwjgl.system.MemoryStack st = org.lwjgl.system.MemoryStack.stackPush()) {
                        java.nio.IntBuffer c = st.mallocInt(1), r = st.mallocInt(1);
                        java.nio.ShortBuffer sb = org.lwjgl.stb.STBVorbis.stb_vorbis_decode_filename(f.getAbsolutePath(), c, r);
                        if (sb == null) throw new java.io.IOException("not an ogg");
                        ch = c.get(0);
                        rate = r.get(0);
                        pcm = new byte[sb.remaining() * 2];
                        for (int i = 0; sb.hasRemaining(); i += 2) { short s = sb.get(); pcm[i] = (byte) s; pcm[i + 1] = (byte) (s >> 8); }
                        org.lwjgl.system.MemoryUtil.memFree(sb);
                    }
                    javax.sound.sampled.AudioFormat fmt = new javax.sound.sampled.AudioFormat(rate * pitch, 16, ch, true, false);
                    in = new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(pcm), fmt, pcm.length / (2L * ch));
                } else {
                    in = javax.sound.sampled.AudioSystem.getAudioInputStream(f);
                    if (pitch != 1f) {
                        javax.sound.sampled.AudioFormat o = in.getFormat();
                        javax.sound.sampled.AudioFormat fmt = new javax.sound.sampled.AudioFormat(o.getEncoding(), o.getSampleRate() * pitch, o.getSampleSizeInBits(),
                                o.getChannels(), o.getFrameSize(), o.getFrameRate() * pitch, o.isBigEndian());
                        in = new javax.sound.sampled.AudioInputStream(in, fmt, in.getFrameLength());
                    }
                }
                final javax.sound.sampled.AudioInputStream fin = in;
                final javax.sound.sampled.Clip clip = javax.sound.sampled.AudioSystem.getClip();
                clip.open(fin);
                try {
                    javax.sound.sampled.FloatControl g = (javax.sound.sampled.FloatControl) clip.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN);
                    g.setValue(Math.max(g.getMinimum(), (float) (20.0 * Math.log10(v))));
                } catch (Exception ignored) {}
                clip.addLineListener(e -> {
                    if (e.getType() == javax.sound.sampled.LineEvent.Type.STOP) { clip.close(); try { fin.close(); } catch (Exception ignored) {} }
                });
                clip.start();
            } catch (Throwable t) {
                say(slot, "Couldn't play your sound file (try another .ogg or .wav).");
            }
        }, "OpenClient sound").start();
        return true;
    }
}
