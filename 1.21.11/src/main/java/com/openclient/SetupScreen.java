package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.Keyboard;
import com.openclient.compat.GL11;

/** Shown once, the very first time: menu style, first outfit, effects quality, what it costs in FPS, and the keys to remember. Every step can be skipped. */
public class SetupScreen extends CanvasScreen {
    private static final float W = 600, H = 392;
    private static final int LAST = 5;
    private int step = 0, picked = 0;                        // picked: 0 = none, 1..8 = a set, 9 = random

    public SetupScreen() { this(null); if (still()) box = 0f; else hello(); }
    public SetupScreen(net.minecraft.client.gui.screens.Screen parent) { super(parent); }

    private FpsCost test = null;
    private static final int[] FPS = {60, 144, 240, 500};

    @Override
    public void drawScreen(int a, int b, float pt) {
        long now = System.currentTimeMillis();
        float dt = last == 0L ? 0f : Math.min(50L, now - last) / 1000f;                   // a slow frame never makes it jump
        last = now;
        if (state == INTRO) { intro(dt); return; }
        if (state == OUTRO) { outro(dt); return; }
        if (from >= 0) {                                       // the old page once more: it fades out under the new one
            int to = step; step = from; from = -1;
            super.drawScreen(-1, -1, pt);
            Fade.grab();
            step = to;
        }
        if (turn < 1f) turn = Math.min(1f, turn + dt / 0.32f);
        if (finish) { box = Math.max(0f, box - dt / 0.35f); if (box <= 0f) { state = OUTRO; clock = 0f; finish = false; outro(0f); return; } }
        else if (box < 1f) box = Math.min(1f, box + dt / 0.55f);
        if (step == 4 && turn >= 1f) {
            if (test == null) test = new FpsCost();
            test.step(mc);
        }
        if (box < 1f) { Ui.backdrop(width, height); Fade.grab(); }
        super.drawScreen(a, b, pt);
        if (box < 1f) Fade.cover(width, height, 1f - soft(box));
        else if (turn < 1f) Fade.cover(width, height, 1f - soft(Math.min(1f, turn * 1.5f)));
        if (leaving) { leaving = false; Fade.intoNext(); gone = true; }
    }

    // =================================================================== the way in, from page to page, and out

    private static final int INTRO = 0, PAGES = 1, OUTRO = 2;
    private int state = PAGES, from = -1, way = 1, warm = 0;
    private float clock = 0f, turn = 1f, box = 1f;              // turn: 0 to 1 while a new page slides in, box: 0 to 1 while the window comes up
    private long last = 0L;
    private boolean leaving = false, gone = false, fresh = false, finish = false;     // finish: the window goes away, then the ending

    private static float soft(float q) { q = Math.max(0f, Math.min(1f, q)); return q * q * (3f - 2f * q); }
    private static float out(float q) { q = 1f - Math.max(0f, Math.min(1f, q)); return 1f - q * q * q; }
    private static boolean still() { return Registry.reduceMotion != null && Registry.reduceMotion.isOn(); }

    /** Very first start: say hello before anything asks you something. */
    private void hello() {
        fresh = true;
        state = INTRO;
        box = 0f;
    }

    private void pages() { state = PAGES; box = 0f; last = 0L; }

    private String name() { return mc.getSession() == null ? "" : mc.getSession().getUsername(); }

    /** You fly around while the pictures of the next pages load. */
    private void intro(float dt) {
        clock += dt;
        warmUp();
        boolean ready = warm > 10 && (OpenMainMenu.skinCame || clock > 4.6f);
        float done = Math.min(ready ? 1f : 0.94f, clock / 3f);
        shown += (done - shown) * Math.min(1f, dt * 9f);
        if (ready && clock > 3.3f && ending < 0f) ending = 0f;
        if (ending >= 0f) ending += dt / 0.45f;
        LoadScreen.see = Math.min(soft(clock / 0.8f), 1f - soft(ending));
        OpenMainMenu.plain = true;
        try { LoadScreen.paint(mc, width, height, ending >= 0f ? 1f : Math.min(1f, shown * 1.01f), "Welcome, " + name() + "!", "Getting things ready for you... press any key to skip", 0); } finally { LoadScreen.see = 1f; OpenMainMenu.plain = false; }
        if (ending >= 1f) pages();
    }
    private float shown = 0f, ending = -1f;

