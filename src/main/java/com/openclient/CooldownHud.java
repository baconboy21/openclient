package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.client.gui.Gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cooldowns: when you use an ender pearl, golden apple, fire charge, snowball or egg, a countdown shows up.
 * Minecraft 1.8 has no real cooldowns, so we count from the moment the item gets used up from your hand
 * (you pick how many seconds for your server).
 */
public class CooldownHud extends HudElement {
    private static final Object[][] TRACK = {
            {"pearl", "Ender Pearl", 15f},
            {"gapple", "Golden Apple", 3f},
            {"fireball", "Fire Charge", 1f},
            {"snowball", "Snowball", 1f},
            {"egg", "Egg", 3f}};

    private static Item itemFor(String key) {
        if (key.equals("pearl")) return Items.ender_pearl;
        if (key.equals("gapple")) return Items.golden_apple;
        if (key.equals("fireball")) return Items.fire_charge;
        if (key.equals("snowball")) return Items.snowball;
        return Items.egg;
    }

    private static String keyFor(Item it) {
        for (Object[] t : TRACK) if (itemFor((String) t[0]) == it) return (String) t[0];
        return null;
    }

    private static final Map<String, Long> until = new HashMap<String, Long>();
    private static final Map<String, Long> total = new HashMap<String, Long>();
    private static Item lastItem = null;
    private static int lastCnt = 0, lastSlot = -1;
    private static long useKeyAt = 0;

    public CooldownHud() {
        super("cooldowns", "Cooldowns", true, 0.40f, 0.78f);
        textOptions();
        bgOptions();
        num("namesize", "Item name size", 0.5f, 1.5f, 0.05f, 0.8f);
        num("timesize", "Time (seconds) size", 0.4f, 1.5f, 0.05f, 0.65f);
        col("timecolor", "Time color", 0xFFE070);
        for (Object[] t : TRACK) {
            bool((String) t[0], (String) t[1], true);
            num(t[0] + "_s", t[1] + " (seconds)", 0.5f, 60f, 0.5f, ((Float) t[2]).floatValue());
        }
        note = "Minecraft 1.8 has no real cooldowns, so this counts down from the moment you use the item up. Set the seconds to match your server.";
    }

    /** Every client tick: did the item in your hand just get used? */
    public static void tick(Minecraft mc) {
        EntityPlayerSP p = mc.thePlayer;
        if (p == null) { lastItem = null; return; }
        if (mc.gameSettings.keyBindUseItem.isKeyDown()) useKeyAt = System.currentTimeMillis();
        ItemStack held = p.getHeldItem();
        Item hi = held == null ? null : held.getItem();
        int cnt = held == null ? 0 : held.stackSize;
        int slot = p.inventory.currentItem;
        if (slot == lastSlot && lastItem != null && mc.currentScreen == null && !p.capabilities.isCreativeMode
                && System.currentTimeMillis() - useKeyAt < 600) {
            boolean used = (hi == lastItem && cnt < lastCnt) || (hi == null && lastCnt == 1);
            if (used) {
                String key = keyFor(lastItem);
                Registry.cooldowns.start(key);
            }
        }
        lastSlot = slot;
        lastItem = hi;
        lastCnt = cnt;
    }

    private void start(String key) {
        if (key == null || !getB(key)) return;
        long ms = (long) (getF(key + "_s") * 1000f);
        until.put(key, System.currentTimeMillis() + ms);
        total.put(key, ms);
    }

    public void draw(Minecraft mc, boolean preview) {
        long now = System.currentTimeMillis();
        List<Object[]> rows = new ArrayList<Object[]>();   // {key, label, remaining ms, total ms}
        for (Object[] t : TRACK) {
            String key = (String) t[0];
            if (preview) {
                if (key.equals("pearl")) rows.add(new Object[]{key, t[1], Long.valueOf(8200L), Long.valueOf(15000L)});
                else if (key.equals("gapple")) rows.add(new Object[]{key, t[1], Long.valueOf(1500L), Long.valueOf(3000L)});
                continue;
            }
            Long e = until.get(key);
            if (e == null || e.longValue() <= now || !getB(key)) continue;
            rows.add(new Object[]{key, t[1], Long.valueOf(e.longValue() - now), total.get(key)});
        }
        HF f = font();
        float ns = getF("namesize"), ts = getF("timesize");
        int rowH = 20;
        float nameMax = 0f;
        for (Object[] r : rows) nameMax = Math.max(nameMax, f.width((String) r[1]) * ns);
        int bw = Math.max(70, (int) (22 + nameMax + 8 + f.width("88.8s") * ts + 4));      // wide enough for the longest name + the time
        h = rows.size() * rowH;
        w = bw;
        if (rows.isEmpty()) return;
        if (getB("bg")) drawBox(0, 0, bw, h, bgColor());
        int y = 0;
        for (Object[] r : rows) {
            String key = (String) r[0];
            long rem = ((Long) r[2]).longValue(), tot = Math.max(1L, ((Long) r[3]).longValue());
            GlStateManager.enableRescaleNormal();
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(new ItemStack(itemFor(key)), 2, y + 2);
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableLighting();
            String secs = String.format("%.1fs", rem / 1000f);
            GlStateManager.pushMatrix();
            GlStateManager.translate(22f, y + 3f, 0f);
            GlStateManager.scale(ns, ns, 1f);
            f.draw((String) r[1], 0f, 0f, color(), getB("shadow"));
            GlStateManager.popMatrix();
            GlStateManager.pushMatrix();
            GlStateManager.translate(bw - 3f - f.width(secs) * ts, y + 2f, 0f);               // small, top right
            GlStateManager.scale(ts, ts, 1f);
            f.draw(secs, 0f, 0f, 0xFF000000 | color("timecolor"), getB("shadow"));
            GlStateManager.popMatrix();
            int bx = 22, bwid = bw - 26, by = y + rowH - 5;
            Gui.drawRect(bx, by, bx + bwid, by + 2, 0x55FFFFFF);
            Gui.drawRect(bx, by, bx + Math.max(1, (int) (bwid * (rem / (float) tot))), by + 2, 0xFF000000 | color("tcolor"));
            y += rowH;
        }
    }
}
