package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MouseHelper;
import net.minecraft.client.gui.Gui;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Raw Input Mouse, Disable Hotbar Scrolling and Memory Saver (the small Misc modules). */
public class MiscMods {
    private boolean rawWarned = false;
    private boolean hadScreen = false, hadWorld = false, justLeft;
    private long lastClean = 0L;
    private int uselessCleans = 0;

    @SubscribeEvent
    public void onMouse(MouseEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.dwheel != 0 && Registry.hotbarLock != null && Registry.hotbarLock.isOn() && mc.currentScreen == null && mc.thePlayer != null) {
            e.setCanceled(true);       // we move the slot ourselves so the skipped ones are jumped over
            int dir = e.dwheel > 0 ? -1 : 1;        // wheel up = slot to the left, like normal
            int cur = mc.thePlayer.inventory.currentItem;
            for (int n = 1; n <= 9; n++) {
                int cand = (((cur + dir * n) % 9) + 9) % 9;
                if (!slotSkipped(cand)) { mc.thePlayer.inventory.currentItem = cand; break; }
            }
        }
    }

    /** True when the wheel must jump over this slot (0 to 8). */
    public static boolean slotSkipped(int slot) {
        Module m = Registry.hotbarLock;
        return m != null && m.getB("s" + (slot + 1));
    }

    @SubscribeEvent
    public void onHotbar(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.HOTBAR) return;
        Module m = Registry.hotbarLock;
        if (m == null || !m.isOn() || !m.getB("marks")) return;
        Minecraft mc = Minecraft.getMinecraft();
        int left = e.resolution.getScaledWidth() / 2 - 90, bottom = e.resolution.getScaledHeight();
        for (int i = 0; i < 9; i++) {
            if (!slotSkipped(i)) continue;
            int x = left + i * 20 + 2, y = bottom - 19;
            Gui.drawRect(x, y, x + 16, y + 16, 0x55FF2222);
            Gui.drawRect(x, y + 17, x + 16, y + 19, 0xFFFF4040);
            mc.fontRendererObj.drawStringWithShadow("x", x + 11, y + 8, 0xFFFF6060);
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        FpsBoost.crashGuard();
        FpsBoost.autoBoostOnce();
        try {
            raw(mc);
        } catch (Throwable t) {
            System.out.println("[OpenClient] raw input: " + t);
        }
        try {
            memory(mc);
        } catch (Throwable t) {
            System.out.println("[OpenClient] memory saver: " + t);
        }
    }

    private void raw(Minecraft mc) {
        Module m = Registry.rawInput;
        boolean on = m != null && m.isOn();
        boolean ours = mc.mouseHelper instanceof RawMouse.Helper;
        if (on && !ours) {
            if (RawMouse.available()) {
                RawMouse.resetFirst();
                mc.mouseHelper = new RawMouse.Helper();
            } else if (!rawWarned) {
                rawWarned = true;
                tell(mc, "Raw Input could not start (" + RawMouse.error + "). Your normal mouse still works.");
            }
        } else if (!on && ours) {
            mc.mouseHelper = new MouseHelper();
            rawWarned = false;
        }
    }

    private static long used() {
        Runtime r = Runtime.getRuntime();
        return r.totalMemory() - r.freeMemory();
    }

    /** ZGC (No-Freeze Mode) cleans while you play and lets memory look full on purpose. Asking for a clean there only makes a freeze. */
    private static final boolean cleansItself = zgc();
    private static boolean zgc() {
        try {
            for (java.lang.management.GarbageCollectorMXBean g : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) if (g.getName().startsWith("ZGC")) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private void memory(Minecraft mc) {
        Module m = Registry.memSaver;
        boolean world = mc.theWorld != null;
        boolean screen = mc.currentScreen != null;
        if (hadWorld && !world) justLeft = true;
        if (world) justLeft = false;
        boolean openedMenu = screen && !hadScreen;
        hadWorld = world;
        hadScreen = screen;
        if (m == null || !m.isOn() || cleansItself || world) return;      // cleaning stops the game for a moment (up to half a second on Java 8), so never while you are in a world
        long max = Runtime.getRuntime().maxMemory();
        float pct = used() * 100f / max;
        long now = System.currentTimeMillis();
        boolean gapOk = now - lastClean >= (long) (m.getF("gap") * 1000f);
        boolean go = gapOk && (pct >= m.getF("limit")
                || m.getB("menus") && (justLeft || openedMenu) && pct >= m.getF("limit") - 15f);
        if (!go || Smooth.busy()) return;             // never while a loading screen is moving
        justLeft = false;
        long before = used();
        lastClean = now;
        System.gc();
        long after = used();
        long freed = (before - after) / 1048576L;
        if (freed <= 5L) uselessCleans++; else uselessCleans = 0;
        if (m.getB("tell") && mc.thePlayer != null) {
            tell(mc, freed > 5L
                    ? "Memory cleaned: " + (before / 1048576L) + " MB -> " + (after / 1048576L) + " MB (freed " + freed + " MB)."
                    : "Memory clean ran but there was nothing to free" + (uselessCleans >= 2 ? " (Java may be blocking manual cleaning)." : "."));
        }
    }

    private static void tell(Minecraft mc, String s) {
        if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText("§8[§9OpenClient§8] §7" + s));
        else System.out.println("[OpenClient] " + s);
    }
}
