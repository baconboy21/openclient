package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** Bedwars Resource Display: iron / gold / diamonds / emeralds you carry, plus what you last saw in the team chest. */
public class ResourceHud extends HudElement {
    private static final String[] IDS = {"iron", "gold", "diamond", "emerald"};
    private static final String[] NAMES = {"Iron", "Gold", "Diamonds", "Emeralds"};
    private static final int[] TEXT = {0xFFFFFFFF, 0xFFFFD83A, 0xFF55FFFF, 0xFF55FF55};
    private static final int[] chest = new int[4];
    private static boolean chestSeen = false;
    private static Object lastWorld;
    private static ItemStack[] icons;

    public ResourceHud() {
        super("resourcehud", "BedWars Resource Display", false, 0.01f, 0.62f);
        cat("Visual");
        for (int i = 0; i < IDS.length; i++) bool("r_" + IDS[i], "Show " + NAMES[i], true);
        bool("icons", "Show item icons", true);
        bool("chest", "Show team chest amounts (as last seen)", false);
        bool("colored", "Color the numbers like the items", false);
        section("GENERAL");
        bool("rainbow", "Rainbow text", false);
        section("SETTINGS");
        textOptions();
        bgOptions();
        note = "Team chest: open your team chest once and the amounts inside are remembered and shown in (brackets) until you leave the game. Other people adding to it only show after you open it again.";
    }

    private static Item item(int i) {
        return i == 0 ? Items.iron_ingot : i == 1 ? Items.gold_ingot : i == 2 ? Items.diamond : Items.emerald;
    }

    private static int idx(ItemStack s) {
        if (s == null) return -1;
        Item it = s.getItem();
        for (int i = 0; i < 4; i++) if (it == item(i)) return i;
        return -1;
    }

    /** Called every client tick (from NewMods): reads the team chest while it is open. */
    public static void tick(Minecraft mc) {
        if (mc.theWorld != lastWorld) {
            lastWorld = mc.theWorld;
            chestSeen = false;
            for (int i = 0; i < 4; i++) chest[i] = 0;
        }
        if (mc.thePlayer == null || mc.currentScreen == null) return;
        Container c = mc.thePlayer.openContainer;
        if (!(c instanceof ContainerChest)) return;
        IInventory inv = ((ContainerChest) c).getLowerChestInventory();
        if (inv == null || inv.getDisplayName() == null) return;
        String t = inv.getDisplayName().getUnformattedText().toLowerCase();
        if (!t.contains("team") && !t.contains("ender")) return;
        int[] n = new int[4];
        for (int s = 0; s < inv.getSizeInventory(); s++) {
            ItemStack st = inv.getStackInSlot(s);
            int k = idx(st);
            if (k >= 0) n[k] += st.stackSize;
        }
        for (int i = 0; i < 4; i++) chest[i] = n[i];
        chestSeen = true;
    }

    private static int count(Minecraft mc, int k) {
        int n = 0;
        for (ItemStack s : mc.thePlayer.inventory.mainInventory) if (s != null && s.getItem() == item(k)) n += s.stackSize;
        return n;
    }

    public void draw(Minecraft mc, boolean preview) {
        if (icons == null) {
            icons = new ItemStack[4];
            for (int i = 0; i < 4; i++) icons[i] = new ItemStack(item(i));
        }
        HF f = font();
        boolean sh = getB("shadow"), ic = getB("icons"), ch = getB("chest");
        boolean rb = getB("rainbow") || tuRainbow(), colored = getB("colored");
        int tc = color();
        boolean real = !preview && mc.thePlayer != null;
        float fh = f.height();
        int rowH = ic ? 14 : (int) Math.ceil(fh) + 3;
        int tx = ic ? 22 : 5;
        int shown = 0;
        float mw = 0;
        String[] a = new String[4], b = new String[4];
        for (int i = 0; i < 4; i++) {
            if (!getB("r_" + IDS[i])) continue;
            a[i] = String.valueOf(real ? count(mc, i) : 0);
            b[i] = ch && (preview || chestSeen) ? " (" + (real ? chest[i] : 0) + ")" : "";
            mw = Math.max(mw, f.width(a[i] + b[i]));
            shown++;
        }
        if (shown == 0) { w = 0; h = 0; return; }
        w = (int) mw + tx + 6;
        h = shown * rowH + 6;
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        int y = 3;
        for (int i = 0; i < 4; i++) {
            if (a[i] == null) continue;
            if (ic) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(5f, y, 0f);
                GlStateManager.scale(0.75f, 0.75f, 1f);
                GlStateManager.enableRescaleNormal();
                RenderHelper.enableGUIStandardItemLighting();
                mc.getRenderItem().renderItemAndEffectIntoGUI(icons[i], 0, 0);
                RenderHelper.disableStandardItemLighting();
                GlStateManager.disableLighting();
                GlStateManager.popMatrix();
                GlStateManager.enableBlend();
                GlStateManager.color(1f, 1f, 1f, 1f);
            }
            int col = rb ? tc : (colored ? TEXT[i] : tc);
            float ty = y + (rowH - 3 - fh) / 2f + (ic ? 1f : 0f);
            f.draw(a[i], tx, ty, col, sh);
            if (b[i].length() > 0) f.draw(b[i], tx + f.width(a[i]), ty, rb ? tc : 0xFFAAAAAA, sh);
            y += rowH;
        }
    }
}