    /** Draws one picture of the next pages behind the sky, so nothing pops in later. */
    private void warmUp() {
        if (clock < 0.9f || warm > 10) return;
        int i = warm++;
        try {
            if (i < 2) { GlStateManager.enableTexture2D(); SkyPic.layoutPicture(i, 0, 0, 64, 36); }
            else {
                Outfits.pretend(i == 2 ? new Outfits.Outfit() : Outfits.SETS.get(i - 3));
                try { you(width / 2f, height / 2f, 20f, 14f); } finally { Outfits.pretend(null); }
            }
        } catch (Throwable t) { Knives.logOnce("setup pictures", t); }
    }

    /** "You're all set!", then the title screen comes in. */
    private void outro(float dt) {
        clock += dt;
        Ui.backdrop(width, height);
        Fade.grab();
        float k = Math.max(0.6f, Math.min(1.7f, Math.min(width / 960f, height / 540f))), pop = 0.7f + 0.3f * out(clock / 0.45f), s = 58 * k * pop, cy = height * 0.40f;
        Ui.fadeV(0, height * 0.2f, width, height * 0.3f, 0x0004070F, 0x7004070F);
        Ui.fadeV(0, height * 0.5f, width, height * 0.3f, 0x7004070F, 0x0004070F);
        Ui.round(width / 2f - s / 2f, cy - s / 2f, s, s, s / 2f, 0xFF22C55E);
        check(width / 2f, cy, s * 0.24f, clock < 0.2f ? 0f : out((clock - 0.2f) / 0.35f));
        UIFont a = UIFont.get(Math.max(12, Math.round(24 * k))), b = UIFont.get(Math.max(8, Math.round(11 * k)));
        a.drawCentered("You're all set!", width / 2f, cy + 46 * k, 0xFFFFFFFF, true);
        b.drawCentered("Have fun, " + name() + ".", width / 2f, cy + 46 * k + a.height() + 9 * k, 0xFFE3EAF8, true);
        Fade.cover(width, height, 1f - soft(clock / 0.35f));
        if (clock > 1.7f && !gone) { Fade.intoNext(); gone = true; }
    }

    private static void check(float x, float y, float r, float q) {
        if (q <= 0f) return;
        float[][] p = {{-1f, 0.05f}, {-0.28f, 0.75f}, {1.05f, -0.7f}};
        GlStateManager.disableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        float l = q * 2.4f;                                     // the short part first, then the long one
        stroke(x + p[0][0] * r, y + p[0][1] * r, x + p[1][0] * r, y + p[1][1] * r, Math.min(1f, l), r * 0.17f);
        if (l > 1f) stroke(x + p[1][0] * r, y + p[1][1] * r, x + p[2][0] * r, y + p[2][1] * r, Math.min(1f, (l - 1f) / 1.4f), r * 0.17f);
        GlStateManager.enableTexture2D();
    }

    private static void stroke(float x0, float y0, float x1, float y1, float q, float w) {
        x1 = x0 + (x1 - x0) * q; y1 = y0 + (y1 - y0) * q;
        for (int i = 0; i <= 24; i++) {
            float x = x0 + (x1 - x0) * i / 24f, y = y0 + (y1 - y0) * i / 24f;
            Ui.round(x - w, y - w, w * 2, w * 2, w, 0xFFFFFFFF);
        }
    }

    /** Leaving happens between two frames, never while drawing. */
    @Override
    public void updateScreen() {
        super.updateScreen();
        if (gone) { gone = false; close(); }
    }

    private void go(int to) {
        way = to > step ? 1 : -1;
        if (!still()) { from = step; turn = 0f; }
        step = to;
    }

