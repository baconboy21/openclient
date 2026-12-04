package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Lists the enchantments on the item in your hand and on your armor. */
public class EnchantHud extends HudElement {
    public EnchantHud() {
        super("enchanthud", "Enchant Display", false, 0.01f, 0.2f);
        cat("Visual");
        bool("hand", "Show held item", true);
        bool("armor", "Show armor", true);
        bool("names", "Show item names (Diamond Helmet etc.)", true);
        bool("useful", "Only useful enchants (Sharpness, Protection...)", true);
        bool("short", "Short names (Sharp 5, Prot 4)", true);
        section("COLOR");
        col("ecolor", "Enchant text color", 0xB8B0D0);
        section("SETTINGS");
        section("GENERAL");
        bool("rainbow", "Rainbow text", false);
        section("SETTINGS");
        textOptions();
        bgOptions();
    }


    private static final String[] NAMES = new String[256];
    static {
        NAMES[0] = "Prot"; NAMES[1] = "Fire Prot"; NAMES[2] = "Feather"; NAMES[3] = "Blast Prot"; NAMES[4] = "Proj Prot";
        NAMES[7] = "Thorns"; NAMES[16] = "Sharp"; NAMES[19] = "KB"; NAMES[20] = "Fire"; NAMES[32] = "Eff";
        NAMES[48] = "Power"; NAMES[49] = "Punch"; NAMES[50] = "Flame";
    }

    /** Which enchants matter for this kind of item (Hypixel: swords, armor, bows, tools). */
    private static boolean useful(ItemStack st, int id) {
        net.minecraft.item.Item it = st.getItem();
        if (it instanceof net.minecraft.item.ItemSword) return id == 16 || id == 19 || id == 20;
        if (it instanceof net.minecraft.item.ItemArmor) return id == 0 || id == 3 || id == 4 || id == 7;
        if (it instanceof net.minecraft.item.ItemBow) return id == 48 || id == 49 || id == 50;
        if (it instanceof net.minecraft.item.ItemTool) return id == 32;
        return true;
    }

    private void add(List<String> out, List<Integer> col, ItemStack st, boolean names) {
        if (st == null) return;
        Map<Integer, Integer> map = EnchantmentHelper.getEnchantments(st);
        if (map == null || map.isEmpty()) return;
        int before = out.size();
        if (names) { out.add(st.getDisplayName()); col.add(0); }
        int head = out.size();
        for (Map.Entry<Integer, Integer> en : map.entrySet()) {
            int id = en.getKey().intValue(), lvl = en.getValue().intValue();
            if (getB("useful") && !useful(st, id)) continue;
            Enchantment ench = Enchantment.getEnchantmentById(id);
            if (ench == null) continue;
            String nm = (getB("short") && id >= 0 && id < 256 && NAMES[id] != null)
                    ? NAMES[id] + " " + lvl : ench.getTranslatedName(lvl);
            out.add((names ? "  " : "") + nm);
            col.add(1);
        }
        if (out.size() == head) {   // nothing useful on this item: drop its name too
            while (out.size() > before) { out.remove(out.size() - 1); col.remove(col.size() - 1); }
        }
    }

    public void draw(Minecraft mc, boolean preview) {
        List<String> lines = new ArrayList<String>();
        List<Integer> kind = new ArrayList<Integer>();
        boolean names = getB("names");
        if (preview || mc.thePlayer == null) {
            if (getB("hand")) {
                if (names) { lines.add("Diamond Sword"); kind.add(0); }
                lines.add((names ? "  " : "") + "Sharp 5"); kind.add(1);
                lines.add((names ? "  " : "") + "KB 2"); kind.add(1);
            }
            if (getB("armor")) {
                if (names) { lines.add("Diamond Helmet"); kind.add(0); }
                lines.add((names ? "  " : "") + "Prot 4"); kind.add(1);
            }
        } else {
            if (getB("hand")) add(lines, kind, mc.thePlayer.getHeldItem(), names);
            if (getB("armor")) for (int i = 3; i >= 0; i--) add(lines, kind, mc.thePlayer.inventory.armorInventory[i], names);
        }
        if (lines.isEmpty()) { w = 0; h = 0; return; }
        HF f = font();
        boolean sh = getB("shadow");
        float fh = f.height() + 1f, mw = 0f;
        for (String s : lines) mw = Math.max(mw, f.width(s));
        w = (int) mw + 10;
        h = (int) (fh * lines.size()) + 6;
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        int tc = color();
        boolean rb = getB("rainbow") || tuRainbow();
        int ec = rb ? tc : (0xFF000000 | (color("ecolor") & 0xFFFFFF));
        for (int i = 0; i < lines.size(); i++)
            f.draw(lines.get(i), 5, 3 + i * fh, kind.get(i) == 0 ? tc : ec, sh);
    }
}
