package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/** Something drawn on screen that you can move, resize and recolor. */
public abstract class HudElement extends Module {
    /** The smallest a HUD piece can be. */
    public static final float SMALLEST = 0.5f;
    public final float defX, defY;
    public boolean rightAnchor = false;   // x position measured from the element's right edge
    public int w = 60, h = 10;            // size (before scaling) from the last draw

    public HudElement(String id, String name, boolean on, float defX, float defY) {
        super(id, name, "HUD", on);
        this.defX = defX;
        this.defY = defY;
        section("GENERAL");
        num("scale", "Size", SMALLEST, 3.0f, 0.1f, 1.0f);
        opt("scale").startNum = SMALLEST;     // new players, a Clean Profile and Reset start here (1.0 stays what an old profile without a size means)
        bool("bg", "Show background", true);
        section("COLOR");
        col("tcolor", "Text color", 0xFFFFFF);
        section("SETTINGS");
    }

    public HudElement cat(String c) { this.category = c; return this; }

    /** A spot this piece must be drawn at right now ({x, y} in GUI pixels), or null to use where you placed it. */
    public int[] fixedPos(net.minecraft.client.gui.ScaledResolution sr, int bw, int bh) { return null; }

    public float getX() { return Settings.getFloat(id + ".x", defX); }
    public float getY() { return Settings.getFloat(id + ".y", defY); }
    public float scale() { return getF("scale"); }

    /** Text color: the picked color, or a slowly changing rainbow. */
    private String tuRb;   // key into the Rainbow Text module, built once

    /** Is the Text UI module making this element's text rainbow? */
    protected boolean tuRainbow() {
        Module t = Registry.textUi;
        if (t == null || !t.isOn()) return false;
        if (tuRb == null) tuRb = "r_" + id;
        return t.getB(tuRb);
    }

    /** The old [MC] look was removed (the font is always Minecraft's now). Kept so old code still builds. */
    public boolean mcStyle() { return false; }

    public int color() {
        if (getB("rainbow") || tuRainbow()) return 0xFF000000 | (java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 4000L) / 4000f, 0.75f, 1f) & 0xFFFFFF);
        return color("tcolor");
    }

    // ---- shared option groups ----
    protected void textOptions() {
        section("GENERAL");
        bool("shadow", "Text shadow", true);
        bool("bold", "Bold text", false);
        section("SETTINGS");
    }

    /** How a HUD piece draws its text: always Minecraft's own font. */
    protected abstract static class HF {
        abstract float width(String s);
        abstract float height();
        abstract void draw(String s, float x, float y, int argb, boolean shadow);
    }

    protected HF font() {
        final boolean bold = !mcStyle() && getB("bold");
        final FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        final String pre = bold ? "\u00a7l" : "";
        return new HF() {
            float width(String s) { return fr.getStringWidth(pre + s); }
            float height() { return 8f; }
            void draw(String s, float x, float y, int argb, boolean shadow) { fr.drawString(pre + s, x, y, argb, shadow); }
        };
    }

    protected void bgOptions() {
        section("BACKGROUND");
        col("bgcol", "Background color", 0x000000);
        num("bgalpha", "Background opacity", 0f, 1f, 0.05f, 0.44f);
        bool("rounded", "Rounded corners", false);
        bool("border", "Border", false);
        col("bordercol", "Border color", 0xFFFFFF);
        bool("accentbar", "Colored bar on the left", false);
        col("accentcol", "Bar color", 0x3D5AFE);
        section("SETTINGS");
    }

    public int bgColor() {
        int a = Math.round(getF("bgalpha") * 255f) & 255;
        return (a << 24) | (color("bgcol") & 0xFFFFFF);
    }

    /** A box using the background options (rounded / border / accent bar). */
    protected void drawBox(int x, int y, int bw, int bh, int argb) {
        if (GlassHud.on("hud") && ((argb >>> 24) > 0 || getB("bg"))) GlassHud.box(x, y, bw, bh, Math.min(5f, bh / 3f));
        else if ((argb >>> 24) > 0) {
            if (getB("rounded")) Ui.round(x, y, bw, bh, 3f, argb);
            else Gui.drawRect(x, y, x + bw, y + bh, argb);
        }
        if (getB("border") && (Registry.hudBorders == null || Registry.hudBorders.isOn())) Ui.outline(x, y, bw, bh, color("bordercol"));
        if (getB("accentbar")) Gui.drawRect(x, y, x + 2, y + bh, color("accentcol"));
    }

    /** Draw at (0,0). Must set w and h. */
    public abstract void draw(Minecraft mc, boolean preview);
}
