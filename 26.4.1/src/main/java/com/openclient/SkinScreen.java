package com.openclient;

import com.openclient.compat.DynamicTexture;
import com.openclient.compat.Gui;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.ResourceLocation;
import com.openclient.compat.Keyboard;
import com.openclient.compat.Mouse;
import com.openclient.compat.GL11;

import java.io.IOException;
import java.util.List;

/**
 * Skin changer, in the same look as the OpenClient menu and the cape gallery: type a name or pick a picture, see it in 3D
 * (drag to spin), then wear it for everyone or just for yourself.
 */
public class SkinScreen extends GuiScreen {
    private static final int PW = 540, PH = 300, SIDE_W = 112, PAD = 14, CARD_H = 96, GAP = 8, COLS = 3, PV = 126;
    private static final String[] NAV = {"Skins", "Mods", "Only me off"};
    private static int sScroll = 0;

    private final net.minecraft.client.gui.screens.Screen parent;
    private float ppu = 2f, ms = 1f;
    private int vw, vh, x0, y0;
    private F f6, f7, f8, f10;
    private float mxv = -1000, myv = -1000;
    private String tip = null;
    private int scroll = sScroll;
    private float sDisp = sScroll;
    private long lastNs = 0;
    private String input = "";
    private boolean focus = true;
    private Skins.Entry pick = null;
    private float yaw = -0.45f, drag = 0;
    private boolean spinning = false;
    private long sure = 0;
    private DynamicTexture model;
    private ResourceLocation modelLoc;
    private int modelW = 0, modelH = 0;
    private String modelKey = "";
    private static int serial = 0;

    public SkinScreen(net.minecraft.client.gui.screens.Screen parent) { this.parent = parent; }

    private static final class F {
        final CanvasFont c;
        F(CanvasFont c) { this.c = c; }
        float w(String s) { return c.w(s); }
        float h() { return c.h(); }
        void draw(String s, float x, float y, int col, boolean shadow) { c.draw(s, x, y, col, shadow); }
        void center(String s, float cx, float y, int col) { c.center(s, cx, y, col); }
        void right(String s, float rx, float y, int col) { c.right(s, rx, y, col); }
        void mid(String s, float x, float y, float bh, int col) { c.mid(s, x, y, bh, col); }
        void midCenter(String s, float cx, float y, float bh, int col) { c.midCenter(s, cx, y, bh, col); }
        String fit(String s, float maxW) { return c.fit(s, maxW); }
    }

    private void layout() {
        float size = Math.max(0.6f, Math.min(1.6f, Settings.getFloat("menu.size", 1f)));
        int sf = UIFont.scaleFactor();
        // big enough that Minecraft's font fits the boxes; whole-pixel font sizes keep it sharp
        float p = Math.min(0.9f * mc.displayWidth / PW, 0.9f * mc.displayHeight / PH) * Math.min(1f, size);
        p = Math.max(p, 1.0f);
        ppu = p;
        ms = p / sf;
        vw = Math.round(width / ms);
        vh = Math.round(height / ms);
        x0 = (vw - PW) / 2;
        y0 = (vh - PH) / 2;
        int kb = Math.max(1, Math.round(p / 1.6f));          // body text: screen pixels per font pixel
        f6 = new F(new CanvasFont(p, ms, kb));
        f7 = f6;
        f8 = f6;
        f10 = new F(new CanvasFont(p, ms, kb + 1));
    }

