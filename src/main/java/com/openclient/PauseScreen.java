package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;

import java.io.IOException;

/**
 * Pause Menu UI (Esc), in four styles:
 *  - Side bar: a slim panel on the left, so you still see the game.
 *  - Card: a small box in the middle.
 *  - Slant and Showcase: see PauseStyles (these two also have a Cosmetics button).
 * All have Back to game, Mods, Edit HUD, Screenshots, Profiles, Options and Save and quit / Disconnect.
 * Hold Shift while pressing Esc for Minecraft's own menu.
 */
public class PauseScreen extends GuiScreen {
    /** Set so the next Esc menu is Minecraft's own (for LAN, achievements and statistics). */
    static boolean vanillaOnce = false;

    private static final String[] SIDE = {"Mods", "Edit HUD", "Screenshots", "Profiles", "Options"};
    private static final String[] SIDE_ICON = {"sliders", "move", "camera", "user", "gear"};
    private boolean leaving = false;
    private static final int PW = 220, SW = 172;

    @Override
    public void initGui() {}

    @Override
    public boolean doesGuiPauseGame() { return true; }

    /** A switch in Pause Menu UI (true when the mod is missing). */
    private static boolean opt(String k) { return Registry.pauseMenu == null || Registry.pauseMenu.opt(k) == null || Registry.pauseMenu.getB(k); }
    private static int dimColor() {
        float d = Registry.pauseMenu == null || Registry.pauseMenu.opt("dim") == null ? 27f : Registry.pauseMenu.getF("dim");
        return ((int) (d / 100f * 255f) & 255) << 24;
    }
    /** Size from Pause Menu UI: 100% = the size it has at GUI scale 2, whatever your GUI scale is. */
    private static float userSize() {
        return Registry.pauseMenu == null || Registry.pauseMenu.opt("size") == null ? 1f : Registry.pauseMenu.getF("size") / 100f;
    }

    // Draw at our own size: k = how many real GUI pixels one of our pixels is.
    private float k = 1f;
    private boolean isPreview = false;

    @Override
    public void setWorldAndResolution(Minecraft m, int w, int h) {
        if (isPreview) { k = 1f; super.setWorldAndResolution(m, w, h); return; }
        int sf = Math.max(1, new net.minecraft.client.gui.ScaledResolution(m).getScaleFactor());
        k = sizeFor(sf, w, h);
        super.setWorldAndResolution(m, Math.round(w / k), Math.round(h / k));
    }

    /** How many real GUI pixels one of ours is. The two big styles get smaller when the window is too small for them. */
    private static float sizeFor(int sf, int w, int h) {
        float s = (sf > 2 ? 2f / sf : 1f) * userSize();
        return fancy() ? Math.min(s, Math.min(w / (float) PauseStyles.MINW, h / (float) PauseStyles.MINH)) : s;
    }

    private static int style() { return Registry.pauseMenu == null ? 0 : Registry.pauseMenu.getI("style"); }
    /** The chat box would stick out from under the slanted panel, so it is hidden while that menu is open. */
    static boolean hidesChat() { return Minecraft.getMinecraft().currentScreen instanceof PauseScreen && style() == PauseStyles.SLANT; }
    /** Slant or Showcase. */
    private static boolean fancy() { return style() >= PauseStyles.SLANT; }
    private final PauseStyles styles = new PauseStyles();

    private void drawFancy(int mx, int my) {
        PauseStyles.Info n = new PauseStyles.Info();
        n.name = mc.getSession() == null ? "Player" : mc.getSession().getUsername();
        boolean single = mc.isIntegratedServerRunning();
        n.where = isPreview || !single && mc.getCurrentServerData() != null && mc.getCurrentServerData().serverIP != null
                ? (isPreview ? "mc.hypixel.net" : mc.getCurrentServerData().serverIP) : single ? "Singleplayer" : "Multiplayer";
        int p = isPreview ? 38 : ping();
        n.ping = p > 0 ? p + "ms" : null;
        n.pingColor = Palette.ping(p);
        n.time = isPreview ? "24m" : played();
        n.leave = single ? "Save and quit" : "Disconnect";
        n.chips = opt("chips");
        n.preview = isPreview;
        n.glass = gl();
        n.dim = (dimColor() >>> 24) / 255f;
        if (style() == PauseStyles.SLANT) styles.slant(width, height, mx, my, n);
        else styles.showcase(width, height, mx, my, n);
    }

    /** The style picked in Pause Menu UI: 0 = Side bar, 1 = Card. */
    private static boolean side() { return Registry.pauseMenu == null || Registry.pauseMenu.getI("style") == 0; }

