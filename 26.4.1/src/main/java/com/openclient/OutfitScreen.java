package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.Keyboard;
import com.openclient.compat.Mouse;

import java.util.ArrayList;
import java.util.List;

/** The Dressing Room: you on the left, everything you can put on at the right. */
public class OutfitScreen extends CanvasScreen {
    private static final float STAGE = 262;
    private static int tab = 0;
    private static boolean night = false;
    private float yaw = 25f, dragX = Float.NaN, scroll = 0f, shownScroll = 0f;
    private long touched = 0L, last = 0L;
    private String name = "";
    private boolean typing = false, picking = false;
    private int look = 0, wasView = 0;                  // 0 = the room, 1 = the game in F5, 2 = the game in first person

    public OutfitScreen(net.minecraft.client.gui.screens.Screen parent) { super(parent); }

    @Override protected float side() { return STAGE; }
    @Override protected boolean windowShown() { return look == 0; }

    private float rx() { return x0 + STAGE + 14; }
    private float rw() { return PW - STAGE - 28; }
    private float[] tabBox(int i) { return new float[]{rx() + i * 104, y0 + 14, 98, 22}; }
    private float top() { return y0 + 46; }
    private float bottom() { return y0 + PH - 44; }
    private float[] cell(int i) { float w = (rw() - 24) / 4f, h = (bottom() - top() - 8) / 2f; return new float[]{rx() + (i % 4) * (w + 8), top() + (i / 4) * (h + 8), w, h}; }
    private float[] row(int i) { return new float[]{rx(), top() + i * 29, rw(), 26}; }
    private float[] foot(int i) { float w = (rw() - 16) / 3f; return new float[]{rx() + i * (w + 8), y0 + PH - 36, w, 24}; }
    private float[] stageBtn(int i) { float w = (STAGE - 34) / 3f; return new float[]{x0 + 10 + i * (w + 5), y0 + PH - 36, w, 24}; }
    private float[] keyBtn() { return new float[]{rx() + rw() - 24 - 8 - 118, y0 + 14, 118, 22}; }

    private int maxScroll() { return tab != 2 ? 0 : Math.max(0, (Outfits.saved().size() + 1 + 3) / 4 - 2); }

