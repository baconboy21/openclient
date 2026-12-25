package com.openclient.compat;

/** Stand-in for 1.8.9's GuiTextField: holds the text and handles typing (OpenClient's screens draw the box themselves). */
public class GuiTextField extends Gui {
    public int xPosition, yPosition, width, height;
    private final int id;
    private String text = "";
    private int maxLen = 32;
    private boolean focused = false, enabled = true, background = true;

    public GuiTextField(int id, FontRenderer fr, int x, int y, int w, int h) {
        this.id = id; xPosition = x; yPosition = y; width = w; height = h;
    }

    public int getId() { return id; }
    public String getText() { return text; }
    public void setText(String t) { text = t == null ? "" : (t.length() > maxLen ? t.substring(0, maxLen) : t); }
    public void setMaxStringLength(int n) { maxLen = n; if (text.length() > n) text = text.substring(0, n); }
    public int getMaxStringLength() { return maxLen; }
    public boolean isFocused() { return focused; }
    public void setFocused(boolean f) { focused = f; }
    public void setEnabled(boolean e) { enabled = e; }
    public void setEnableBackgroundDrawing(boolean b) { background = b; }
    public int getWidth() { return width; }
    public void setCursorPositionEnd() {}
    public void updateCursorCounter() {}

    public void writeText(String s) {
        String t = text + ChatAllowedCharacters.filterAllowedCharacters(s);
        setText(t);
    }

    /** Typing while focused. True when the key was used. */
    public boolean textboxKeyTyped(char c, int key) {
        if (!focused || !enabled) return false;
        if (GuiScreen.isCtrlKeyDown() && key == Keyboard.KEY_V) { writeText(GuiScreen.getClipboardString().replace("\n", "").replace("\r", "")); return true; }
        if (GuiScreen.isCtrlKeyDown() && key == Keyboard.KEY_A) return true;
        if (GuiScreen.isCtrlKeyDown() && key == Keyboard.KEY_C) { GuiScreen.setClipboardString(text); return true; }
        if (key == Keyboard.KEY_BACK) { if (text.length() > 0) text = text.substring(0, text.length() - 1); return true; }
        if (ChatAllowedCharacters.isAllowedCharacter(c)) { writeText(String.valueOf(c)); return true; }
        return false;
    }

    public boolean mouseClicked(int mx, int my, int btn) {
        focused = mx >= xPosition && mx < xPosition + width && my >= yPosition && my < yPosition + height;
        return focused;
    }

    /** OpenClient's screens draw their own boxes; this draws a plain one for anything that still asks. */
    public void drawTextBox() {
        if (background) drawRect(xPosition - 1, yPosition - 1, xPosition + width + 1, yPosition + height + 1, 0xFF000000);
        FontRenderer.INSTANCE.drawStringWithShadow(text + (focused && (System.currentTimeMillis() / 500L) % 2 == 0 ? "_" : ""), xPosition + 2, yPosition + (height - 8) / 2f, 0xFFE0E0E0);
    }
}
