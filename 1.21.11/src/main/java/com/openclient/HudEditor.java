package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.ScaledResolution;
import com.openclient.compat.Keyboard;
import com.openclient.compat.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Move, resize, remove HUD pieces. Drag to move, mouse wheel to resize, red X (or Backspace) to remove,
 * borders live in their own mod (HUD Borders).
 */
public class HudEditor extends GuiScreen {
    private HudElement drag;
    private final HudUndo undo = new HudUndo();     // Ctrl + Z
    private int dx, dy;
    private final HudElement focus;      // the element being previewed (may be turned off), or null
    private Elements.ScoreboardHud dragBoard = null;  // which scoreboard the line belongs to
    private int dragLine = -2;                 // scoreboard line being dragged (-1 = its title)
    private int lastMx, lastMy;
    private int snapX = -1, snapY = -1;        // guide lines that light up while a piece snaps to them
    private HudElement hoverEl;                // piece under the mouse (the gear shows for it)
    private HudElement lastSel;                // last piece you touched (the gear opens its settings)

    public HudEditor() { this(null); }

    public HudEditor(HudElement focus) { this.focus = focus; }

    // ---- geometry helpers
    private int[] xBtn(HudElement el, ScaledResolution sr) {
        int[] b = Hud.bounds(el, sr);
        int bw = Math.max(b[2], 12);
        return new int[]{b[0] + bw - 5, b[1] - 8, 13, 13};
    }

    private HudElement under(int mx, int my) {
        ScaledResolution sr = new ScaledResolution(mc);
        for (int i = Registry.HUDS.size() - 1; i >= 0; i--) {
            HudElement el = Registry.HUDS.get(i);
            if (!el.isOn() && el != focus) continue;
            int[] b = Hud.bounds(el, sr);
            int bw = Math.max(b[2], 12), bh = Math.max(b[3], 10);
            if (mx >= b[0] && mx <= b[0] + bw && my >= b[1] && my <= b[1] + bh) return el;
            int[] x = xBtn(el, sr);
            if (Ui.in(mx, my, x[0], x[1], x[2], x[3])) return el;
            if (el instanceof Elements.ScoreboardHud) {
                float s = el.scale();
                if (((Elements.ScoreboardHud) el).lineAt((mx - b[0]) / s, (my - b[1]) / s) != -2) return el;
            }
        }
        return null;
    }

    private Elements.ScoreboardHud sbUnder(int mx, int my) {
        ScaledResolution sr = new ScaledResolution(mc);
        for (Elements.ScoreboardHud sb : new Elements.ScoreboardHud[]{Registry.donutBoard, Registry.scoreboard}) {   // the normal one and the Donut SMP one
            if (sb == null || (!sb.isOn() && sb != focus)) continue;
            int[] b = Hud.bounds(sb, sr);
            if (sb.lineAt((mx - b[0]) / sb.scale(), (my - b[1]) / sb.scale()) != -2) return sb;
        }
        return null;
    }