    @Override
    protected void content() {
        long now = System.nanoTime();
        float dt = last == 0 ? 0f : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        shownScroll += (scroll - shownScroll) * Math.min(1f, dt * 14f);
        if (!Float.isNaN(dragX) && Mouse.isButtonDown(0)) { yaw += (mx - dragX) * 1.4f; dragX = mx; touched = now; }
        else { dragX = Float.NaN; if (now - touched > 2500000000L) yaw += dt * 22f; }

        // ---- you
        float sx = x0 + 10, sy = y0 + 44, sw = STAGE - 24, sh = PH - 90;
        big.draw("Dressing Room", x0 + 14, y0 + 18, Theme.TITLE, false);
        Ui.round(sx, sy, sw, sh, 10, night ? 0xFF0A0E1E : 0xFF8FC1F5);
        clip(sx, sy, sw, sh);
        if (night) {
            java.util.Random r = new java.util.Random(4);
            for (int i = 0; i < 46; i++) { float q = r.nextFloat(); Ui.round(sx + 6 + r.nextFloat() * (sw - 12), sy + 6 + r.nextFloat() * sh * 0.6f, 1.2f, 1.2f, 0.6f, Theme.alpha(0xFFFFFFFF, (int) (60 + 150 * q))); }
            Ui.roundBottom(sx, sy + sh * 0.80f, sw, sh * 0.20f, 10, 0xFF141B2E);
        } else {
            for (int i = 0; i < 3; i++) { float cx = sx + (i * 97 + 26) % sw, cy = sy + 26 + i * 27; Ui.round(cx, cy, 44, 10, 5, 0xB0FFFFFF); Ui.round(cx + 9, cy - 6, 24, 12, 6, 0xB0FFFFFF); }
            Ui.roundBottom(sx, sy + sh * 0.80f, sw, sh * 0.20f, 10, 0xFF79B356);
        }
        you(sx + sw / 2f, sy + sh * 0.88f, 108f, yaw);
        f.center("Drag to spin", sx + sw / 2f, sy + sh - 14, night ? 0x90FFFFFF : 0x90102040);
        unclip();
        button(night ? "Day" : "Night", stageBtn(0), false);
        button("F5 in game", stageBtn(1), false);
        button("First person", stageBtn(2), false);
        if (mc.theWorld == null && (hot(stageBtn(1)) || hot(stageBtn(2)))) tip = "Join a world or server first";
        else if (hot(stageBtn(1)) || hot(stageBtn(2))) tip = "See it in the real game, click to come back";

        // ---- the right side
        String[] tabs = {"Matching sets", "Pieces", "My outfits"};
        for (int i = 0; i < 3; i++) button(tabs[i], tabBox(i), tab == i);
        iconButton("close", rx() + rw() - 24, y0 + 14, 22);
        float[] kb = keyBtn();
        int code = Registry.outfits.getI("key");
        button(picking ? "Press a key..." : code == 0 ? "Switch key: none" : "Switch key: " + Keys.name(code), kb, false);
        if (hot(kb)) tip = "This key puts on your next favorite outfit in the game. Esc = none";

        if (tab == 0) {
            for (int i = 0; i < Outfits.SETS.size(); i++) outfitCard(Outfits.SETS.get(i), cell(i), true);
        } else if (tab == 1) {
            Object[][] p = Outfits.pieces();
            for (int i = 0; i < p.length; i++) {
                float[] b = row(i);
                Module m = (Module) p[i][1];
                Ui.round(b[0], b[1], b[2], b[3], 7, hot(b) ? Theme.CARD_HOT : Theme.CARD);
                f.mid((String) p[i][0], b[0] + 12, b[1], b[3], Theme.TEXT);
                if (i != 7) toggle(b[0] + 110, b[1] + 6, m.isOnSelf());
                String key = (String) p[i][2];
                if (key == null) { f.midCenter(m.getI("knife") < 2 ? "Only one look" : "", b[0] + 330, b[1], b[3], Theme.MUTED); continue; }
                Module.Opt o = m.opt(key);
                iconButton("prev", b[0] + 176, b[1] + 4, 18);
                iconButton("next", b[0] + b[2] - 30, b[1] + 4, 18);
                f.midCenter(o.choices[m.getI(key)], b[0] + (176 + 18 + b[2] - 30) / 2f, b[1], b[3], m.isOnSelf() ? Theme.TEXT : Theme.MUTED);
            }
        } else {
            List<Outfits.Outfit> l = Outfits.saved();
            float h = cell(4)[1] - cell(0)[1];
            for (int i = -1; i < l.size(); i++) {
                float[] b = cell(i + 1);
                b[1] -= shownScroll * h;
                if (b[1] + b[3] < top() - 1 || b[1] > bottom()) continue;
                clip(rx() - 3, top() - 3, rw() + 6, bottom() - top() + 6);
                if (i < 0) {                                        // the "save this one" card
                    card(b, false);
                    f.center("Save what", b[0] + b[2] / 2f, b[1] + 26, Theme.TEXT);
                    f.center("you wear now", b[0] + b[2] / 2f, b[1] + 38, Theme.TEXT);
                    float[] n = {b[0] + 8, b[1] + 62, b[2] - 16, 20}, s = {b[0] + 8, b[1] + 90, b[2] - 16, 22};
                    Ui.round(n[0], n[1], n[2], n[3], 6, typing ? Theme.FIELD_HOT : Theme.FIELD);
                    String t = name.length() == 0 && !typing ? "Name" : name + (typing && System.currentTimeMillis() / 500 % 2 == 0 ? "_" : "");
                    f.mid(f.fit(t, n[2] - 10), n[0] + 6, n[1], n[3], name.length() == 0 && !typing ? Theme.MUTED : Theme.TEXT);
                    button("Save", s, true);
                } else {
                    outfitCard(l.get(i), b, false);
                    boolean hv = hot(b), fav = l.get(i).fav;
                    if (hv || fav) Ui.star(b[0] + 13, b[1] + 13, 6f, fav, fav ? 0xFFFFC53D : Theme.MUTED);
                    if (hv) {
                        iconButton("close", b[0] + b[2] - 22, b[1] + 5, 16);
                        if (hot(b[0] + 4, b[1] + 4, 18, 18)) tip = fav ? "Not a favorite anymore" : "Favorite (the switch key goes through these)";
                        else if (hot(b[0] + b[2] - 22, b[1] + 5, 16, 16)) tip = "Delete this outfit";
                    }
                }
                unclip();
            }
        }
        button("Random outfit", foot(0), true);
        button("Take everything off", foot(1), false);
        button("Cosmetic settings", foot(2), false);
    }