    @Override
    public void initGui() {
        layout();
        Skins.load();
        Skins.findReal();
        if (pick == null) for (Skins.Entry e : Skins.history) if (Skins.isReal(e) || e.file.equals(Skins.currentFile())) pick = e;
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void onGuiClosed() {
        if (model != null) { mc.getTextureManager().deleteTexture(modelLoc); model = null; }
        sScroll = scroll;
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    // ---------------------------------------------------------------- geometry
    private int cx() { return x0 + SIDE_W + PAD; }
    private int cr() { return x0 + PW - PAD; }
    private int cw() { return cr() - cx(); }
    private int hy() { return y0 + 12; }
    private int gw() { return cw() - PV - GAP; }
    private int px() { return cr() - PV; }
    private float[] armBtn() { return new float[]{px() + 8, y0 + 198, PV - 16, 17}; }
    private float[] allBtn() { return new float[]{px() + 8, y0 + 220, PV - 16, 24}; }
    private float[] meBtn() { return new float[]{px() + 8, y0 + 248, PV - 16, 19}; }
    private float[] fileBtn() { return new float[]{cx() + gw() - 82, y0 + 73, 82, 15}; }
    private int cardW() { return (gw() - GAP * (COLS - 1)) / COLS; }
    private int gridTop() { return y0 + 92; }
    private int gridBottom() { return y0 + PH - 8; }
    private float navY(int i) { return y0 + 46 + i * 27; }
    private float[] inputBox() { return new float[]{cx(), y0 + 44, gw() - 70, 24}; }
    private float[] getBtn() { return new float[]{cx() + gw() - 64, y0 + 44, 64, 24}; }

    private boolean in(float mx, float my, float x, float y, float w, float h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private boolean hot(float x, float y, float w, float h) { return in(mxv, myv, x, y, w, h); }

    private void clipV(float x, float y, float w, float h) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        int px = Math.round(x * ppu), pw = Math.round(w * ppu), ph = Math.round(h * ppu);
        int py = mc.displayHeight - Math.round((y + h) * ppu);
        GL11.glScissor(Math.max(0, px), Math.max(0, py), Math.max(0, pw), Math.max(0, ph));
    }

    private void unclip() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }

    private int maxScroll(int count) {
        int rows = (count + COLS - 1) / COLS;
        return Math.max(0, rows * (CARD_H + GAP) - GAP - (gridBottom() - gridTop()));
    }

    private float[] cardRect(int i) {
        int col = i % COLS, row = i / COLS;
        return new float[]{cx() + col * (cardW() + GAP), gridTop() + row * (CARD_H + GAP) - sDisp, cardW(), CARD_H};
    }

    // ---------------------------------------------------------------- drawing
    private void button(String text, float x, float y, float w, float h, boolean hot, boolean primary) {
        int bg = primary ? (hot ? Ui.accentHot() : Ui.ACCENT) : (hot ? Theme.FIELD_HOT : Theme.FIELD);
        Ui.round(x, y, w, h, Math.min(7f, h / 2f), bg);
        f7.midCenter(text, x + w / 2f, y, h, primary ? 0xFFFFFFFF : Theme.TEXT);
    }

    private void iconButton(int icon, float x, float y, float s, boolean hot) {
        Ui.round(x, y, s, s, s / 2f, hot ? Theme.FIELD_HOT : Theme.FIELD);
        Icons.draw(icon, Math.round(x + s / 2f - 5), Math.round(y + s / 2f - 5), 10, Theme.ICON);
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        if (f7 == null) layout();
        mxv = mx / ms;
        myv = my / ms;
        tip = null;
        long nowNs = System.nanoTime();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (nowNs - lastNs) / 1.0e9f);
        lastNs = nowNs;
        sDisp += (scroll - sDisp) * (1f - (float) Math.exp(-dt * 22f));
        if (Math.abs(scroll - sDisp) < 0.02f) sDisp = scroll;

        Ui.backdrop(width, height);
        if (Theme.glass) Glass.capture(Theme.blur());
        Gui.drawRect(0, 0, width, height, Theme.DIM);
        GlStateManager.pushMatrix();
        GlStateManager.scale(ms, ms, 1f);

        Ui.window(x0, y0, PW, PH, SIDE_W, 10);
        Gui.drawRect(x0 + SIDE_W, y0 + 6, x0 + SIDE_W + 1, y0 + PH - 6, Ui.accentA(0x70));
        drawSidebar();

        // header
        Icons.draw(Icons.named("shirt"), cx(), hy() + 3, 16, Theme.ICON);
        f10.mid("Skin Changer", cx() + 22, hy(), 22, Theme.TITLE);
        float xs = cr() - 22;
        iconButton(Icons.named("close"), xs, hy(), 22, hot(xs, hy(), 22, 22));
        String st = Skins.status;
        if (st != null && st.length() > 0) f7.right(f7.fit(st, cw() - 150), xs - 10, hy() + (22 - f7.h()) / 2f, Theme.MUTED);

        // name box
        float[] ib = inputBox();
        f6.draw("Type a Minecraft name, then press Enter", ib[0], ib[1] - 12, Theme.MUTED, false);
        Ui.round(ib[0], ib[1], ib[2], ib[3], 12, Theme.FIELD);
        if (focus) Ui.round(ib[0], ib[1], ib[2], ib[3], 12, Ui.accentA(0x22));
        if (input.length() == 0 && !focus) f7.mid("Minecraft name...", ib[0] + 12, ib[1], ib[3], Theme.MUTED);
        else f7.mid(input, ib[0] + 12, ib[1], ib[3], Theme.TEXT);
        if (focus && (System.currentTimeMillis() / 500L) % 2 == 0) Ui.round(ib[0] + 13 + f7.w(input), ib[1] + 7, 1, 10, 0, Theme.TITLE);
        float[] gb = getBtn();
        button(Skins.busy ? "..." : "Get skin", gb[0], gb[1], gb[2], gb[3], hot(gb[0], gb[1], gb[2], gb[3]) && !Skins.busy, true);

        f6.draw("YOUR SKINS", cx(), gridTop() - 14, Ui.accentText(), false);
        float[] fb = fileBtn();
        button("+ From my PC", fb[0], fb[1], fb[2], fb[3], hot(fb[0], fb[1], fb[2], fb[3]), false);
        if (Skins.picked != null) { pick = Skins.picked; Skins.picked = null; scroll = 0; sure = 0; }
        if (pick == null && !Skins.history.isEmpty()) pick = Skins.history.get(0);
        drawGrid();
        drawPick(dt);
        if (tip != null) {
            float tw = f6.w(tip) + 10;
            float tx = Math.min(mxv + 8, x0 + PW - tw - 4), ty = myv + 12;
            Ui.round(tx, ty, tw, 14, 4, Theme.TIP);
            f6.midCenter(tip, tx + tw / 2f, ty, 14, Theme.TIP_TEXT);
        }
        GlStateManager.popMatrix();
    }