    /** Screen rectangle {x, y, w, h} of one scoreboard line. */
    private int[] lineRect(Elements.ScoreboardHud sb, int idx, ScaledResolution sr) {
        int[] b = Hud.bounds(sb, sr);
        float s = sb.scale();
        for (float[] l : sb.lineBox) {
            if ((int) l[0] == idx) return new int[]{Math.round(b[0] + l[1] * s), Math.round(b[1] + l[2] * s), Math.round(l[3] * s), Math.round(l[4] * s)};
        }
        return null;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        Gui.drawRect(0, 0, width, height, 0x66000000);
        ScaledResolution sr = new ScaledResolution(mc);
        if (!altDown()) drawGuides();                       // hold Alt: no guide lines at all
        HudElement hov = under(mouseX, mouseY);
        for (HudElement el : Registry.HUDS) {
            if (!el.isOn() && el != focus) continue;
            Hud.render(mc, el, sr, true);
            if (el == drag || el == focus || el == hov) {
                int[] b = Hud.bounds(el, sr);
                int bw = Math.max(b[2], 12), bh = Math.max(b[3], 10), c = Ui.ACCENT;
                Gui.drawRect(b[0] - 1, b[1] - 1, b[0] + bw + 1, b[1], c);
                Gui.drawRect(b[0] - 1, b[1] + bh, b[0] + bw + 1, b[1] + bh + 1, c);
                Gui.drawRect(b[0] - 1, b[1], b[0], b[1] + bh, c);
                Gui.drawRect(b[0] + bw, b[1], b[0] + bw + 1, b[1] + bh, c);
            }
            if (el == hov || el == drag) {      // red X to remove
                int[] x = xBtn(el, sr);
                boolean xh = Ui.in(mouseX, mouseY, x[0], x[1], x[2], x[3]);
                Ui.round(x[0], x[1], x[2], x[3], 6.5f, xh ? 0xFFFF4444 : 0xFFC93030);
                drawX(x[0], x[1]);
            }
        }

        // scoreboard: highlight the line you point at, with its own red X
        Elements.ScoreboardHud sbl = dragLine != -2 && dragBoard != null ? dragBoard : sbUnder(mouseX, mouseY);
        if (sbl != null) {
            int[] b0 = Hud.bounds(sbl, sr);
            int li = sbl.lineAt((mouseX - b0[0]) / sbl.scale(), (mouseY - b0[1]) / sbl.scale());
            if (dragLine != -2) li = dragLine;
            if (li != -2) {
                int[] lr = lineRect(sbl, li, sr);
                if (lr != null) {
                    int c = 0xFFFFFFFF;
                    Gui.drawRect(lr[0] - 1, lr[1] - 1, lr[0] + lr[2] + 1, lr[1], c);
                    Gui.drawRect(lr[0] - 1, lr[1] + lr[3], lr[0] + lr[2] + 1, lr[1] + lr[3] + 1, c);
                    Gui.drawRect(lr[0] - 1, lr[1], lr[0], lr[1] + lr[3], c);
                    Gui.drawRect(lr[0] + lr[2], lr[1], lr[0] + lr[2] + 1, lr[1] + lr[3], c);
                    int xx = lr[0] + lr[2] + 3, xy = lr[1] - 1;
                    boolean hid = sbl.lineHidden(li);
                    boolean xh = Ui.in(mouseX, mouseY, xx, xy, 10, 10);
                    Ui.round(xx, xy, 10, 10, 5f, hid ? (xh ? 0xFF55DD55 : 0xFF2EAA4A) : (xh ? 0xFFFF4444 : 0xFFC93030));
                    UIFont ff = UIFont.get(7);
                    ff.drawCentered(hid ? "+" : "x", xx + 5, xy + (10 - ff.height()) / 2f, 0xFFFFFFFF, false);
                    String al = new String[]{"default", "left", "center", "right"}[sbl.lineAlign(li)];
                    ff.draw("align: " + al + "  (right-click to change)", lr[0], lr[1] + lr[3] + 3, 0xFFFFFFFF, true);
                }
            }
        }

        UIFont f = UIFont.get(8);
        // settings gear (bottom left): opens the settings of the piece you picked
        int[] g = gearR();
        boolean gh = Ui.in(mouseX, mouseY, g[0], g[1], g[2], g[3]);
        if (!gh) hoverEl = under(mouseX, mouseY);               // keep the last hovered piece while the mouse is on the gear
        if (settingsTarget() != null || gh) {
            Ui.round(g[0], g[1], g[2], g[3], 6, gh ? 0xFF3A3A46 : 0xFF26262E);
            Icons.draw(Icons.named("gear"), g[0] + 3, g[1] + 3, 16, 0xFFFFFFFF);
        }
        if (gh) {
            HudElement t = settingsTarget();
            UIFont tf = UIFont.get(7);
            tf.draw(t != null ? "Settings: " + t.name : "Open mod menu", g[0] + g[2] + 5, g[1] + (g[3] - tf.height()) / 2f, 0xFFFFFFFF, true);
        }

        String msg = focus != null
                ? "Preview: " + focus.name + (focus.isOn() ? "" : " (off)") + "  |  Drag to move  |  Wheel to resize  |  Ctrl + Z = undo  |  X = remove  |  ESC = back"
                : "Drag to move (Shift = no snap, Alt = no lines)  |  Wheel to resize  |  Ctrl + Z = undo  |  X = remove  |  Right-click scoreboard line: align  |  ESC = back";
        UIFont sf = UIFont.get(6);
        String up = null;                                    // too long for this screen: two lines
        if (sf.width(msg) > width - 8) {
            int cut = -1;
            for (int i = msg.indexOf("  |  "); i >= 0; i = msg.indexOf("  |  ", i + 1)) if (cut < 0 || Math.abs(i - msg.length() / 2) < Math.abs(cut - msg.length() / 2)) cut = i;
            if (cut > 0) { up = msg.substring(0, cut); msg = msg.substring(cut + 5); }
        }
        if (up != null) sf.drawCentered(up, width / 2f, height - sf.height() * 2 - 5, 0xFFD8D8E0, true);
        sf.drawCentered(msg, width / 2f, height - sf.height() - 3, 0xFFD8D8E0, true);
        if (System.currentTimeMillis() < undoUntil) {
            float uw = f.width(undoMsg) + 16;
            Ui.round((width - uw) / 2f, height - 36, uw, 16, 5, 0xE0202028);
            f.drawCentered(undoMsg, width / 2f, height - 28 - f.height() / 2f, 0xFFFFFFFF, false);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private String undoMsg = "";
    private long undoUntil = 0L;

    private int[] gearR() { return new int[]{6, height - 30, 22, 22}; }

    private HudElement settingsTarget() { return focus != null ? focus : (hoverEl != null ? hoverEl : lastSel); }

    private static boolean altDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU);
    }

