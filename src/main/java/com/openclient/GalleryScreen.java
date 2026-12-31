package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingDeque;

/**
 * Screenshot Gallery: look at the screenshots in your .minecraft/screenshots folder without leaving the game.
 * Everything stays on your PC; nothing is uploaded.
 */
public class GalleryScreen extends GuiScreen {
    private static final int THUMB_W = 192, THUMB_H = 108, KEEP = 80;
    private static final SimpleDateFormat DATE = new SimpleDateFormat("MMM d, yyyy  h:mm a");

    private final GuiScreen parent;
    private final File dir;
    private List<File> files = new ArrayList<File>();

    // thumbnails: loaded on a helper thread, turned into textures on the game thread
    private final Map<File, ResourceLocation> thumbs = new LinkedHashMap<File, ResourceLocation>(64, 0.75f, true);
    private final Map<File, int[]> sizes = new java.util.HashMap<File, int[]>();
    private final Set<File> asked = new HashSet<File>();
    private final LinkedBlockingDeque<File> wanted = new LinkedBlockingDeque<File>();
    private final ConcurrentLinkedQueue<Object[]> done = new ConcurrentLinkedQueue<Object[]>();
    private volatile boolean open = true;
    private Thread loader;

    // big view
    private int viewing = -1;
    private ResourceLocation big;
    private int bigW, bigH;
    private File bigFile;
    private volatile Object[] bigReady;
    private int bigSerial = 0;

    private int px, py, pw, ph, gx, gy, gw, gh, cols, cellW, cellH;
    private float scroll = 0f;
    private volatile String msg = "";
    private volatile long msgUntil = 0L;
    private long deleteArmed = 0L;
    private static int serial = 0;

    public GalleryScreen(GuiScreen parent) {
        this.parent = parent;
        this.dir = new File(Minecraft.getMinecraft().mcDataDir, "screenshots");
        refreshList();
    }

    private void refreshList() {
        File[] list = dir.listFiles();
        List<File> out = new ArrayList<File>();
        if (list != null) {
            for (File f : list) {
                String n = f.getName().toLowerCase();
                if (f.isFile() && (n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg"))) out.add(f);
            }
        }
        File[] arr = out.toArray(new File[0]);
        Arrays.sort(arr, new Comparator<File>() {
            public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); }   // newest first
        });
        files = new ArrayList<File>(Arrays.asList(arr));
    }

