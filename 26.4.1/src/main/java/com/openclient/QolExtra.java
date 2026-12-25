package com.openclient;

import com.openclient.compat.EnumChatFormatting;
import com.openclient.compat.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Quality of life mods for 1.21.11 (any server): Shulker Preview, Inventory Search, Streamer Mode, Totem Counter,
 * Durability Warning and Chat Filter. They only show you things you can already see. Nothing is sent anywhere.
 */
public final class QolExtra {
    private QolExtra() {}

    private static boolean on(Module m) { return m != null && m.isOn(); }

    // ================================================================== Shulker Preview

    /** What is inside a shulker box, as a picture for the tooltip. */
    public record ShulkerTip(List<ItemStack> items, int tint) implements TooltipComponent {}

    /** Draws the 9 x 3 grid of items under the tooltip. */
    public static final class ShulkerTipDraw implements ClientTooltipComponent {
        private final ShulkerTip t;
        public ShulkerTipDraw(ShulkerTip t) { this.t = t; }

        @Override public int getHeight(Font f) { return 3 * 18 + 4; }
        @Override public int getWidth(Font f) { return 9 * 18 + 2; }

        @Override
        public void extractImage(Font f, int x, int y, int w, int h, GuiGraphicsExtractor g) {
            int bg = 0xC0000000 | (t.tint() & 0xFFFFFF);
            g.fill(x, y, x + 9 * 18 + 2, y + 3 * 18 + 2, bg);
            for (int i = 0; i < 27; i++) {
                int sx = x + 1 + (i % 9) * 18, sy = y + 1 + (i / 9) * 18;
                g.fill(sx, sy, sx + 18, sy + 18, 0x40000000);
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x30FFFFFF);
                if (i < t.items().size()) {
                    ItemStack s = t.items().get(i);
                    if (!s.isEmpty()) {
                        g.item(s, sx + 1, sy + 1);
                        g.itemDecorations(f, s, sx + 1, sy + 1);
                    }
                }
            }
        }
    }

    /** Used by the ItemStack mixin: a shulker box's contents, or null for every other item. */
    public static ShulkerTip shulkerTip(ItemStack s) {
        if (!on(Registry.shulkerPreview) || s == null || s.isEmpty()) return null;
        if (!(s.getItem() instanceof net.minecraft.world.item.BlockItem bi) || !(bi.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock sb)) return null;
        net.minecraft.world.item.component.ItemContainerContents c = s.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (c == null) return null;
        net.minecraft.core.NonNullList<ItemStack> list = net.minecraft.core.NonNullList.withSize(27, ItemStack.EMPTY);
        c.copyInto(list);
        boolean any = false;
        for (ItemStack it : list) if (!it.isEmpty()) any = true;
        if (!any) return null;
        int tint = 0x6B4C7A;                                         // the normal purple shulker
        if (Registry.shulkerPreview.getB("color") && sb.getColor() != null) tint = DYES[sb.getColor().ordinal()];
        return new ShulkerTip(new ArrayList<ItemStack>(list), darker(tint));
    }

    /** Minecraft's dye colors, white to black. */
    private static final int[] DYES = {0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52, 0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    private static int darker(int rgb) {
        int r = ((rgb >> 16) & 255) * 45 / 100, g = ((rgb >> 8) & 255) * 45 / 100, b = (rgb & 255) * 45 / 100;
        return (r << 16) | (g << 8) | b;
    }

    // ================================================================== Inventory Search

    private static EditBox box;
    private static Screen boxScreen;

    private static boolean searchable(Screen s) {
        return on(Registry.invSearch) && s instanceof AbstractContainerScreen
                && !(s instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen);
    }

    /** Adds the search box when a chest or your inventory opens. */
    public static void afterInit(Screen s) {
        if (!searchable(s)) { if (boxScreen == s) { box = null; boxScreen = null; } return; }
        String keep = box != null && boxScreen == s ? box.getValue() : "";
        Font f = net.minecraft.client.Minecraft.getInstance().font;
        box = new EditBox(f, 0, 0, 90, 12, Component.literal("Search"));
        box.setHint(Component.literal("§7Search items..."));
        box.setMaxLength(40);
        box.setValue(keep);
        boxScreen = s;
        net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(s).add(box);
        place(s);
    }

    private static void place(Screen s) {
        if (box == null || boxScreen != s) return;
        com.openclient.mixin.ContainerScreenAccess a = (com.openclient.mixin.ContainerScreenAccess) s;
        box.setX(a.oc$left() + a.oc$width() - 90);
        box.setY(Math.max(2, a.oc$top() - 14));
    }

    public static void beforeRender(Screen s) { place(s); }

    /** Every item that does not match goes dark, so the ones you look for stand out. */
    public static void afterRender(Screen s, GuiGraphicsExtractor g) {
        if (box == null || boxScreen != s || !searchable(s)) return;
        String q = box.getValue().trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return;
        com.openclient.mixin.ContainerScreenAccess a = (com.openclient.mixin.ContainerScreenAccess) s;
        int left = a.oc$left(), top = a.oc$top();
        for (Slot sl : ((AbstractContainerScreen<?>) s).getMenu().slots) {
            if (!sl.isActive()) continue;
            ItemStack st = sl.getItem();
            int x = left + sl.x, y = top + sl.y;
            if (!st.isEmpty() && matches(st, q)) g.fill(x - 1, y - 1, x + 17, y + 17, 0x5533AAFF);
            else g.fill(x, y, x + 16, y + 16, 0xC0101010);
        }
    }

    private static boolean matches(ItemStack st, String q) {
        String name = EnumChatFormatting.getTextWithoutFormattingCodes(st.getHoverName().getString()).toLowerCase(Locale.ROOT);
        if (name.contains(q)) return true;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().replace('_', ' ');
        if (id.contains(q)) return true;
        ShulkerTip t = shulkerTip(st);                               // a shulker box that has the item inside counts too
        if (t != null) for (ItemStack in : t.items()) if (!in.isEmpty() && matches(in, q)) return true;
        return false;
    }

    /** While you type in the box, keys go to the box (so E does not close the chest). True = used. */
    public static boolean typing(Screen s, net.minecraft.client.input.KeyEvent e) {
        if (box == null || boxScreen != s || !box.isFocused()) return false;
        if (e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE || e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN) {
            box.setFocused(false);
            s.setFocused(null);
            return true;
        }
        box.keyPressed(e);
        return true;
    }

    /** Clicking anywhere else stops typing. */
    public static void click(Screen s, double mx, double my) {
        if (box == null || boxScreen != s) return;
        if (!box.isMouseOver(mx, my) && box.isFocused()) { box.setFocused(false); s.setFocused(null); }
    }

    // ================================================================== Streamer Mode

    public static boolean streamer() { return on(Registry.streamer); }

    public static boolean hideCoords() { return streamer() && Registry.streamer.getB("coords"); }

    public static boolean hideIp() { return streamer() && Registry.streamer.getB("ip"); }

    /** Scoreboard lines with the server address get the replacement text. */
    public static String scoreboardLine(String line) {
        if (!hideIp() || line == null) return line;
        String ip = G.serverAddress();
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(line);
        if (plain == null) return line;
        String p = plain.toLowerCase(Locale.ROOT).replace(" ", "");
        if ((ip != null && p.contains(ip.toLowerCase(Locale.ROOT).split(":")[0])) || p.matches(".*\\b[a-z0-9-]+\\.(net|com|org|gg|io|me|us|co)\\b.*")) {
            return "§7" + Registry.streamer.getS("iptext");
        }
        return line;
    }

    // ================================================================== Totem Counter

    private static int lastTotems = -1, pops = 0;
    private static long lastPopAt = 0L;

    public static int totems() {
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        if (p == null) return 0;
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)) n += s.getCount();
        }
        return n;
    }

    /** Totems you have, and how many you used in this fight (the count starts over 2 minutes after your last pop, or when you die). */
    public static class TotemHud extends TextHud {
        public TotemHud() {
            super("totemhud", "Totem Counter", false, 0.01f, 0.42f);
            cat("Utility");
            bool("pops", "Count totems you used this fight", true);
            bool("hidezero", "Hide when you have no totems", false);
            note = "Shows how many Totems of Undying you have (inventory and off hand together), and how many you popped in this fight.";
        }

        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return getB("pops") ? list("Totems: 6", "Pops: 2") : list("Totems: 6");
            net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
            if (p == null) return list();
            int n = totems();
            if (p.isDeadOrDying()) { pops = 0; lastTotems = -1; }
            if (lastTotems >= 0 && n < lastTotems && p.getHealth() > 0) { pops += lastTotems - n; lastPopAt = System.currentTimeMillis(); }
            lastTotems = n;
            if (pops > 0 && System.currentTimeMillis() - lastPopAt > 120000L) pops = 0;
            if (n == 0 && getB("hidezero") && pops == 0) return list();
            String c = n == 0 ? "§c" : n <= 2 ? "§e" : "";
            return getB("pops") && pops > 0 ? list("Totems: " + c + n, "Pops: " + pops) : list("Totems: " + c + n);
        }
    }

    // ================================================================== Durability Warning

    private static final boolean[] warned = new boolean[6];
    private static int duraTick = 0;

    public static void tick() {
        Module m = Registry.duraWarn;
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        if (!on(m) || p == null || (duraTick++ % 10) != 0) return;
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET,
                net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.entity.EquipmentSlot.OFFHAND};
        float limit = m.getF("percent") / 100f;
        for (int i = 0; i < slots.length; i++) {
            ItemStack s = p.getItemBySlot(slots[i]);
            if (s.isEmpty() || !s.isDamageableItem() || s.getMaxDamage() <= 0) { warned[i] = false; continue; }
            if (i >= 4 && !m.getB("tools")) { warned[i] = false; continue; }
            int left = s.getMaxDamage() - s.getDamageValue();
            float pct = left / (float) s.getMaxDamage();
            if (pct > limit + 0.05f) { warned[i] = false; continue; }
            if (pct <= limit && !warned[i]) {
                warned[i] = true;
                if (m.getB("sound")) KillAudio.ui(net.minecraft.sounds.SoundEvents.ANVIL_LAND, 0.4f, 1.6f);
                if (m.getB("popup")) {
                    net.minecraft.client.gui.components.toasts.SystemToast.addOrUpdate(Minecraft.real().gui.toastManager(), DURA,
                            Component.literal("§cAlmost broken!"), Component.literal(s.getHoverName().getString() + ": " + left + " uses left"));
                }
            }
        }
    }

    private static final net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId DURA = new net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId(4000L);

    // ================================================================== Chat Filter

    /** True = hide this chat line (it has one of your words). */
    public static boolean filtered(Component msg) {
        Module m = Registry.chatFilter;
        if (!on(m) || msg == null) return false;
        String plain = EnumChatFormatting.getTextWithoutFormattingCodes(msg.getString());
        if (plain == null) return false;
        String low = plain.toLowerCase(Locale.ROOT);
        for (String w : m.getS("words").split(",")) {
            String t = w.trim().toLowerCase(Locale.ROOT);
            if (t.length() >= 2 && low.contains(t)) return true;
        }
        return false;
    }
}
