package com.openclient;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.GlyphVector;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Screenshot Editor: crop, draw, arrows, text and blur. Saving always makes a new picture, the screenshot you started with is never changed.
 * Everything happens on your PC.
 */
public class ShotEditor extends GuiScreen {
    static final int CROP = 0, DRAW = 1, ARROW = 2, TEXT = 3, BLUR = 4;
    private static final String[] TOOLS = {"Crop", "Draw", "Arrow", "Text", "Blur"};
    private static final String[] HINTS = {"Drag a box around the part you want to keep.", "Hold the mouse button and draw.", "Drag from the start to where it points.",
            "Click where the text goes, type, then press Enter.", "Drag a box over what nobody should see."};
    static final int[] COLORS = {0xFFFF3B30, 0xFFFFCC00, 0xFF34C759, 0xFF0A84FF, 0xFFFF5FC4, 0xFFFFFFFF, 0xFF111111};

    /** One change. The numbers are pixels of the picture as it was right before this change. */
    static final class Op {
        final int kind, rgb, size;
        final List<float[]> at = new ArrayList<float[]>();
        String text = "";
        Op(int kind, int rgb, int size) { this.kind = kind; this.rgb = rgb; this.size = size; }
    }

    private final GalleryScreen gallery;
    private final File file;
    private volatile BufferedImage loaded;
    private volatile boolean broken = false;
    private BufferedImage base, work, small;             // the screenshot, the same with every change, and that one at the size it has on screen
    private final List<Op> ops = new ArrayList<Op>();
    private Op live;                                     // the change you are making right now
    private boolean dirtyView = true, saved = true;
    private int tool = DRAW, color = 0, size = 1;
    private DynamicTexture tex;
    private ResourceLocation loc;
    private int texW, texH;
    private static int serial = 0;

    private int px, py, pw, ph, gx, gy, gw, gh;
    private volatile String msg = "";
    private volatile long msgUntil = 0L;
    private long leaveArmed = 0L;
    private volatile File openAfter;                     // a picture that was just saved: show it in the gallery

    public ShotEditor(GalleryScreen gallery, File file) {
        this.gallery = gallery;
        this.file = file;
        final File f = file;
        new Thread(new Runnable() {
            public void run() {
                try {
                    BufferedImage i = ImageIO.read(f);
                    if (i == null) { broken = true; return; }
                    BufferedImage c = new BufferedImage(i.getWidth(), i.getHeight(), BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = c.createGraphics();
                    g.drawImage(i, 0, 0, null);
                    g.dispose();
                    loaded = c;
                } catch (Throwable t) { broken = true; }
            }
        }, "OpenClient editor").start();
    }

    // =================================================================== the picture itself (no Minecraft in here)

    /** Line thickness and letter size in pixels, so they look the same on small and big screenshots. */
    static float thick(int size, int w, int h) { return Math.max(1.5f, Math.max(w, h) / 1920f * new float[]{5f, 10f, 20f}[size]); }
    static float letters(int size, int w, int h) { return Math.max(9f, Math.max(w, h) / 1920f * new float[]{36f, 64f, 110f}[size]); }

    static int[] rect(Op o, int w, int h) {
        float[] a = o.at.get(0), b = o.at.get(o.at.size() - 1);
        int x0 = Math.max(0, Math.round(Math.min(a[0], b[0]))), y0 = Math.max(0, Math.round(Math.min(a[1], b[1])));
        int x1 = Math.min(w, Math.round(Math.max(a[0], b[0]))), y1 = Math.min(h, Math.round(Math.max(a[1], b[1])));
        return new int[]{x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0)};
    }

