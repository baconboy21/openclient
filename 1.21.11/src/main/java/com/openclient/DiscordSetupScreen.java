package com.openclient;

import com.openclient.compat.Minecraft;
import com.openclient.compat.GuiButton;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.GuiTextField;
import com.openclient.compat.Keyboard;

import java.io.IOException;
import java.util.List;

/**
 * A step-by-step helper for the Discord voice overlay.
 * Shows the easy way (Discord's own overlay) first, then walks you through making
 * your own free Discord app and pasting its ID and secret.
 */
public class DiscordSetupScreen extends GuiScreen {
    private static final String DEV_URL = "https://discord.com/developers/applications";
    private static final String REDIRECT = "http://localhost";

    private final net.minecraft.client.gui.screens.Screen parent;
    private GuiTextField idField, secretField;
    private boolean showSecret = false;
    private String msg = "";
    private int msgColor = 0xFF22C55E;
    private long msgUntil = 0L;

    // layout (worked out in initGui)
    private int px, py, pw, ph, stepX, stepW, btnX, rowY0;
    private static final int ROW = 24, BTN_W = 86;

    public DiscordSetupScreen(net.minecraft.client.gui.screens.Screen parent) { this.parent = parent; }

    private static DiscordOverlay overlay() { return (DiscordOverlay) Registry.discordOverlay; }

