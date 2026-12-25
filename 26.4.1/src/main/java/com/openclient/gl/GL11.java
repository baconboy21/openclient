package com.openclient.gl;

/** 1.8.9's GL11: the drawing commands and their numbers. */
public final class GL11 {
    private GL11() {}
    public static final int GL_ALPHA_SCALE = 3356;
    public static final int GL_ALPHA_TEST = 3008;
    public static final int GL_AMBIENT = 4608;
    public static final int GL_BACK = 1029;
    public static final int GL_BLEND = 3042;
    public static final int GL_CLAMP = 10496;
    public static final int GL_COLOR_BUFFER_BIT = 16384;
    public static final int GL_COLOR_MATERIAL = 2903;
    public static final int GL_COMPILE = 4864;
    public static final int GL_CULL_FACE = 2884;
    public static final int GL_CURRENT_BIT = 1;
    public static final int GL_DEPTH_BUFFER_BIT = 256;
    public static final int GL_DEPTH_TEST = 2929;
    public static final int GL_DIFFUSE = 4609;
    public static final int GL_ENABLE_BIT = 8192;
    public static final int GL_FALSE = 0;
    public static final int GL_FLAT = 7424;
    public static final int GL_FOG = 2912;
    public static final int GL_FRONT = 1028;
    public static final int GL_GREATER = 516;
    public static final int GL_LEQUAL = 515;
    public static final int GL_LIGHT0 = 16384;
    public static final int GL_LIGHTING = 2896;
    public static final int GL_LIGHTING_BIT = 64;
    public static final int GL_LIGHT_MODEL_AMBIENT = 2899;
    public static final int GL_LINEAR = 9729;
    public static final int GL_LINEAR_MIPMAP_LINEAR = 9987;
    public static final int GL_LINES = 1;
    public static final int GL_LINE_BIT = 4;
    public static final int GL_LINE_LOOP = 2;
    public static final int GL_LINE_STRIP = 3;
    public static final int GL_MODELVIEW = 5888;
    public static final int GL_MODELVIEW_MATRIX = 2982;
    public static final int GL_MODELVIEW_STACK_DEPTH = 2979;
    public static final int GL_MODULATE = 8448;
    public static final int GL_NEAREST = 9728;
    public static final int GL_NORMALIZE = 2977;
    public static final int GL_ONE = 1;
    public static final int GL_ONE_MINUS_SRC_ALPHA = 771;
    public static final int GL_PACK_ALIGNMENT = 3333;
    public static final int GL_POINTS = 0;
    public static final int GL_POLYGON = 9;
    public static final int GL_POLYGON_BIT = 8;
    public static final int GL_POLYGON_OFFSET_FILL = 32823;
    public static final int GL_POSITION = 4611;
    public static final int GL_PROJECTION = 5889;
    public static final int GL_PROJECTION_MATRIX = 2983;
    public static final int GL_PROJECTION_STACK_DEPTH = 2980;
    public static final int GL_QUADS = 7;
    public static final int GL_QUAD_STRIP = 8;
    public static final int GL_REPEAT = 10497;
    public static final int GL_RGB = 6407;
    public static final int GL_RGB8 = 32849;
    public static final int GL_RGBA = 6408;
    public static final int GL_RGBA8 = 32856;
    public static final int GL_S = 8192;
    public static final int GL_SCISSOR_TEST = 3089;
    public static final int GL_SMOOTH = 7425;
    public static final int GL_SPECULAR = 4610;
    public static final int GL_SPHERE_MAP = 9218;
    public static final int GL_SRC_ALPHA = 770;
    public static final int GL_SRC_COLOR = 768;
    public static final int GL_T = 8193;
    public static final int GL_TEXTURE = 5890;
    public static final int GL_TEXTURE_2D = 3553;
    public static final int GL_TEXTURE_BINDING_2D = 32873;
    public static final int GL_TEXTURE_BIT = 262144;
    public static final int GL_TEXTURE_ENV = 8960;
    public static final int GL_TEXTURE_ENV_COLOR = 8705;
    public static final int GL_TEXTURE_ENV_MODE = 8704;
    public static final int GL_TEXTURE_GEN_MODE = 9472;
    public static final int GL_TEXTURE_GEN_S = 3168;
    public static final int GL_TEXTURE_GEN_T = 3169;
    public static final int GL_TEXTURE_MAG_FILTER = 10240;
    public static final int GL_TEXTURE_MIN_FILTER = 10241;
    public static final int GL_TEXTURE_STACK_DEPTH = 2981;
    public static final int GL_TEXTURE_WRAP_S = 10242;
    public static final int GL_TEXTURE_WRAP_T = 10243;
    public static final int GL_TRANSFORM_BIT = 4096;
    public static final int GL_TRIANGLES = 4;
    public static final int GL_TRIANGLE_FAN = 6;
    public static final int GL_TRIANGLE_STRIP = 5;
    public static final int GL_UNPACK_ALIGNMENT = 3317;
    public static final int GL_UNPACK_ROW_LENGTH = 3314;
    public static final int GL_UNPACK_SKIP_PIXELS = 3316;
    public static final int GL_UNPACK_SKIP_ROWS = 3315;
    public static final int GL_UNSIGNED_BYTE = 5121;
    public static final int GL_VIEWPORT_BIT = 2048;