    /** Does the change to a picture. k: how much smaller this picture is than the real one. Gives back the picture to go on with (a new one after a crop). */
    static BufferedImage apply(Op o, BufferedImage img, float k, int fullW, int fullH) {
        if (o.at.isEmpty()) return img;
        int w = img.getWidth(), h = img.getHeight();
        Op s = o;
        if (k != 1f) {
            s = new Op(o.kind, o.rgb, o.size);
            s.text = o.text;
            for (float[] p : o.at) s.at.add(new float[]{p[0] * k, p[1] * k});
        }
        float t = thick(o.size, fullW, fullH) * k;
        if (o.kind == CROP) {
            int[] r = rect(s, w, h);
            if (r[2] < 1 || r[3] < 1) return img;
            BufferedImage c = new BufferedImage(r[2], r[3], BufferedImage.TYPE_INT_RGB);
            Graphics2D g = c.createGraphics();
            g.drawImage(img, -r[0], -r[1], null);
            g.dispose();
            return c;
        }
        if (o.kind == BLUR) { blocks(img, rect(s, w, h), Math.max(3, Math.round(new int[]{18, 28, 44}[o.size] * Math.max(fullW, fullH) / 1920f * k))); return img; }
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(new Color(o.rgb));
        List<float[]> p = s.at;
        if (o.kind == DRAW) {
            g.setStroke(new BasicStroke(t, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D.Float path = new Path2D.Float();
            path.moveTo(p.get(0)[0], p.get(0)[1]);
            if (p.size() == 1) path.lineTo(p.get(0)[0] + 0.01f, p.get(0)[1]);
            for (int i = 1; i < p.size(); i++) {                     // through the middles, so it is a smooth line
                float[] a = p.get(i - 1), b = p.get(i);
                if (i + 1 < p.size()) path.quadTo(a[0], a[1], (a[0] + b[0]) / 2f, (a[1] + b[1]) / 2f); else path.lineTo(b[0], b[1]);
            }
            g.draw(path);
        } else if (o.kind == ARROW) {
            float[] a = p.get(0), b = p.get(p.size() - 1);
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (len > 1) {
                double ux = (b[0] - a[0]) / len, uy = (b[1] - a[1]) / len, head = Math.min(len, t * 4.2), wide = head * 0.62;
                float mx = (float) (b[0] - ux * head * 0.8), my = (float) (b[1] - uy * head * 0.8);
                g.setStroke(new BasicStroke(t, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                if (len > head) g.draw(new java.awt.geom.Line2D.Float(a[0], a[1], mx, my));
                Path2D.Float tip = new Path2D.Float();
                tip.moveTo(b[0], b[1]);
                tip.lineTo((float) (b[0] - ux * head - uy * wide), (float) (b[1] - uy * head + ux * wide));
                tip.lineTo((float) (b[0] - ux * head + uy * wide), (float) (b[1] - uy * head - ux * wide));
                tip.closePath();
                g.setStroke(new BasicStroke(t * 0.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.fill(tip);
                g.draw(tip);
            }
        } else if (o.kind == TEXT && o.text.length() > 0) {
            float px = letters(o.size, fullW, fullH) * k;
            GlyphVector v = new Font("SansSerif", Font.BOLD, 1).deriveFont(px).createGlyphVector(g.getFontRenderContext(), o.text);
            java.awt.Shape shape = v.getOutline(p.get(0)[0], p.get(0)[1] + px * 0.36f);      // the middle of the letters is where you clicked
            boolean bright = ((o.rgb >> 16 & 255) * 3 + (o.rgb >> 8 & 255) * 6 + (o.rgb & 255)) / 10 > 60;
            g.setColor(bright ? new Color(0, 0, 0, 215) : new Color(255, 255, 255, 215));       // an edge around it, so you can read it on anything
            g.setStroke(new BasicStroke(px * 0.14f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(shape);
            g.setColor(new Color(o.rgb));
            g.fill(shape);
        }
        g.dispose();
        return img;
    }

    /** Hides a part for real: every block becomes one flat color, so nothing can be read from it anymore. */
    static void blocks(BufferedImage img, int[] r, int n) {
        for (int y = r[1]; y < r[1] + r[3]; y += n) for (int x = r[0]; x < r[0] + r[2]; x += n) {
            int w = Math.min(n, r[0] + r[2] - x), h = Math.min(n, r[1] + r[3] - y);
            long a = 0, b = 0, c = 0;
            int[] px = img.getRGB(x, y, w, h, null, 0, w);
            for (int q : px) { a += q >> 16 & 255; b += q >> 8 & 255; c += q & 255; }
            int m = px.length, v = 0xFF000000 | (int) (a / m) << 16 | (int) (b / m) << 8 | (int) (c / m);
            java.util.Arrays.fill(px, v);
            img.setRGB(x, y, w, h, px, 0, w);
        }
    }

    static BufferedImage copy(BufferedImage i, int w, int h) {
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = o.createGraphics();
        if (w != i.getWidth()) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        BufferedImage s = i;
        while (s.getWidth() > w * 2 && s.getHeight() > h * 2) {        // in halves, or thin lines get lost
            BufferedImage half = new BufferedImage(s.getWidth() / 2, s.getHeight() / 2, BufferedImage.TYPE_INT_RGB);
            Graphics2D q = half.createGraphics();
            q.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            q.drawImage(s, 0, 0, half.getWidth(), half.getHeight(), null);
            q.dispose();
            s = half;
        }
        g.drawImage(s, 0, 0, w, h, null);
        g.dispose();
        return o;
    }

    private void commit(Op o) {
        if (o.kind == TEXT && o.text.trim().length() == 0) return;
        if (o.kind == CROP || o.kind == BLUR) {
            int[] r = rect(o, work.getWidth(), work.getHeight());
            int least = o.kind == CROP ? 24 : 3;
            if (r[2] < least || r[3] < least) { if (o.kind == CROP && o.at.size() > 1) say("That's too small. Drag a bigger box."); return; }
        }
        ops.add(o);
        work = apply(o, work, 1f, work.getWidth(), work.getHeight());
        small = null;
        saved = false;
        dirtyView = true;
    }

    private void undo() {
        if (live != null) { live = null; dirtyView = true; return; }
        if (ops.isEmpty()) { say("Nothing to undo."); return; }
        ops.remove(ops.size() - 1);
        work = copy(base, base.getWidth(), base.getHeight());
        for (Op o : ops) work = apply(o, work, 1f, work.getWidth(), work.getHeight());
        small = null;
        saved = ops.isEmpty();
        dirtyView = true;
    }

    // =================================================================== the screen

    private static class Btn extends GuiButton {
        final boolean main;
        Btn(int id, int x, int y, int w, int h, String t, boolean main) { super(id, x, y, w, h, t); this.main = main; }
        @Override
        public void drawButton(net.minecraft.client.Minecraft mc, int mx, int my) {
            hovered = enabled && Ui.in(mx, my, xPosition, yPosition, width, height);
            Ui.round(xPosition, yPosition, width, height, 4, main ? (hovered ? Ui.accentHot() : Ui.ACCENT) : (hovered ? Theme.CARD_HOT : Theme.CARD));
            mc.fontRendererObj.drawString(displayString, xPosition + (width - mc.fontRendererObj.getStringWidth(displayString) + 1) / 2, yPosition + (height - 8) / 2, main ? 0xFFFFFFFF : Theme.TEXT);
        }
    }

    private void say(String s) { msg = s; msgUntil = System.currentTimeMillis() + 3000L; }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        pw = Math.min(width - 16, 620);
        ph = height - 16;
        px = (width - pw) / 2;
        py = 8;
        gx = px + 10;
        gy = py + 28;
        gw = pw - 20;
        gh = ph - 28 - 44;
        small = null;
        dirtyView = true;
        buildButtons();
    }

    private void buildButtons() {
        buttonList.clear();
        int by = py + ph - 26, bw = 76, gap = 5, x = px + (pw - (bw * 4 + gap * 3)) / 2;
        buttonList.add(new Btn(1, x, by, bw, 20, "Undo", false));
        buttonList.add(new Btn(2, x + (bw + gap), by, bw, 20, "Copy", false));
        buttonList.add(new Btn(3, x + (bw + gap) * 2, by, bw, 20, "Save", true));
        buttonList.add(new Btn(4, x + (bw + gap) * 3, by, bw, 20, leaveArmed > System.currentTimeMillis() ? "Not saved!" : "Back", false));
    }

    // the row on top: tools, colors, sizes
    private int toolW() { return Math.min(52, (pw - 20 - COLORS.length * 14 - 3 * 16 - 20) / TOOLS.length - 3); }
    private int[] toolBox(int i) { return new int[]{px + 10 + i * (toolW() + 3), py + 6, toolW(), 17}; }
    private int[] colorBox(int i) { return new int[]{px + pw - 10 - 3 * 16 - 8 - (COLORS.length - i) * 14, py + 8, 12, 12}; }
    private int[] sizeBox(int i) { return new int[]{px + pw - 10 - (3 - i) * 16, py + 7, 15, 15}; }

    /** Where the picture is on the screen: {x, y, w, h}. */
    private int[] picBox() {
        float k = Math.min(gw / (float) work.getWidth(), gh / (float) work.getHeight());
        int w = Math.max(1, Math.round(work.getWidth() * k)), h = Math.max(1, Math.round(work.getHeight() * k));
        return new int[]{gx + (gw - w) / 2, gy + (gh - h) / 2, w, h};
    }

    private float[] toPic(int mx, int my) {
        int[] b = picBox();
        float x = (mx + 0.5f - b[0]) * work.getWidth() / b[2], y = (my + 0.5f - b[1]) * work.getHeight() / b[3];
        return new float[]{Math.max(0, Math.min(work.getWidth(), x)), Math.max(0, Math.min(work.getHeight(), y))};
    }

    /** Puts the picture (with what you are drawing right now) on the graphics card, only when something changed. */
    private void refresh() {
        if (!dirtyView && !(live != null && live.kind == TEXT)) return;
        dirtyView = false;
        int[] b = picBox();
        float ui = mc.displayWidth / (float) Math.max(1, width);
        int w = Math.max(1, Math.min(work.getWidth(), Math.round(b[2] * ui))), h = Math.max(1, Math.min(work.getHeight(), Math.round(b[3] * ui)));
        if (small == null || small.getWidth() != w || small.getHeight() != h) small = copy(work, w, h);
        BufferedImage show = small;
        if (live != null && live.kind != CROP) {
            show = copy(small, w, h);
            Op o = live;
            if (o.kind == TEXT && System.currentTimeMillis() / 500 % 2 == 0) { o = new Op(TEXT, live.rgb, live.size); o.at.addAll(live.at); o.text = live.text + "|"; }
            apply(o, show, w / (float) work.getWidth(), work.getWidth(), work.getHeight());
        }
        if (tex == null || texW != w || texH != h) {
            drop();
            tex = new DynamicTexture(w, h);
            loc = mc.getTextureManager().getDynamicTextureLocation("oceditor" + (serial++), tex);
            texW = w;
            texH = h;
        }
        int[] d = tex.getTextureData();
        show.getRGB(0, 0, w, h, d, 0, w);
        tex.updateDynamicTexture();
    }

    private void drop() {
        if (loc != null) mc.getTextureManager().deleteTexture(loc);
        loc = null;
        tex = null;
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        if (openAfter != null) { File f = openAfter; openAfter = null; gallery.showFile(f); mc.displayGuiScreen(gallery.again()); return; }
        if (leaveArmed != 0L && leaveArmed < System.currentTimeMillis()) { leaveArmed = 0L; buildButtons(); }
        if (loaded != null) { base = loaded; loaded = null; work = copy(base, base.getWidth(), base.getHeight()); dirtyView = true; }
        drawDefaultBackground();
        Ui.round(px, py, pw, ph, 8, Theme.BG);
        Ui.outline(px, py, pw, ph, Theme.LINE);
        for (int i = 0; i < TOOLS.length; i++) {
            int[] b = toolBox(i);
            boolean on = tool == i, hv = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
            Ui.round(b[0], b[1], b[2], b[3], 4, on ? Ui.ACCENT : hv ? Theme.CARD_HOT : Theme.CARD);
            String t = TOOLS[i];
            fontRendererObj.drawString(t, b[0] + (b[2] - fontRendererObj.getStringWidth(t) + 1) / 2, b[1] + 5, on ? 0xFFFFFFFF : Theme.TEXT);
        }
        boolean paint = tool == DRAW || tool == ARROW || tool == TEXT;
        for (int i = 0; i < COLORS.length; i++) {
            int[] b = colorBox(i);
            if (i == color && paint) Ui.round(b[0] - 1, b[1] - 1, 14, 14, 7, Theme.TITLE);
            else if (Ui.in(mx, my, b[0], b[1], 12, 12)) Ui.round(b[0] - 1, b[1] - 1, 14, 14, 7, Theme.MUTED);
            Ui.round(b[0] + 1, b[1] + 1, 10, 10, 5, paint ? COLORS[i] : Theme.alpha(COLORS[i], 0x50));
        }
        for (int i = 0; i < 3; i++) {
            int[] b = sizeBox(i);
            Ui.round(b[0], b[1], 15, 15, 4, tool == CROP ? Theme.FIELD : size == i ? Ui.ACCENT : Ui.in(mx, my, b[0], b[1], 15, 15) ? Theme.CARD_HOT : Theme.CARD);
            float r = 1.5f + i * 1.6f;
            Ui.round(b[0] + 7.5f - r, b[1] + 7.5f - r, r * 2, r * 2, r, size == i && tool != CROP ? 0xFFFFFFFF : Theme.MUTED);
        }
        if (work == null) {
            String l = broken ? "This picture can't be opened." : "loading...";
            fontRendererObj.drawString(l, px + (pw - fontRendererObj.getStringWidth(l)) / 2, gy + gh / 2 - 4, Theme.TEXT);
        } else {
            refresh();
            int[] b = picBox();
            Ui.tex(loc, b[0], b[1], b[2], b[3]);
            if (live != null && live.kind == CROP && live.at.size() > 1) crop(b);
        }
        boolean told = System.currentTimeMillis() < msgUntil;
        String s = fontRendererObj.trimStringToWidth(told ? msg : HINTS[tool], pw - 20);
        fontRendererObj.drawString(s, px + (pw - fontRendererObj.getStringWidth(s)) / 2, py + ph - 38, told ? 0xFF22C55E : Theme.MUTED);
        super.drawScreen(mx, my, pt);
    }

    /** Everything that will be cut off gets dark. */
    private void crop(int[] b) {
        int[] r = rect(live, work.getWidth(), work.getHeight());
        float k = b[2] / (float) work.getWidth();
        int x0 = b[0] + Math.round(r[0] * k), y0 = b[1] + Math.round(r[1] * k), x1 = b[0] + Math.round((r[0] + r[2]) * k), y1 = b[1] + Math.round((r[1] + r[3]) * k), dark = 0xB0000000;
        drawRect(b[0], b[1], b[0] + b[2], y0, dark);
        drawRect(b[0], y1, b[0] + b[2], b[1] + b[3], dark);
        drawRect(b[0], y0, x0, y1, dark);
        drawRect(x1, y0, b[0] + b[2], y1, dark);
        Ui.outline(x0, y0, Math.max(1, x1 - x0), Math.max(1, y1 - y0), 0xFFFFFFFF);
        fontRendererObj.drawStringWithShadow(r[2] + " x " + r[3], x0 + 3, y0 + 3, 0xFFFFFFFF);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn != 0) return;
        for (int i = 0; i < TOOLS.length; i++) { int[] b = toolBox(i); if (Ui.in(mx, my, b[0], b[1], b[2], b[3])) { finishText(); tool = i; return; } }
        for (int i = 0; i < COLORS.length; i++) { int[] b = colorBox(i); if (Ui.in(mx, my, b[0], b[1], 13, 13)) { color = i; if (tool == CROP || tool == BLUR) tool = DRAW; restyle(); return; } }
        for (int i = 0; i < 3; i++) { int[] b = sizeBox(i); if (Ui.in(mx, my, b[0], b[1], 15, 15)) { size = i; restyle(); return; } }
        if (work != null && Ui.in(mx, my, gx, gy, gw, gh)) {
            float[] p = toPic(mx, my);
            if (tool == TEXT && live != null) { live.at.clear(); live.at.add(p); return; }        // moves the text you are typing
            live = new Op(tool, COLORS[color], size);
            live.at.add(p);
            dirtyView = true;
            return;
        }
        super.mouseClicked(mx, my, btn);
    }

    /** A new color or size while you are typing changes that text. */
    private void restyle() {
        if (live == null || live.kind != TEXT) return;
        Op o = new Op(TEXT, COLORS[color], size);
        o.at.addAll(live.at);
        o.text = live.text;
        live = o;
    }

    private void finishText() {
        if (live != null && live.kind == TEXT) { Op o = live; live = null; dirtyView = true; commit(o); }
    }

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long time) {
        if (live == null || btn != 0) return;
        float[] p = toPic(mx, my);
        if (live.kind == TEXT) { live.at.clear(); live.at.add(p); return; }
        if (live.kind == DRAW) {
            float[] l = live.at.get(live.at.size() - 1);
            if (Math.hypot(p[0] - l[0], p[1] - l[1]) < 1.5) return;
            live.at.add(p);
        } else {
            while (live.at.size() > 1) live.at.remove(1);
            live.at.add(p);
        }
        dirtyView = true;
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        if (live == null || live.kind == TEXT || state != 0) return;
        Op o = live;
        live = null;
        dirtyView = true;
        if (o.kind == DRAW || o.at.size() > 1) commit(o);
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (isCtrlKeyDown() && k == Keyboard.KEY_Z) { if (work != null) undo(); return; }
        if (live != null && live.kind == TEXT) {
            if (k == Keyboard.KEY_ESCAPE) { live = null; dirtyView = true; }
            else if (k == Keyboard.KEY_RETURN || k == Keyboard.KEY_NUMPADENTER) finishText();
            else if (k == Keyboard.KEY_BACK) { if (live.text.length() > 0) live.text = live.text.substring(0, live.text.length() - 1); }
            else if (c >= 32 && c != 127 && live.text.length() < 80) live.text += c;
            return;
        }
        if (isCtrlKeyDown() && k == Keyboard.KEY_S) { save(); return; }
        if (isCtrlKeyDown() && k == Keyboard.KEY_C) { copyIt(); return; }
        if (k == Keyboard.KEY_ESCAPE) back();
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        if (b.id == 4) { back(); return; }
        if (work == null) return;
        if (b.id == 1) undo();
        else if (b.id == 2) copyIt();
        else if (b.id == 3) save();
    }

    private void back() {
        finishText();
        if (!saved && leaveArmed < System.currentTimeMillis()) {
            leaveArmed = System.currentTimeMillis() + 3000L;
            say("Your changes aren't saved. Click again to leave anyway.");
            buildButtons();
            return;
        }
        gallery.showFile(file);
        mc.displayGuiScreen(gallery.again());
    }

    /** "name_edited.png", or "name_edited_2.png" when that one is there already. */
    static File freeName(File f) {
        String n = f.getName();
        int d = n.lastIndexOf('.');
        n = (d > 0 ? n.substring(0, d) : n).replaceAll("_edited(_\\d+)?$", "") + "_edited";
        File o = new File(f.getParentFile(), n + ".png");
        for (int i = 2; o.exists(); i++) o = new File(f.getParentFile(), n + "_" + i + ".png");
        return o;
    }

    private volatile boolean busy = false;

    private void save() {
        finishText();
        if (busy || work == null) return;
        if (ops.isEmpty()) { say("You didn't change anything yet."); return; }
        busy = true;
        say("Saving...");
        final BufferedImage img = work.getWidth() > 0 ? copy(work, work.getWidth(), work.getHeight()) : work;
        final File to = freeName(file);
        new Thread(new Runnable() {
            public void run() {
                try {
                    if (!ImageIO.write(img, "png", to)) throw new IOException("no png writer");
                    saved = true;
                    openAfter = to;
                } catch (Throwable t) {
                    to.delete();
                    say("Couldn't save it. Is the disk full?");
                }
                busy = false;
            }
        }, "OpenClient save picture").start();
    }

    private void copyIt() {
        finishText();
        if (busy || work == null) return;
        busy = true;
        say("Copying...");
        final BufferedImage img = copy(work, work.getWidth(), work.getHeight());
        final File tmp = new File(mc.mcDataDir, "openclient/copied.png");
        new Thread(new Runnable() {
            public void run() {
                boolean ok = false;
                try { tmp.getParentFile().mkdirs(); ok = ImageIO.write(img, "png", tmp) && GalleryScreen.copyToClipboard(tmp); } catch (Throwable ignored) {}
                tmp.delete();
                say(ok ? "Copied! Paste it in Discord or anywhere." : "Couldn't copy it on this PC. Use Save instead.");
                busy = false;
            }
        }, "OpenClient copy").start();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        drop();
    }

    @Override
    public boolean doesGuiPauseGame() { return true; }
}
