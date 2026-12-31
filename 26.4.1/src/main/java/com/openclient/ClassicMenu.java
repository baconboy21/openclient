package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.compat.Gui;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.GL11;

/** The first OpenClient title screen: a blue and white gradient with the title and buttons in the middle. Everything else works like the new one. */
public class ClassicMenu extends OpenMainMenu {
    static int plain() { return Theme.dark ? 0xE6141A2C : 0xEFFFFFFF; }

    @Override int topY() { return height / 2 - (OpenClient.DISCORD.length() > 0 ? 68 : 52); }
    @Override int charX() { return (int) (width * 0.86f); }
    @Override int feetY() { return (int) (height * 0.90f); }
    @Override float midX() { return width / 2f; }
    @Override float midY() { return topY() + 50f; }
    @Override int fill() { return plain(); }
    @Override int edge() { return 0; }
    @Override int ink() { return Theme.TITLE; }
    @Override int hintGap() { return 6; }
    @Override int hintColor() { return Theme.dark ? 0xFF8A94AD : 0xFF4A5A80; }
    @Override int[] skyBox() { return new int[]{-9, -9, 0, 0}; }
    @Override void shade() {}
    @Override void shadow(float cx, float cy) {}

    private static final class OldButton extends FlatButton {
        OldButton(int id, int x, int y, int w, int h, String text, boolean accent, String ckey) { super(id, x, y, w, h, text, accent, ckey, "", 1f); }

        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            boolean anim = k < 1f;
            float ccx = xPosition + width / 2f, ccy = yPosition + height / 2f;
            if (anim) {   // springs out of the middle of the button column
                float sp = OpenMainMenu.elastic(k);
                GlStateManager.pushMatrix();
                GlStateManager.translate(ox + (ccx - ox) * sp, oy + (ccy - oy) * sp, 0f);
                GlStateManager.scale(sp, sp, 1f);
                GlStateManager.translate(-ccx, -ccy, 0f);
            }
            hovered = !anim && Ui.in(mx, my, xPosition, yPosition, width, height);
            int base = accent ? bc(ckey, Ui.ACCENT) : bc(ckey, plain());
            int bg;
            if (accent) bg = hovered ? (Settings.getStr("menusky." + ckey, "").length() == 0 ? Ui.accentHot() : lighten(base, 0.18f)) : base;
            else bg = hovered ? (Theme.dark ? lighten(base, 0.08f) : darken(base, 0.05f) | 0xFF000000) : base;
            Ui.round(xPosition + 0.5f, yPosition + 1.5f, width, height, 6, 0x22000000);          // soft shadow
            Ui.round(xPosition, yPosition, width, height, 6, bg);
            if (hovered && !accent) Ui.round(xPosition, yPosition + height - 2, width, 2, 1, Ui.ACCENT);
            UIFont f = UIFont.get(9);
            f.drawCentered(displayString, xPosition + width / 2f, yPosition + (height - f.height()) / 2f, textOn(bg), false);
            if (anim) GlStateManager.popMatrix();
        }
    }

    @Override
    void addButtons() {
        int w = 200, h = 20, gap = 5;
        int x = width / 2 - w / 2;
        int y = topY();
        int half = (w - gap) / 2;
        buttonList.add(new OldButton(0, x, y, w, h, "Singleplayer", false, "btn_single"));
        buttonList.add(new OldButton(1, x, y + (h + gap), half, h, "Multiplayer", false, "btn_multi"));
        buttonList.add(new OldButton(5, x + half + gap, y + (h + gap), half, h, "Realms", false, "btn_multi"));
        if (srvShown()) {
            buttonList.add(new OldButton(2, x, y + 2 * (h + gap), half, h, srvName(), false, "btn_hyp"));
            buttonList.add(new OldButton(3, x + half + gap, y + 2 * (h + gap), half, h, "Mods", true, "btn_mods"));
        } else {
            buttonList.add(new OldButton(3, x, y + 2 * (h + gap), w, h, "Mods", true, "btn_mods"));
        }
        buttonList.add(new OldButton(4, x, y + 3 * (h + gap), w, h + 6, "Minecraft Settings", false, "btn_mcset"));
    }

    /** As wide as the buttons (200). In a small window a bit smaller, so it stays off your name in the corner. */
    private float logoW() { return topY() - 20f - UIFont.fitHeight("OPENCLIENT", 200f) >= 34f ? 200f : Math.max(110f, Math.min(200f, width - 300f)); }

    @Override
    void logoBox() {
        float lw = logoW(), th = UIFont.fitHeight("OPENCLIENT", lw);
        logo = LogoColor.get(mc, width / 2f - lw / 2f, Math.max(6f, topY() - 20f - th), lw, th, width, height);
    }

    @Override
    void title() {
        // the OPENCLIENT title above the buttons: exactly as wide as they are (200)
        float lw = logoW(), th = UIFont.fitHeight("OPENCLIENT", lw);
        float ty = Math.max(6f, topY() - 20f - th);      // tiny window: stay on the screen
        LogoColor.draw(width / 2f - lw / 2f, ty, lw, logo);
        UIFont tiny = UIFont.get(7, false);
        String ver = "OpenClient " + OpenClient.VERSION + "  |  Minecraft " + OpenClient.MC;
        tiny.draw(ver, 8, height - tiny.height() - 6, Theme.dark ? 0xAAFFFFFF : 0xCC24345C, false);
    }

    @Override void drawTopRight(int mx, int my) {
        int[] q = quitBox();
        boolean h = Ui.in(mx, my, q[0], q[1], q[2], q[3]);
        int qc = bc("btn_quit", plain());
        Ui.round(q[0], q[1], q[2], q[3], 6, h ? lighten(qc, 0.12f) : qc);
        Icons.draw(Icons.named("close"), q[0] + 3, q[1] + 3, 14, h ? 0xFFFF5A6A : textOn(qc));
    }

    // little pixel pictures (2 px per pixel): a Minecraft-style cape and a pair of wings
    private static final String[] CAPE_PX = {
            "LLLLLLLLLLLL",
            "LLLLLLLLLLLL",
            "CLLLLLLLLDDC",
            "CLLLLLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CCCCCCCCCCCC"};
    private static final int[] CAPE_COL = {'C', 0xFFFFFFFF, 'L', 0xFFF2F2F6, 'R', 0xFFD9D9E2, 'D', 0xFFBDBDCB};
    private static final String[] WING_PX = {
            "....KKKK...",
            "..KKWWWWKK.",
            ".KWWWWWWWWK",
            "KWWGWWGWWWK",
            "KWGWWGWWGWK",
            "KGWWGWWGWWK",
            "KWWGWWGWWK.",
            "KWGWKWGWK..",
            "KGW.KGW.K..",
            "KK..KK..K.."};
    private static final int[] WING_COL = {'K', 0xFF0E0E0E, 'W', 0xFFF2F2F2, 'G', 0xFFB4B4B4};

    private static int pxColor(int[] pal, char c) {
        for (int i = 0; i < pal.length; i += 2) if (pal[i] == c) return pal[i + 1];
        return 0;
    }

    /** Draws a pixel picture centered on (cx, cy); mirror = also draw its mirror image next to it (for wings). */
    private static void drawPx(String[] rows, int[] pal, boolean mirror, float cx, float cy, int cell) {
        int w = rows[0].length(), h = rows.length;
        int total = mirror ? w * 2 : w;
        float x0 = cx - total * cell / 2f, y0 = cy - h * cell / 2f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                char c = rows[y].charAt(x);
                if (c == '.') continue;
                int col = pxColor(pal, c);
                if (mirror) {
                    Ui.rect(Math.round(x0 + (w - 1 - x) * cell), Math.round(y0 + y * cell), cell, cell, col);
                    Ui.rect(Math.round(x0 + (w + x) * cell), Math.round(y0 + y * cell), cell, cell, col);
                } else {
                    Ui.rect(Math.round(x0 + x * cell), Math.round(y0 + y * cell), cell, cell, col);
                }
            }
        }
    }

    @Override int[] barBox(int i) {
        int s = 28, gap = 8, total = BAR.length * s + (BAR.length - 1) * gap;
        float mid = buttonList.isEmpty() ? width / 2f : buttonList.get(0).xPosition + buttonList.get(0).width / 2f;
        return new int[]{Math.round(mid - total / 2f) + i * (s + gap), height - 14 - s, s, s};
    }

    @Override void drawBottomBar(int mx, int my) {
        int hovered = -1;
        for (int i = 0; i < BAR.length; i++) {
            int[] b = barBox(i);
            boolean h = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
            if (h) hovered = i;
            int fc = bc(BAR_KEYS[i], Ui.ACCENT) | 0xFF000000;
            int fill = h ? lighten(fc, 0.14f) : fc;
            Ui.round(b[0] + 0.5f, b[1] + 1.5f, b[2], b[3], 7, 0x26000000);
            Ui.round(b[0], b[1], b[2], b[3], 7, fill);
            int col = textOn(fill);
            float cx = b[0] + b[2] / 2f, cy = b[1] + b[3] / 2f;
            if (i == 0) {
                if (col == 0xFFFFFFFF) drawPx(CAPE_PX, CAPE_COL, false, cx, cy, 1);
                else Icons.draw(Icons.named("cape"), Math.round(cx - 8), Math.round(cy - 8), 16, col);
            } else if (i == 1) {
                Icons.draw(Icons.named("palette"), Math.round(cx - 8), Math.round(cy - 8), 16, col);
            } else {             // a globe: ring, a vertical oval, and the equator
                int hole = fill;
                Ui.round(cx - 7, cy - 7, 14, 14, 7, col);
                Ui.round(cx - 6, cy - 6, 12, 12, 6, hole);
                Ui.round(cx - 3, cy - 6, 6, 12, 3, col);
                Ui.round(cx - 2, cy - 5, 4, 10, 2, hole);
                Ui.rect((int) (cx - 6), (int) cy, 12, 1, col);
                Ui.rect((int) cx, (int) (cy - 6), 1, 12, col);
            }
        }
        if (hovered >= 0) {      // label box above the hovered button: name + one line about it
            UIFont f = UIFont.get(9, true), sf = UIFont.get(8, false);
            int[] b = barBox(hovered);
            String name = BAR[hovered], sub = BAR_SUB[hovered];
            float tw = Math.max(f.width(name), sf.width(sub)) + 20, th = 14 + f.height() + sf.height();
            float tx = Math.max(6, Math.min(width - tw - 6, b[0] + b[2] / 2f - tw / 2f)), ty = b[1] - th - 6;
            Ui.round(tx - 1, ty - 1, tw + 2, th + 2, 8, Theme.LINE);
            Ui.round(tx, ty, tw, th, 7, Theme.dark ? 0xFF121826 : 0xFFFFFFFF);
            f.draw(name, tx + 10, ty + 6, Theme.TITLE, false);
            sf.draw(sub, tx + 10, ty + 8 + f.height(), Theme.MUTED, false);
        }
    }

    @Override int[] discBox() {
        int y = topY() + 4 * 25 + 6 + 6;
        y = Math.min(y, height - 14 - 28 - 8 - 28);       // always above the bottom buttons
        return new int[]{width / 2 - 100, y, 200, 28};
    }

    @Override void drawDiscord(int mx, int my) {
        if (OpenClient.DISCORD.length() == 0) return;
        int[] b = discBox();
        boolean h = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
        int dc = bc("btn_disc", 0xFF5865F2);
        Ui.round(b[0], b[1], b[2], b[3], 6, h ? lighten(dc, 0.1f) : dc);
        mc.getTextureManager().bindTexture(DISCORD);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(b[0] + 5, b[1] + 6, 0f, 0f, 128, 128, 16, 16, 128f, 128f);
        UIFont f = UIFont.get(8, true), f2 = UIFont.get(8, false);
        boolean copied = System.currentTimeMillis() - copiedT0 < 2000L;
        float line1 = f.height() + 3f, total = line1 + f2.height();          // a little gap between the two lines
        float ty = b[1] + (b[3] - total) / 2f;
        f.draw(copied ? "Copied! Paste it in Discord" : "Join our Discord", b[0] + 26, ty, 0xFFFFFFFF, false);
        f2.draw(OpenClient.DISCORD.replace("https://", ""), b[0] + 26, ty + line1, 0xFFE4E7FF, false);
    }
}
