package com.openclient.compat;

/**
 * Stand-in for 1.8.9's GlStateManager. Moving, scaling and turning go to the current GuiGraphicsExtractor; the color
 * becomes the tint for pictures. Blending, culling, textures and so on are handled by 1.21.11 itself, so those
 * calls do nothing.
 */
public final class GlStateManager {
    private GlStateManager() {}

    public static void pushMatrix() { Gfx.push(); }
    public static void popMatrix() { Gfx.pop(); }

    public static void translate(float x, float y, float z) { if (Gfx.g != null) Gfx.g.pose().translate(x, y); }
    public static void translate(double x, double y, double z) { translate((float) x, (float) y, (float) z); }

    public static void scale(float x, float y, float z) { if (Gfx.g != null) Gfx.g.pose().scale(x, y); }
    public static void scale(double x, double y, double z) { scale((float) x, (float) y, (float) z); }

    /** Only turning around the z axis (flat on the screen) means anything on a 2D screen. */
    public static void rotate(float angle, float x, float y, float z) {
        if (Gfx.g != null && z != 0f && x == 0f && y == 0f) Gfx.g.pose().rotate((float) Math.toRadians(z > 0 ? angle : -angle));
    }

    public static void color(float r, float g, float b, float a) { Gfx.tr = r; Gfx.tg = g; Gfx.tb = b; Gfx.ta = a; }
    public static void color(float r, float g, float b) { color(r, g, b, 1f); }
    public static void resetColor() { color(1f, 1f, 1f, 1f); }

    // ---- nothing to do in 1.21.11
    public static void enableBlend() {}
    public static void disableBlend() {}
    public static void blendFunc(int a, int b) {}
    public static void tryBlendFuncSeparate(int a, int b, int c, int d) {}
    public static void enableTexture2D() {}
    public static void disableTexture2D() {}
    public static void enableAlpha() {}
    public static void disableAlpha() {}
    public static void alphaFunc(int f, float r) {}
    public static void enableCull() {}
    public static void disableCull() {}
    public static void enableDepth() {}
    public static void disableDepth() {}
    public static void depthMask(boolean b) {}
    public static void enableLighting() {}
    public static void disableLighting() {}
    public static void enableRescaleNormal() {}
    public static void disableRescaleNormal() {}
    public static void shadeModel(int m) {}
    public static void enableColorMaterial() {}
    public static void disableColorMaterial() {}
    public static void enableFog() {}
    public static void disableFog() {}
    public static void bindTexture(int id) { Gfx.boundId = id; }
    public static void enablePolygonOffset() {}
    public static void disablePolygonOffset() {}
    public static void doPolygonOffset(float a, float b) {}
    public static void colorMask(boolean r, boolean g, boolean b, boolean a) {}
    public static void clear(int mask) {}
    public static void matrixMode(int m) {}
    public static void loadIdentity() {}
    public static void depthFunc(int f) {}
}