    @Override protected void clip(float cx, float cy, float w, float h) {
        float l = Math.max(cx, x()), r = Math.min(cx + w, x() + W);
        super.clip(l, cy, Math.max(0f, r - l), h);
    }
    @Override protected void unclip() { if (turn < 1f && inPage) clip(x(), y(), W, H); else super.unclip(); }
    private boolean inPage = false;

    @Override public void onGuiClosed() { if (test != null) test.close(); super.onGuiClosed(); }

    private float[] row(int q) { return new float[]{in(), y() + 108 + q * 44, iw(), 38}; }
    private float[] again() { return new float[]{in() + iw() - 92, y() + 252, 92, 22}; }

    private void costs() {
        head("What do cosmetics cost on your PC?", "A real test: your PC draws you with wings, hat, aura, trail and pet on.");
        if (test == null || !test.done()) {
            float p = test == null ? 0f : test.progress(), w = 260, bx = in() + (iw() - w) / 2f, by = y() + 176;
            f.center("Testing your PC...", in() + iw() / 2f, by - 20, Theme.TEXT);
            Ui.round(bx, by, w, 6, 3, Theme.PILL_OFF);
            Ui.round(bx, by, Math.max(6, w * p), 6, 3, Ui.ACCENT);
            return;
        }
        if (test.failed) {
            f.center("The test does not work with Fast Render on.", in() + iw() / 2f, y() + 160, Theme.TEXT);
            f.center("Leave effects quality on Auto: it turns effects down by itself when your FPS drops.", in() + iw() / 2f, y() + 180, Theme.MUTED);
            return;
        }
        float col = (iw() - 150) / 4f;
        f.draw("If you have", in() + 14, y() + 88, Theme.MUTED, false);
        for (int i = 0; i < 4; i++) f.center(FPS[i] + " FPS", in() + 150 + col * (i + 0.5f), y() + 88, Theme.MUTED);
        String[] n = {"Low", "Medium", "High"};
        int now = Registry.cosmetics.getI("quality");
        for (int q = 0; q < 3; q++) {
            float[] b = row(q);
            card(b, now == q);
            f.mid(n[q], b[0] + 14, b[1], b[3], Theme.TEXT);
            for (int i = 0; i < 4; i++) {
                int a = test.after(FPS[i], q);
                float lost = 1f - a / (float) FPS[i];
                float px = in() + 150 + col * (i + 0.5f);
                Ui.round(px - 24, b[1] + 10, 48, b[3] - 20, (b[3] - 20) / 2f, lost < 0.08f ? 0xFF15803D : lost < 0.22f ? 0xFFB45309 : 0xFFB91C1C);
                f.midCenter("" + a, px, b[1], b[3], 0xFFFFFFFF);
            }
        }
        float l = 1f - test.after(144, 2) / 144f, m = 1f - test.after(144, 0) / 144f;
        f.draw(l < 0.08f ? "Your PC is strong enough for High." : m < 0.12f ? "Pick Low or Auto for the most FPS." : "Cosmetics are heavy on this PC. Use only a few, or none.", in() + 2, y() + 254, Theme.TEXT, false);
        f.draw("This is with everything on in F5. In first person you lose less. Click a row to pick it" + (now == 3 ? ", or stay on Auto." : "."), in() + 2, y() + 276, Theme.MUTED, false);
        f.draw("It is an estimate: other players, maps and shaders change your FPS too.", in() + 2, y() + 294, Theme.MUTED, false);
        button("Test again", again(), false);
    }

