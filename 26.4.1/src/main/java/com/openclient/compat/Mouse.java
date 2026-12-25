package com.openclient.compat;

/**
 * Stand-in for 1.8.9's Mouse (LWJGL 2). Positions are real screen pixels with y counted from the BOTTOM,
 * just like the old one.
 */
public final class Mouse {
    private Mouse() {}

    static int evWheel = 0, evButton = -1;
    static boolean evState = false;

    /** The new Minecraft counts 1 left, 2 middle, 3 right; 1.8.9 counted 0 left, 1 right, 2 middle. */
    public static int old(int b) { return b == 1 ? 0 : b == 3 ? 1 : b == 2 ? 2 : b - 1; }

    private static final boolean[] down = new boolean[8];
    /** Told by MouseHandlerMixin whenever a button goes down or up (Minecraft's own number). */
    public static void button(int b, boolean pressed) { int o = old(b); if (o >= 0 && o < 8) down[o] = pressed; }

    public static boolean isButtonDown(int b) {
        net.minecraft.client.MouseHandler h = Minecraft.real().mouseHandler;
        if (h == null) return false;
        return b >= 0 && b < 8 && down[b];
    }

    private static double[] pos() {
        // the cursor position is in window units; on high-DPI screens the picture can be bigger
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc == null || mc.getWindow() == null || mc.mouseHandler == null) return new double[2];
        double sx = mc.getWindow().getWidth() / (double) Math.max(1, mc.getWindow().getScreenWidth());
        double sy = mc.getWindow().getHeight() / (double) Math.max(1, mc.getWindow().getScreenHeight());
        return new double[]{((com.openclient.mixin.MouseAccess) mc.mouseHandler).oc$x() * sx, ((com.openclient.mixin.MouseAccess) mc.mouseHandler).oc$y() * sy};
    }

    public static int getX() { return (int) pos()[0]; }

    public static int getY() { return Minecraft.getMinecraft().displayHeight - (int) pos()[1] - 1; }

    public static int getEventX() { return getX(); }
    public static int getEventY() { return getY(); }

    /** Mouse wheel in the event being handled (120 per notch, like 1.8.9 on Windows). */
    public static int getEventDWheel() { return evWheel; }
    public static int getDWheel() { int w = evWheel; evWheel = 0; return w; }
    public static int getEventButton() { return evButton; }
    public static boolean getEventButtonState() { return evState; }

    public static boolean isGrabbed() { return Minecraft.real().mouseHandler.isMouseGrabbed(); }
}
