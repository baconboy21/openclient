package com.openclient;

import com.openclient.compat.EnumChatFormatting;
import com.openclient.compat.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Chat Search, Block Counter, Drop Protection, Item Pickup Feed and Last Stack Warning.
 * All of them only look at your own game. Nothing is sent anywhere.
 */
public final class QolHold {
    private QolHold() {}

    private static boolean on(Module m) { return m != null && m.isOn(); }

    /** Every game tick. */
    public static void tick() {
        pickupTick();
        stackTick();
    }

    // ================================================================== Chat Search

    private static EditBox search;
    private static Screen searchScreen;
    private static String query = "";

    /** Chat lines shown while you search: only the ones with your words. */
    public static boolean hideWhileSearching(Component c) {
        if (query.isEmpty() || c == null) return false;
        String p = EnumChatFormatting.getTextWithoutFormattingCodes(c.getString());
        return p == null || !p.toLowerCase(Locale.ROOT).contains(query);
    }

    private static void setQuery(String q) {
        String n = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (n.equals(query)) return;
        query = n;
        try { Minecraft.real().gui.hud.getChat().rescaleChat(); } catch (Throwable ignored) {}
    }

    public static void chatInit(Screen s) {
        if (!(s instanceof net.minecraft.client.gui.screens.ChatScreen)) return;
        search = null; searchScreen = s;
        setQuery("");
        if (!on(Registry.chatSearch)) return;
        net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents.allowKeyPress(s).register((sc, e) -> {
            boolean ctrl = (e.modifiers() & com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL) != 0;
            if (ctrl && e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_F) { openSearch(sc); return false; }
            if (search != null && search.isFocused()) {
                if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
                    search.setFocused(false);
                    sc.setFocused(null);
                    return false;
                }
            }
            return true;
        });
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.remove(s).register(sc -> { setQuery(""); search = null; });
    }

    private static void openSearch(Screen s) {
        if (search == null) {
            search = new EditBox(Minecraft.real().font, 2, s.height - 28, 160, 12, Component.literal("Search chat"));
            search.setHint(Component.literal("§7Search chat... (Ctrl+F)"));
            search.setMaxLength(60);
            search.setResponder(QolHold::setQuery);
            net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(s).add(search);
        }
        s.setFocused(search);
        search.setFocused(true);
    }

    // ================================================================== Block Counter

    private static boolean isWool(ItemStack s) { return s.is(net.minecraft.tags.ItemTags.WOOL); }

    private static boolean isBlock(ItemStack s) {
        return !s.isEmpty() && s.getItem() instanceof net.minecraft.world.item.BlockItem;
    }

    /** How many blocks you have, and the block whose picture is shown (your texture pack's picture). */
    public static class BlockHud extends HudElement {
        public BlockHud() {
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

        @Override
        public void draw(Minecraft mc, boolean preview) {
            net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
            ItemStack show;
            int n;
            if (preview || p == null) {
                show = new ItemStack(net.minecraft.world.item.Items.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE));
                n = 48;
            } else {
                ItemStack held = p.getMainHandItem();
                int mode = getI("count");
                if (getB("onlyhold") && !isBlock(held)) { w = 0; h = 0; return; }
                show = ItemStack.EMPTY;
                n = 0;
                java.util.Map<net.minecraft.world.item.Item, Integer> most = new java.util.HashMap<net.minecraft.world.item.Item, Integer>();
                for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                    ItemStack s = p.getInventory().getItem(i);
                    if (!isBlock(s)) continue;
                    boolean counts = mode == 2 || (mode == 1 && isWool(s)) || (mode == 0 && isBlock(held) && s.is(held.getItem()));
                    if (!counts) continue;
                    n += s.getCount();
                    most.merge(s.getItem(), s.getCount(), Integer::sum);
                }
                if (isBlock(held) && (mode != 1 || isWool(held))) show = held;
                else {
                    net.minecraft.world.item.Item best = null; int bc = 0;
                    for (java.util.Map.Entry<net.minecraft.world.item.Item, Integer> e : most.entrySet()) if (e.getValue() > bc) { bc = e.getValue(); best = e.getKey(); }
                    if (best != null) show = new ItemStack(best);
                }
                if (mode == 0 && !isBlock(held)) { w = 0; h = 0; return; }
                if (show.isEmpty() && n == 0 && mode != 0) show = ItemStack.EMPTY;
            }
            HF f = font();
            String txt = (getB("label") ? "Blocks: " : "") + n;
            boolean icon = getB("icon") && !show.isEmpty();
            int tx = icon ? 20 : 4;
            w = (int) (tx + f.width(txt) + 5);
            h = 20;
            if (getB("bg")) drawBox(0, 0, w, h, bgColor());
            if (icon) G.item(show, 2, 2);
            int c = n < getF("low") ? 0xFF000000 | color("lowcol") : color();
            f.draw(txt, tx, 6, c, getB("shadow"));
        }
    }

    // ================================================================== Drop Protection

    private static long confirmUntil = 0L;
    private static net.minecraft.world.item.Item confirmItem = null;

    public static boolean valuable(ItemStack s) {
        Module m = Registry.dropProtect;
        if (s == null || s.isEmpty() || m == null) return false;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        if (m.getB("swords") && s.is(net.minecraft.tags.ItemTags.SWORDS)) return true;
        if (m.getB("netherite") && id.startsWith("netherite_")) return true;
        if (m.getB("elytra") && s.is(net.minecraft.world.item.Items.ELYTRA)) return true;
        if (m.getB("shulker") && s.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock) return true;
        if (m.getB("totem") && s.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) return true;
        if (m.getB("enchanted") && s.isEnchanted() && s.isDamageableItem()) return true;
        if (m.getB("rare") && (id.equals("enchanted_golden_apple") || id.equals("beacon") || id.equals("spawner") || id.equals("nether_star")
                || id.equals("dragon_egg") || id.equals("trident") || id.equals("mace") || id.equals("heavy_core"))) return true;
        for (String w : m.getS("extra").split(",")) if (w.trim().length() > 0 && id.equals(w.trim().toLowerCase(Locale.ROOT).replace(' ', '_'))) return true;
        return false;
    }

    /** True = stop this drop (the first press only asks; a second press within 2 seconds really drops it). */
    public static boolean blockDrop(ItemStack s) {
        if (!on(Registry.dropProtect) || !valuable(s)) return false;
        long now = System.currentTimeMillis();
        if (now < confirmUntil && confirmItem == s.getItem()) { confirmUntil = 0L; return false; }
        confirmUntil = now + 2000L;
        confirmItem = s.getItem();
        Minecraft.real().gui.hud.setOverlayMessage(Component.literal("§eDrop " + s.getHoverName().getString() + "? Press again to drop it."), false);
        KillAudio.ui(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS, 0.6f, 1.0f);
        return true;
    }

    // ================================================================== Item Pickup Feed

    private static final class Pick { ItemStack item; int count; long at; }
    private static final List<Pick> picks = new ArrayList<Pick>();

    /** Called when the server says you picked up an item. */
    public static void picked(net.minecraft.world.entity.Entity e, int amount) {
        if (!on(Registry.pickupFeed) || !(e instanceof net.minecraft.world.entity.item.ItemEntity ie)) return;
        ItemStack s = ie.getItem();
        if (s.isEmpty()) return;
        int n = amount > 0 ? amount : s.getCount();
        long now = System.currentTimeMillis();
        for (Pick p : picks) {
            if (ItemStack.isSameItemSameComponents(p.item, s) && now - p.at < 4000L) { p.count += n; p.at = now; return; }
        }
        Pick p = new Pick();
        p.item = s.copyWithCount(1); p.count = n; p.at = now;
        picks.add(0, p);
        while (picks.size() > 8) picks.remove(picks.size() - 1);
    }

    private static void pickupTick() {
        long now = System.currentTimeMillis();
        picks.removeIf(p -> now - p.at > 5000L);
    }

    public static class PickupHud extends HudElement {
        public PickupHud() {
            super("pickupfeed", "Item Pickup Feed", false, 0.01f, 0.70f);
            cat("Utility");
            num("max", "How many lines", 1f, 8f, 1f, 5f);
            bool("icon", "Show the item's picture", true);
            textOptions();
            bgOptions();
            note = "A short list of what you just picked up, like \"+3 Diamond\". Lines fade away after a few seconds.";
        }

        @Override
        public void draw(Minecraft mc, boolean preview) {
            List<Pick> list = picks;
            if (preview) {
                list = new ArrayList<Pick>();
                Object[][] ex = {{net.minecraft.world.item.Items.DIAMOND, 3}, {net.minecraft.world.item.Items.IRON_INGOT, 16}, {net.minecraft.world.item.Items.EMERALD, 1}};
                for (Object[] o : ex) { Pick p = new Pick(); p.item = new ItemStack((net.minecraft.world.item.Item) o[0]); p.count = (Integer) o[1]; p.at = System.currentTimeMillis(); list.add(p); }
            }
            int max = Math.round(getF("max"));
            if (list.isEmpty()) { w = 0; h = 0; return; }
            HF f = font();
            boolean icon = getB("icon");
            int rowH = icon ? 18 : 11, n = Math.min(max, list.size());
            float mw = 0;
            for (int i = 0; i < n; i++) mw = Math.max(mw, f.width(label(list.get(i))));
            w = (int) ((icon ? 20 : 4) + mw + 5);
            h = n * rowH + 2;
            if (getB("bg")) drawBox(0, 0, w, h, bgColor());
            long now = System.currentTimeMillis();
            for (int i = 0; i < n; i++) {
                Pick p = list.get(i);
                float age = (now - p.at) / 1000f;
                int a = preview ? 255 : (int) (255 * Math.max(0.15f, Math.min(1f, (5f - age) / 1.0f)));
                int y = 1 + i * rowH;
                if (icon) G.item(p.item, 2, y + 1);
                int c = (a << 24) | (color() & 0xFFFFFF);
                f.draw(label(p), icon ? 20 : 4, y + (icon ? 5 : 1), c, getB("shadow"));
            }
        }

        private static String label(Pick p) { return "§a+" + p.count + "§r " + p.item.getHoverName().getString(); }
    }

    // ================================================================== Last Stack Warning

    private static final String[] CATS = {"pearls", "blocks", "food", "arrows", "rockets", "totems"};
    private static final int[] LIMIT = {4, 32, 5, 16, 8, 1};
    private static final boolean[] warned = new boolean[CATS.length];
    private static int stackT = 0;

    private static int count(net.minecraft.client.player.LocalPlayer p, int cat) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            boolean m = switch (cat) {
                case 0 -> s.is(net.minecraft.world.item.Items.ENDER_PEARL);
                case 1 -> isBlock(s);
                case 2 -> s.has(net.minecraft.core.component.DataComponents.FOOD);
                case 3 -> s.is(net.minecraft.tags.ItemTags.ARROWS);
                case 4 -> s.is(net.minecraft.world.item.Items.FIREWORK_ROCKET);
                default -> s.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);
            };
            if (m) n += s.getCount();
        }
        return n;
    }

    private static final int[] last = {-1, -1, -1, -1, -1, -1};
    private static final String[] NAMES = {"ender pearls", "blocks", "food", "arrows", "rockets", "totems"};

    private static void stackTick() {
        Module m = Registry.lastStack;
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        if (!on(m) || p == null || (stackT++ % 10) != 0) return;
        for (int c = 0; c < CATS.length; c++) {
            if (!m.getB(CATS[c])) { warned[c] = false; last[c] = -1; continue; }
            int n = count(p, c);
            if (n > LIMIT[c]) warned[c] = false;
            // only when it goes down by using it (not when you just never had any)
            if (!warned[c] && n <= LIMIT[c] && last[c] > n) {
                warned[c] = true;
                if (m.getB("sound")) KillAudio.ui(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT, 0.7f, 0.8f);
                net.minecraft.client.gui.components.toasts.SystemToast.addOrUpdate(Minecraft.real().gui.toastManager(), LOW,
                        Component.literal("§eRunning low!"), Component.literal(n == 0 ? "You're out of " + NAMES[c] + "." : "Only " + n + " " + NAMES[c] + " left."));
            }
            last[c] = n;
        }
    }

    private static final net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId LOW = new net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId(3500L);
}