    private void outfitCard(Outfits.Outfit o, float[] b, boolean set) {
        boolean on = Outfits.wearing(o);
        card(b, on);
        float ty = Math.max(b[1] + 2, top() - 3), by = Math.min(b[1] + b[3] - 24, bottom() + 3);
        if (by > ty) {
            clip(b[0] + 1, ty, b[2] - 2, by - ty);
            Ui.round(b[0] + 3, b[1] + 3, b[2] - 6, b[3] - 28, 7, 0xFF161D33);
            Ui.roundBottom(b[0] + 3, b[1] + b[3] - 62, b[2] - 6, 37, 7, 0xFF1F2844);
            Outfits.pretend(o);
            try { you(b[0] + b[2] / 2f, b[1] + b[3] - 38, 41f, hot(b) ? yaw : 14f); } finally { Outfits.pretend(null); }
        }
        clip(rx() - 3, top() - 3, rw() + 6, bottom() - top() + 6);
        f.midCenter(f.fit(on ? o.name + " (on)" : o.name, b[2] - 10), b[0] + b[2] / 2f, b[1] + b[3] - 24, 22, Theme.TEXT);
        unclip();
        if (hot(b) && tip == null) tip = on ? null : "Click to put it on";
    }

    @Override
    protected void bare() {
        String t = "Click anywhere to go back to the Dressing Room";
        float w = f.w(t) + 24;
        Ui.round((vw - w) / 2f, vh - 84, w, 22, 11, 0xB0101626);
        f.midCenter(t, vw / 2f, vh - 84, 22, 0xFFFFFFFF);
    }

    private void view(int to) {
        if (to > 0 && mc.theWorld == null) return;
        if (look == 0) wasView = mc.gameSettings.thirdPersonView();
        look = to;
        com.openclient.compat.Old.view(to == 1 ? (Registry.skipFront != null && Registry.skipFront.isOn() ? 1 : 2) : to == 2 ? 0 : wasView);
    }