    // ---------------------------------------------------------------- colors (follow the light / dark Theme)
    /** Glass look: from the Glass theme, or from the Glass Everywhere mod. */
    private static boolean gl() { return Theme.glass || GlassHud.on("pause"); }
    private static int panelTop()  { return gl() ? 0x00FFFFFF : Theme.dark ? 0xFF161D33 : 0xFFF7F9FE; }
    private static int panelBot()  { return gl() ? 0x00FFFFFF : Theme.dark ? 0xFF0B0F1D : 0xFFE6EBF6; }
    private static int card()      { return gl() ? 0x00FFFFFF : Theme.dark ? 0xFF11172A : 0xFFF5F7FC; }
    private static int edge()      { return gl() ? 0x30FFFFFF : Theme.dark ? 0xFF262E48 : 0xFFD3DAEA; }
    private static int rowHot()    { return gl() ? 0x38FFFFFF : Theme.dark ? 0xFF1E2744 : 0xFFDDE4F5; }
    private static int iconBox()   { return gl() ? 0x2CFFFFFF : Theme.dark ? 0xFF1C2546 : 0xFFDDE5FB; }
    private static int chip()      { return gl() ? 0x2CFFFFFF : Theme.dark ? 0xFF1A2138 : 0xFFE1E7F4; }
    private static int text()      { return gl() ? 0xFFFFFFFF : Theme.dark ? 0xFFE3E8F6 : 0xFF1B2440; }
    private static int muted()     { return gl() ? 0xC4FFFFFF : Theme.dark ? 0xFF8790B0 : 0xFF66708E; }
    private static int icon()      { return gl() ? 0xFFFFFFFF : Theme.dark ? 0xFF93A8FF : Ui.ACCENT; }
    private static final int RED = 0xFFFF6B7D;
    private static int redBox()    { return gl() ? 0x50FF5A6E : Theme.dark ? 0xFF35172A : 0xFFFADDE2; }
    private static int redHot()    { return gl() ? 0x40FF5A6E : Theme.dark ? 0xFF2B1524 : 0xFFF8E3E7; }

    /** A rounded box with a thin edge. */
    private static void framed(float x, float y, float w, float h, float r, int edgeCol, int fill) {
        Ui.round(x, y, w, h, r, edgeCol);
        Ui.round(x + 1, y + 1, w - 2, h - 2, r - 1, fill);
    }

