package com.openclient;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A HUD element that is just lines of text. */
public abstract class TextHud extends HudElement {
    public TextHud(String id, String name, boolean on, float x, float y) {
        super(id, name, on, x, y);
        textOptions();
        bgOptions();
        section("GENERAL");
        bool("label", "Show label (like FPS:)", true);
        bool("reverse", "Reverse text (60 FPS)", false);
        bool("brackets", "Brackets [ ]", false);
        section("COLOR");
        bool("rainbow", "Rainbow text", false);
        section("SETTINGS");
    }

    protected abstract List<String> lines(Minecraft mc, boolean preview);

    protected static List<String> list(String... s) {
        return Arrays.asList(s);
    }

    /** Applies label / reverse / brackets to one line. */
    private String style(String s, boolean label, boolean reverse, boolean brackets) {
        String t = s;
        int i = t.indexOf(": ");
        if (i > 0 && (!label || reverse)) {
            String lab = t.substring(0, i), val = t.substring(i + 2);
            t = !label ? val : val + " " + lab;
        }
        return brackets ? "[" + t + "]" : t;
    }

    @Override
    public void draw(Minecraft mc, boolean preview) {
        List<String> ls = lines(mc, preview);
        if (ls == null || ls.isEmpty()) {
            if (preview) {
                ls = list(name);
            } else {
                w = 0; h = 0;
                return;
            }
        }
        boolean label = getB("label"), reverse = getB("reverse"), brackets = getB("brackets");
        List<String> out = new ArrayList<String>();
        for (String s : ls) out.add(style(s, label, reverse, brackets));
        HF f = font();
        float maxW = 0;
        for (String s : out) maxW = Math.max(maxW, f.width(s));
        int lh = (int) Math.ceil(f.height()) + 2;
        w = (int) Math.ceil(maxW) + 10;
        h = out.size() * lh + 4;
        if (mcStyle()) net.minecraft.client.gui.Gui.drawRect(0, 0, w, h, 0x90606068);       // [MC]: plain gray box
        else if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        else if (getB("border")) drawBox(0, 0, w, h, 0);
        int yy = 3;
        boolean sh = getB("shadow");
        int col = color();
        for (String s : out) {
            f.draw(s, 5, yy, col, sh);
            yy += lh;
        }
    }
}
