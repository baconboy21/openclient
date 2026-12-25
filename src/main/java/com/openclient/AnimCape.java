package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Animated cape. Two kinds of files work:
 *  - a GIF (each frame is a full cape picture, twice as wide as tall)
 *  - a PNG "film strip": several cape pictures stacked top to bottom, e.g. 64 x 96 = 3 frames of 64x32.
 */
public final class AnimCape {
    private static final List<int[]> frames = new ArrayList<int[]>();
    private static final List<Long> delays = new ArrayList<Long>();
    private static DynamicTexture tex;
    private static ResourceLocation loc;
    private static int cur = 0, serial = 0, fw = 0, fh = 0;
    private static long nextAt = 0;

    private AnimCape() {}

    public static ResourceLocation location() { return loc; }

    public static void clear() {
        frames.clear();
        delays.clear();
        tex = null;
        loc = null;
    }

    /** Loads a file; returns a message when it fails, or null when fine. */
    public static String load(File f) {
        try {
            List<BufferedImage> imgs = new ArrayList<BufferedImage>();
            List<Long> dl = new ArrayList<Long>();
            String n = f.getName().toLowerCase();
            if (n.endsWith(".gif")) {
                readGif(f, imgs, dl);
            } else {
                BufferedImage sheet = ImageIO.read(f);
                if (sheet == null) return "That file is not an image.";
                int fw = sheet.getWidth(), fh = fw / 2;
                if (fh <= 0 || sheet.getHeight() % fh != 0) return "A strip must be a stack of cape pictures (each twice as wide as tall). Yours is " + sheet.getWidth() + "x" + sheet.getHeight() + ".";
                for (int y = 0; y + fh <= sheet.getHeight(); y += fh) {
                    imgs.add(sheet.getSubimage(0, y, fw, fh));
                    dl.add(Long.valueOf(100L));
                }
            }
            return use(imgs, dl);
        } catch (Throwable t) {
            return "Could not load that file.";
        }
    }

    /** Uses these pictures as the cape. */
    static String use(List<BufferedImage> imgs, List<Long> dl) {
        try {
            if (imgs.size() > 24) {                     // too many pictures: keep every few, add up the waits
                int step = (imgs.size() + 23) / 24;
                List<BufferedImage> ni = new ArrayList<BufferedImage>();
                List<Long> nd = new ArrayList<Long>();
                for (int i = 0; i < imgs.size(); i += step) {
                    long d = 0;
                    for (int k = i; k < Math.min(imgs.size(), i + step); k++) d += dl.get(k).longValue();
                    ni.add(imgs.get(i));
                    nd.add(Long.valueOf(d));
                }
                imgs = ni;
                dl = nd;
            }
            if (imgs.size() < 2) return "That image has only one frame. Use the normal cape button for still capes.";
            if (!CapeTools.isCapeShape(imgs.get(0))) {      // any picture: fit each frame onto the cape for the user
                for (int i = 0; i < imgs.size(); i++) imgs.set(i, CapeTools.autoFit(imgs.get(i), 2));
            }
            int w = imgs.get(0).getWidth(), h = imgs.get(0).getHeight();
            if (w > 1024) return "Too big. Use a width of 1024 or less.";
            clear();
            for (int i = 0; i < imgs.size(); i++) {
                BufferedImage src = imgs.get(i);
                BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = b.createGraphics();
                g.drawImage(src, 0, 0, w, h, null);
                g.dispose();
                int[] px = new int[w * h];
                b.getRGB(0, 0, w, h, px, 0, w);
                frames.add(px);
                delays.add(Long.valueOf(Math.max(40L, dl.get(i).longValue())));
            }
            fw = w; fh = h;
            tex = new DynamicTexture(w, h);
            System.arraycopy(frames.get(0), 0, tex.getTextureData(), 0, w * h);
            tex.updateDynamicTexture();
            loc = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("ocanimcape" + (serial++), tex);
            cur = 0;
            nextAt = System.currentTimeMillis() + delays.get(0).longValue();
            return null;
        } catch (Throwable t) {
            return "Could not load that file.";
        }
    }

