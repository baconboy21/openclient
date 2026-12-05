package com.openclient.compat;

import net.minecraft.client.gui.Font;

import java.util.ArrayList;
import java.util.List;

/** Stand-in for 1.8.9's FontRenderer, drawing with 1.21.11's font. Color codes (the § letters) still work. */
public class FontRenderer {
    public static final FontRenderer INSTANCE = new FontRenderer();
    public int FONT_HEIGHT = 9;
    public java.util.Random fontRandom = new java.util.Random();

    private static Font font() { return net.minecraft.client.Minecraft.getInstance().font; }

    public int getStringWidth(String s) {
        if (s == null) return 0;
        if (s.indexOf('\u00a7') >= 0 && (s.indexOf("\u00a7x") >= 0 || s.indexOf("\u00a7X") >= 0)) return font().width(toComponent(s));
        return font().width(s);
    }

    public int getCharWidth(char c) { return font().width(String.valueOf(c)); }

    /** 1.8.9 treated a color with no alpha as fully visible. */
    private static int fixAlpha(int c) { return (c & 0xFC000000) == 0 ? c | 0xFF000000 : c; }

    /** Turns text with § codes into real text with styles. Also reads exact colors written as §x§r§r§g§g§b§b. */
    public static net.minecraft.network.chat.MutableComponent toComponent(String s) {
        net.minecraft.network.chat.MutableComponent out = net.minecraft.network.chat.Component.empty();
        net.minecraft.network.chat.Style st = net.minecraft.network.chat.Style.EMPTY;
        StringBuilder run = new StringBuilder();
        int i = 0, n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '\u00a7' && i + 1 < n) {
                char k = Character.toLowerCase(s.charAt(i + 1));
                if (run.length() > 0) { out.append(net.minecraft.network.chat.Component.literal(run.toString()).setStyle(st)); run.setLength(0); }
                if (k == 'x' && i + 13 < n) {
                    StringBuilder hex = new StringBuilder();
                    boolean ok = true;
                    for (int j = 0; j < 6; j++) {
                        int at = i + 2 + j * 2;
                        if (at + 1 >= n || s.charAt(at) != '\u00a7') { ok = false; break; }
                        hex.append(s.charAt(at + 1));
                    }
                    if (ok) {
                        try {
                            st = net.minecraft.network.chat.Style.EMPTY.withColor(net.minecraft.network.chat.TextColor.fromRgb(Integer.parseInt(hex.toString(), 16)));
                            i += 14;
                            continue;
                        } catch (NumberFormatException ignored) {}
                    }
                }
                net.minecraft.ChatFormatting f = net.minecraft.ChatFormatting.getByCode(k);
                if (f != null) st = f == net.minecraft.ChatFormatting.RESET ? net.minecraft.network.chat.Style.EMPTY : (f.isColor() ? net.minecraft.network.chat.Style.EMPTY.withColor(f) : st.applyFormat(f));
                i += 2;
                continue;
            }
            run.append(c);
            i++;
        }
        if (run.length() > 0) out.append(net.minecraft.network.chat.Component.literal(run.toString()).setStyle(st));
        return out;
    }

    public int drawString(String s, float x, float y, int color, boolean shadow) {
        if (s == null || Gfx.g == null) return 0;
        color = fixAlpha(color);
        if (s.indexOf("\u00a7x") >= 0 || s.indexOf("\u00a7X") >= 0) {      // exact colors: draw it as real styled text
            net.minecraft.network.chat.Component comp = toComponent(s);
            Gfx.g.pose().pushMatrix();
            Gfx.g.pose().translate(x, y);
            Gfx.g.drawString(font(), comp, 0, 0, color, shadow);
            Gfx.g.pose().popMatrix();
            return (int) x + font().width(comp) + (shadow ? 1 : 0);
        }
        if (x == (int) x && y == (int) y) {
            Gfx.g.drawString(font(), s, (int) x, (int) y, color, shadow);
        } else {
            Gfx.g.pose().pushMatrix();
            Gfx.g.pose().translate(x, y);
            Gfx.g.drawString(font(), s, 0, 0, color, shadow);
            Gfx.g.pose().popMatrix();
        }
        return (int) x + getStringWidth(s) + (shadow ? 1 : 0);
    }

    public int drawString(String s, int x, int y, int color) { return drawString(s, (float) x, (float) y, color, false); }

    public int drawStringWithShadow(String s, float x, float y, int color) { return drawString(s, x, y, color, true); }

    public String trimStringToWidth(String s, int width) { return trimStringToWidth(s, width, false); }

    public String trimStringToWidth(String s, int width, boolean reverse) {
        if (s == null) return "";
        if (!reverse) return font().plainSubstrByWidth(s, width);
        StringBuilder b = new StringBuilder();
        for (int i = s.length() - 1; i >= 0; i--) {
            String next = s.charAt(i) + b.toString();
            if (getStringWidth(next) > width) break;
            b.insert(0, s.charAt(i));
        }
        return b.toString();
    }

    /** Breaks text into lines no wider than width (keeps the color of the line above). */
    public List<String> listFormattedStringToWidth(String text, int width) {
        List<String> out = new ArrayList<String>();
        if (text == null) return out;
        for (String para : text.split("\n", -1)) {
            String carry = "";
            String[] words = para.split(" ", -1);
            StringBuilder line = new StringBuilder();
            for (String w : words) {
                String tryLine = line.length() == 0 ? w : line + " " + w;
                if (getStringWidth(carry + tryLine) <= width || line.length() == 0) {
                    line.setLength(0);
                    line.append(tryLine);
                    while (getStringWidth(carry + line) > width && line.length() > 1) {   // one very long word
                        String full = line.toString();
                        String cut = trimStringToWidth(carry + full, width).substring(Math.min(carry.length(), trimStringToWidth(carry + full, width).length()));
                        if (cut.length() == 0) cut = full.substring(0, 1);
                        out.add(carry + cut);
                        carry = lastFormat(carry + cut);
                        line.setLength(0);
                        line.append(full.substring(cut.length()));
                    }
                } else {
                    out.add(carry + line);
                    carry = lastFormat(carry + line);
                    line.setLength(0);
                    line.append(w);
                }
            }
            out.add(carry + line);
        }
        return out;
    }

    /** The color/style codes still active at the end of s. */
    static String lastFormat(String s) {
        String col = "", style = "";
        for (int i = 0; i < s.length() - 1; i++) {
            if (s.charAt(i) != '§') continue;
            char c = Character.toLowerCase(s.charAt(i + 1));
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || c == 'r') { col = c == 'r' ? "" : "§" + c; style = ""; }
            else if (c >= 'k' && c <= 'o') style += "§" + c;
        }
        return col + style;
    }

    public int splitStringWidth(String text, int width) { return FONT_HEIGHT * listFormattedStringToWidth(text, width).size(); }

    public boolean getBidiFlag() { return false; }

    public boolean getUnicodeFlag() { return false; }
}