    @Override protected float side() { return 0f; }
    private float x() { return x0 + (PW - W) / 2f; }
    private float y() { return y0 + (PH - H) / 2f + (box < 1f ? (1f - out(box)) * 46f : 0f); }
    private float in() { return x() + 26 + (turn < 1f ? way * (1f - out(turn)) * 110f : 0f); }
    private float iw() { return W - 52; }
    private float[] next() { return new float[]{x() + W - 26 - 96, y() + H - 44, 96, 24}; }
    private float[] skip() { return new float[]{x() + 26, y() + H - 44, 70, 24}; }
    private float[] backBtn() { return new float[]{x() + W - 26 - 96 - 66, y() + H - 44, 58, 24}; }
    private float[] style(int i) { float w = (iw() - 24) / 3f; return new float[]{in() + i * (w + 12), y() + 78, w, 146}; }
    private float[] glassRow() { return new float[]{in(), y() + 242, iw(), 40}; }
    private float[] menuBox(int i) { float w = (iw() - 14) / 2f; return new float[]{in() + i * (w + 14), y() + 78, w, (w - 16) * 9f / 16f + 52}; }
    private float[] fit(int i) { float w = (iw() - 32) / 5f; return new float[]{in() + (i % 5) * (w + 8), y() + 74 + (i / 5) * 132, w, 124}; }
    private float[] qual(int i) { float w = (iw() - 12) / 2f; return new float[]{in() + (i % 2) * (w + 12), y() + 78 + (i / 2) * 74, w, 64}; }

    @Override
    protected void window() {
        if (Theme.glass) { Theme.panel(x(), y(), W, H, 16); return; }
        for (int g = 5; g >= 1; g--) Ui.round(x() - g * 1.6f, y() - g * 1.6f + 2, W + g * 3.2f, H + g * 3.2f, 12 + g * 1.6f, 0x0A000000);
        Ui.round(x(), y(), W, H, 12, Theme.BG);
    }

    private void head(String a, String b) {
        big.draw(a, in(), y() + 26, Theme.TITLE, false);
        f.draw(b, in(), y() + 50, Theme.MUTED, false);
    }

