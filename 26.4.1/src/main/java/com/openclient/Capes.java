package com.openclient;

import com.openclient.compat.DynamicTexture;
import com.openclient.compat.FileChooser;
import com.openclient.compat.Minecraft;
import com.openclient.compat.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Your custom cape (picture, animated GIF, or a real cape from Capes Preset). Only you see it.
 * 1.21.11: the cape is put into your skin info (see the AbstractClientPlayer mixin), so Minecraft draws it like a real cape.
 */
public final class Capes {
    private static ResourceLocation capeLoc;
    private static boolean capeTried = false;
    private static int capeSerial = 0;

    private Capes() {}

    /** The cape to wear right now, or null (none picked, or the Custom Cape mod is off). */
    public static ResourceLocation current() {
        if (Registry.cape == null || !Registry.cape.isOn()) return null;
        loadSavedCape();
        return capeLoc;
    }

    public static void tick() {
        AnimCape.tick();
    }

    private static void pick(final String title, final String desc, final String[] exts, final java.util.function.Consumer<File> then) {
        new Thread(() -> {
            FileChooser fc = new FileChooser();
            fc.setDialogTitle(title);
            fc.setFileFilter(new FileChooser.Filter(desc, exts));
            if (fc.showOpenDialog(null) == FileChooser.APPROVE_OPTION) {
                final File f = fc.getSelectedFile();
                Minecraft.getMinecraft().execute(() -> then.accept(f));
            }
        }, "OpenClient file picker").start();
    }

    public static void chooseCape() {
        pick("Choose a cape (any picture or GIF works)", "Pictures and GIFs", new String[]{"png", "jpg", "jpeg", "gif"}, CapePresets::addMine);
    }

    public static void chooseAnimCape() {
        pick("Choose an animated cape (GIF or PNG strip)", "GIF or PNG", new String[]{"gif", "png"}, Capes::applyAnimCape);
    }

    /** The "Cape" switch in Skin Customization hides every cape when it is off, so it is turned on when you pick a cape. */
    static void ensureCapePart() {
        try {
            net.minecraft.client.Options o = Minecraft.real().options;
            if (!o.isModelPartEnabled(net.minecraft.world.entity.player.PlayerModelPart.CAPE)) {
                o.setModelPart(net.minecraft.world.entity.player.PlayerModelPart.CAPE, true);
                o.save();
            }
        } catch (Throwable ignored) {}
    }

    /** The cape for your character in the menus. */
    static ResourceLocation menu() {
        if (Registry.cape == null || !Registry.cape.isOn()) return null;
        loadSavedCape();
        return current();
    }

    /** One of OpenClient's own moving capes. */
    static void applyOwnCape(String file) {
        ensureCapePart();
        if (!ownCape(file)) { Registry.cape.note = "Could not load that cape."; return; }
        try {
            File dir = new File(Minecraft.getMinecraft().mcDataDir, "openclient");
            dir.mkdirs();
            for (String n : new String[]{"cape.png", "cape_anim.gif", "cape_anim.png"}) new File(dir, n).delete();
            java.nio.file.Files.write(OwnCapes.saved().toPath(), file.getBytes("UTF-8"));
        } catch (Exception ignored) {}
        capeTried = true;
        Registry.cape.note = "Moving cape on.";
    }

    private static boolean ownCape(String file) {
        try {
            java.util.List<BufferedImage> l = OwnCapes.frames(file);
            java.util.List<Long> d = new java.util.ArrayList<Long>();
            for (int i = 0; i < l.size(); i++) d.add(Long.valueOf(100L));
            if (l.isEmpty() || AnimCape.use(l, d) != null) return false;
            capeLoc = AnimCape.location();
            return true;
        } catch (Throwable t) { return false; }
    }