    static float lineWidth = 1f;
    private static final WorldRenderer IMM = new WorldRenderer();

    private static void set(int cap, boolean v) {
        Gl.State s = Gl.s;
        switch (cap) {
            case GL_TEXTURE_2D: if (Gl.unit == 1) s.unit1 = v; else s.tex = v; break;
            case GL_BLEND: s.blend = v; break;
            case GL_DEPTH_TEST: s.depth = v; break;
            case GL_CULL_FACE: s.cull = v; break;
            case GL_ALPHA_TEST: s.alphaTest = v; break;
            case GL_LIGHTING: s.light = v; break;
            case GL_FOG: s.fog = v; break;
            case GL_TEXTURE_GEN_S: s.sphere = v; break;
            case GL_POLYGON_OFFSET_FILL: s.offset = v; break;
            default: break;
        }
    }
    public static void glEnable(int cap) { set(cap, true); }
    public static void glDisable(int cap) { set(cap, false); }
    public static boolean glIsEnabled(int cap) {
        Gl.State s = Gl.s;
        switch (cap) {
            case GL_TEXTURE_2D: return Gl.unit == 1 ? s.unit1 : s.tex;
            case GL_BLEND: return s.blend;
            case GL_DEPTH_TEST: return s.depth;
            case GL_CULL_FACE: return s.cull;
            case GL_ALPHA_TEST: return s.alphaTest;
            case GL_LIGHTING: return s.light;
            case GL_FOG: return s.fog;
            default: return false;
        }
    }
    public static void glPushMatrix() { java.util.List<org.joml.Matrix4f> l = Gl.stack(); l.add(new org.joml.Matrix4f(l.get(l.size() - 1))); }
    public static void glPopMatrix() { java.util.List<org.joml.Matrix4f> l = Gl.stack(); if (l.size() > 1) l.remove(l.size() - 1); if (Gl.mode == GL_PROJECTION && l.size() == 1 && !Gl.keepProj) Gl.ownProj = false; }
    public static void glMatrixMode(int m) { Gl.mode = m; }
    public static void glLoadIdentity() { Gl.top().identity(); }
    public static void glTranslatef(float x, float y, float z) { Gl.top().translate(x, y, z); }
    public static void glScalef(float x, float y, float z) { Gl.top().scale(x, y, z); }
    public static void glRotatef(float a, float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        if (l > 1e-6f) Gl.top().rotate((float) Math.toRadians(a), x / l, y / l, z / l);
    }
    public static void glMultMatrix(java.nio.FloatBuffer b) { Gl.top().mul(new org.joml.Matrix4f(b)); }
    public static void glLoadMatrix(java.nio.FloatBuffer b) { Gl.top().set(b); }
    public static void glGetFloat(int what, java.nio.FloatBuffer b) { (what == GL_PROJECTION_MATRIX ? Gl.projection() : Gl.modelView()).get(b.position(), b); }
    public static int glGetInteger(int what) {
        if (what == GL_MODELVIEW_STACK_DEPTH) return Gl.mv.size();
        if (what == GL_PROJECTION_STACK_DEPTH) return Gl.pj.size();
        if (what == GL_TEXTURE_STACK_DEPTH) return Gl.tx.size();
        if (what == GL_TEXTURE_BINDING_2D) return Gl.s.tex1;
        return 0;
    }
    public static void glColor4f(float r, float g, float b, float a) { Gl.State s = Gl.s; s.r = r; s.g = g; s.b = b; s.a = a; if (inside) IMM.color(r, g, b, a); }
    public static void glColor3f(float r, float g, float b) { glColor4f(r, g, b, 1f); }
    public static void glColor4ub(byte r, byte g, byte b, byte a) { if (inside) IMM.color(r & 255, g & 255, b & 255, a & 255); else glColor4f((r & 255) / 255f, (g & 255) / 255f, (b & 255) / 255f, (a & 255) / 255f); }
    private static boolean inside = false;
    public static void glBegin(int mode) { IMM.begin(mode, 0); inside = true; }
    public static void glTexCoord2f(float u, float v) { IMM.tex(u, v); }
    public static void glNormal3f(float x, float y, float z) { IMM.normal(x, y, z); }
    public static void glVertex3f(float x, float y, float z) { IMM.pos(x, y, z).endVertex(); }
    public static void glVertex3d(double x, double y, double z) { IMM.pos(x, y, z).endVertex(); }
    public static void glVertex2f(float x, float y) { IMM.pos(x, y, 0).endVertex(); }
    public static void glEnd() { inside = false; IMM.finish(); }

