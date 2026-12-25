package com.openclient.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.io.IOException;

/**
 * Stand-in for 1.8.9's GuiScreen. OpenClient's screens extend this, so they keep their old methods
 * (drawScreen, mouseClicked, keyTyped, handleMouseInput...) and this class passes 1.21.11's events to them.
 * Keys use the OLD key numbers (see Keyboard).
 */
public abstract class GuiScreen extends Screen {
    public Minecraft mc;
    public FontRenderer fontRendererObj;
    public boolean allowUserInput = false;
    /** Buttons of screens that use them (like 1.8.9's buttonList). */
    protected java.util.List<GuiButton> buttonList = new java.util.ArrayList<GuiButton>();

    /** Screens drawn at their own size return how many real GUI pixels one of their pixels is (clicks get shrunk by it). */
    protected float inputScale() { return 1f; }

    private int sx(double v) { return (int) Math.round(v / inputScale()); }

    /** In a world: blur the game behind this screen (1.21.11's own blur). */
    protected boolean blurBackground = false;
    private int lastMx, lastMy, heldButton = -1;
    private long heldSince;
    private int pendingKey = 0;   // a letter key waiting for its typed letter

    protected GuiScreen() {
        super(Component.empty());
        mc = Minecraft.getMinecraft();
        fontRendererObj = FontRenderer.INSTANCE;
    }

    // ================= 1.21.11 -> old methods =================

    @Override
    protected void init() {
        mc = Minecraft.getMinecraft();
        mc.refresh();
        fontRendererObj = mc.fontRendererObj;
        setWorldAndResolution(mc, this.width, this.height);
    }

    /** Like 1.8.9: sets the size and calls initGui(). Screens can override it to use their own size. */
    public void setWorldAndResolution(Minecraft mc, int w, int h) {
        this.mc = mc;
        this.width = w;
        this.height = h;
        buttonList.clear();
        initGui();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY();
        float pt = g.partialTicks();
        flushKey();
        Gfx.begin(g);
        try {
            lastMx = mx;
            lastMy = my;
            if (blurBackground && Minecraft.real().level != null) extractBlurredBackground(g);
            drawScreen(mx, my, pt);
        } finally {
            Gfx.end();
        }
    }