    private static void readGif(File f, List<BufferedImage> out, List<Long> dl) throws Exception {
        Iterator<ImageReader> it = ImageIO.getImageReadersByFormatName("gif");
        ImageReader r = it.next();
        ImageInputStream in = ImageIO.createImageInputStream(f);
        r.setInput(in, false);
        int n = r.getNumImages(true);
        int cw = 0, ch = 0;
        BufferedImage canvas = null;
        for (int i = 0; i < n && i < 120; i++) {
            BufferedImage fr = r.read(i);
            IIOMetadata md = r.getImageMetadata(i);
            String fmt = md.getNativeMetadataFormatName();
            IIOMetadataNode root = (IIOMetadataNode) md.getAsTree(fmt);
            int x = 0, y = 0;
            long delay = 100;
            String disposal = "none";
            for (int k = 0; k < root.getLength(); k++) {
                IIOMetadataNode nd = (IIOMetadataNode) root.item(k);
                if (nd.getNodeName().equals("ImageDescriptor")) {
                    x = Integer.parseInt(nd.getAttribute("imageLeftPosition"));
                    y = Integer.parseInt(nd.getAttribute("imageTopPosition"));
                } else if (nd.getNodeName().equals("GraphicControlExtension")) {
                    delay = Integer.parseInt(nd.getAttribute("delayTime")) * 10L;
                    disposal = nd.getAttribute("disposalMethod");
                }
            }
            if (canvas == null) {
                cw = Math.max(fr.getWidth() + x, fr.getWidth());
                ch = Math.max(fr.getHeight() + y, fr.getHeight());
                canvas = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
            }
            Graphics2D g = canvas.createGraphics();
            g.drawImage(fr, x, y, null);
            g.dispose();
            BufferedImage snap = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = snap.createGraphics();
            g2.drawImage(canvas, 0, 0, null);
            g2.dispose();
            out.add(snap);
            dl.add(Long.valueOf(delay <= 0 ? 100 : delay));
            if (disposal.startsWith("restoreToBackground")) {
                Graphics2D g3 = canvas.createGraphics();
                g3.setComposite(java.awt.AlphaComposite.Clear);
                g3.fillRect(x, y, fr.getWidth(), fr.getHeight());
                g3.dispose();
            }
        }
        r.dispose();
        in.close();
    }

    public static int frameCount() { return frames.size(); }

    public static int averageDelay() {
        long t = 0;
        for (Long d : delays) t += d.longValue();
        return delays.isEmpty() ? 100 : (int) (t / delays.size());
    }

    /** All pictures stacked top to bottom as a PNG (what gets shared), each at most 128 wide. */
    public static byte[] stripPng() throws Exception {
        if (frames.isEmpty() || fw <= 0) return null;
        int n = frames.size();
        BufferedImage sheet = new BufferedImage(fw, fh * n, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < n; i++) sheet.setRGB(0, i * fh, fw, fh, frames.get(i), 0, fw);
        if (fw > 128) {
            int nw = 128, nh = 64;
            BufferedImage small = new BufferedImage(nw, nh * n, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = small.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            for (int i = 0; i < n; i++) g.drawImage(sheet.getSubimage(0, i * fh, fw, fh), 0, i * nh, nw, nh, null);
            g.dispose();
            sheet = small;
        }
        return CapeTools.png(sheet);
    }

    /** Call every tick: moves to the next picture when it is time. */
    public static void tick() {
        if (tex == null || frames.size() < 2) return;
        long now = System.currentTimeMillis();
        if (now < nextAt) return;
        cur = (cur + 1) % frames.size();
        int[] px = frames.get(cur);
        System.arraycopy(px, 0, tex.getTextureData(), 0, px.length);
        tex.updateDynamicTexture();
        nextAt = now + delays.get(cur).longValue();
    }
}