    private void small(String s, float x, float y, int col) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        GlStateManager.scale(0.75f, 0.75f, 1f);
        fontRendererObj.drawString(s, 0, 0, col);
        GlStateManager.popMatrix();
    }

    private float smallW(String s) { return fontRendererObj.getStringWidth(s) * 0.75f; }

    /** Little rounded tags: "● 38ms" and "1m played". Returns their total width. Right-aligned when right = true. */
    private float chips(float x, float y, boolean right) {
        int ping = ping();
        String t = played();
        float tw = smallW(t) + 10, pw = ping > 0 ? smallW(ping + "ms") + 16 : 0, total = tw + (pw > 0 ? pw + 4 : 0);
        float cx = right ? x - total : x;
        if (pw > 0) {
            Ui.round(cx, y, pw, 11, 5.5f, chip());
            Ui.round(cx + 5, y + 3.5f, 4, 4, 2, Palette.ping(ping));
            small(ping + "ms", cx + 12, y + 2.5f, muted());
            cx += pw + 4;
        }
        Ui.round(cx, y, tw, 11, 5.5f, chip());
        small(t, cx + 5, y + 2.5f, muted());
        return total;
    }

    private void logo(int x, int y) {
        fontRendererObj.drawString("OPEN", x, y, LogoColor.open());
        fontRendererObj.drawString("CLIENT", x + fontRendererObj.getStringWidth("OPEN"), y, text());
    }

    /** The big blue button with a play arrow. */
    private void backButton(int[] b, boolean hot) {
        Ui.round(b[0], b[1], b[2], b[3], 7, hot ? Ui.accentHot() : Ui.ACCENT);
        String s = "Back to game";
        int sw = fontRendererObj.getStringWidth(s), tx = b[0] + (b[2] - sw) / 2 + 6;
        Icons.draw(Icons.named("play"), tx - 14, b[1] + (b[3] - 9) / 2, 9, 0xFFFFFFFF);
        fontRendererObj.drawString(s, tx, b[1] + (b[3] - 8) / 2 + 1, 0xFFFFFFFF);
    }

    private void iconAt(String name, float x, float y, int size, int col, int behind) {
        if (name.equals("camera")) camera(x - 0.5f, y - 0.5f, col, behind);
        else Icons.draw(Icons.named(name), Math.round(x), Math.round(y), size, col);
    }

    // ---------------------------------------------------------------- Side bar
    private static final int ROWS_Y = 104;

    /** true when there is room for your name card at the bottom. */
    private boolean hasCard() { return height >= 304 && opt("you"); }
    private int cardY() { return height - 44; }

    /** Row height: the buttons grow to fill the panel, so there is no empty gap and nothing is squashed. */
    private int rowStep() {
        int bottom = hasCard() ? cardY() - 12 : height - 10;
        int step = (bottom - ROWS_Y - 11) / 6;
        return Math.max(20, Math.min(32, step));
    }

    /** 0 = Back to game, 1..5 = the list, 6 = Save and quit. */
    private int[] sideBox(int i) {
        if (i == 0) return new int[]{12, 56, SW - 24, 24};
        int st = rowStep(), h = st - 4;
        if (i == 6) return new int[]{8, ROWS_Y + 5 * st + 11, SW - 16, h};
        return new int[]{8, ROWS_Y + (i - 1) * st, SW - 16, h};
    }

    private void drawSide(int mx, int my) {
        Gui.drawRect(0, 0, width, height, dimColor());                  // light shade: you still see the game
        if (gl()) { Glass.capture(Theme.blur()); Theme.panel(-20, -20, SW + 20, height + 40, 16); }
        else drawGradientRect(0, 0, SW, height, panelTop(), panelBot());
        Gui.drawRect(SW, 0, SW + 1, height, Ui.accentA(0x88));          // thin blue line on the edge
        logo(16, 18);
        if (opt("chips")) chips(16, 33, false);

        int[] b = sideBox(0);
        backButton(b, in(mx, my, b));
        if (opt("menulabel")) small("MENU", 16, 91, muted());
        for (int i = 1; i <= 6; i++) {
            int[] r = sideBox(i);
            drawRow(r, i, mx, my);
            if (i == 5) Gui.drawRect(16, r[1] + r[3] + 7, SW - 16, r[1] + r[3] + 8, edge());   // line above Save and quit
        }
        if (hasCard()) drawYou(10, cardY(), SW - 20, 32);
    }

    /** One button of the list (1..5 = Mods ... Options, 6 = Save and quit). Same look in both styles. */
    private void drawRow(int[] r, int i, int mx, int my) {
        {
            boolean h = in(mx, my, r), quit = i == 6;
            if (h) {
                Ui.round(r[0], r[1], r[2], r[3], 7, quit ? redHot() : rowHot());
                Ui.round(r[0], r[1] + 5, 2, r[3] - 10, 1, quit ? RED : Ui.ACCENT);   // little bar on the left
            }
            int ib = 16, iy = r[1] + (r[3] - ib) / 2;
            Ui.round(r[0] + 7, iy, ib, ib, 5, quit ? redBox() : iconBox());
            if (quit) Icons.draw(Icons.named("back"), r[0] + 10, iy + 3, 10, RED);
            else iconAt(SIDE_ICON[i - 1], r[0] + 10, iy + 3, 10, icon(), iconBox());
            String label = quit ? (mc.isIntegratedServerRunning() ? "Save and quit" : "Disconnect") : SIDE[i - 1];
            int ty = r[1] + (r[3] - 8) / 2 + 1;
            fontRendererObj.drawString(label, r[0] + 31, ty, quit ? RED : (h ? text() : (gl() ? 0xF0FFFFFF : Theme.dark ? 0xFFC6CDE3 : 0xFF333C58)));
            if (h && !quit) fontRendererObj.drawString(">", r[0] + r[2] - 12, ty, muted());
        }
    }

    /** Your skin face and name at the bottom of the side bar. */
    private void drawYou(int x, int y, int w, int h) {
        Ui.round(x, y, w, h, 8, chip());
        try {
            net.minecraft.util.ResourceLocation skin = mc.thePlayer != null ? mc.thePlayer.getLocationSkin()
                    : net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkinLegacy();
            mc.getTextureManager().bindTexture(skin);
            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
            Gui.drawScaledCustomSizeModalRect(x + 7, y + 7, 8f, 8f, 8, 8, 18, 18, 64f, 64f);
            Gui.drawScaledCustomSizeModalRect(x + 7, y + 7, 40f, 8f, 8, 8, 18, 18, 64f, 64f);
        } catch (Throwable ignored) {}
        String name = mc.getSession() == null ? "Player" : mc.getSession().getUsername();
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(name, w - 40), x + 32, y + 7, text());
        small(mc.isIntegratedServerRunning() ? "Singleplayer" : "Multiplayer", x + 32, y + 19, muted());
    }

    // ---------------------------------------------------------------- Card
    // A roomy box in the middle: the list on top, then Back to game and Save and quit as two big buttons at the bottom.
    private static int listY() { return 40; }
    private int cardStep() { return height >= 280 ? 27 : 23; }
    private int bottomY() { return listY() + 5 * cardStep() + 10; }          // where the two big buttons start
    private int cardH() { return bottomY() + 26 + 6 + 26 + 16; }
    private int px() { return width / 2 - PW / 2; }
    private int top() { return Math.max(4, (height - cardH()) / 2); }

    /** 0 = Back to game, 1..5 = the list, 6 = Save and quit. */
    private int[] cardBox(int i) {
        int st = cardStep();
        if (i == 0) return new int[]{px() + 16, top() + bottomY(), PW - 32, 26};
        if (i == 6) return new int[]{px() + 16, top() + bottomY() + 32, PW - 32, 26};
        return new int[]{px() + 12, top() + listY() + (i - 1) * st, PW - 24, st - 4};
    }

    /** The big red button, the same size and shape as Back to game. */
    private void quitButton(int[] b, boolean hot) {
        Ui.round(b[0], b[1], b[2], b[3], 7, hot ? 0xFFFF8593 : 0xFFE5485C);
        String s = mc.isIntegratedServerRunning() ? "Save and quit" : "Disconnect";
        int sw = fontRendererObj.getStringWidth(s), tx = b[0] + (b[2] - sw) / 2 + 6;
        Icons.draw(Icons.named("back"), tx - 14, b[1] + (b[3] - 9) / 2, 9, 0xFFFFFFFF);
        fontRendererObj.drawString(s, tx, b[1] + (b[3] - 8) / 2 + 1, 0xFFFFFFFF);
    }

    private void drawCard(int mx, int my) {
        int px = px(), top = top(), ch = cardH();
        if (gl()) { Glass.capture(Theme.blur()); Theme.panel(px, top, PW, ch, 14); }
        else framed(px, top, PW, ch, 12, edge(), card());
        Ui.round(px + 24, top, PW - 48, 2, 1, Ui.ACCENT);         // thin blue line on top
        logo(px + 16, top + 16);
        if (opt("chips")) chips(px + PW - 16, top + 15, true);
        for (int i = 1; i <= 5; i++) drawRow(cardBox(i), i, mx, my);
        int[] back = cardBox(0), quit = cardBox(6);
        Gui.drawRect(px + 16, back[1] - 6, px + PW - 16, back[1] - 5, edge());
        backButton(back, in(mx, my, back));
        quitButton(quit, in(mx, my, quit));
    }

    @Override
    public void drawScreen(int rmx, int rmy, float pt) {
        net.minecraft.client.gui.ScaledResolution now = new net.minecraft.client.gui.ScaledResolution(mc);
        float want = sizeFor(Math.max(1, now.getScaleFactor()), now.getScaledWidth(), now.getScaledHeight());
        if (Math.abs(want - k) > 0.001f) {                  // the Size setting changed: lay out again
            net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
            setWorldAndResolution(mc, sr.getScaledWidth(), sr.getScaledHeight());
        }
        int mx = Math.round(rmx / k), my = Math.round(rmy / k);
        GlStateManager.pushMatrix();
        GlStateManager.scale(k, k, 1f);
        if (fancy()) drawFancy(mx, my);
        else if (side()) drawSide(mx, my);
        else { Gui.drawRect(0, 0, width, height, dimColor()); drawCard(mx, my); }
        GlStateManager.popMatrix();
    }

    // ---------------------------------------------------------------- preview in the mod menu
    private static PauseScreen prev;
    private static final int VW = 540, VH = 304;

    /** Draws the pause menu (the style you picked) over a pretend game, shrunk into this box. */
    public static void preview(float x, float y, float w, float h) {
        Minecraft mc = Minecraft.getMinecraft();
        if (prev == null) { prev = new PauseScreen(); prev.isPreview = true; }
        float ku = fancy() ? Math.min(userSize(), VH / (float) PauseStyles.MINH) : userSize();
        int vw = Math.round(VW / ku), vh = Math.round(VH / ku);       // a bigger Size = fewer pretend pixels, so things look bigger
        if (prev.width != vw || prev.height != vh) prev.setWorldAndResolution(mc, vw, vh);
        float sc = Math.min(w / VW, h / VH);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + (w - VW * sc) / 2f, y + (h - VH * sc) / 2f, 0f);
        GlStateManager.scale(sc, sc, 1f);
        prev.drawGradientRect(0, 0, VW, (int) (VH * 0.56f), 0xFF3B5BB5, 0xFF9CB8F0);     // sky
        Gui.drawRect(0, (int) (VH * 0.56f), VW, VH, 0xFF4F8A3C);                         // grass
        Gui.drawRect(340, 140, 392, 172, 0xFF6B5233);                                     // a little block house
        Gui.drawRect(332, 130, 400, 140, 0xFF7D7D7D);
        GlStateManager.pushMatrix();
        GlStateManager.scale(ku, ku, 1f);
        if (fancy()) prev.drawFancy(-999, -999);
        else if (side()) prev.drawSide(-999, -999);
        else { Gui.drawRect(0, 0, vw, vh, 0x88101018); prev.drawCard(-999, -999); }
        GlStateManager.popMatrix();
        GlStateManager.popMatrix();
    }

    private void center(String s, int[] b, int col) {
        fontRendererObj.drawString(s, b[0] + (b[2] - fontRendererObj.getStringWidth(s)) / 2, b[1] + (b[3] - 8) / 2 + 1, col);
    }

    /** Your ping on a server (-1 in singleplayer). */
    private int ping() {
        if (mc.isIntegratedServerRunning() || mc.getCurrentServerData() == null) return -1;
        try {
            NetworkPlayerInfo pi = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
            if (pi != null) return pi.getResponseTime();
        } catch (Throwable ignored) {}
        return -1;
    }

    /** How long you have been in this world: "24m" or "1h 12m". */
    private static String played() {
        long s = Math.max(0L, (System.currentTimeMillis() - GameEvents.joinedAt) / 1000L);
        return s >= 3600 ? (s / 3600) + "h " + ((s / 60) % 60) + "m" : Math.max(1, (s / 60) % 60) + "m";
    }

    /** 11 px camera (same as the menu sidebar). */
    static void camera(float x, float y, int col, int behind) {
        Ui.round(x + 3, y + 1, 5, 3, 1, col);
        Ui.round(x, y + 2.5f, 11, 8, 2, col);
        Ui.round(x + 3, y + 4, 5, 5, 2.5f, behind);
        Ui.round(x + 4.25f, y + 5.25f, 2.5f, 2.5f, 1.25f, col);
    }

    @Override
    protected void mouseClicked(int rmx, int rmy, int btn) throws IOException {
        if (btn != 0 || leaving) return;
        int mx = rmx, my = rmy;                         // clicks already come in our own size (Minecraft uses our width/height for them)
        int pick = -1;                                  // 0 back, 1 mods, 2 hud, 3 screenshots, 4 profiles, 5 options, 6 leave, 7 cosmetics
        if (fancy()) {
            int i = PauseStyles.at(style(), width, height, mx, my);
            if (i >= 0) {
                pick = PauseStyles.ACT[i];
                mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.create(new net.minecraft.util.ResourceLocation("gui.button.press"), 1f));
            }
        } else if (side()) {
            for (int i = 0; i <= 6; i++) if (in(mx, my, sideBox(i))) pick = i;
        } else {
            for (int i = 0; i <= 6; i++) if (in(mx, my, cardBox(i))) pick = i;
        }
        switch (pick) {
            case 0: mc.displayGuiScreen(null); mc.setIngameFocus(); break;
            case 1: mc.displayGuiScreen(new ModMenu()); break;
            case 2: mc.displayGuiScreen(new HudEditor()); break;
            case 3: mc.displayGuiScreen(new GalleryScreen(this)); break;
            case 4: mc.displayGuiScreen(ModMenu.atPage(ModMenu.P_PROFILES)); break;
            case 5: mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)); break;
            case 6: leave(); break;
            case 7: mc.displayGuiScreen(ModMenu.atPage(ModMenu.P_COSMETICS)); break;
            default: break;
        }
    }

    private static boolean in(int mx, int my, int[] b) { return Ui.in(mx, my, b[0], b[1], b[2], b[3]); }

    /** Same as Minecraft's own Disconnect / Save and quit button. */
    private void leave() {
        leaving = true;
        boolean single = mc.isIntegratedServerRunning();
        boolean realms = mc.isConnectedToRealms();
        mc.theWorld.sendQuittingDisconnectingPacket();
        mc.loadWorld((WorldClient) null);
        if (single) mc.displayGuiScreen(new GuiMainMenu());
        else if (realms) new net.minecraft.realms.RealmsBridge().switchToRealms(new GuiMainMenu());
        else mc.displayGuiScreen(new GuiMultiplayer(new GuiMainMenu()));
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(null); mc.setIngameFocus(); }
    }
}
