package com.openclient.gl;

/** 1.8.9's GlStateManager for 3D code. */
public final class GlStateManager {
    private GlStateManager() {}
    public static void pushMatrix() { GL11.glPushMatrix(); }
    public static void popMatrix() { GL11.glPopMatrix(); }
    public static void translate(float x, float y, float z) { Gl.top().translate(x, y, z); }
    public static void translate(double x, double y, double z) { translate((float) x, (float) y, (float) z); }
    public static void scale(float x, float y, float z) { Gl.top().scale(x, y, z); }
    public static void scale(double x, double y, double z) { scale((float) x, (float) y, (float) z); }
    public static void rotate(float a, float x, float y, float z) { GL11.glRotatef(a, x, y, z); }
    public static void matrixMode(int m) { Gl.mode = m; }
    public static void loadIdentity() { Gl.top().identity(); }
    public static void color(float r, float g, float b, float a) { GL11.glColor4f(r, g, b, a); }
    public static void color(float r, float g, float b) { color(r, g, b, 1f); }
    public static void resetColor() { color(1f, 1f, 1f, 1f); }
    public static void enableBlend() { Gl.s.blend = true; }
    public static void disableBlend() { Gl.s.blend = false; }
    public static void blendFunc(int a, int b) { GL11.glBlendFunc(a, b); }
    public static void tryBlendFuncSeparate(int a, int b, int c, int d) { GL11.glBlendFunc(a, b); }
    public static void enableTexture2D() { GL11.glEnable(GL11.GL_TEXTURE_2D); }
    public static void disableTexture2D() { GL11.glDisable(GL11.GL_TEXTURE_2D); }
    public static void enableAlpha() { Gl.s.alphaTest = true; }
    public static void disableAlpha() { Gl.s.alphaTest = false; }
    public static void alphaFunc(int f, float r) { GL11.glAlphaFunc(f, r); }
    public static void enableCull() { Gl.s.cull = true; }
    public static void disableCull() { Gl.s.cull = false; }
    public static void cullFace(int f) { Gl.s.cullFace = f; }
    public static void enableDepth() { Gl.s.depth = true; }
    public static void disableDepth() { Gl.s.depth = false; }
    public static void depthFunc(int f) { Gl.s.depthFunc = f; }
    public static void depthMask(boolean b) { Gl.s.depthMask = b; }
    public static void enableLighting() { Gl.s.light = true; }
    public static void disableLighting() { Gl.s.light = false; }
    public static void enableRescaleNormal() {}
    public static void disableRescaleNormal() {}
    public static void shadeModel(int m) {}
    public static void enableColorMaterial() {}
    public static void disableColorMaterial() {}
    public static void enableFog() { Gl.s.fog = true; }
    public static void disableFog() { Gl.s.fog = false; }
    public static void bindTexture(int id) { Gl.bind(id); }
    public static void enablePolygonOffset() { Gl.s.offset = true; }
    public static void disablePolygonOffset() { Gl.s.offset = false; }
    public static void doPolygonOffset(float a, float b) {}
    public static void colorMask(boolean r, boolean g, boolean b, boolean a) { Gl.s.colorMask = r || g || b || a; }
    public static void clear(int mask) { GL11.glClear(mask); }
    public static void setActiveTexture(int u) { OpenGlHelper.setActiveTexture(u); }
    public static void deleteTexture(int id) { Gl.deleteTexture(id); }
    public static int generateTexture() { return Gl.genTexture(); }
}
