package com.openclient;

import com.openclient.compat.Minecraft;
import com.openclient.compat.GuiButton;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.GuiTextField;
import com.openclient.compat.Keyboard;

import java.io.IOException;
import java.util.List;

/**
 * "Get your Hypixel key": tells players they need their OWN Hypixel API key for the Stats Overlay,
 * opens Hypixel's developer site for them, and checks the key they paste.
 */
public class HypixelKeyScreen extends GuiScreen {
    private static final String DEV_URL = "https://developer.hypixel.net/dashboard";

    private final net.minecraft.client.gui.screens.Screen parent;
    private GuiTextField keyField;
    private boolean showKey = false;
    private String msg = "";
    private int msgColor = 0xFF22C55E;
    private long msgUntil = 0L;
    private volatile String testResult = null;
    private volatile int testColor = 0;
    private volatile boolean testing = false;

    private int px, py, pw, ph, stepX, stepW, btnX, rowY0;
    private static final int ROW = 24, BTN_W = 86;
    private static final String WHY = "The Stats Overlay needs YOUR OWN free Hypixel key. A shared key would get stolen and run out, so everyone gets their own. It takes about 2 minutes, one time. (The quick \"Create API Key\" also works but stops after 3 days.)";

    public HypixelKeyScreen(net.minecraft.client.gui.screens.Screen parent) { this.parent = parent; }

