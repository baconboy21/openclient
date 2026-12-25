package com.openclient.compat;

/** Stand-in for 1.8.9's Tessellator: collects points and sends them to the current screen as shapes. */
public class Tessellator {
    private static final Tessellator INSTANCE = new Tessellator();
    private final WorldRenderer wr = new WorldRenderer();

    public static Tessellator getInstance() { return INSTANCE; }

    public WorldRenderer getWorldRenderer() { return wr; }

    public void draw() { wr.finish(); }
}
