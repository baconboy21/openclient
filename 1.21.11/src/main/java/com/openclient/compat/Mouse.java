package com.openclient.compat;

import org.lwjgl.glfw.GLFW;

/**
 * Stand-in for 1.8.9's Mouse (LWJGL 2). Positions are real screen pixels with y counted from the BOTTOM,
 * just like the old one.
 */
public final class Mouse {
    private Mouse() {}

    static int evWheel = 0, evButton = -1;
    static boolean evState = false;

    private static long win() { return GLFW.glfwGetCurrentContext(); }

    public static boolean isButtonDown(int b) {
        long w = win();
        return w != 0L && b >= 0 && b <= 7 && GLFW.glfwGetMouseButton(w, b) == GLFW.GLFW_PRESS;
    }

    private static double[] pos() {
        double[] x = new double[1], y = new double[1];
        long w = win();
        if (w != 0L) GLFW.glfwGetCursorPos(w, x, y);
        // the cursor position is in window units; on high-DPI screens the picture can be bigger
        net.minecraft.client.Minecraft mc = Minecraft.real();
        double sx = 1, sy = 1;
        if (mc != null && mc.getWindow() != null && mc.getWindow().getScreenWidth() > 0) {
            sx = mc.getWindow().getWidth() / (double) mc.getWindow().getScreenWidth();
            sy = mc.getWindow().getHeight() / (double) Math.max(1, mc.getWindow().getScreenHeight());
        }
        return new double[]{x[0] * sx, y[0] * sy};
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