    @Override
    protected void click(int btn) {
        if (look > 0) { view(0); return; }
        if (picking) { Registry.outfits.setOpt(Registry.outfits.opt("key"), btn - 100); picking = false; return; }
        typing = false;
        if (btn != 0) return;
        if (hot(rx() + rw() - 24, y0 + 14, 22, 22)) { sound(); mc.displayGuiScreen(parent); return; }
        if (hot(x0 + 10, y0 + 44, STAGE - 24, PH - 90)) { dragX = mx; return; }
        if (hot(stageBtn(0))) { night = !night; sound(); return; }
        if (hot(stageBtn(1))) { view(1); return; }
        if (hot(stageBtn(2))) { view(2); return; }
        for (int i = 0; i < 3; i++) if (hot(tabBox(i))) { tab = i; scroll = shownScroll = 0f; sound(); return; }
        if (hot(keyBtn())) { picking = true; return; }
        if (hot(foot(0))) { Outfits.random(); sound(); return; }
        if (hot(foot(1))) { Outfits.nothing(); sound(); return; }
        if (hot(foot(2))) { mc.displayGuiScreen(ModMenu.at(ModMenu.P_COSMETICS, Registry.cosmetics)); return; }
        if (tab == 0) {
            for (int i = 0; i < Outfits.SETS.size(); i++) if (hot(cell(i))) {
                Outfits.Outfit o = Outfits.SETS.get(i);
                if (Outfits.wearing(o)) Outfits.nothing(); else Outfits.wear(o, true);
                sound();
            }
        } else if (tab == 1) {
            Object[][] p = Outfits.pieces();
            for (int i = 0; i < p.length; i++) {
                float[] b = row(i);
                if (!hot(b)) continue;
                Module m = (Module) p[i][1];
                String key = (String) p[i][2];
                if (i != 7 && hot(b[0], b[1], 150, b[3])) { m.setOn(!m.isOnSelf()); sound(); return; }
                if (key == null) return;
                Module.Opt o = m.opt(key);
                int n = o.choices.length, d = hot(b[0] + 170, b[1], 40, b[3]) ? -1 : hot(b[0] + 210, b[1], b[2], b[3]) ? 1 : 0;
                if (d == 0) return;
                m.setOpt(o, (m.getI(key) + d + n) % n);
                if (!m.isOnSelf()) m.setOn(true);
                sound();
                return;
            }
        } else if (hot(rx(), top(), rw(), bottom() - top())) {
            List<Outfits.Outfit> l = new ArrayList<Outfits.Outfit>(Outfits.saved());
            float h = cell(4)[1] - cell(0)[1];
            for (int i = -1; i < l.size(); i++) {
                float[] b = cell(i + 1);
                b[1] -= shownScroll * h;
                if (!hot(b)) continue;
                if (i < 0) {
                    if (hot(b[0] + 8, b[1] + 62, b[2] - 16, 20)) typing = true;
                    else if (hot(b[0] + 8, b[1] + 90, b[2] - 16, 22)) save();
                    return;
                }
                Outfits.Outfit o = l.get(i);
                if (hot(b[0] + 4, b[1] + 4, 18, 18)) { o.fav = !o.fav; Outfits.store(l); }
                else if (hot(b[0] + b[2] - 22, b[1] + 5, 16, 16)) { l.remove(i); Outfits.store(l); scroll = Math.min(scroll, maxScroll()); }
                else { Outfits.wear(o, false); Settings.set("outfits.last", o.name); }
                sound();
                return;
            }
        }
    }

    private void save() {
        List<Outfits.Outfit> l = new ArrayList<Outfits.Outfit>(Outfits.saved());
        String n = name.trim();
        if (n.length() == 0) n = "Outfit " + (l.size() + 1);
        for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).name.equalsIgnoreCase(n)) l.remove(i);         // the same name = replace it
        l.add(Outfits.now(n));
        Outfits.store(l);
        Settings.set("outfits.last", n);
        name = "";
        sound();
    }

    @Override protected void wheel(int d) { scroll = Math.max(0, Math.min(maxScroll(), scroll + d)); }

    @Override
    protected void keyTyped(char c, int code) {
        if (look > 0) { view(0); return; }
        if (picking) { Registry.outfits.setOpt(Registry.outfits.opt("key"), code == Keyboard.KEY_ESCAPE ? 0 : code); picking = false; return; }
        if (code == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        if (!typing) return;
        if (code == Keyboard.KEY_BACK) { if (name.length() > 0) name = name.substring(0, name.length() - 1); }
        else if (code == Keyboard.KEY_RETURN) { typing = false; save(); }
        else if (name.length() < 18 && c >= ' ' && c != 127 && c != '=' && c != '\u00a7') name += c;
    }

    @Override public void onGuiClosed() { if (look > 0) view(0); super.onGuiClosed(); }
}