    public static void applyAnimCape(File f) {
        OwnCapes.saved().delete();
        ensureCapePart();
        Minecraft mc = Minecraft.getMinecraft();
        String err = AnimCape.load(f);
        if (err != null) { Registry.cape.note = err; return; }
        try {
            File dir = new File(mc.mcDataDir, "openclient");
            dir.mkdirs();
            new File(dir, "cape_anim.gif").delete();
            new File(dir, "cape_anim.png").delete();
            String ext = f.getName().toLowerCase().endsWith(".gif") ? "gif" : "png";
            java.nio.file.Files.copy(f.toPath(), new File(dir, "cape_anim." + ext).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            new File(dir, "cape.png").delete();
        } catch (Exception ignored) {}
        capeLoc = AnimCape.location();
        capeTried = true;
        Registry.cape.note = "Animated cape set: " + f.getName();
    }

    public static void applyCapeFile(File f) {
        ensureCapePart();
        Minecraft mc = Minecraft.getMinecraft();
        try {
            BufferedImage img = ImageIO.read(f);
            if (img == null) { Registry.cape.note = "That file is not an image."; return; }
            boolean fitted = false;
            if (!CapeTools.isCapeShape(img)) {      // any picture: the client fits it onto the cape
                img = CapeTools.autoFit(img, 4);
                fitted = true;
            }
            File dir = new File(mc.mcDataDir, "openclient");
            dir.mkdirs();
            ImageIO.write(img, "png", new File(dir, "cape.png"));
            AnimCape.clear();
            OwnCapes.saved().delete();
            new File(dir, "cape_anim.gif").delete();
            new File(dir, "cape_anim.png").delete();
            capeSerial++;
            capeLoc = mc.getTextureManager().getDynamicTextureLocation("occape" + capeSerial, new DynamicTexture(img));
            capeTried = true;
            Registry.cape.note = "Cape set: " + f.getName() + (fitted ? " (fitted onto the cape for you)" : "");
        } catch (Exception e) {
            Registry.cape.note = "Could not load that file.";
        }
    }

    public static void removeCape() {
        OwnCapes.saved().delete();
        Minecraft mc = Minecraft.getMinecraft();
        new File(mc.mcDataDir, "openclient/cape.png").delete();
        new File(mc.mcDataDir, "openclient/cape_anim.gif").delete();
        new File(mc.mcDataDir, "openclient/cape_anim.png").delete();
        AnimCape.clear();
        capeLoc = null;
        capeTried = true;
        Registry.cape.note = "Cape removed. Your normal cape is back.";
    }

    /** Shows a cape you just equipped on your real account right away. */
    public static void showRealCape(final ResourceLocation tex) {
        Minecraft.getMinecraft().execute(() -> {
            removeCape();
            ensureCapePart();
            Registry.cape.setOn(true);
            capeLoc = tex;
            capeTried = true;
            Registry.cape.note = "Your real cape is on.";
        });
    }

    /** Loads your saved custom cape from disk (once). */
    static void loadSavedCape() {
        if (capeTried) return;
        capeTried = true;
        if (OwnCapes.saved().exists()) {
            try { if (ownCape(new String(java.nio.file.Files.readAllBytes(OwnCapes.saved().toPath()), "UTF-8").trim())) return; } catch (Exception ignored) {}
        }
        Minecraft mc = Minecraft.getMinecraft();
        File f = new File(mc.mcDataDir, "openclient/cape.png");
        File af = new File(mc.mcDataDir, "openclient/cape_anim.gif");
        if (!af.exists()) af = new File(mc.mcDataDir, "openclient/cape_anim.png");
        if (af.exists() && AnimCape.load(af) == null) {
            capeLoc = AnimCape.location();
        } else if (f.exists()) {
            try {
                BufferedImage img = ImageIO.read(f);
                if (img != null) capeLoc = mc.getTextureManager().getDynamicTextureLocation("occape", new DynamicTexture(img));
            } catch (Exception ignored) {}
        }
    }

    /** Your skin info with the custom cape put in (used by the mixin). */
    public static net.minecraft.world.entity.player.PlayerSkin withCape(net.minecraft.world.entity.player.PlayerSkin skin) {
        ResourceLocation c = current();
        if (c == null || skin == null) return skin;
        net.minecraft.core.ClientAsset.Texture tex = new net.minecraft.core.ClientAsset.ResourceTexture(c.id(), c.id());
        return new net.minecraft.world.entity.player.PlayerSkin(skin.body(), tex, tex, skin.model(), skin.secure());
    }
}
