package com.openclient;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Every Minecraft cape, in the same look as the OpenClient menu (same size on any GUI scale, black panel,
 * sidebar, rounded cards). Name on top, the cape below; it spins only while you point at it. Click to wear it.
 */
public class CapeScreen extends GuiScreen {
    private static final int WARN = 0xFFE0A030, GOOD = 0xFF22C55E;
    private static final int PW = 540, PH = 262, SIDE_W = 112, PAD = 14, CARD_H = 106, GAP = 8, COLS = 4;
    private static final String[] NAV = {"Capes", "Mods", "Add my own", "No cape", "Template", "Open my folder", "OptiFine cape"};
    private static final int HDR_H = 26;
    private static final String REAL_CHIP = "Real capes";

    private static ModelPlayer model;
    private static int sChip = 0, sScroll = 0;
    private static final List<String> CHIPS = new ArrayList<String>();

    private static void chips() {
        CHIPS.clear();
        CHIPS.add("All");
        for (CapePresets.Preset p : CapePresets.LIST) if (!CHIPS.contains(p.group)) CHIPS.add(p.group);
        CHIPS.add(REAL_CHIP);
    }

    private final GuiScreen parent;
    private float ppu = 2f, ms = 1f;
    private int vw, vh, x0, y0;
    private F f6, f7, f8, f10;
    private float mxv = -1000, myv = -1000;
    private String tip = null;
    private int chip = sChip, scroll = sScroll;
    private float sDisp = sScroll;
    private long lastNs = 0;
    private float[] angle = new float[600];
    private String seenMsg = "";
    private String msg = "";
    private long msgAt = 0;
    private int chipRows = 1;

    public CapeScreen(GuiScreen parent) { this.parent = parent; }

