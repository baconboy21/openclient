package com.openclient.compat;

/**
 * The few OpenGL calls the old screens made directly. Clipping (scissor) is passed to the GuiGraphicsExtractor;
 * glBegin/glVertex shapes become triangles. Anything else does nothing on 1.21.11 screens.
 */
public final class GL11 {
    public static final int GL_POINTS = 0, GL_LINES = 1, GL_LINE_LOOP = 2, GL_LINE_STRIP = 3, GL_TRIANGLES = 4,
            GL_TRIANGLE_STRIP = 5, GL_TRIANGLE_FAN = 6, GL_QUADS = 7, GL_QUAD_STRIP = 8, GL_POLYGON = 9;
    public static final int GL_SCISSOR_TEST = 3089, GL_TEXTURE_2D = 3553, GL_BLEND = 3042, GL_DEPTH_TEST = 2929,
            GL_LINE_SMOOTH = 2848, GL_CULL_FACE = 2884, GL_ALPHA_TEST = 3008, GL_LIGHTING = 2896,
            GL_TEXTURE_MIN_FILTER = 10241, GL_TEXTURE_MAG_FILTER = 10240, GL_LINEAR = 9729, GL_NEAREST = 9728,
            GL_SRC_ALPHA = 770, GL_ONE_MINUS_SRC_ALPHA = 771, GL_ONE = 1, GL_ZERO = 0, GL_SMOOTH = 7425, GL_FLAT = 7424,
            GL_GREATER = 516, GL_LINE_SMOOTH_HINT = 3154, GL_NICEST = 4354, GL_TEXTURE_WRAP_S = 10242, GL_TEXTURE_WRAP_T = 10243, GL_REPEAT = 10497, GL_RGBA = 6408, GL_RGBA8 = 32856, GL_UNSIGNED_BYTE = 5121, GL_UNPACK_ROW_LENGTH = 3314, GL_UNPACK_SKIP_ROWS = 3315, GL_UNPACK_SKIP_PIXELS = 3316, GL_UNPACK_ALIGNMENT = 3317,
            GL_MODELVIEW = 5888, GL_PROJECTION = 5889, GL_TEXTURE = 5890, GL_LEQUAL = 515, GL_COLOR_BUFFER_BIT = 16384, GL_DEPTH_BUFFER_BIT = 256;

    static float lineWidth = 1f;
    private static boolean scissorOn = false;
    private static final WorldRenderer IMM = new WorldRenderer();

    private GL11() {}

    public static void glEnable(int cap) {}

    public static void glDisable(int cap) {
        if (cap == GL_SCISSOR_TEST && scissorOn) { Gfx.unclip(); scissorOn = false; }
    }

    /** x, y, w, h in real screen pixels, y measured from the bottom (like OpenGL). */
    public static void glScissor(int x, int y, int w, int h) {
        if (scissorOn) { Gfx.unclip(); scissorOn = false; }
        float s = Minecraft.guiScale();
        int dh = Minecraft.getMinecraft().displayHeight;
        Gfx.clipAbs(x / s, (dh - y - h) / s, w / s, h / s);
        scissorOn = true;
    }

    public static void glLineWidth(float w) { lineWidth = w; }
    public static void glTexParameteri(int target, int p, int v) { com.openclient.gl.Gl.texParam(Gfx.boundId, p, v); }
    public static void glBindTexture(int target, int id) { Gfx.boundId = id; }
    public static int glGenTextures() { return com.openclient.gl.Gl.genTexture(); }
    public static void glDeleteTextures(int id) { com.openclient.gl.Gl.deleteTexture(id); }
    public static void glPixelStorei(int a, int b) {}
    public static void glTexImage2D(int t, int level, int fmt, int w, int h, int border, int f, int type, java.nio.ByteBuffer b) { if (level == 0) com.openclient.gl.Gl.image(Gfx.boundId, w, h, b); }
    public static void glTexCoord2f(float u, float v) { IMM.tex(u, v); }
    public static void glTexCoord2d(double u, double v) { IMM.tex(u, v); }
    public static void glColor3f(float r, float g, float b) { glColor4f(r, g, b, 1f); }
    public static void glClear(int mask) {}
    public static void glDepthMask(boolean b) {}
    public static boolean glIsEnabled(int cap) { return false; }
    public static void glHint(int a, int b) {}
    public static void glShadeModel(int m) {}
    public static void glBlendFunc(int a, int b) {}
    public static void glPushMatrix() { Gfx.push(); }
    public static void glPopMatrix() { Gfx.pop(); }
    public static void glColor4f(float r, float g, float b, float a) { GlStateManager.color(r, g, b, a); }

    public static void glBegin(int mode) { IMM.begin(mode, DefaultVertexFormats.POSITION_COLOR); }
    public static void glVertex2f(float x, float y) { IMM.pos(x, y, 0).endVertex(); }
    public static void glVertex2d(double x, double y) { IMM.pos(x, y, 0).endVertex(); }
    public static void glVertex3d(double x, double y, double z) { IMM.pos(x, y, 0).endVertex(); }
    public static void glEnd() { IMM.finish(); }
}
