package com.openclient;

/** Raw Input Mouse, Disable Hotbar Scrolling and Memory Saver (the small Misc modules). */
public final class MiscMods {
    private MiscMods() {}

    private static boolean hadScreen = false, hadWorld = false;
    private static long lastClean = 0L;
    private static int uselessCleans = 0;

    /** True when the wheel must jump over this slot (0 to 8). */
    public static boolean slotSkipped(int slot) {
        Module m = Registry.hotbarLock;
        return m != null && m.getB("s" + (slot + 1));
    }

    /** Mouse wheel in the game (from the mouse mixin). True = we moved the slot ourselves. */
    public static boolean scrolled(double dwheel) {
        net.minecraft.client.Minecraft mc = G.mc();
        if (dwheel == 0 || Registry.hotbarLock == null || !Registry.hotbarLock.isOn() || mc.screen != null || mc.player == null) return false;
        int dir = dwheel > 0 ? -1 : 1;                 // wheel up = slot to the left, like normal
        int cur = mc.player.getInventory().getSelectedSlot();
        for (int n = 1; n <= 9; n++) {
            int cand = (((cur + dir * n) % 9) + 9) % 9;
            if (!slotSkipped(cand)) { mc.player.getInventory().setSelectedSlot(cand); break; }
        }
        return true;
    }

    public static void tick() {
        try {
            // Raw Input: 1.21.11 has it built in, so the module just switches Minecraft's own setting
            Module m = Registry.rawInput;
            net.minecraft.client.Options o = G.mc().options;
            boolean want = m != null && m.isOn();
            if (o.rawMouseInput().get() != want) o.rawMouseInput().set(want);
        } catch (Throwable t) {
            System.out.println("[OpenClient] raw input: " + t);
        }
        try { memory(); } catch (Throwable t) { System.out.println("[OpenClient] memory saver: " + t); }
    }

    private static long used() {
        Runtime r = Runtime.getRuntime();
        return r.totalMemory() - r.freeMemory();
    }

    private static void memory() {
        net.minecraft.client.Minecraft mc = com.openclient.compat.Minecraft.real();
        Module m = Registry.memSaver;
        boolean world = mc.level != null;
        boolean screen = mc.screen != null;
        boolean leftWorld = hadWorld && !world;
        boolean openedMenu = screen && !hadScreen;
        hadWorld = world;
        hadScreen = screen;
        if (m == null || !m.isOn()) return;
        long max = Runtime.getRuntime().maxMemory();
        float pct = used() * 100f / max;
        long now = System.currentTimeMillis();
        boolean gapOk = now - lastClean >= (long) (m.getF("gap") * 1000f);
        boolean over = pct >= m.getF("limit");
        boolean calm = screen || !world;                 // a menu is open: the tiny pause is not noticed
        boolean emergency = pct >= 94f && now - lastClean > 10000L;
        boolean go = emergency
                || (gapOk && over && calm)
                || (gapOk && m.getB("menus") && (leftWorld || openedMenu) && pct >= m.getF("limit") - 15f);
        if (!go || Smooth.busy() && !emergency) return;             // never while a loading screen is moving
        long before = used();
        lastClean = now;
        System.gc();
        long after = used();
        long freed = (before - after) / 1048576L;
        if (freed <= 5L) uselessCleans++; else uselessCleans = 0;
        if (m.getB("tell") && mc.player != null) {
            tell(freed > 5L
                    ? "Memory cleaned: " + (before / 1048576L) + " MB -> " + (after / 1048576L) + " MB (freed " + freed + " MB)."
                    : "Memory clean ran but there was nothing to free" + (uselessCleans >= 2 ? " (Java may be blocking manual cleaning)." : "."));
        }
    }

    private static void tell(String s) {
        com.openclient.compat.Minecraft.getMinecraft().addChat("\u00a78[\u00a79OpenClient\u00a78] \u00a77" + s);
    }

    // ====================================================== Tab Ping Numbers

    /** Draws the ping as a number where the bars go. True = the bars are skipped. */
    public static boolean tabPing(net.minecraft.client.gui.GuiGraphics g, int width, int x, int y, int ping) {
        Module m = Registry.tabPing;
        Module so = Registry.statsOverlay;
        boolean own = m != null && m.isOn(), stats = StatsOverlay.tabPingOn();
        if (!own && !stats) return false;
        net.minecraft.client.gui.Font f = com.openclient.compat.Minecraft.real().font;
        String t = ping <= 0 ? "?" : String.valueOf(Math.min(ping, 9999)) + (stats && so.getB("pingms") ? "ms" : "");
        int col = ping <= 0 ? 0xFFAAAAAA : ping < 80 ? 0xFF55FF55 : ping < 150 ? 0xFFA8FF55 : ping < 250 ? 0xFFFFFF55 : ping < 400 ? 0xFFFFAA00 : 0xFFFF5555;
        if (!own && !so.getB("pingcolors")) col = 0xFFAAAAAA;
        int tw = f.width(t);
        g.drawString(f, t, x + width - tw - 1, y, col, true);
        return true;
    }

    // ====================================================== Hand Switch

    /** Hand Switch: your hand is drawn on the other side (only on your screen). */
    public static net.minecraft.world.entity.HumanoidArm arm(net.minecraft.world.entity.HumanoidArm a) {
        Module m = Registry.handSwitch;
        return m != null && m.isOn() && a != null ? a.getOpposite() : a;
    }
}