    @Override
    protected void content() {
        inPage = true;
        if (turn < 1f) clip(x(), y(), W, H);
        if (step == 0) {
            head("Welcome to OpenClient!", "Pick how your menu looks. You can change it later in Themes.");
            String[] n = {"Classic", "Classic dark", "Polyglass"}, d = {"White and blue", "Dark blue", "See-through glass"};
            for (int i = 0; i < 3; i++) {
                float[] b = style(i);
                card(b, Theme.mode() == i);
                float px = b[0] + 8, py = b[1] + 8, pw = b[2] - 16, ph = 86;
                int bg = i == 0 ? 0xFF6E95FF : i == 1 ? 0xFF0A1230 : 0xFFE79BC8, body = i == 0 ? 0xFFFFFFFF : i == 1 ? 0xFF161D33 : 0x66FFFFFF, cell = i == 0 ? 0xFFDDE6FA : i == 1 ? 0xFF27304E : 0x66FFFFFF;
                Ui.round(px, py, pw, ph, 6, bg);
                if (i == 2) { Ui.roundBottom(px, py + ph * 0.6f, pw, ph * 0.4f, 6, 0xFF8FC777); Ui.round(px + 12, py + 10, 50, 12, 6, 0x80FFFFFF); }
                float mx0 = px + pw / 2f - 48, my0 = py + 10;
                Ui.round(mx0, my0, 96, ph - 20, 5, body);
                Ui.round(mx0 + 5, my0 + 5, 18, ph - 30, 3, cell);
                for (int k = 0; k < 4; k++) Ui.round(mx0 + 28 + (k % 2) * 33, my0 + 5 + (k / 2) * 29, 29, 25, 3, k == 1 ? Ui.ACCENT : cell);
                f.draw(n[i], b[0] + 10, b[1] + 104, Theme.TEXT, false);
                f.draw(d[i], b[0] + 10, b[1] + 122, Theme.MUTED, false);
            }
            float[] g = glassRow();
            card(g, false);
            f.draw("Glass everywhere", g[0] + 12, g[1] + 9, Theme.TEXT, false);
            f.draw("Also use glass on your HUD, hotbar, chat and inventory", g[0] + 12, g[1] + 24, Theme.MUTED, false);
            toggle(g[0] + g[2] - 38, g[1] + 13, Registry.glassHud.isOnSelf());
        } else if (step == 1) {
            head("Pick your main menu", "The first thing you see when you start the game. You can change it later in Themes.");
            String[] n = {"New", "Classic"}, d = {"Painted skies, buttons on the left", "Blue and white, buttons in the middle"};
            for (int i = 0; i < 2; i++) {
                float[] b = menuBox(i);
                card(b, OpenMainMenu.classic() == (i == 1));
                SkyPic.layoutPicture(i, b[0] + 8, b[1] + 8, b[2] - 16, (b[2] - 16) * 9f / 16f);
                f.draw(n[i], b[0] + 10, b[1] + b[3] - 34, Theme.TEXT, false);
                f.draw(d[i], b[0] + 10, b[1] + b[3] - 18, Theme.MUTED, false);
            }
        } else if (step == 2) {
            head("Pick your first outfit", "Wings, hat or mask, weapon and aura in one click. Only you can see it.");
            for (int i = 0; i < 10; i++) {
                float[] b = fit(i);
                card(b, picked == i);
                Ui.round(b[0] + 3, b[1] + 3, b[2] - 6, b[3] - 27, 7, 0xFF161D33);
                if (i == 9) { big.center("?", b[0] + b[2] / 2f, b[1] + 42, 0xFFFFFFFF); }
                else {
                    clip(b[0] + 3, b[1] + 3, b[2] - 6, b[3] - 27);
                    Outfits.pretend(i == 0 ? new Outfits.Outfit() : Outfits.SETS.get(i - 1));
                    try { you(b[0] + b[2] / 2f, b[1] + b[3] - 32, 36f, hot(b) ? (System.currentTimeMillis() % 6000L) / 6000f * 360f : 14f); } finally { Outfits.pretend(null); }
                    unclip();
                }
                f.midCenter(i == 0 ? "None" : i == 9 ? "Random" : Outfits.SETS.get(i - 1).name, b[0] + b[2] / 2f, b[1] + b[3] - 23, 22, Theme.TEXT);
            }
        } else if (step == 3) {
            head("How strong is your PC?", "This sets your effects quality. Auto is best if you are not sure.");
            String[] n = {"Auto", "Low", "Medium", "High"}, d = {"Turns effects down when your FPS drops", "Most FPS, fewer particles, no glow", "A good mix of both", "Everything on, for strong PCs"}, ic = {"sparkle", "gauge", "sliders", "bolt"};
            int[] q = {3, 0, 1, 2};
            for (int i = 0; i < 4; i++) {
                float[] b = qual(i);
                card(b, Registry.cosmetics.getI("quality") == q[i]);
                Icons.draw(Icons.named(ic[i]), Math.round(b[0] + 16), Math.round(b[1] + b[3] / 2f - 9), 18, Theme.glass ? 0xFFFFFFFF : Ui.ACCENT);
                f.draw(n[i], b[0] + 48, b[1] + 19, Theme.TEXT, false);
                f.draw(f.fit(d[i], b[2] - 56), b[0] + 48, b[1] + 37, Theme.MUTED, false);
            }
            float[] b = {in(), y() + 78 + 148, iw(), 44};
            card(b, false);
            Ui.round(b[0] + 14, b[1] + 13, 18, 18, 9, 0xFF22C55E);
            Icons.draw(Icons.named("bolt"), Math.round(b[0] + 18), Math.round(b[1] + 17), 10, 0xFFFFFFFF);
            f.draw("FPS boost is on", b[0] + 42, b[1] + 11, Theme.TEXT, false);
            f.draw("Always turned on for you, no matter what you pick", b[0] + 42, b[1] + 27, Theme.MUTED, false);
        } else if (step == 4) {
            costs();
        } else {
            head("You are ready!", "These are the keys to remember. You can change them in the menu.");
            String[][] k = {{"Open the mod menu", Keys.name(OpenClient.keyOf(OpenClient.menuKey))}, {"Inspect your weapon", Keys.name(Registry.customSword.getI("key"))},
                    {"Hide or show all cosmetics", Keys.name(Registry.cosmetics.getI("hide"))}, {"Emote wheel (when Emotes is on)", Keys.name(Registry.emotes.getI("emotekey"))}};
            for (int i = 0; i < k.length; i++) {
                float ry = y() + 78 + i * 46;
                card(new float[]{in(), ry, iw(), 38}, false);
                f.mid(k[i][0], in() + 14, ry, 38, Theme.TEXT);
                String s = nice(k[i][1]);
                float w = Math.max(28, f.w(s) + 18);
                Ui.round(in() + iw() - 12 - w, ry + 8, w, 22, 5, Theme.FIELD_HOT);
                f.midCenter(s, in() + iw() - 12 - w / 2f, ry + 8, 22, Theme.TEXT);
            }
        }
        // ---- the bottom row
        inPage = false;
        unclip();
        if (step < LAST) f.mid("Skip setup", skip()[0], skip()[1], skip()[3], hot(skip()) ? Theme.TEXT : Theme.MUTED);
        for (int i = 0; i <= LAST; i++) Ui.round(x() + W / 2f - 40 + i * 14, y() + H - 35, 6, 6, 3, i == step ? (Theme.glass ? 0xFFFFFFFF : Ui.ACCENT) : Theme.PILL_OFF);
        if (step > 0) button("Back", backBtn(), false);
        button(step == LAST ? "Start playing" : "Next", next(), true);
    }