    /** The chosen skin in 3D, and what you can do with it. */
    private void drawPick(float dt) {
        int x = px(), y = y0 + 44, h = PH - 52;
        Ui.round(x, y, PV, h, 10, Theme.CARD);
        if (pick != null && !Skins.history.contains(pick)) { pick = null; sure = 0; }
        if (pick == null) { f6.center("Pick a skin", x + PV / 2f, y + 70, Theme.MUTED); return; }
        if (!spinning) { yaw += drag * dt; drag *= (float) Math.exp(-dt * 3.5f); if (Math.abs(drag) < 0.02f) drag = 0; }
        int w = Math.round(PV * ppu), ph = Math.round(134 * ppu);
        String key = pick.file + pick.slim + Math.round(yaw * 200);
        if (model == null || modelW != w || modelH != ph) {
            if (model != null) mc.getTextureManager().deleteTexture(modelLoc);
            model = new DynamicTexture(w, ph);
            modelLoc = mc.getTextureManager().getDynamicTextureLocation("ocskinview" + (serial++), model);
            modelW = w; modelH = ph; modelKey = "";
        }
        if (!key.equals(modelKey)) {
            java.awt.image.BufferedImage img = Skins.picture(pick);
            if (img != null) { SkinModel.draw(img, pick.slim, yaw, w, ph, model.getTextureData()); model.updateDynamicTexture(); }
            modelKey = key;
        }
        mc.getTextureManager().bindTexture(modelLoc);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(x, y + 3, 0f, 0f, 1, 1, PV, 134, 1f, 1f);
        f8.center(f8.fit(pick.name, PV - 16), x + PV / 2f, y + 140, Theme.TITLE);
        boolean real = Skins.isReal(pick), me = pick.file.equals(Skins.currentFile()) && Skins.wearingSomething(), ask = System.currentTimeMillis() - sure < 4000;
        float[] a = armBtn(), b = allBtn(), c = meBtn();
        button(pick.slim ? "Arms: slim" : "Arms: normal", a[0], a[1], a[2], a[3], hot(a[0], a[1], a[2], a[3]), false);
        button(Skins.busy ? "..." : real ? "Everyone sees it" : ask ? "Sure? Click again" : "Wear for everyone", b[0], b[1], b[2], b[3], hot(b[0], b[1], b[2], b[3]) && !real && !Skins.busy, !real);
        button(me ? "Only me: on" : "Only me", c[0], c[1], c[2], c[3], hot(c[0], c[1], c[2], c[3]), false);
        if (hot(b[0], b[1], b[2], b[3]) && !real) tip = "Changes your real Minecraft skin. The old one is saved.";
        else if (hot(c[0], c[1], c[2], c[3])) tip = "Just on your screen. Others don't see it.";
        f6.center("Drag to spin", x + PV / 2f, y0 + 272, Theme.MUTED);
    }