    // ---------------------------------------------------------------- text helper (same trick as the mod menu)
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
        chipRows = chipRects().length == 0 ? 1 : (int) chipRects()[chipRects().length - 1][4] + 1;
    }

    @Override
    public void initGui() {
        CapePresets.scanMine();
        chips();
        chip = Math.min(chip, CHIPS.size() - 1);
        layout();
        CapePresets.start(false);
        CapePresets.start(true);
        CapePresets.loadReal(false);
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void onGuiClosed() {
        sChip = chip;
        sScroll = scroll;
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    // ---------------------------------------------------------------- geometry
    private int cx() { return x0 + SIDE_W + PAD; }
    private int cr() { return x0 + PW - PAD; }
    private int cw() { return cr() - cx(); }
    private int hy() { return y0 + 12; }
    private int cardW() { return (cw() - GAP * (COLS - 1)) / COLS; }
    private int gridTop() { return y0 + 42 + chipRows * 22 + 4; }
    private int gridBottom() { return y0 + PH - 8; }

    private boolean in(float mx, float my, float x, float y, float w, float h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    private boolean hot(float x, float y, float w, float h) { return in(mxv, myv, x, y, w, h); }

    private void clipV(float x, float y, float w, float h) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        int px = Math.round(x * ppu), pw = Math.round(w * ppu), ph = Math.round(h * ppu);
        int py = mc.displayHeight - Math.round((y + h) * ppu);
        GL11.glScissor(Math.max(0, px), Math.max(0, py), Math.max(0, pw), Math.max(0, ph));
    }

    private void unclip() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }

    /** A group whose pictures could not be found anywhere is left out once loading is done. */
    private boolean chipHidden(int i) {
        if (i == 0 || REAL_CHIP.equals(CHIPS.get(i))) return false;
        if (CapePresets.busy() || CapePresets.readyCount() == 0) return false;
        for (CapePresets.Preset p : CapePresets.LIST) if (p.group.equals(CHIPS.get(i)) && p.state != 3) return false;
        return true;
    }

    /** {x, y, w, h, row} for every chip; wraps onto a second row when it does not fit. */
    private float[][] chipRects() {
        float[][] out = new float[CHIPS.size()][5];
        if (f7 == null) return new float[0][0];
        float x = cx(), y = y0 + 42;
        int row = 0;
        for (int i = 0; i < CHIPS.size(); i++) {
            if (chipHidden(i)) { out[i] = new float[]{-1000, -1000, 0, 0, row}; continue; }
            float w = f7.w(CHIPS.get(i)) + 20;
            if (x + w > cr() + 1 && x > cx()) { x = cx(); y += 22; row++; }
            out[i] = new float[]{x, y, w, 18, row};
            x += w + 6;
        }
        return out;
    }

    /** Ids: 0.. = a preset, 1000.. = one of your real capes, -1 = the "real capes" title row, -2 = empty slot. */
    private List<Integer> filtered() {
        List<Integer> out = new ArrayList<Integer>();
        boolean onlyReal = chip > 0 && REAL_CHIP.equals(CHIPS.get(chip));
        // capes with no picture are hidden once loading is done (unless nothing loaded at all, so you can still see the error)
        boolean hideMissing = !CapePresets.busy() && CapePresets.readyCount() > 0;
        if (!onlyReal) {
            for (int i = 0; i < CapePresets.LIST.size(); i++) {
                CapePresets.Preset q = CapePresets.LIST.get(i);
                if (chip > 0 && !q.group.equals(CHIPS.get(chip))) continue;
                if (hideMissing && q.state == 3) continue;
                out.add(i);
            }
        }
        if (chip == 0 || onlyReal) {
            while (out.size() % COLS != 0) out.add(-2);
            out.add(-1);
            for (int i = 1; i < COLS; i++) out.add(-2);
            for (int i = 0; i < CapePresets.REAL.size(); i++) out.add(1000 + i);
        }
        return out;
    }

    private CapePresets.Preset pr(int id) {
        if (id >= 1000) {
            int i = id - 1000;
            return i < CapePresets.REAL.size() ? CapePresets.REAL.get(i) : null;
        }
        return id >= 0 && id < CapePresets.LIST.size() ? CapePresets.LIST.get(id) : null;
    }

    private int ai(int id) { return Math.min(angle.length - 1, id >= 1000 ? CapePresets.LIST.size() + id - 1000 : id); }

    private int headerRow(List<Integer> list) {
        for (int k = 0; k < list.size(); k++) if (list.get(k) == -1) return k / COLS;
        return -1;
    }

    private int rowY(int row, int hr) {
        if (hr < 0 || row <= hr) return row * (CARD_H + GAP);
        return hr * (CARD_H + GAP) + HDR_H + (row - hr - 1) * (CARD_H + GAP);
    }

    private int maxScroll(List<Integer> list) {
        int rows = (list.size() + COLS - 1) / COLS;
        if (rows == 0) return 0;
        int hr = headerRow(list), last = rows - 1;
        int total = rowY(last, hr) + (last == hr ? HDR_H - GAP : CARD_H);
        return Math.max(0, total - (gridBottom() - gridTop()));
    }

    private float navY(int i) { return y0 + 44 + i * 24; }

    private List<String> wrap(F f, String s, float maxW, int maxLines) {
        List<String> out = new ArrayList<String>();
        String line = "";
        for (String word : s.split(" ")) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (f.w(test) > maxW && line.length() > 0) { out.add(line); line = word; }
            else line = test;
        }
        if (line.length() > 0) out.add(line);
        while (out.size() > maxLines) {
            String last = out.remove(out.size() - 1);
            out.set(out.size() - 1, out.get(out.size() - 1) + " " + last);
        }
        for (int i = 0; i < out.size(); i++) out.set(i, f.fit(out.get(i), maxW));
        return out;
    }

    private void say(String s) {
        msg = s;
        msgAt = System.currentTimeMillis();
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
        { float[][] cr0 = chipRects(); if (cr0.length > 0) chipRows = (int) cr0[cr0.length - 1][4] + 1; }
        if (!CapePresets.realMsg.equals(seenMsg)) { seenMsg = CapePresets.realMsg; say(seenMsg); }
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
        drawSidebar();
        drawHeader();
        drawChips();
        drawGrid(dt);

        if (msg.length() > 0 && System.currentTimeMillis() - msgAt < 6000) {
            List<String> lines = wrap(f6, msg, cw() - 20, 3);
            float bh = lines.size() * 9 + 10, by = gridBottom() - bh - 2;
            Ui.round(cx(), by, cw(), bh, 8, Theme.TIP);
            Ui.round(cx(), by, cw(), bh, 8, Ui.accentA(0x20));
            for (int i = 0; i < lines.size(); i++) f6.draw(lines.get(i), cx() + 10, by + 5 + i * 9, Theme.TIP_TEXT, false);
        }
        if (tip != null) {
            float tw = f6.w(tip) + 10;
            float tx = Math.min(mxv + 8, x0 + PW - tw - 4), ty = myv + 12;
            Ui.round(tx, ty, tw, 14, 4, Theme.TIP);
            f6.midCenter(tip, tx + tw / 2f, ty, 14, Theme.TIP_TEXT);
        }
        GlStateManager.popMatrix();
    }

    private void drawSidebar() {
        f10.draw("OPEN", x0 + 14, y0 + 16, LogoColor.open(), false);
        f10.draw("CLIENT", x0 + 14 + f10.w("OPEN") + 1, y0 + 16, Theme.TITLE, false);
        int[] icons = {Icons.named("cape"), Icons.named("puzzle"), Icons.named("palette"), Icons.named("eye"), Icons.named("doc"), Icons.named("list"), Icons.named("cape")};
        for (int i = 0; i < NAV.length; i++) {
            float x = x0 + 8, y = navY(i), w = SIDE_W - 16, h = 22;
            boolean act = i == 0;
            boolean hv = hot(x, y, w, h);
            if (act) Ui.round(x, y, w, h, 7, Ui.ACCENT);
            else if (hv) Ui.round(x, y, w, h, 7, Theme.FIELD);
            Icons.draw(icons[i], Math.round(x + 9), Math.round(y + 7), 12, act ? 0xFFFFFFFF : Theme.TEXT);
            f7.mid(NAV[i], x + 28, y, h, act ? 0xFFFFFFFF : Theme.TEXT);
        }
        float bx = x0 + 8, by = y0 + PH - 36, bw = SIDE_W - 16;
        button("Close", bx, by, bw, 26, hot(bx, by, bw, 26), false);
    }

    private void drawHeader() {
        Icons.draw(Icons.named("cape"), cx(), hy() + 3, 16, Theme.ICON);
        f10.mid("Capes", cx() + 22, hy(), 22, Theme.TITLE);
        float xs = cr() - 22;
        iconButton(Icons.named("close"), xs, hy(), 22, hot(xs, hy(), 22, 22));
        String st = CapePresets.busy() ? "Loading pictures... " + CapePresets.readyCount() + "/" + CapePresets.LIST.size()
                : CapePresets.readyCount() + " of " + CapePresets.LIST.size() + " ready";
        if (!CapePresets.busy() && CapePresets.readyCount() == 0 && CapePresets.status.length() > 0) {
            st = CapePresets.status;
            if (st.length() > 58) st = st.substring(0, 57) + "...";
        } else if (CapePresets.busy() && CapePresets.status.startsWith("Checking")) st = CapePresets.status;
        f7.right(st, xs - 10, hy() + (22 - f7.h()) / 2f, Theme.MUTED);
    }

    private void drawChips() {
        float[][] r = chipRects();
        for (int i = 0; i < r.length; i++) {
            if (r[i][2] == 0) continue;
            boolean act = chip == i, hv = hot(r[i][0], r[i][1], r[i][2], r[i][3]);
            Ui.round(r[i][0], r[i][1], r[i][2], r[i][3], 9, act ? Ui.ACCENT : (hv ? Theme.FIELD_HOT : Theme.FIELD));
            f7.midCenter(CHIPS.get(i), r[i][0] + r[i][2] / 2f, r[i][1], r[i][3], act ? 0xFFFFFFFF : Theme.TEXT);
        }
    }

    private void drawGrid(float dt) {
        List<Integer> list = filtered();
        scroll = Math.max(0, Math.min(maxScroll(list), scroll));
        int top = gridTop(), bottom = gridBottom();
        clipV(x0 + SIDE_W, top, PW - SIDE_W, bottom - top);
        int cw = cardW();
        int gi = (int) Math.floor(sDisp);
        float frac = sDisp - gi;
        boolean live = myv >= top && myv < bottom;
        List<float[]> to3d = new ArrayList<float[]>();
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, -frac, 0f);
        int hr = headerRow(list);
        for (int k = 0; k < list.size(); k++) {
            int idx = list.get(k);
            if (idx == -2) continue;
            int col = k % COLS, row = k / COLS;
            int x = cx() + col * (cw + GAP);
            int y = top + rowY(row, hr) - gi;
            if (idx == -1) {
                if (y + HDR_H >= top - 1 && y <= bottom + 1) {
                    f8.mid("Your own real capes", cx(), y, 18, Theme.TITLE);
                    String st = CapePresets.realStatus;
                    if (st.length() > 0) f6.right(st, cr(), y + 4, Theme.MUTED);
                    else f6.right("click one to wear it on your real account", cr(), y + 4, Theme.MUTED);
                    Gui.drawRect(cx(), y + 19, cr(), y + 20, Theme.LINE);
                }
                continue;
            }
            CapePresets.Preset p = pr(idx);
            if (p == null) continue;
            boolean isReal = p.realId != null;
            boolean hv = live && hot(x, y - frac, cw, CARD_H);
            if (y + CARD_H < top - 1 || y > bottom + 1) {
                relax(ai(idx), false, dt);
                continue;
            }
            if (p.pending != null) CapePresets.upload(p);
            CapePresets.animate(p);
            boolean wearing = isReal ? p.realId.equals(CapePresets.realActive) : p.file.equals(CapePresets.worn);
            if (wearing) Ui.round(x - 1, y - 1, cw + 2, CARD_H + 2, 10, Ui.ACCENT);
            Ui.round(x, y, cw, CARD_H, 9, hv ? Theme.CARD_HOT : Theme.CARD);
            List<String> lines = wrap(f7, p.name, cw - 16, 2);
            for (int i = 0; i < lines.size(); i++) f7.center(lines.get(i), x + cw / 2f, y + 8 + i * 9, Theme.TITLE);
            f6.center(wearing ? "Wearing" : (isReal ? "Your cape" : p.group), x + cw / 2f, y + CARD_H - 13, wearing ? Ui.accentText() : Theme.MUTED);
            relax(ai(idx), hv, dt);
            if (p.state == 2 && p.tex != null) to3d.add(new float[]{idx, x + cw / 2f, y + 62});
            else f6.center(p.state == 3 ? "no picture found" : "loading...", x + cw / 2f, y + CARD_H / 2f - 2, Theme.MUTED);
            if (hv && p.state == 3 && p.why.length() > 0) tip = p.why;
        }
        // the 3D capes go on top of the flat parts
        if (!to3d.isEmpty()) {
            if (model == null) model = new ModelPlayer(0.0F, false);
            for (float[] o : to3d) {
                int idx = (int) o[0];
                draw3d(pr(idx), o[1], o[2], 56f, angle[ai(idx)]);
            }
            GlStateManager.clear(256);
        }
        GlStateManager.popMatrix();
        unclip();
        if (list.isEmpty()) f7.center("Nothing here.", cx() + cw() / 2f, top + 30, Theme.MUTED);

        int maxS = maxScroll(list);
        if (maxS > 0) {
            float trackH = bottom - top;
            float th = Math.max(20, trackH * trackH / (trackH + maxS));
            float ty = top + (trackH - th) * Math.max(0f, Math.min(maxS, sDisp)) / maxS;
            Ui.round(cr() + 5, ty, 3, th, 1.5f, Ui.accentA(0x55));
        }
    }

    /** Spin only while pointed at, then settle back to the back view. */
    private void relax(int i, boolean hover, float dt) {
        if (hover) { angle[i] += 170f * dt; return; }
        float a = angle[i] % 360f;
        if (a > 180f) a -= 360f;
        angle[i] = Math.abs(a) < 1f ? 0f : a * (float) Math.pow(0.02, dt);
    }

    /** One cape, centred at (cx, cy) in menu units, about `size` tall. */
    private void draw3d(CapePresets.Preset p, float cx, float cy, float size, float spin) {
        float s = size / 0.95f;
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        GlStateManager.scale(1f, 1f, ms);                  // the menu is scaled evenly in 3D too, so the lighting stays right
        GlStateManager.translate(cx, cy + 0.945f * s, 100.0F);
        GlStateManager.scale(-s, s, s);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.rotate(180.0F + spin, 0.0F, 1.0F, 0.0F);    // 180 = we look at the back, where the cape is
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
        GlStateManager.translate(0.0F, -1.5078125F, 0.0F);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableDepth();
        GlStateManager.translate(0.0F, 0.0F, 0.125F);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        mc.getTextureManager().bindTexture(p.tex);
        model.renderCape(0.0625F);
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
    }

    // ---------------------------------------------------------------- input
    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (code == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (code == Keyboard.KEY_R) { CapePresets.scanMine(); CapePresets.start(true); CapePresets.loadReal(true); say("Trying the missing pictures again..."); }
        super.keyTyped(c, code);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        float vx = mx / ms, vy = my / ms;
        mxv = vx; myv = vy;
        if (btn != 0) return;
        if (in(vx, vy, cr() - 22, hy(), 22, 22)) { mc.displayGuiScreen(null); return; }
        for (int i = 0; i < NAV.length; i++) {
            if (!in(vx, vy, x0 + 8, navY(i), SIDE_W - 16, 22)) continue;
            if (i == 1) mc.displayGuiScreen(parent);
            else if (i == 6) say(OpenClient.useOptiFineCape());
            else if (i == 2) { OpenClient.chooseCape(); say("Pick any picture or GIF. It goes to My capes and you wear it."); }
            else if (i == 3) { OpenClient.removeCape(); CapePresets.worn = ""; say("Cape off. Your normal cape comes back when you rejoin."); }
            else if (i == 4) {
                try { say("Template saved: " + CapeTools.saveTemplate().getAbsolutePath()); } catch (Throwable t) { say("Could not save the template."); }
            }
            else if (i == 5) {
                try { java.awt.Desktop.getDesktop().open(CapePresets.mineDir()); say("Every picture or GIF in this folder is in My capes. Close and open this screen to see new ones."); }
                catch (Throwable t) { say("Could not open the folder: " + CapePresets.mineDir().getAbsolutePath()); }
            }
            return;
        }
        if (in(vx, vy, x0 + 8, y0 + PH - 36, SIDE_W - 16, 26)) { mc.displayGuiScreen(null); return; }
        float[][] r = chipRects();
        for (int i = 0; i < r.length; i++) {
            if (r[i][2] > 0 && in(vx, vy, r[i][0], r[i][1], r[i][2], r[i][3])) { chip = i; scroll = 0; sDisp = 0f; return; }
        }
        int top = gridTop(), bottom = gridBottom();
        if (vy < top || vy >= bottom) return;
        List<Integer> list = filtered();
        int cw = cardW();
        int hr = headerRow(list);
        for (int k = 0; k < list.size(); k++) {
            if (list.get(k) < 0) continue;
            int col = k % COLS, row = k / COLS;
            int x = cx() + col * (cw + GAP);
            float y = top + rowY(row, hr) - sDisp;
            if (!in(vx, vy, x, y, cw, CARD_H)) continue;
            CapePresets.Preset p = pr(list.get(k));
            if (p == null) continue;
            if (p.realId != null) {
                if (p.state == 2) { CapePresets.equipReal(p); say("Equipping the " + p.name + " on your real account..."); }
                else say("Still loading that one...");
                return;
            }
            if (p.state == 2) {
                CapePresets.wear(p);
                say("Wearing " + p.name + ". Press F5 in a game to see it.");
            } else if (p.state == 3) {
                say("No picture for the " + p.name + (p.why.length() > 0 ? " (" + p.why + ")" : "")
                        + ". Press R to try again, or put a PNG named " + p.file + " in .minecraft/openclient/capepresets");
            } else {
                say("Still loading that one...");
            }
            return;
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d == 0) return;
        scroll = Math.max(0, Math.min(maxScroll(filtered()), scroll + (d > 0 ? -34 : 34)));
    }
}