    private static String nice(String k) { return k.equals("RSHIFT") ? "Right Shift" : k.equals("LMENU") ? "Left Alt" : k; }

    private void done() {
        if (!fresh || mc.theWorld != null) { close(); return; }
        if (step == LAST && !still()) { finish = true; box = 0.999f; }
        else leaving = true;
    }

    private void close() {
        Settings.remove("ui.setup");
        Settings.save();
        mc.displayGuiScreen(parent != null ? parent : mc.theWorld == null ? OpenMainMenu.make() : null);
    }

    @Override
    protected void click(int btn) {
        if (state == INTRO) { if (clock > 0.4f && ending < 0f) ending = 0f; return; }
        if (btn != 0 || state != PAGES || box < 0.8f || turn < 0.6f || leaving || gone || finish) return;
        if (hot(next())) { sound(); if (step == LAST) done(); else go(step + 1); return; }
        if (step < LAST && hot(skip())) { sound(); done(); return; }
        if (step > 0 && hot(backBtn())) { sound(); go(step - 1); return; }
        if (step == 0) {
            for (int i = 0; i < 3; i++) if (hot(style(i))) { Theme.mode(i); sound(); }
            if (hot(glassRow())) { Registry.glassHud.setOn(!Registry.glassHud.isOnSelf()); sound(); }
        } else if (step == 1) {
            for (int i = 0; i < 2; i++) if (hot(menuBox(i))) { OpenMainMenu.layout(i); sound(); }
        } else if (step == 2) {
            for (int i = 0; i < 10; i++) if (hot(fit(i))) {
                picked = i;
                if (i == 0) Outfits.nothing(); else if (i == 9) Outfits.random(); else Outfits.wear(Outfits.SETS.get(i - 1), true);
                sound();
            }
        } else if (step == 3) {
            int[] q = {3, 0, 1, 2};
            for (int i = 0; i < 4; i++) if (hot(qual(i))) { Registry.cosmetics.setOpt(Registry.cosmetics.opt("quality"), q[i]); sound(); }
        } else if (step == 4 && test != null && test.done() && !test.failed) {
            if (hot(again())) { test = null; sound(); return; }
            for (int q = 0; q < 3; q++) if (hot(row(q))) { Registry.cosmetics.setOpt(Registry.cosmetics.opt("quality"), q); sound(); }
        }
    }

    @Override protected void keyTyped(char c, int code) {
        if (state == INTRO) { if (clock > 0.4f && ending < 0f) ending = 0f; return; }
        if (code == Keyboard.KEY_ESCAPE && state == PAGES && !leaving && !gone && !finish) done();
    }
}