    public static void glBlendFunc(int a, int b) { Gl.s.src = a; Gl.s.dst = b; }
    public static void glAlphaFunc(int f, float r) { Gl.s.alphaRef = r; }
    public static void glDepthFunc(int f) { Gl.s.depthFunc = f; }
    public static void glDepthMask(boolean b) { Gl.s.depthMask = b; }
    public static void glShadeModel(int m) {}
    public static void glLineWidth(float w) { lineWidth = w; }
    public static void glHint(int a, int b) {}
    public static void glClear(int mask) { if ((mask & GL_DEPTH_BUFFER_BIT) != 0) Gl.clearDepth(); }
    public static void glPushAttrib(int m) { Gl.pushAttrib(); }
    public static void glPopAttrib() { Gl.popAttrib(); }
    public static void glLightModel(int what, java.nio.FloatBuffer b) { Gl.s.ambient = b.get(b.position()); }

    public static void glNewList(int l, int mode) { Gl.recording = new java.util.ArrayList<Gl.ListPart>(); recId = l; }
    private static int recId;
    public static void glEndList() { Gl.lists.put(recId, Gl.recording); Gl.recording = null; }
    public static void glCallList(int l) { Gl.call(l); }

    public static int glGenTextures() { return Gl.genTexture(); }
    public static void glDeleteTextures(int id) { Gl.deleteTexture(id); }
    public static void glBindTexture(int target, int id) { Gl.bind(id); }
    public static void glTexParameteri(int target, int p, int v) { Gl.texParam(p, v); }
    public static void glPixelStorei(int a, int b) {}
    public static void glTexImage2D(int t, int level, int fmt, int w, int h, int border, int f, int type, java.nio.ByteBuffer b) { if (level == 0) Gl.image(w, h, b); }
    public static void glTexEnvi(int t, int p, int v) { if (Gl.unit == 1 && p == GL_TEXTURE_ENV_MODE) Gl.s.tintMode = v != GL_MODULATE; }
    public static void glTexEnvf(int t, int p, float v) {}
    public static void glTexEnv(int t, int p, java.nio.FloatBuffer b) {
        if (p == GL_TEXTURE_ENV_COLOR) { int i = b.position(); Gl.s.tr = b.get(i); Gl.s.tg = b.get(i + 1); Gl.s.tb = b.get(i + 2); Gl.s.ta = b.get(i + 3); }
    }
    public static void glTexGeni(int a, int b, int c) {}
}
