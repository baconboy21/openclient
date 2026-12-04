package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Your own picture (.png / .jpg) or animated .gif as the title-screen background or the game sky. */
public final class CustomBg {
    public static final class Slot {
        final String name;
        String path = "";
        volatile List<BufferedImage> pending;
        volatile int[] pendingDelay;
        volatile String error = "";
        final List<ResourceLocation> frames = new ArrayList<ResourceLocation>();
        int[] delay = new int[0];
        int total = 1;
        int uploaded = 0;
        int shown = 0;
        long start = 0;
        int aw = 1, ah = 1;
        Slot(String n) { name = n; }
    }

    public static final Slot MENU = new Slot("menu"), GAME = new Slot("game"), MODMENU = new Slot("modmenu");

    private CustomBg() {}

    /** Opens a file picker (in the background) and stores the path in the module's "file" option. */
    public static void choose(final Module m) {
        new Thread(new Runnable() {
            public void run() {
                try { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
                javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
                fc.setDialogTitle("Choose a picture (.png, .jpg) or an animated .gif");
                fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Picture or GIF (.png, .jpg, .gif)", "png", "jpg", "jpeg", "gif"));
                if (fc.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
                    final String p = fc.getSelectedFile().getAbsolutePath();
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        public void run() { Settings.set(m.id + ".file", p); }
                    });
                }
            }
        }).start();
    }

    /** The texture to draw right now (null while loading, or when no file / a bad file is set). */
    public static ResourceLocation tex(Slot s, Module m) {
        Minecraft mc = Minecraft.getMinecraft();
        String p = m.getS("file").trim();
        if (!p.equals(s.path)) {                       // a new file was picked: forget the old one, load the new one
            for (ResourceLocation r : s.frames) mc.getTextureManager().deleteTexture(r);
            s.frames.clear();
            s.uploaded = 0;
            s.pending = null;
            s.error = "";
            s.path = p;
            s.total = 1;
            if (p.length() > 0) load(s, p);
        }
        List<BufferedImage> pend = s.pending;
        if (pend != null) {                            // upload a few frames per call so the game does not freeze
            int n = 0;
            while (s.uploaded < pend.size() && n < 8) {
                BufferedImage b = pend.get(s.uploaded);
                if (s.uploaded == 0) { s.aw = b.getWidth(); s.ah = b.getHeight(); }
                s.frames.add(mc.getTextureManager().getDynamicTextureLocation("ocbg" + s.name + s.uploaded, new DynamicTexture(b)));
                pend.set(s.uploaded, null);
                s.uploaded++;
                n++;
            }
            if (s.uploaded >= pend.size()) {
                s.delay = s.pendingDelay;
                s.total = 0;
                for (int d : s.delay) s.total += d;
                s.total = Math.max(1, s.total);
                s.pending = null;
                s.start = System.currentTimeMillis();
            }
        }
        if (s.frames.isEmpty()) return null;
        if (s.pending != null || s.frames.size() == 1) return s.frames.get(0);
        int t = (int) ((System.currentTimeMillis() - s.start) % s.total);
        for (int i = 0; i < s.delay.length && i < s.frames.size(); i++) {
            t -= s.delay[i];
            if (t < 0) return s.frames.get(i);
        }
        return s.frames.get(0);
    }

    public static String error(Slot s) { return s.error; }

    private static void load(final Slot s, final String path) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    File f = new File(path);
                    if (!f.isFile()) { s.error = "file not found"; return; }
                    String low = path.toLowerCase();
                    List<BufferedImage> out = new ArrayList<BufferedImage>();
                    List<Integer> dl = new ArrayList<Integer>();
                    if (low.endsWith(".gif")) readGif(f, out, dl);
                    else {
                        BufferedImage b = ImageIO.read(f);
                        if (b == null) { s.error = "could not read that picture"; return; }
                        out.add(fit(b, 2048));
                        dl.add(100);
                    }
                    if (out.isEmpty()) { s.error = "no picture found in the file"; return; }
                    int[] d = new int[dl.size()];
                    for (int i = 0; i < d.length; i++) d[i] = dl.get(i);
                    s.pendingDelay = d;
                    if (!path.equals(s.path)) return;      // a different file was picked meanwhile
                    s.pending = out;
                } catch (Throwable t) {
                    s.error = String.valueOf(t);
                }
            }
        }, "OpenClient-BgLoad").start();
    }

    /** Shrinks a picture so its width is at most maxW. */
    private static BufferedImage fit(BufferedImage src, int maxW) {
        int w = src.getWidth(), h = src.getHeight();
        if (w <= maxW) {
            BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = o.createGraphics();
            g.drawImage(src, 0, 0, null);
            g.dispose();
            return o;
        }
        int nw = maxW, nh = Math.max(1, h * maxW / w);
        BufferedImage o = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = o.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return o;
    }

    private static void readGif(File f, List<BufferedImage> out, List<Integer> dl) throws Exception {
        ImageInputStream in = ImageIO.createImageInputStream(f);
        Iterator<ImageReader> it = ImageIO.getImageReadersByFormatName("gif");
        if (!it.hasNext()) throw new Exception("no gif reader");
        ImageReader r = it.next();
        r.setInput(in, false);
        int n = r.getNumImages(true);
        int step = Math.max(1, (n + 119) / 120);          // at most about 120 frames
        int sw = 0, sh = 0;
        try {
            IIOMetadataNode root = (IIOMetadataNode) r.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
            IIOMetadataNode lsd = (IIOMetadataNode) root.getElementsByTagName("LogicalScreenDescriptor").item(0);
            sw = Integer.parseInt(lsd.getAttribute("logicalScreenWidth"));
            sh = Integer.parseInt(lsd.getAttribute("logicalScreenHeight"));
        } catch (Throwable ignored) {}
        if (sw <= 0 || sh <= 0) { BufferedImage b0 = r.read(0); sw = b0.getWidth(); sh = b0.getHeight(); }
        BufferedImage canvas = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB);
        int acc = 0;
        for (int i = 0; i < n; i++) {
            BufferedImage fr = r.read(i);
            int x = 0, y = 0, delay = 10;
            String disp = "none";
            IIOMetadata md = r.getImageMetadata(i);
            IIOMetadataNode root = (IIOMetadataNode) md.getAsTree("javax_imageio_gif_image_1.0");
            IIOMetadataNode id = (IIOMetadataNode) root.getElementsByTagName("ImageDescriptor").item(0);
            if (id != null) { x = Integer.parseInt(id.getAttribute("imageLeftPosition")); y = Integer.parseInt(id.getAttribute("imageTopPosition")); }
            IIOMetadataNode gc = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension").item(0);
            if (gc != null) {
                delay = Integer.parseInt(gc.getAttribute("delayTime"));
                disp = gc.getAttribute("disposalMethod");
            }
            Graphics2D g = canvas.createGraphics();
            g.drawImage(fr, x, y, null);
            g.dispose();
            acc += Math.max(2, delay) * 10;
            if (i % step == 0) {
                out.add(fit(canvas, 640));
                dl.add(acc);
                acc = 0;
            }
            if ("restoreToBackgroundColor".equals(disp)) {
                Graphics2D g2 = canvas.createGraphics();
                g2.setComposite(java.awt.AlphaComposite.Clear);
                g2.fillRect(x, y, fr.getWidth(), fr.getHeight());
                g2.dispose();
            }
        }
        r.dispose();
        in.close();
    }

    // ---------------------------------------------------------------- drawing

    private static void prep(ResourceLocation r, float b) {
        GlStateManager.disableLighting();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        Minecraft.getMinecraft().getTextureManager().bindTexture(r);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        float c = Math.min(1f, b);
        GlStateManager.color(c, c, c, 1f);
    }

    /** Title screen: the picture fills the screen (the sides are cut off if the shape is different). */
    public static void drawFlat(Slot s, ResourceLocation r, int w, int h, float bright) {
        prep(r, bright);
        float sa = (float) w / h, ia = (float) s.aw / Math.max(1, s.ah);
        float u0 = 0f, u1 = 1f, v0 = 0f, v1 = 1f;
        if (ia > sa) { float k = sa / ia; u0 = (1f - k) / 2f; u1 = u0 + k; }
        else { float k = ia / sa; v0 = (1f - k) / 2f; v1 = v0 + k; }
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(u0, v0); GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(u0, v1); GL11.glVertex2f(0, h);
        GL11.glTexCoord2f(u1, v1); GL11.glVertex2f(w, h);
        GL11.glTexCoord2f(u1, v0); GL11.glVertex2f(w, 0);
        GL11.glEnd();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** Mod menu: the picture is stretched to exactly fill a rounded box (its shape follows the box, not the picture). */
    public static void drawRounded(ResourceLocation r, float x, float y, float w, float h, float rad) {
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        Minecraft.getMinecraft().getTextureManager().bindTexture(r);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.color(1f, 1f, 1f, 1f);
        rad = Math.min(rad, Math.min(w, h) / 2f);
        float[][] corners = {{x + w - rad, y + rad, -90f}, {x + w - rad, y + h - rad, 0f}, {x + rad, y + h - rad, 90f}, {x + rad, y + rad, 180f}};
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glTexCoord2f(0.5f, 0.5f);
        GL11.glVertex2f(x + w / 2f, y + h / 2f);
        for (float[] c : corners) {
            for (int i = 0; i <= 6; i++) {
                double a = Math.toRadians(c[2] + i * 15.0);
                float px = c[0] + (float) Math.cos(a) * rad, py = c[1] + (float) Math.sin(a) * rad;
                GL11.glTexCoord2f((px - x) / w, (py - y) / h);
                GL11.glVertex2f(px, py);
            }
        }
        float px = x + w - rad, py = y;                 // close the shape back at the first corner
        GL11.glTexCoord2f((px - x) / w, 0f);
        GL11.glVertex2f(px, py);
        GL11.glEnd();
    }

    /** Game sky: the picture wraps around you like a panorama (best with a wide picture). */
    public static void drawSphere(ResourceLocation r, float bright) {
        GlStateManager.disableFog();
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        prep(r, bright);
        final int LON = 48, LAT = 24;
        final float R = 60f;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < LAT; i++) {
            double a0 = Math.PI / 2 - Math.PI * i / LAT, a1 = Math.PI / 2 - Math.PI * (i + 1) / LAT;
            float v0 = (float) i / LAT, v1 = (float) (i + 1) / LAT;
            for (int j = 0; j < LON; j++) {
                double l0 = 2 * Math.PI * j / LON, l1 = 2 * Math.PI * (j + 1) / LON;
                float u0 = (float) j / LON, u1 = (float) (j + 1) / LON;
                vert(a0, l0, u0, v0, R); vert(a0, l1, u1, v0, R);
                vert(a1, l1, u1, v1, R); vert(a1, l0, u0, v1, R);
            }
        }
        GL11.glEnd();
    }

    private static void vert(double lat, double lon, float u, float v, float R) {
        GL11.glTexCoord2f(u, v);
        GL11.glVertex3f((float) (R * Math.cos(lat) * Math.sin(lon)), (float) (R * Math.sin(lat)), (float) (R * Math.cos(lat) * Math.cos(lon)));
    }
}
