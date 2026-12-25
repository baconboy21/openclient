package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.Keyboard;

/** Pick a look for the whole HUD. */
public class HudThemeScreen extends CanvasScreen {
    private static final float W = 700, H = 420;

    public HudThemeScreen(net.minecraft.client.gui.screens.Screen parent) { super(parent); }

    @Override protected float side() { return 0f; }
    private float x() { return x0 + (PW - W) / 2f; }
    private float y() { return y0 + (PH - H) / 2f; }
    private float[] cell(int i) { float w = (W - 48 - 30) / 4f; return new float[]{x() + 24 + (i % 4) * (w + 10), y() + 66 + (i / 4) * 98, w, 90}; }
    private float[] done() { return new float[]{x() + W - 24 - 90, y() + H - 40, 90, 24}; }
    private float[] undo() { return new float[]{x() + W - 24 - 90 - 78, y() + H - 40, 70, 24}; }
    private float[] follow() { return new float[]{x() + 24, y() + H - 38, 230, 20}; }

    @Override
    protected void window() {
        if (Theme.glass) { Theme.panel(x(), y(), W, H, 16); return; }
        for (int g = 5; g >= 1; g--) Ui.round(x() - g * 1.6f, y() - g * 1.6f + 2, W + g * 3.2f, H + g * 3.2f, 12 + g * 1.6f, 0x0A000000);
        Ui.round(x(), y(), W, H, 12, Theme.BG);
    }

    private void sample(float[] b, HudThemes.Look l) {
        float px = b[0] + 5, py = b[1] + 5, pw = b[2] - 10, ph = b[3] - 28;
        Ui.round(px, py, pw, ph, 6, 0xFF5E7B4C);                                              // a bit of grass and sky behind it, like in a game
        Ui.round(px, py, pw, ph * 0.55f, 6, 0xFF8DB4F0);
        int bg = l == null ? 0x70000000 : (Math.round(l.alpha * 255f) << 24) | l.bg, text = l == null ? 0xFFFFFFFF : 0xFF000000 | l.text;
        box(px + 7, py + 7, 62, 15, bg, l); f.midCenter("240 FPS", px + 38, py + 7, 15, text);
        box(px + 7, py + 26, 62, 15, bg, l); f.midCenter("12 CPS", px + 38, py + 26, 15, text);
        float kx = px + pw - 58;
        for (int i = 0; i < 4; i++) {
            float x = kx + (i == 0 ? 17 : (i - 1) * 17), y = py + (i == 0 ? 7 : 24);
            boolean on = i == 0;
            box(x, y, 15, 15, on ? l == null ? 0xFFFFFFFF : 0xFF000000 | l.accent : bg, l);
            f.midCenter(new String[]{"W", "A", "S", "D"}[i], x + 7.5f, y, 15, on ? l == null ? 0xFF000000 : 0xFF000000 | l.bg : text);
        }
    }

    private static void box(float x, float y, float w, float h, int bg, HudThemes.Look l) {
        if (l != null) Ui.round(x - 0.8f, y - 0.8f, w + 1.6f, h + 1.6f, 3.8f, 0xFF000000 | l.border);
        if (l != null) Ui.round(x, y, w, h, 3f, 0xFF000000 | Theme.mix(0xFF7C9C9E, 0xFF000000 | l.bg, l.alpha) & 0xFFFFFF);
        if (l == null || (bg >>> 24) == 255) Ui.round(x, y, w, h, l == null ? 0f : 3f, bg);
    }

    @Override
    protected void content() {
        big.draw("HUD Themes", x() + 24, y() + 22, Theme.TITLE, false);
        f.draw(GlassHud.on("hud") ? "Glass Everywhere is on: your HUD keeps its glass boxes and only the text and borders change." : "One click changes your whole HUD. Places and sizes stay the same.", x() + 24, y() + 44, Theme.MUTED, false);
        String now = HudThemes.current();
        for (int i = 0; i < 11; i++) {
            float[] b = cell(i);
            HudThemes.Look l = i == 0 ? null : i == 10 ? HudThemes.outfit() : HudThemes.ALL[i - 1];
            card(b, i == 0 ? now.isEmpty() : i < 10 && l.name.equals(now));
            sample(b, l);
            f.midCenter(i == 0 ? "Normal" : i == 10 ? "Match my outfit" : l.name, b[0] + b[2] / 2f, b[1] + b[3] - 22, 20, Theme.TEXT);
            if (i == 10 && l == null && hot(b)) tip = "Put on wings or an aura first";
        }
        float[] g = follow();
        toggle(g[0], g[1] + 3, Registry.hudThemes.getB("follow"));
        f.mid("Always match my outfit", g[0] + 34, g[1], g[3], Theme.TEXT);
        if (HudThemes.canUndo()) button("Undo", undo(), false);
        button("Done", done(), true);
    }

    @Override
    protected void click(int btn) {
        if (btn != 0) return;
        if (hot(done())) { sound(); mc.displayGuiScreen(parent); return; }
        if (HudThemes.canUndo() && hot(undo())) { sound(); HudThemes.undo(); return; }
        if (hot(follow())) { sound(); Registry.hudThemes.setOpt(Registry.hudThemes.opt("follow"), !Registry.hudThemes.getB("follow")); return; }
        for (int i = 0; i < 11; i++) if (hot(cell(i))) {
            HudThemes.Look l = i == 0 ? null : i == 10 ? HudThemes.outfit() : HudThemes.ALL[i - 1];
            if (i == 10 && l == null) return;
            if (i != 10) Registry.hudThemes.setOpt(Registry.hudThemes.opt("follow"), false);          // you picked one yourself
            if (i == 0) HudThemes.normal(); else HudThemes.use(l, true);
            sound();
        }
    }

    @Override protected void keyTyped(char c, int code) { if (code == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent); }
}