    private void drawSidebar() {
        f10.draw("OPEN", x0 + 14, y0 + 16, LogoColor.open(), false);
        f10.draw("CLIENT", x0 + 14 + f10.w("OPEN") + 1, y0 + 16, Theme.TITLE, false);
        int[] icons = {Icons.named("shirt"), Icons.named("puzzle"), Icons.named("reset")};
        for (int i = 0; i < NAV.length; i++) {
            float x = x0 + 8, y = navY(i), w = SIDE_W - 16, h = 25;
            boolean act = i == 0, hv = hot(x, y, w, h);
            if (act) {
                Ui.round(x - 1.5f, y - 1.5f, w + 3, h + 3, 9, Ui.accentA(0x40));
                Ui.round(x, y, w, h, 7, Ui.ACCENT);
            } else if (hv) Ui.round(x, y, w, h, 7, Theme.FIELD);
            Icons.draw(icons[i], Math.round(x + 9), Math.round(y + 7), 12, act ? 0xFFFFFFFF : Theme.TEXT);
            f7.mid(NAV[i], x + 28, y, h, act ? 0xFFFFFFFF : Theme.TEXT);
        }
        float bx = x0 + 8, by = y0 + PH - 36, bw = SIDE_W - 16;
        button("Close", bx, by, bw, 26, hot(bx, by, bw, 26), false);
    }

    private void drawGrid() {
        List<Skins.Entry> hist = Skins.history;
        scroll = Math.max(0, Math.min(maxScroll(hist.size()), scroll));
        int top = gridTop(), bottom = gridBottom();
        clipV(x0 + SIDE_W, top - 1, PAD + gw() + 4, bottom - top + 1);
        for (int i = 0; i < hist.size(); i++) {
            float[] r = cardRect(i);
            if (r[1] + r[3] < top - 2 || r[1] > bottom + 2) continue;
            Skins.Entry e = hist.get(i);
            boolean on = e == pick, real = Skins.isReal(e), me = e.file.equals(Skins.currentFile()) && Skins.wearingSomething();
            boolean hov = hot(r[0], r[1], r[2], r[3]) && myv >= top && myv < bottom;
            if (on) Ui.round(r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, 10, Ui.accentA(0xC0));
            Ui.round(r[0], r[1], r[2], r[3], 9, hov ? Theme.CARD_HOT : Theme.CARD);
            ResourceLocation tex = Skins.thumb(e);
            if (tex != null) {
                float fs = Math.min(r[2] - 24, 52);
                mc.getTextureManager().bindTexture(tex);
                GlStateManager.enableBlend();
                GlStateManager.color(1f, 1f, 1f, 1f);
                float fx = r[0] + (r[2] - fs) / 2f, fy = r[1] + 12;
                Gui.drawScaledCustomSizeModalRect((int) fx, (int) fy, 8f, 8f, 8, 8, (int) fs, (int) fs, 64f, 64f);
                Gui.drawScaledCustomSizeModalRect((int) fx, (int) fy, 40f, 8f, 8, 8, (int) fs, (int) fs, 64f, 64f);
            }
            f8.center(f8.fit(e.name, r[2] - 14), r[0] + r[2] / 2f, r[1] + 68, Theme.TITLE);
            f6.center(real ? "everyone sees it" : me ? "only me" : (e.slim ? "slim" : "normal"), r[0] + r[2] / 2f, r[1] + 82, real || me ? Ui.accentText() : Theme.MUTED);
            if (hov) {
                boolean xh = hot(r[0] + r[2] - 17, r[1] + 5, 12, 12);
                Ui.round(r[0] + r[2] - 17, r[1] + 5, 12, 12, 6, xh ? 0xFFFF4444 : 0xFFC93030);
                f6.center("x", r[0] + r[2] - 11, r[1] + 5 + (12 - f6.h()) / 2f, 0xFFFFFFFF);
            }
        }
        unclip();
        if (hist.isEmpty()) f7.center("No skins yet. Type a name and press Enter.", cx() + gw() / 2f, top + 30, Theme.MUTED);
        int maxS = maxScroll(hist.size());
        if (maxS > 0) {
            float trackH = bottom - top, th = Math.max(20, trackH * trackH / (trackH + maxS));
            float ty = top + (trackH - th) * Math.max(0f, Math.min(maxS, sDisp)) / maxS;
            Ui.round(cx() + gw() + 2, ty, 3, th, 1.5f, Ui.accentA(0x55));
        }
    }