    /** A flat rounded button in the OpenClient colors. */
    private static class Btn extends GuiButton {
        final boolean main;
        Btn(int id, int x, int y, int w, int h, String t, boolean main) { super(id, x, y, w, h, t); this.main = main; }
        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            hovered = Ui.in(mx, my, xPosition, yPosition, width, height);
            int bg = main ? (hovered ? Ui.accentHot() : Ui.ACCENT) : (hovered ? Theme.FIELD_HOT : Theme.FIELD);
            Ui.round(xPosition, yPosition, width, height, 4, bg);
            int col = main ? 0xFFFFFFFF : Theme.TEXT;
            int tw = mc.fontRendererObj.getStringWidth(displayString);
            mc.fontRendererObj.drawString(displayString, xPosition + (width - tw + 1) / 2, yPosition + (height - 8) / 2, col);
        }
    }

    // Drawn like at GUI scale 2 even when your GUI scale is bigger (it was huge before).
    private float k = 1f;

    @Override
    public void setWorldAndResolution(Minecraft m, int w, int h) {
        int sf = Math.max(1, new com.openclient.compat.ScaledResolution(m).getScaleFactor());
        k = Math.min(sf > 2 ? 2f / sf : 1f, Math.min(h / 270f, w / 456f));       // a small window: everything a bit smaller, so nothing runs into the buttons
        super.setWorldAndResolution(m, Math.round(w / k), Math.round(h / k));
    }

    /** 1.21.11 gives clicks in real GUI pixels: shrink them like the drawing, so the buttons line up. */
    @Override
    protected float inputScale() { return k; }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        pw = Math.min(440, width - 16);
        ph = Math.min(262, height - 8);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        stepX = px + 26;
        btnX = px + pw - 12 - BTN_W;
        stepW = btnX - 8 - stepX;
        rowY0 = py + 80;

        String oldId = idField == null ? overlay().getS("clientid") : idField.getText();
        String oldSecret = secretField == null ? overlay().getS("secret") : secretField.getText();

        buttonList.add(new Btn(1, btnX, rowY0 + 2, BTN_W, 18, "Open site", false));
        buttonList.add(new Btn(2, btnX, rowY0 + ROW + 2, BTN_W, 18, "Copy link", false));

        int fy = rowY0 + ROW * 3 + 2;
        int fx = stepX + 46, fw = btnX - 8 - fx;
        idField = field(10, fx, fy, fw, oldId);
        secretField = field(11, fx, fy + 20, fw, oldSecret);
        buttonList.add(new Btn(3, btnX, fy + 20, BTN_W, 18, showSecret ? "Hide" : "Show", false));

        int by = py + ph - 26, bw = 120;
        buttonList.add(new Btn(4, px + pw / 2 - bw - 4, by, bw, 20, "Save & connect", true));
        buttonList.add(new Btn(5, px + pw / 2 + 4, by, bw, 20, "Done", false));
    }

    private GuiTextField field(int id, int x, int y, int w, String text) {
        // no vanilla box: we draw our own, the text sits inside it
        GuiTextField f = new GuiTextField(id, fontRendererObj, x + 5, y + 5, w - 10, 9);
        f.setEnableBackgroundDrawing(false);
        f.setMaxStringLength(120);
        f.setText(text == null ? "" : text);
        return f;
    }

    private void say(String s, int color) { msg = s; msgColor = color; msgUntil = System.currentTimeMillis() + 6000L; }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        switch (b.id) {
            case 1:
                try { net.minecraft.util.Util.getPlatform().openUri(DEV_URL); say("Opened Discord's developer site in your browser.", 0xFF22C55E); }
                catch (Throwable t) { setClipboardString(DEV_URL); say("Couldn't open the browser, so the link was copied. Paste it in your browser.", 0xFFE0A030); }
                break;
            case 2:
                setClipboardString(REDIRECT);
                say("Copied http://localhost . Paste it under OAuth2 > Redirects.", 0xFF22C55E);
                break;
            case 3:
                showSecret = !showSecret;
                b.displayString = showSecret ? "Hide" : "Show";
                break;
            case 4: save(); break;
            case 5: mc.displayGuiScreen(parent); break;
        }
    }

    private void save() {
        String id = idField.getText().replaceAll("[^0-9]", "");
        String secret = secretField.getText().trim();
        if (id.length() < 15) { say("The App ID should be a long number. Copy it from General Information.", 0xFFEF4444); return; }
        if (secret.length() < 20) { say("Paste the secret from OAuth2 (press Reset Secret to get one).", 0xFFEF4444); return; }
        DiscordOverlay o = overlay();
        boolean changed = !id.equals(o.getS("clientid")) || !secret.equals(o.getS("secret"));
        o.setOpt(o.opt("clientid"), id);
        o.setOpt(o.opt("secret"), secret);
        if (changed) o.poke();   // try the new app right away
        o.setOn(true);
        Settings.save();
        idField.setText(id);
        say("Saved! Join a voice call and press Authorize in Discord.", 0xFF22C55E);
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        if (k == Keyboard.KEY_TAB) {
            boolean a = idField.isFocused();
            idField.setFocused(!a);
            secretField.setFocused(a);
            return;
        }
        if (k == Keyboard.KEY_RETURN && (idField.isFocused() || secretField.isFocused())) { save(); return; }
        idField.textboxKeyTyped(c, k);
        secretField.textboxKeyTyped(c, k);
    }

    @Override
    protected void mouseClicked(int rmx, int rmy, int btn) throws IOException {
        int mx = rmx, my = rmy;                         // already shrunk to our size by inputScale()
        super.mouseClicked(mx, my, btn);
        // click anywhere in a box to type in it
        idField.setFocused(inBox(idField, mx, my));
        secretField.setFocused(inBox(secretField, mx, my));
        if (idField.isFocused()) idField.setCursorPositionEnd();
        if (secretField.isFocused()) secretField.setCursorPositionEnd();
    }

    private static boolean inBox(GuiTextField f, int mx, int my) {
        return Ui.in(mx, my, f.xPosition - 5, f.yPosition - 5, f.getWidth() + 10, 18);
    }

    @Override
    public void updateScreen() {
        idField.updateCursorCounter();
        secretField.updateCursorCounter();
    }

    @Override
    public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    // ---------------------------------------------------------------- drawing

    private void text(String s, int x, int y, int c) { fontRendererObj.drawString(s, x, y, c); }

    /** Draws text that wraps onto more lines if it is too long. Returns how many lines it used. */
    private int wrap(String s, int x, int y, int w, int c) {
        List<String> lines = fontRendererObj.listFormattedStringToWidth(s, w);
        for (int i = 0; i < lines.size(); i++) text(lines.get(i), x, y + i * 10, c);
        return lines.size();
    }

    private void stepNum(int n, int y) {
        int x = px + 10;
        Ui.round(x, y, 12, 12, 6, Ui.ACCENT);
        String s = String.valueOf(n);
        text(s, x + (13 - fontRendererObj.getStringWidth(s)) / 2, y + 2, 0xFFFFFFFF);
    }

    private void step(int n, int y, String s) { step(n, y, s, stepW); }

    private void step(int n, int y, String s, int w) {
        stepNum(n, y + 3);
        List<String> lines = fontRendererObj.listFormattedStringToWidth(s, w);
        int top = y + 11 - lines.size() * 5;
        for (int i = 0; i < lines.size(); i++) text(lines.get(i), stepX, top + i * 10, Theme.TEXT);
    }

    private void box(GuiTextField f, boolean masked) {
        int x = f.xPosition - 5, y = f.yPosition - 5, w = f.getWidth() + 10;
        Ui.round(x, y, w, 18, 4, f.isFocused() ? Theme.FIELD_HOT : Theme.FIELD);
        if (f.isFocused()) Ui.outline(x, y, w, 18, Ui.accentA(0xAA));
        String t = f.getText();
        if (masked) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < Math.min(t.length(), 60); i++) sb.append('*');
            t = sb.toString();
        }
        boolean blink = f.isFocused() && (System.currentTimeMillis() / 500L) % 2L == 0L;
        int room = f.getWidth() - 6;
        String shown = fontRendererObj.trimStringToWidth(t, room, true);   // keep the end you are typing
        text(shown, f.xPosition, f.yPosition, Theme.TEXT);
        if (blink) text("_", f.xPosition + fontRendererObj.getStringWidth(shown), f.yPosition, Theme.TEXT);
    }

    @Override
    public void drawScreen(int rmx, int rmy, float pt) {
        com.openclient.compat.GlStateManager.pushMatrix();
        com.openclient.compat.GlStateManager.scale(k, k, 1f);
        drawInner(Math.round(rmx / k), Math.round(rmy / k), pt);
        com.openclient.compat.GlStateManager.popMatrix();
    }

    private void drawInner(int mx, int my, float pt) {
        drawDefaultBackground();
        Ui.round(px, py, pw, ph, 8, Theme.BG);
        Ui.outline(px, py, pw, ph, Theme.LINE);

        String title = "Discord Overlay setup";
        text("§l" + title, px + (pw - fontRendererObj.getStringWidth("§l" + title)) / 2, py + 9, Theme.TITLE);

        // the easy way first
        int ex = px + 10, ey = py + 22, ew = pw - 20;
        String easy = "In the Discord app: Settings > Game Overlay > turn it on. That's it!";
        int eh = 18 + fontRendererObj.listFormattedStringToWidth(easy, ew - 18).size() * 10;
        Ui.round(ex, ey, ew, eh, 5, Theme.CARD);
        Ui.rect(ex, ey + 4, 3, eh - 8, Ui.ACCENT);
        text("Easiest: Discord's own overlay (no setup)", ex + 10, ey + 5, Ui.ACCENT);
        wrap(easy, ex + 10, ey + 16, ew - 18, Theme.MUTED);

        text("Or use the OpenClient overlay (one time, about 2 minutes):", px + 10, py + 66, Theme.TITLE);

        int y = rowY0;
        step(1, y, "Make a free app on Discord's site (press New Application).");
        y += ROW;
        step(2, y, "In OAuth2, add the Redirect http://localhost and Save.");
        y += ROW;
        step(3, y, "Press Reset Secret and copy it. Never show it to anyone!");
        y += ROW;
        stepNum(4, y + 4);
        text("App ID", stepX, idField.yPosition, Theme.MUTED);
        text("Secret", stepX, secretField.yPosition, Theme.MUTED);
        box(idField, false);
        box(secretField, !showSecret);
        if (idField.getText().isEmpty() && !idField.isFocused())
            text("from General Information", idField.xPosition, idField.yPosition, Theme.MUTED);
        if (secretField.getText().isEmpty() && !secretField.isFocused())
            text("paste your secret", secretField.xPosition, secretField.yPosition, Theme.MUTED);
        y += 46;
        step(5, y, "Press Save & connect, join a voice call, then Authorize in Discord.", pw - 36);

        super.drawScreen(mx, my, pt);

        // what the overlay is doing right now (or our last message)
        String line;
        int col;
        if (System.currentTimeMillis() < msgUntil) { line = msg; col = msgColor; }
        else {
            DiscordOverlay o = overlay();
            String st = o.statusText();
            if (!o.isOn()) { line = "The overlay is off. Save & connect turns it on."; col = Theme.MUTED; }
            else if (st.isEmpty()) { line = "Connected to Discord!"; col = 0xFF22C55E; }
            else { line = st.startsWith("!") ? st.substring(1) : st; col = line.contains("failed") ? 0xFFEF4444 : Theme.MUTED; }
        }
        line = fontRendererObj.trimStringToWidth(line, pw - 20);
        text(line, px + (pw - fontRendererObj.getStringWidth(line)) / 2, py + ph - 37, col);
    }
}