    /** Faint guides: screen edges, corners and the middle, so you can see where things line up. */
    private void drawGuides() {
        int faint = 0x40FFFFFF, mid = 0x60FFFFFF, cc = 0xA0FFFFFF;
        int cx = width / 2, cy = height / 2;
        Gui.drawRect(cx, 0, cx + 1, height, mid);                 // middle (up-down line)
        Gui.drawRect(0, cy, width, cy + 1, mid);                  // middle (side-to-side line)
        Gui.drawRect(0, 0, width, 1, faint);                      // screen edges
        Gui.drawRect(0, height - 1, width, height, faint);
        Gui.drawRect(0, 0, 1, height, faint);
        Gui.drawRect(width - 1, 0, width, height, faint);
        int L = 10;                                               // corner marks
        Gui.drawRect(0, 0, L, 2, cc); Gui.drawRect(0, 0, 2, L, cc);
        Gui.drawRect(width - L, 0, width, 2, cc); Gui.drawRect(width - 2, 0, width, L, cc);
        Gui.drawRect(0, height - 2, L, height, cc); Gui.drawRect(0, height - L, 2, height, cc);
        Gui.drawRect(width - L, height - 2, width, height, cc); Gui.drawRect(width - 2, height - L, width, height, cc);
        // little crosshair + label in the exact middle
        Gui.drawRect(cx - 6, cy, cx + 7, cy + 1, cc);
        Gui.drawRect(cx, cy - 6, cx + 1, cy + 7, cc);
        UIFont lf = UIFont.get(6);
        lf.drawCentered("MIDDLE", cx, 4, 0xB0FFFFFF, false);
        // active snap lines
        if (snapX >= 0) Gui.drawRect(snapX, 0, snapX + 1, height, Ui.ACCENT);
        if (snapY >= 0) Gui.drawRect(0, snapY, width, snapY + 1, Ui.ACCENT);
    }