    // ---------------------------------------------------------------- input
    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (code == Keyboard.KEY_ESCAPE) {
            if (focus && input.length() > 0) { input = ""; return; }
            mc.displayGuiScreen(parent);
            return;
        }
        if (!focus) return;
        if (code == Keyboard.KEY_RETURN || code == Keyboard.KEY_NUMPADENTER) { Skins.lookup(input.trim()); return; }
        if (code == Keyboard.KEY_BACK) {
            if (input.length() > 0) input = input.substring(0, input.length() - 1);
        } else if (GuiScreen.isCtrlKeyDown() && code == Keyboard.KEY_V) {
            String clip = GuiScreen.getClipboardString();
            if (clip != null) {
                String keep = clip.replaceAll("[^A-Za-z0-9_]", "");
                input = (input + keep).substring(0, Math.min(16, (input + keep).length()));
            }
        } else if ((Character.isLetterOrDigit(c) || c == '_') && input.length() < 16 && c < 128) {
            input += c;
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        float vx = mx / ms, vy = my / ms;
        mxv = vx; myv = vy;
        if (btn != 0) return;
        if (in(vx, vy, cr() - 22, hy(), 22, 22)) { mc.displayGuiScreen(null); return; }
        for (int i = 0; i < NAV.length; i++) {
            if (!in(vx, vy, x0 + 8, navY(i), SIDE_W - 16, 25)) continue;
            if (i == 1) mc.displayGuiScreen(parent);
            else if (i == 2) Skins.reset();
            return;
        }
        if (in(vx, vy, x0 + 8, y0 + PH - 36, SIDE_W - 16, 26)) { mc.displayGuiScreen(null); return; }
        float[] ib = inputBox(), gb = getBtn();
        focus = in(vx, vy, ib[0], ib[1], ib[2], ib[3]);
        if (in(vx, vy, gb[0], gb[1], gb[2], gb[3])) { Skins.lookup(input.trim()); return; }
        float[] fb = fileBtn();
        if (in(vx, vy, fb[0], fb[1], fb[2], fb[3])) { Skins.chooseFile(); return; }
        if (vx >= px() - 1) {
            if (pick == null) return;
            float[] a = armBtn(), b = allBtn(), c = meBtn();
            if (in(vx, vy, a[0], a[1], a[2], a[3])) { if (!Skins.busy) { Skins.setSlim(pick, !pick.slim); sure = 0; } }
            else if (in(vx, vy, b[0], b[1], b[2], b[3])) {
                if (Skins.busy || Skins.isReal(pick)) return;
                if (System.currentTimeMillis() - sure < 4000) { sure = 0; Skins.wearForEveryone(pick); } else sure = System.currentTimeMillis();
            }
            else if (in(vx, vy, c[0], c[1], c[2], c[3])) { if (pick.file.equals(Skins.currentFile())) Skins.reset(); else Skins.wear(pick); }
            else if (in(vx, vy, px(), y0 + 44, PV, 140)) { spinning = true; spinAt = vx; drag = 0; }
            return;
        }
        int top = gridTop(), bottom = gridBottom();
        if (vy < top || vy >= bottom) return;
        List<Skins.Entry> hist = Skins.history;
        for (int i = 0; i < hist.size(); i++) {
            float[] r = cardRect(i);
            if (!in(vx, vy, r[0], r[1], r[2], r[3])) continue;
            Skins.Entry e = hist.get(i);
            if (in(vx, vy, r[0] + r[2] - 17, r[1] + 5, 12, 12)) Skins.remove(e);
            else { pick = e; sure = 0; }
            return;
        }
    }

    private float spinAt = 0;

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long since) {
        if (!spinning) return;
        float vx = mx / ms, d = (vx - spinAt) * 0.022f;
        yaw += d;
        drag = drag * 0.5f + d * 25f;
        spinAt = vx;
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) { spinning = false; drag = Math.max(-7f, Math.min(7f, drag)); }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d == 0) return;
        scroll = Math.max(0, Math.min(maxScroll(Skins.history.size()), scroll + (d > 0 ? -34 : 34)));
    }
}
