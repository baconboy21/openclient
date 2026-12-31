package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Locale;

/** Drop Protection: swords and other good items need two presses to drop, in your hand and in your inventory. */
public final class DropGuard {
    static Module build() {
        Module m = new Module("dropprotect", "Drop Protection", "Misc", true)
                .bool("swords", "Swords", true)
                .bool("tools", "Pickaxes, axes, shovels and shears", true)
                .bool("bows", "Bows", true)
                .bool("armor", "Armor", true)
                .bool("enchanted", "Anything enchanted", true)
                .bool("rare", "God apples, beacons and nether stars", true)
                .bool("sound", "Play a sound when it stops a drop", true)
                .text("extra", "More items (like ender_pearl, egg)", "");
        m.note = "Good items need two presses to drop (Q twice, or throwing them out of your inventory twice), so you never lose your sword by accident. Works on any server.";
        return m;
    }

    private static long until = 0L;
    private static Item asked = null;

    static boolean valuable(ItemStack s) {
        Module m = Registry.dropProtect;
        if (s == null || m == null) return false;
        Item i = s.getItem();
        if (i == null) return false;
        if (m.getB("swords") && i instanceof ItemSword) return true;
        if (m.getB("tools") && (i instanceof ItemTool || i instanceof ItemShears)) return true;
        if (m.getB("bows") && i instanceof ItemBow) return true;
        if (m.getB("armor") && i instanceof ItemArmor) return true;
        if (m.getB("enchanted") && s.isItemEnchanted()) return true;
        if (m.getB("rare") && (i == Items.golden_apple && s.getMetadata() == 1 || i == Items.nether_star
                || i == Item.getItemFromBlock(net.minecraft.init.Blocks.beacon))) return true;
        Object id = Item.itemRegistry.getNameForObject(i);
        String n = id == null ? "" : id.toString().replace("minecraft:", "");
        for (String w : m.getS("extra").split(",")) if (w.trim().length() > 0 && n.equals(w.trim().toLowerCase(Locale.ROOT).replace(' ', '_'))) return true;
        return false;
    }

    /** True = stop this drop. The first press only asks, a second one within 2 seconds really drops it. */
    static boolean stop(ItemStack s) {
        Module m = Registry.dropProtect;
        if (m == null || !m.isOn() || !valuable(s)) return false;
        long now = System.currentTimeMillis();
        if (now < until && asked == s.getItem()) { until = 0L; return false; }
        until = now + 2000L;
        asked = s.getItem();
        Qol.bar("\u00a7eDrop " + s.getDisplayName() + "\u00a7e? Press again to drop it.");
        if (m.getB("sound")) Qol.ding(0.5f, 0.6f);
        return true;
    }

    // ---- in your hand: this runs after Minecraft saw the key and before it drops the item

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent e) { hand(); }

    @SubscribeEvent
    public void onMouseKey(InputEvent.MouseInputEvent e) { hand(); }

    private static void hand() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.currentScreen != null || mc.thePlayer.isSpectator()) return;
        KeyBinding k = mc.gameSettings.keyBindDrop;
        if (!k.isPressed()) return;                                // this took the press away from Minecraft...
        if (!stop(mc.thePlayer.getHeldItem())) KeyBinding.onTick(k.getKeyCode());     // ...and this gives it back
    }

    // ---- in an inventory

    private static boolean outside(GuiContainer g) {
        Minecraft mc = Minecraft.getMinecraft();
        int x = Mouse.getEventX() * g.width / mc.displayWidth, y = g.height - Mouse.getEventY() * g.height / mc.displayHeight - 1;
        int l = val(g, "guiLeft", "field_147003_i"), t = val(g, "guiTop", "field_147009_r");
        return x < l || y < t || x >= l + val(g, "xSize", "field_146999_f") || y >= t + val(g, "ySize", "field_147000_g");
    }

    private static int val(GuiContainer g, String a, String b) { return ((Integer) ReflectionHelper.getPrivateValue(GuiContainer.class, g, a, b)).intValue(); }

    private boolean eat = false;                                   // the release of a click we stopped (that is when Minecraft drops it)

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onClick(GuiScreenEvent.MouseInputEvent.Pre e) {
        if (!(e.gui instanceof GuiContainer)) { eat = false; return; }
        int b = Mouse.getEventButton();
        if (b < 0) return;
        try {
            if (!Mouse.getEventButtonState()) {
                if (eat) { eat = false; e.setCanceled(true); }
                return;
            }
            eat = false;
            Minecraft mc = Minecraft.getMinecraft();
            if (b > 1 || mc.thePlayer == null) return;
            ItemStack held = mc.thePlayer.inventory.getItemStack();
            if (held != null && outside((GuiContainer) e.gui) && stop(held)) { eat = true; e.setCanceled(true); }
        } catch (Throwable ignored) {}
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onGuiKey(GuiScreenEvent.KeyboardInputEvent.Pre e) {
        if (!(e.gui instanceof GuiContainer) || !Keyboard.getEventKeyState()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || Keyboard.getEventKey() != mc.gameSettings.keyBindDrop.getKeyCode() || Keyboard.getEventKey() == 0) return;
        if (e.gui instanceof net.minecraft.client.gui.inventory.GuiContainerCreative || e.gui instanceof net.minecraft.client.gui.GuiRepair) return;      // you may be typing there
        try {
            Slot s = ReflectionHelper.getPrivateValue(GuiContainer.class, (GuiContainer) e.gui, "theSlot", "field_147006_u");
            if (s != null && s.getHasStack() && mc.thePlayer.inventory.getItemStack() == null && stop(s.getStack())) e.setCanceled(true);
        } catch (Throwable ignored) {}
    }
}