    private void drawX(int x, int y) {
        // two thin diagonal lines made from small squares
        for (int i = 0; i < 5; i++) {
            Gui.drawRect(x + 4 + i, y + 4 + i, x + 5 + i, y + 5 + i, 0xFFFFFFFF);
            Gui.drawRect(x + 8 - i, y + 4 + i, x + 9 - i, y + 5 + i, 0xFFFFFFFF);
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        super.mouseClicked(mx, my, btn);
        if (btn == 1) {                    // right-click a scoreboard line = change how it lines up
            Elements.ScoreboardHud sb = sbUnder(mx, my);
            if (sb != null) {
                undo.mark(null);
                ScaledResolution sr0 = new ScaledResolution(mc);
                int[] b0 = Hud.bounds(sb, sr0);
                sb.cycleAlign(sb.lineAt((mx - b0[0]) / sb.scale(), (my - b0[1]) / sb.scale()));
            }
            return;
        }
        if (btn != 0) return;
        int[] gr = gearR();
        if (Ui.in(mx, my, gr[0], gr[1], gr[2], gr[3])) {
            Settings.save();
            mc.displayGuiScreen(new ModMenu(settingsTarget()));
            return;
        }
        undo.mark(null);
        ScaledResolution sr = new ScaledResolution(mc);
        // scoreboard lines: their own X, or drag one line (hold Ctrl to move the whole scoreboard instead)
        Elements.ScoreboardHud sbl = sbUnder(mx, my);
        if (sbl != null) {
            int[] b0 = Hud.bounds(sbl, sr);
            int li = sbl.lineAt((mx - b0[0]) / sbl.scale(), (my - b0[1]) / sbl.scale());
            int[] lr = lineRect(sbl, li, sr);
            if (lr != null && Ui.in(mx, my, lr[0] + lr[2] + 3, lr[1] - 1, 10, 10)) {
                sbl.hideLine(li, !sbl.lineHidden(li));
                return;
            }
            if (!isCtrlKeyDown()) {
                dragLine = li;
                dragBoard = sbl;
                lastMx = mx;
                lastMy = my;
                return;
            }
        }
        HudElement el = under(mx, my);
        if (el == null) return;
        int[] x = xBtn(el, sr);
        if (Ui.in(mx, my, x[0], x[1], x[2], x[3])) {     // red X
            el.setOn(false);
            return;
        }
        int[] b = Hud.bounds(el, sr);
        drag = el;
        lastSel = el;
        dx = mx - b[0];
        dy = my - b[1];
    }

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long time) {
        if (dragLine != -2 && dragBoard != null) {
            float s = dragBoard.scale();
            dragBoard.moveLine(dragLine, (mx - lastMx) / s, (my - lastMy) / s);
            lastMx = mx;
            lastMy = my;
            return;
        }
        if (drag == null) return;
        ScaledResolution sr = new ScaledResolution(mc);
        int[] b = Hud.bounds(drag, sr);
        int px = mx - dx;
        int py = my - dy;
        snapX = -1; snapY = -1;
        if (!isShiftKeyDown() && !altDown()) {         // hold Shift or Alt to move freely with no snapping
            int bw = Math.max(b[2], 12), bh = Math.max(b[3], 10);
            List<Integer> tx = new ArrayList<Integer>(), ty = new ArrayList<Integer>();
            tx.add(0); tx.add(width / 2); tx.add(width - 1);
            ty.add(0); ty.add(height / 2); ty.add(height - 1);
            for (HudElement o : Registry.HUDS) {       // line up with the other pieces too
                if (o == drag || !o.isOn()) continue;
                int[] ob = Hud.bounds(o, sr);
                int ow = Math.max(ob[2], 12), oh = Math.max(ob[3], 10);
                tx.add(ob[0]); tx.add(ob[0] + ow / 2); tx.add(ob[0] + ow);
                ty.add(ob[1]); ty.add(ob[1] + oh / 2); ty.add(ob[1] + oh);
            }
            int[] cxs = {px, px + bw / 2, px + bw - 1}, cys = {py, py + bh / 2, py + bh - 1};
            int bestX = 6, bestY = 6, shX = 0, shY = 0;
            for (int c : cxs) for (int t : tx) { int d = Math.abs(c - t); if (d < bestX) { bestX = d; shX = t - c; snapX = t; } }
            for (int c : cys) for (int t : ty) { int d = Math.abs(c - t); if (d < bestY) { bestY = d; shY = t - c; snapY = t; } }
            px += shX;
            py += shY;
        }
        float fx = (px + (drag.rightAnchor ? b[2] : 0)) / (float) sr.getScaledWidth();
        float fy = py / (float) sr.getScaledHeight();
        fx = Math.max(0f, Math.min(1f, fx));
        fy = Math.max(0f, Math.min(1f, fy));
        Settings.set(drag.id + ".x", fx);
        Settings.set(drag.id + ".y", fy);
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        drag = null;
        dragLine = -2;
        dragBoard = null;
        snapX = -1;
        snapY = -1;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) return;
        int mx = Mouse.getEventX() * width / mc.displayWidth;
        int my = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        HudElement el = under(mx, my);
        if (el == null) return;
        undo.mark(el);
        float s = el.scale() + (wheel > 0 ? 0.1f : -0.1f);
        s = Math.max(0.5f, Math.min(3.0f, Math.round(s * 10f) / 10f));
        Settings.set(el.id + ".scale", s);
    }

    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (code == Keyboard.KEY_ESCAPE) {
            Settings.save();
            mc.displayGuiScreen(new ModMenu(focus));   // back to the menu, same page
            return;
        }
        if (isCtrlKeyDown() && (code == Keyboard.KEY_Z || code == Keyboard.KEY_Y)) {
            drag = null;
            dragLine = -2;
            boolean redo = code == Keyboard.KEY_Y || isShiftKeyDown(), did = redo ? undo.redo() : undo.undo();
            undoMsg = did ? (redo ? "Done again" : "Undone") : redo ? "Nothing to do again" : "Nothing to undo";
            undoUntil = System.currentTimeMillis() + 1200L;
            return;
        }
        if (code == Keyboard.KEY_BACK || code == Keyboard.KEY_DELETE) {     // remove the one you point at
            int mx = Mouse.getX() * width / mc.displayWidth;
            int my = height - Mouse.getY() * height / mc.displayHeight - 1;
            undo.mark(null);
            Elements.ScoreboardHud sbk = sbUnder(mx, my);
            if (sbk != null) {            // only that line goes away
                ScaledResolution sr1 = new ScaledResolution(mc);
                int[] b1 = Hud.bounds(sbk, sr1);
                int li = sbk.lineAt((mx - b1[0]) / sbk.scale(), (my - b1[1]) / sbk.scale());
                sbk.hideLine(li, !sbk.lineHidden(li));
                return;
            }
            HudElement el = under(mx, my);
            if (el == null) el = focus;
            if (el != null) el.setOn(false);
            return;
        }
        super.keyTyped(c, code);
    }

    @Override
    public void onGuiClosed() {
        Settings.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
