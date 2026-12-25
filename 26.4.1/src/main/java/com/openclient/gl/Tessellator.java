package com.openclient.gl;

/** 1.8.9's Tessellator for 3D code: collects corners and draws them with the settings of Gl. */
public final class Tessellator {
    private static final Tessellator INSTANCE = new Tessellator();
    private final WorldRenderer wr = new WorldRenderer();
    public static Tessellator getInstance() { return INSTANCE; }
    public WorldRenderer getWorldRenderer() { return wr; }
    public void draw() { wr.finish(); }
}
