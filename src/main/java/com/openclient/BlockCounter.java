package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Block Counter: how many blocks you have left, with the block's own picture (so a texture pack's picture shows too).
 * Count the block in your hand, only wool (Bed Wars), or every block.
 */
public class BlockCounter extends HudElement {
    public BlockCounter() {
        super("blockcounter", "Block Counter", false, 0.52f, 0.62f);
        cat("Utility");
        cycle("count", "What to count", new String[]{"The block in your hand", "Wool only", "All blocks"}, 0);
        bool("onlyhold", "Only show while holding a block", false);
        bool("label", "Show the word Blocks", false);
        bool("icon", "Show the block's picture", true);
        col("lowcol", "Color when you're running low", 0xFF5555);
        num("low", "Running low below", 0f, 64f, 1f, 16f);
        textOptions();
        bgOptions();
        note = "Shows how many blocks you have left, with the block's own picture (from your texture pack too). Count the block in your hand, only wool (great for Bed Wars), or every block.";
    }

    private static boolean isBlock(ItemStack s) { return s != null && s.getItem() instanceof ItemBlock; }

    private static boolean isWool(ItemStack s) { return s != null && s.getItem() == Item.getItemFromBlock(Blocks.wool); }

    @Override
    public void draw(Minecraft mc, boolean preview) {
        EntityPlayer p = mc.thePlayer;
        ItemStack show;
        int n;
        if (preview || p == null) {
            show = new ItemStack(Blocks.wool, 1, 0);
            n = 48;
        } else {
            ItemStack held = p.getHeldItem();
            int mode = getI("count");
            if ((getB("onlyhold") || mode == 0) && !isBlock(held)) { w = 0; h = 0; return; }
            show = null;
            n = 0;
            Map<String, ItemStack> kind = new HashMap<String, ItemStack>();
            Map<String, Integer> most = new HashMap<String, Integer>();
            for (ItemStack s : p.inventory.mainInventory) {
                if (!isBlock(s)) continue;
                boolean counts = mode == 2 || (mode == 1 && isWool(s))
                        || (mode == 0 && s.getItem() == held.getItem() && s.getMetadata() == held.getMetadata());
                if (!counts) continue;
                n += s.stackSize;
                String k = Item.getIdFromItem(s.getItem()) + ":" + s.getMetadata();
                kind.put(k, s);
                Integer c = most.get(k);
                most.put(k, (c == null ? 0 : c) + s.stackSize);
            }
            if (isBlock(held) && (mode != 1 || isWool(held))) show = held;
            else {
                String best = null; int bc = 0;
                for (Map.Entry<String, Integer> e : most.entrySet()) if (e.getValue() > bc) { bc = e.getValue(); best = e.getKey(); }
                if (best != null) show = kind.get(best);
            }
        }
        HF f = font();
        String txt = (getB("label") ? "Blocks: " : "") + n;
        boolean icon = getB("icon") && show != null;
        int tx = icon ? 20 : 4;
        w = (int) (tx + f.width(txt) + 5);
        h = 20;
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        if (icon) {
            GlStateManager.pushMatrix();
            GlStateManager.enableRescaleNormal();
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(show, 2, 2);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableLighting();
            GlStateManager.popMatrix();
            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
        int c = n < getF("low") ? 0xFF000000 | color("lowcol") : color();
        f.draw(txt, tx, 6, c, getB("shadow"));
    }
}
