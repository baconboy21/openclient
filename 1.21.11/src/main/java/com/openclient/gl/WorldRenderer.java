package com.openclient.gl;

import java.nio.ByteBuffer;

/** Collects the corners of a 3D shape and turns every kind of shape into triangles. */
public final class WorldRenderer {
    private final Gl.Mesh mesh = new Gl.Mesh();
    private int mode, n;
    private float ox, oy, oz;
    private static final int F = 9;                       // x y z u v nx ny nz color
    private float[] v = new float[F * 64];                // the last corners (a whole fan or strip while it is open)
    private int[] c = new int[64];
    private float x, y, z, u, w, nx, ny, nz;
    private int col;

    public void begin(int glMode, int format) { mode = glMode; n = 0; mesh.clear(); col = -1; u = w = 0f; nx = 0f; ny = 1f; nz = 0f; }
    public void setTranslation(double a, double b, double d) { ox = (float) a; oy = (float) b; oz = (float) d; }

    public WorldRenderer pos(double a, double b, double d) { x = (float) a + ox; y = (float) b + oy; z = (float) d + oz; return this; }
    public WorldRenderer tex(double a, double b) { u = (float) a; w = (float) b; mesh.textured = true; return this; }
    public WorldRenderer color(int r, int g, int b, int a) {
        col = ((a & 255) << 24) | ((b & 255) << 16) | ((g & 255) << 8) | (r & 255);
        mesh.colored = true;
        return this;
    }
    private static int k(float f) { return f <= 0f ? 0 : f >= 1f ? 255 : (int) (f * 255f + 0.5f); }
    public WorldRenderer color(float r, float g, float b, float a) { return color(k(r), k(g), k(b), k(a)); }
    public WorldRenderer normal(float a, float b, float d) { nx = a; ny = b; nz = d; mesh.normals = true; return this; }
    public WorldRenderer lightmap(int a, int b) { return this; }

    public void endVertex() {
        if (n >= c.length) { c = java.util.Arrays.copyOf(c, n * 2); v = java.util.Arrays.copyOf(v, n * 2 * F); }
        int i = n * F;
        v[i] = x; v[i + 1] = y; v[i + 2] = z; v[i + 3] = u; v[i + 4] = w; v[i + 5] = nx; v[i + 6] = ny; v[i + 7] = nz;
        c[n++] = col;
        if (mode == GL11.GL_QUADS && n == 4) { tri(0, 1, 2); tri(0, 2, 3); n = 0; }
        else if (mode == GL11.GL_TRIANGLES && n == 3) { tri(0, 1, 2); n = 0; }
    }

    private void tri(int a, int b, int d) { mesh.room(3); put(a); put(b); put(d); }

    private static byte s8(float f) { return (byte) Math.max(-127, Math.min(127, Math.round(f * 127f))); }

    private void put(int k) {
        int i = k * F;
        ByteBuffer b = mesh.b;
        b.putFloat(v[i]).putFloat(v[i + 1]).putFloat(v[i + 2]).putFloat(v[i + 3]).putFloat(v[i + 4]).putInt(c[k]);
        b.put(s8(v[i + 5])).put(s8(v[i + 6])).put(s8(v[i + 7])).put((byte) 0);
        mesh.n++;
    }

    void finish() {
        if (mode == GL11.GL_TRIANGLE_FAN || mode == GL11.GL_POLYGON) for (int i = 1; i + 1 < n; i++) tri(0, i, i + 1);
        else if (mode == GL11.GL_TRIANGLE_STRIP || mode == GL11.GL_QUAD_STRIP) for (int i = 0; i + 2 < n; i++) { if ((i & 1) == 0) tri(i, i + 1, i + 2); else tri(i + 1, i, i + 2); }
        else if (mode == GL11.GL_LINES || mode == GL11.GL_LINE_STRIP || mode == GL11.GL_LINE_LOOP) lines();
        n = 0;
        Gl.drawn(mesh);
        mesh.clear();
    }

    /** Lines become thin flat strips that face you. */
    private void lines() {
        int segs = mode == GL11.GL_LINES ? n / 2 : mode == GL11.GL_LINE_LOOP ? n : n - 1;
        if (segs <= 0) return;
        org.joml.Matrix4f m = new org.joml.Matrix4f(Gl.modelView()), inv = new org.joml.Matrix4f(m).invert();
        int have = n;
        float[] keep = java.util.Arrays.copyOf(v, have * F);
        int[] kc = java.util.Arrays.copyOf(c, have);
        float px = GL11.lineWidth / Math.max(1, net.minecraft.client.Minecraft.getInstance().getWindow().getHeight()) * 1.4f;
        if (v.length < F * 4) { v = new float[F * 4]; c = new int[4]; }
        for (int s = 0; s < segs; s++) {
            int a = mode == GL11.GL_LINES ? s * 2 : s, b = mode == GL11.GL_LINES ? s * 2 + 1 : (s + 1) % have;
            org.joml.Vector3f p = m.transformPosition(new org.joml.Vector3f(keep[a * F], keep[a * F + 1], keep[a * F + 2]));
            org.joml.Vector3f q = m.transformPosition(new org.joml.Vector3f(keep[b * F], keep[b * F + 1], keep[b * F + 2]));
            org.joml.Vector3f side = new org.joml.Vector3f(q).sub(p).cross(new org.joml.Vector3f(p).add(q).mul(0.5f));
            if (side.lengthSquared() < 1e-12f) continue;
            side.normalize();
            float wa = Math.max(0.0005f, Math.abs(p.z) * px * 0.5f), wb = Math.max(0.0005f, Math.abs(q.z) * px * 0.5f);
            org.joml.Vector3f[] o = {new org.joml.Vector3f(side).mul(wa).add(p), new org.joml.Vector3f(side).mul(-wa).add(p), new org.joml.Vector3f(side).mul(-wb).add(q), new org.joml.Vector3f(side).mul(wb).add(q)};
            for (int i = 0; i < 4; i++) {
                inv.transformPosition(o[i]);
                int from = i < 2 ? a : b;
                System.arraycopy(keep, from * F, v, i * F, F);
                v[i * F] = o[i].x; v[i * F + 1] = o[i].y; v[i * F + 2] = o[i].z;
                c[i] = kc[from];
            }
            tri(0, 1, 2); tri(0, 2, 3);
        }
    }
}