    /** A flat rounded button in the OpenClient colors. */
    private static class Btn extends GuiButton {
        final boolean main;
        Btn(int id, int x, int y, int w, int h, String t, boolean main) { super(id, x, y, w, h, t); this.main = main; }
        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            hovered = enabled && Ui.in(mx, my, xPosition, yPosition, width, height);
            int bg = main ? (hovered ? Ui.accentHot() : Ui.ACCENT) : (hovered ? Theme.CARD_HOT : Theme.CARD);
            Ui.round(xPosition, yPosition, width, height, 4, bg);
            int col = !enabled ? Theme.MUTED : main ? 0xFFFFFFFF : Theme.TEXT;
            int tw = mc.fontRendererObj.getStringWidth(displayString);
            mc.fontRendererObj.drawString(displayString, xPosition + (width - tw + 1) / 2, yPosition + (height - 8) / 2, col);
        }
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        pw = Math.min(width - 16, 620);
        ph = height - 16;
        px = (width - pw) / 2;
        py = 8;
        gx = px + 10;
        gy = py + 26;
        gw = pw - 20;
        gh = ph - 26 - 34;
        cols = Math.max(2, Math.min(5, gw / 110));
        cellW = (gw - (cols - 1) * 6) / cols;
        cellH = cellW * 9 / 16 + 14;
        if (loader == null) startLoader();
        if (showNext != null) { int i = files.indexOf(showNext); showNext = null; if (i >= 0) showBig(i); }
        buildButtons();
    }

    private void buildButtons() {
        buttonList.clear();
        int by = py + ph - 26;
        if (viewing < 0) {
            int bw = 110;
            buttonList.add(new Btn(1, px + pw / 2 - bw * 3 / 2 - 6, by, bw, 20, "Open folder", false));
            buttonList.add(new Btn(2, px + pw / 2 - bw / 2, by, bw, 20, "Refresh", false));
            buttonList.add(new Btn(3, px + pw / 2 + bw / 2 + 6, by, bw, 20, "Done", true));
        } else {
            int gap = 5, bw = Math.min(76, (pw - 20 - gap * 5) / 6), total = bw * 6 + gap * 5, x = px + (pw - total) / 2;
            buttonList.add(new Btn(10, x, by, bw, 20, "< Previous", false));
            buttonList.add(new Btn(11, x + (bw + gap), by, bw, 20, "Copy", false));
            buttonList.add(new Btn(12, x + (bw + gap) * 2, by, bw, 20, deleteArmed > System.currentTimeMillis() ? "Sure? Click" : "Delete", false));
            buttonList.add(new Btn(15, x + (bw + gap) * 3, by, bw, 20, "Edit", false));
            buttonList.add(new Btn(13, x + (bw + gap) * 4, by, bw, 20, "Back", true));
            buttonList.add(new Btn(14, x + (bw + gap) * 5, by, bw, 20, "Next >", false));
        }
    }

    private void say(String s) { msg = s; msgUntil = System.currentTimeMillis() + 3500L; }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        switch (b.id) {
            case 1: openFolder(); break;
            case 2:
                refreshList();
                scroll = 0f;
                say(files.size() + " screenshot" + (files.size() == 1 ? "" : "s"));
                break;
            case 3: mc.displayGuiScreen(parent); break;
            case 10: step(-1); break;
            case 11: copyImage(files.get(viewing)); break;
            case 12: delete(); break;
            case 13: closeBig(); break;
            case 14: step(1); break;
            case 15: mc.displayGuiScreen(new ShotEditor(this, files.get(viewing))); break;
        }
    }

    private void openFolder() {
        if (!dir.exists()) dir.mkdirs();
        final File d = dir;
        new Thread(new Runnable() {
            public void run() {
                try { java.awt.Desktop.getDesktop().open(d); }
                catch (Throwable t) {
                    try { org.lwjgl.Sys.openURL("file://" + d.getAbsolutePath()); }
                    catch (Throwable t2) { setClipboardString(d.getAbsolutePath()); say("Couldn't open it, so the folder path was copied."); }
                }
            }
        }, "OpenClient folder").start();
    }

    private void copyImage(final File f) {
        say("Copying...");
        new Thread(new Runnable() {
            public void run() {
                if (copyToClipboard(f)) say("Picture copied! Paste it in Discord or anywhere.");
                else say("Couldn't copy the picture on this PC. Use Open folder instead.");
            }
        }, "OpenClient copy").start();
    }

    /** Puts a picture file on the clipboard (so it can be pasted in Discord). Slow: call it off the game thread. */
    public static boolean copyToClipboard(File f) {
        try {
            final BufferedImage img = ImageIO.read(f);
            if (img == null) return false;
            java.awt.datatransfer.Transferable t = new java.awt.datatransfer.Transferable() {
                public java.awt.datatransfer.DataFlavor[] getTransferDataFlavors() {
                    return new java.awt.datatransfer.DataFlavor[]{java.awt.datatransfer.DataFlavor.imageFlavor};
                }
                public boolean isDataFlavorSupported(java.awt.datatransfer.DataFlavor fl) {
                    return java.awt.datatransfer.DataFlavor.imageFlavor.equals(fl);
                }
                public Object getTransferData(java.awt.datatransfer.DataFlavor fl) { return img; }
            };
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(t, null);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private void delete() {
        long now = System.currentTimeMillis();
        if (deleteArmed < now) {           // first click only asks
            deleteArmed = now + 3000L;
            say("Click Delete again to delete this screenshot for good.");
            buildButtons();
            return;
        }
        deleteArmed = 0L;
        File f = files.get(viewing);
        if (f.delete()) {
            ResourceLocation r = thumbs.remove(f);
            if (r != null) mc.getTextureManager().deleteTexture(r);
            files.remove(viewing);
            say("Deleted " + f.getName());
            if (files.isEmpty()) { closeBig(); return; }
            if (viewing >= files.size()) viewing = files.size() - 1;
            showBig(viewing);
        } else {
            say("Couldn't delete it (is it open in another app?)");
            buildButtons();
        }
    }

    /** Which picture to show when this screen opens again. */
    void showFile(File f) { showNext = f; }
    private File showNext;

    /** The editor closed this screen, so going back needs a fresh one. */
    GalleryScreen again() {
        GalleryScreen g = new GalleryScreen(parent);
        g.showNext = showNext;
        g.scroll = scroll;
        return g;
    }

    private void step(int d) {
        if (files.isEmpty()) return;
        showBig((viewing + d + files.size()) % files.size());
    }

    private void showBig(int i) {
        viewing = i;
        deleteArmed = 0L;
        final File f = files.get(i);
        bigFile = f;
        final int my = ++bigSerial;
        new Thread(new Runnable() {
            public void run() {
                try {
                    BufferedImage img = ImageIO.read(f);
                    if (img != null && my == bigSerial) bigReady = new Object[]{f, fit(img, 1920, 1080)};
                } catch (Throwable ignored) {}
            }
        }, "OpenClient big").start();
        buildButtons();
    }

    private void closeBig() {
        viewing = -1;
        bigFile = null;
        dropBig();
        buildButtons();
    }

    private void dropBig() {
        if (big != null) { mc.getTextureManager().deleteTexture(big); big = null; }
    }

    /** Shrinks a picture to fit inside maxW x maxH (never makes it bigger). */
    private static BufferedImage fit(BufferedImage src, int maxW, int maxH) {
        float k = Math.min(1f, Math.min(maxW / (float) src.getWidth(), maxH / (float) src.getHeight()));
        int w = Math.max(1, Math.round(src.getWidth() * k)), h = Math.max(1, Math.round(src.getHeight() * k));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    private void startLoader() {
        loader = new Thread(new Runnable() {
            public void run() {
                while (open) {
                    try {
                        File f = wanted.pollFirst(250, java.util.concurrent.TimeUnit.MILLISECONDS);
                        if (f == null) continue;
                        BufferedImage img = ImageIO.read(f);
                        if (img != null) done.add(new Object[]{f, fit(img, THUMB_W, THUMB_H)});
                        else done.add(new Object[]{f, null});
                    } catch (InterruptedException e) {
                        return;
                    } catch (Throwable ignored) {}
                }
            }
        }, "OpenClient gallery");
        loader.setDaemon(true);
        loader.start();
    }

    /** Turns finished pictures into textures (must happen on the game thread). */
    private void upload() {
        for (int n = 0; n < 4; n++) {
            Object[] r = done.poll();
            if (r == null) break;
            File f = (File) r[0];
            BufferedImage img = (BufferedImage) r[1];
            if (img == null) { sizes.put(f, new int[]{0, 0}); continue; }
            ResourceLocation loc = mc.getTextureManager().getDynamicTextureLocation("ocgallery" + (serial++), new DynamicTexture(img));
            thumbs.put(f, loc);
            sizes.put(f, new int[]{img.getWidth(), img.getHeight()});
        }
        while (thumbs.size() > KEEP) {         // forget the ones not looked at for the longest time
            Iterator<Map.Entry<File, ResourceLocation>> it = thumbs.entrySet().iterator();
            Map.Entry<File, ResourceLocation> old = it.next();
            mc.getTextureManager().deleteTexture(old.getValue());
            asked.remove(old.getKey());
            it.remove();
        }
        Object[] b = bigReady;
        if (b != null) {
            bigReady = null;
            if (b[0] == bigFile) {
                dropBig();
                BufferedImage img = (BufferedImage) b[1];
                bigW = img.getWidth();
                bigH = img.getHeight();
                big = mc.getTextureManager().getDynamicTextureLocation("ocgallerybig" + (serial++), new DynamicTexture(img));
            }
        }
    }

    private int rows() { return (files.size() + cols - 1) / cols; }
    private float maxScroll() { return Math.max(0f, rows() * (cellH + 6) - 6 - gh); }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int w = Mouse.getEventDWheel();
        if (w != 0 && viewing < 0) scroll = Math.max(0f, Math.min(maxScroll(), scroll - Math.signum(w) * (cellH + 6) / 2f));
        else if (w != 0) step(w > 0 ? -1 : 1);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        super.mouseClicked(mx, my, btn);
        if (viewing < 0 && btn == 0 && Registry.gShots != null) {
            int[] g = gearBox();
            if (Ui.in(mx, my, g[0], g[1], g[2], g[3])) { mc.displayGuiScreen(new ModMenu(Registry.gShots, this)); return; }
        }
        if (viewing >= 0 || btn != 0 || !Ui.in(mx, my, gx, gy, gw, gh)) return;
        int i = indexAt(mx, my);
        if (i >= 0) showBig(i);
    }

    private int indexAt(int mx, int my) {
        int lx = mx - gx, ly = (int) (my - gy + scroll);
        int c = lx / (cellW + 6), r = ly / (cellH + 6);
        if (c < 0 || c >= cols || lx % (cellW + 6) >= cellW || ly % (cellH + 6) >= cellH) return -1;
        int i = r * cols + c;
        return i >= 0 && i < files.size() ? i : -1;
    }

    @Override
    protected void keyTyped(char ch, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) {
            if (viewing >= 0) closeBig();
            else mc.displayGuiScreen(parent);
            return;
        }
        if (viewing >= 0 && k == Keyboard.KEY_LEFT) step(-1);
        if (viewing >= 0 && k == Keyboard.KEY_RIGHT) step(1);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        open = false;
        wanted.clear();
        if (loader != null) loader.interrupt();
        for (ResourceLocation r : thumbs.values()) mc.getTextureManager().deleteTexture(r);
        thumbs.clear();
        dropBig();
    }

    @Override
    public boolean doesGuiPauseGame() { return true; }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        upload();
        drawDefaultBackground();
        Ui.round(px, py, pw, ph, 8, Theme.BG);
        Ui.outline(px, py, pw, ph, Theme.LINE);
        if (deleteArmed != 0L && deleteArmed < System.currentTimeMillis()) { deleteArmed = 0L; buildButtons(); }

        if (viewing >= 0 && viewing < files.size()) drawBig();
        else drawGrid(mx, my);

        super.drawScreen(mx, my, pt);
        if (System.currentTimeMillis() < msgUntil) {
            String s = fontRendererObj.trimStringToWidth(msg, pw - 20);
            fontRendererObj.drawString(s, px + (pw - fontRendererObj.getStringWidth(s)) / 2, py + ph - 37, 0xFF22C55E);
        }
    }

    /** The gear in the top right: Screenshots settings (Auto-Copy, Photo Mode, 2K / 4K). */
    private int[] gearBox() { return new int[]{px + pw - 24, py + 5, 18, 18}; }

    private void drawGrid(int mx, int my) {
        String title = "§lScreenshots §r§7(" + files.size() + ")";
        fontRendererObj.drawString(title, px + (pw - fontRendererObj.getStringWidth(title)) / 2, py + 9, Theme.TITLE);
        int[] g = gearBox();
        boolean gHot = Ui.in(mx, my, g[0], g[1], g[2], g[3]);
        Ui.round(g[0], g[1], g[2], g[3], 5, gHot ? Theme.FIELD_HOT : Theme.FIELD);
        Icons.draw(Icons.named("gear"), g[0] + 4, g[1] + 4, 10, Theme.ICON);
        if (gHot) {
            String t = "Settings";
            fontRendererObj.drawString(t, g[0] - 4 - fontRendererObj.getStringWidth(t), g[1] + 5, Theme.MUTED);
        }
        if (files.isEmpty()) {
            String a = "No screenshots yet.", b = "Press F2 in game to take one, then come back here.";
            fontRendererObj.drawString(a, px + (pw - fontRendererObj.getStringWidth(a)) / 2, gy + gh / 2 - 10, Theme.TEXT);
            fontRendererObj.drawString(b, px + (pw - fontRendererObj.getStringWidth(b)) / 2, gy + gh / 2 + 2, Theme.MUTED);
            return;
        }
        scroll = Math.max(0f, Math.min(maxScroll(), scroll));
        int hover = Ui.in(mx, my, gx, gy, gw, gh) ? indexAt(mx, my) : -1;
        int first = (int) (scroll / (cellH + 6)) * cols;
        int last = Math.min(files.size(), first + (gh / (cellH + 6) + 2) * cols);
        // ask for what is on screen first, then a row or two ahead
        for (int i = Math.min(files.size(), last + cols * 2) - 1; i >= first; i--) {
            File f = files.get(i);
            if (!thumbs.containsKey(f) && asked.add(f)) {
                if (i < last) wanted.addFirst(f); else wanted.addLast(f);
            }
        }
        Ui.clip(gx, gy, gw, gh);
        for (int i = first; i < last; i++) {
            int c = i % cols, r = i / cols;
            int x = gx + c * (cellW + 6), y = (int) (gy + r * (cellH + 6) - scroll);
            File f = files.get(i);
            boolean hot = i == hover;
            Ui.round(x, y, cellW, cellH, 5, hot ? Theme.CARD_HOT : Theme.CARD);
            int iw = cellW - 6, ih = cellH - 20;
            ResourceLocation t = thumbs.get(f);
            if (t != null) {
                int[] s = sizes.get(f);
                drawFit(t, s[0], s[1], x + 3, y + 3, iw, ih);
            } else {
                int[] s = sizes.get(f);
                String l = s != null && s[0] == 0 ? "can't open" : "loading...";
                fontRendererObj.drawString(l, x + (cellW - fontRendererObj.getStringWidth(l)) / 2, y + 3 + ih / 2 - 4, Theme.MUTED);
            }
            if (hot) Ui.outline(x, y, cellW, cellH, Ui.ACCENT);
            String when = fontRendererObj.trimStringToWidth(DATE.format(new Date(f.lastModified())), cellW - 8);
            fontRendererObj.drawString(when, x + 4, y + cellH - 13, hot ? Theme.TEXT : Theme.MUTED);
        }
        Ui.endClip();
        float ms = maxScroll();
        if (ms > 0) {             // little scroll bar
            int barH = Math.max(20, (int) (gh * gh / (gh + ms)));
            int barY = gy + (int) ((gh - barH) * (scroll / ms));
            Ui.round(px + pw - 6, barY, 3, barH, 1.5f, Theme.LINE);
        }
    }

    private void drawBig() {
        File f = files.get(viewing);
        String title = "§l" + (viewing + 1) + " / " + files.size() + "§r§7   " + DATE.format(new Date(f.lastModified()));
        title = fontRendererObj.trimStringToWidth(title, pw - 20);
        fontRendererObj.drawString(title, px + (pw - fontRendererObj.getStringWidth(title)) / 2, py + 9, Theme.TITLE);
        if (big != null && bigFile == f) drawFit(big, bigW, bigH, gx, gy, gw, gh - 6);
        else {
            ResourceLocation t = thumbs.get(f);       // show the small one blurry while the big one loads
            int[] s = sizes.get(f);
            if (t != null && s != null && s[0] > 0) drawFit(t, s[0], s[1], gx, gy, gw, gh - 6);
            String l = "loading...";
            fontRendererObj.drawStringWithShadow(l, px + (pw - fontRendererObj.getStringWidth(l)) / 2, gy + gh / 2 - 4, 0xFFFFFFFF);
        }
        String name = fontRendererObj.trimStringToWidth(f.getName(), pw - 20);
        fontRendererObj.drawString(name, px + (pw - fontRendererObj.getStringWidth(name)) / 2, py + ph - 37 + (System.currentTimeMillis() < msgUntil ? -10 : 0), Theme.MUTED);
    }

    /** Draws a picture as big as fits in the box, keeping its shape, centered. */
    private static void drawFit(ResourceLocation t, int iw, int ih, int x, int y, int w, int h) {
        if (iw <= 0 || ih <= 0) return;
        float k = Math.min(w / (float) iw, h / (float) ih);
        int dw = Math.max(1, Math.round(iw * k)), dh = Math.max(1, Math.round(ih * k));
        Ui.tex(t, x + (w - dw) / 2, y + (h - dh) / 2, dw, dh);
    }
}