    private static Module stats() { return Registry.statsOverlay; }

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

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        pw = Math.min(440, width - 16);
        // size everything to what is on it, so there are no empty gaps
        int eh = 8 + fontRendererObj.listFormattedStringToWidth(WHY, pw - 38).size() * 10;
        int relRow0 = 22 + eh + 10;
        ph = Math.min(relRow0 + 140, height - 8);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        stepX = px + 26;
        btnX = px + pw - 12 - BTN_W;
        stepW = btnX - 8 - stepX;
        rowY0 = py + relRow0;
        String old = keyField == null ? stats().getS("apikey") : keyField.getText();
        buttonList.add(new Btn(1, btnX, rowY0 + 2, BTN_W, 18, "Open Hypixel", false));
        int fy = rowY0 + ROW * 3 + 2;
        int fx = stepX + 46, fw = btnX - 8 - fx;
        keyField = field(10, fx, fy, fw, old);
        buttonList.add(new Btn(3, btnX, fy, BTN_W, 18, showKey ? "Hide" : "Show", false));
        int by = py + ph - 26, bw = 120;
        buttonList.add(new Btn(4, px + pw / 2 - bw - 4, by, bw, 20, "Save & test", true));
        buttonList.add(new Btn(5, px + pw / 2 + 4, by, bw, 20, "Done", false));
    }

    private GuiTextField field(int id, int x, int y, int w, String text) {
        GuiTextField f = new GuiTextField(id, fontRendererObj, x + 5, y + 5, w - 10, 9);
        f.setEnableBackgroundDrawing(false);
        f.setMaxStringLength(60);
        f.setText(text == null ? "" : text);
        return f;
    }

    private void say(String s, int color) { msg = s; msgColor = color; msgUntil = System.currentTimeMillis() + 7000L; }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        switch (b.id) {
            case 1:
                try { net.minecraft.util.Util.getPlatform().openUri(DEV_URL); say("Opened Hypixel's developer site in your browser.", 0xFF22C55E); }
                catch (Throwable t) { setClipboardString(DEV_URL); say("Couldn't open the browser, so the link was copied. Paste it in your browser.", 0xFFE0A030); }
                break;
            case 3:
                showKey = !showKey;
                b.displayString = showKey ? "Hide" : "Show";
                break;
            case 4: save(); break;
            case 5: mc.displayGuiScreen(parent); break;
        }
    }

    private void save() {
        final String key = keyField.getText().trim().replaceAll("[^0-9a-fA-F-]", "");
        if (!key.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
            say("That doesn't look like a Hypixel key. It looks like xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx", 0xFFEF4444);
            return;
        }
        Module m = stats();
        m.setOpt(m.opt("apikey"), key);
        m.setOn(true);
        Settings.save();
        keyField.setText(key);
        if (testing) return;
        testing = true;
        testResult = "Saved. Checking the key with Hypixel...";
        testColor = 0xFFE0A030;
        final String uuid = mc.getSession().getPlayerID();
        new Thread(new Runnable() {
            public void run() {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(
                            "https://api.hypixel.net/v2/player?uuid=" + (uuid == null ? "" : uuid.replace("-", ""))).openConnection();
                    c.setConnectTimeout(6000);
                    c.setReadTimeout(10000);
                    c.setRequestProperty("API-Key", key);
                    c.setRequestProperty("User-Agent", "OpenClient");
                    int code = c.getResponseCode();
                    if (code == 200) { testResult = "Your key works! The Stats Overlay is ready."; testColor = 0xFF22C55E; }
                    else if (code == 403) { testResult = "Hypixel says that key is wrong or ran out. Make a new one."; testColor = 0xFFEF4444; }
                    else if (code == 429) { testResult = "Saved. Hypixel is busy right now, it should work in a minute."; testColor = 0xFFE0A030; }
                    else { testResult = "Saved, but Hypixel answered " + code + ". Try again later."; testColor = 0xFFE0A030; }
                } catch (Throwable t) {
                    testResult = "Saved, but couldn't reach Hypixel to check it (no internet?).";
                    testColor = 0xFFE0A030;
                } finally {
                    testing = false;
                }
            }
        }, "OpenClient-KeyTest").start();
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        if (k == Keyboard.KEY_RETURN && keyField.isFocused()) { save(); return; }
        keyField.textboxKeyTyped(c, k);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        super.mouseClicked(mx, my, btn);
        keyField.setFocused(Ui.in(mx, my, keyField.xPosition - 5, keyField.yPosition - 5, keyField.getWidth() + 10, 18));
        if (keyField.isFocused()) keyField.setCursorPositionEnd();
    }

    @Override
    public void updateScreen() { keyField.updateCursorCounter(); }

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
    public void drawScreen(int mx, int my, float pt) {
        drawDefaultBackground();
        Ui.round(px, py, pw, ph, 8, Theme.BG);
        Ui.outline(px, py, pw, ph, Theme.LINE);
        String title = "\u00a7lGet your Hypixel key";
        text(title, px + (pw - fontRendererObj.getStringWidth(title)) / 2, py + 9, Theme.TITLE);

        int ex = px + 10, ey = py + 22, ew = pw - 20;
        String why = WHY;
        int eh = 8 + fontRendererObj.listFormattedStringToWidth(why, ew - 18).size() * 10;
        Ui.round(ex, ey, ew, eh, 5, Theme.CARD);
        Ui.rect(ex, ey + 4, 3, eh - 8, Ui.ACCENT);
        wrap(why, ex + 10, ey + 5, ew - 18, Theme.TEXT);

        int y = rowY0;
        step(1, y, "Open Hypixel's developer site and log in with your Hypixel forums account.");
        y += ROW;
        step(2, y, "Press Create App, then Personal API Key, and fill in the short form.");
        y += ROW;
        step(3, y, "Copy your key when it shows up. Never show it to anyone!");
        y += ROW;
        stepNum(4, y + 4);
        text("Key", stepX, keyField.yPosition, Theme.MUTED);
        box(keyField, !showKey);
        if (keyField.getText().isEmpty() && !keyField.isFocused())
            text("paste your key here", keyField.xPosition, keyField.yPosition, Theme.MUTED);

        super.drawScreen(mx, my, pt);

        String line;
        int col;
        if (System.currentTimeMillis() < msgUntil) { line = msg; col = msgColor; }
        else if (testResult != null) { line = testResult; col = testColor; }
        else { line = stats().getS("apikey").trim().isEmpty() ? "No key saved yet." : "A key is saved. Press Save & test to check it."; col = Theme.MUTED; }
        line = fontRendererObj.trimStringToWidth(line, pw - 20);
        text(line, px + (pw - fontRendererObj.getStringWidth(line)) / 2, py + ph - 37, col);
    }
}