    /** OpenClient draws its own background (drawDefaultBackground) */
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {}

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        flushKey();
        heldButton = Mouse.old(e.button());
        heldSince = System.currentTimeMillis();
        Mouse.evButton = Mouse.old(e.button());
        Mouse.evState = true;
        try { mouseClicked(sx(e.x()), sx(e.y()), Mouse.old(e.button())); } catch (IOException ignored) {}
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        heldButton = -1;
        Mouse.evButton = Mouse.old(e.button());
        Mouse.evState = false;
        mouseReleased(sx(e.x()), sx(e.y()), Mouse.old(e.button()));
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        mouseClickMove(sx(e.x()), sx(e.y()), Mouse.old(e.button()), System.currentTimeMillis() - heldSince);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        Mouse.evWheel = (int) Math.round(v * 120.0);
        Mouse.evButton = -1;
        try { handleMouseInput(); } catch (IOException ignored) {}
        Mouse.evWheel = 0;
        return true;
    }

    private static boolean typesALetter(int k) {
        return (k >= 4 && k <= 39) || (k >= 44 && k <= 56) || (k >= 84 && k <= 99 && k != 88) || k == 100 || k == 103;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        flushKey();
        int code = Keyboard.fromGlfw(e.key());
        boolean ctrlOrAlt = (e.modifiers() & (com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL | com.mojang.blaze3d.platform.InputConstants.MOD_ALT | com.mojang.blaze3d.platform.InputConstants.MOD_SUPER)) != 0;
        if (code != 0 && typesALetter(e.key()) && !ctrlOrAlt) {
            pendingKey = code;          // the letter itself comes in charTyped right after
            return true;
        }
        if (code == 0) return true;
        sendKey((char) 0, code);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        int cp = e.codepoint();
        int code = pendingKey;
        pendingKey = 0;
        if (Character.isBmpCodePoint(cp)) sendKey((char) cp, code);
        else if (code != 0) sendKey((char) 0, code);
        return true;
    }

    /** A key that never sent a letter (like a dead key) still counts as a key press. */
    private void flushKey() {
        if (pendingKey != 0) {
            int k = pendingKey;
            pendingKey = 0;
            sendKey((char) 0, k);
        }
    }

    private void sendKey(char c, int code) {
        Keyboard.evKey = code;
        Keyboard.evChar = c;
        try { keyTyped(c, code); } catch (IOException ignored) {}
    }

    @Override
    public void tick() {
        flushKey();
        updateScreen();
    }

    @Override
    public void added() { Minecraft.real().textInputManager().onTextInputFocusChange(this, true); }     // the new Minecraft only sends typed letters when a screen asks for them

    @Override
    public void removed() {
        Minecraft.real().textInputManager().onTextInputFocusChange(this, false);
        onGuiClosed();
    }

    @Override
    public boolean isPauseScreen() { return doesGuiPauseGame(); }

    @Override
    public boolean shouldCloseOnEsc() { return false; }   // keyTyped handles Escape, like 1.8.9

    // ================= the old methods (screens override these) =================

    public void initGui() {}

    /** Like 1.8.9: draws the buttons (screens call super.drawScreen after their own drawing). */
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        for (GuiButton b : buttonList) b.drawButton(mc, mouseX, mouseY);
    }

    /** Like 1.8.9: a left click on a button runs actionPerformed. */
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) return;
        for (GuiButton b : new java.util.ArrayList<GuiButton>(buttonList)) {
            if (b.mousePressed(mc, mouseX, mouseY)) {
                net.minecraft.client.Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK));
                actionPerformed(b);
                return;
            }
        }
    }

    protected void actionPerformed(GuiButton button) throws IOException {}

    protected void mouseReleased(int mouseX, int mouseY, int state) {}

    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {}

    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
        }
    }

    /** Called for the mouse wheel (Mouse.getEventDWheel()). */
    public void handleMouseInput() throws IOException {}

    public void handleKeyboardInput() throws IOException {}

    public void updateScreen() {}

    public void onGuiClosed() {}

    public boolean doesGuiPauseGame() { return true; }

    /** Dark see-through layer in a world, the normal menu background outside one. */
    public void drawDefaultBackground() {
        if (Gfx.g == null) return;
        if (Minecraft.real().level != null) Gfx.g.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);
        else super.extractBackground(Gfx.g);
    }

    public void drawWorldBackground(int tint) { drawDefaultBackground(); }

    public void drawGradientRect(int left, int top, int right, int bottom, int startColor, int endColor) {
        Gui.drawGradientRectStatic(left, top, right, bottom, startColor, endColor);
    }

    public void drawCenteredString(FontRenderer fr, String text, int x, int y, int color) {
        fr.drawStringWithShadow(text, (float) (x - fr.getStringWidth(text) / 2), (float) y, color);
    }

    public void drawString(FontRenderer fr, String text, int x, int y, int color) {
        fr.drawStringWithShadow(text, (float) x, (float) y, color);
    }

    public static void drawRect(int l, int t, int r, int b, int c) { Gui.drawRect(l, t, r, b, c); }

    public static boolean isCtrlKeyDown() {
        boolean mac = net.minecraft.util.Util.getPlatform() == net.minecraft.util.Util.OS.OSX;
        return mac ? Keyboard.isKeyDown(Keyboard.KEY_LMETA) || Keyboard.isKeyDown(Keyboard.KEY_RMETA)
                : Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
    }

    public static boolean isShiftKeyDown() { return Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT); }

    public static boolean isAltKeyDown() { return Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU); }

    public static String getClipboardString() {
        try { return Minecraft.real().keyboardHandler.getClipboard(); } catch (Throwable t) { return ""; }
    }

    public static void setClipboardString(String s) {
        try { Minecraft.real().keyboardHandler.setClipboard(s); } catch (Throwable ignored) {}
    }

    /** Opens a web page in the browser. */
    public static void openLink(String url) {
        try { com.mojang.blaze3d.Blaze3D.openUri(java.net.URI.create(url)); } catch (Throwable ignored) {}
    }

    /** Opens a folder or file on the computer. */
    public static void openFile(java.io.File f) {
        try { com.mojang.blaze3d.Blaze3D.openPath(f.toPath()); } catch (Throwable ignored) {}
    }
}
