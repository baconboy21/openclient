package com.openclient;

import org.lwjgl.opengl.GL11;

/**
 * The short drawing commands, sent as the ones Minecraft uses itself. Normal mode draws exactly the same with them,
 * and OpenClient Vulkan only knows these.
 */
final class Gl {
    private Gl() {}

    static void v2(float x, float y) { GL11.glVertex3f(x, y, 0f); }
    static void v3(double x, double y, double z) { GL11.glVertex3f((float) x, (float) y, (float) z); }
    static void uv(double u, double v) { GL11.glTexCoord2f((float) u, (float) v); }
    static void c3(float r, float g, float b) { GL11.glColor4f(r, g, b, 1f); }
    static void c3b(byte r, byte g, byte b) { GL11.glColor4f((r & 255) / 255f, (g & 255) / 255f, (b & 255) / 255f, 1f); }
    static void c4b(byte r, byte g, byte b, byte a) { GL11.glColor4f((r & 255) / 255f, (g & 255) / 255f, (b & 255) / 255f, (a & 255) / 255f); }
}
