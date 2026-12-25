package com.openclient.gl;

import org.joml.Vector3f;

/** Minecraft 1.8.9's two lamps. Like there, they are placed in the space that is set up when they are switched on. */
public final class RenderHelper {
    private RenderHelper() {}
    public static void enableStandardItemLighting() {
        Gl.s.light = true;
        Gl.s.ambient = 0.4f;
        Gl.s.l0.set(place(0.2f, 1f, -0.7f));
        Gl.s.l1.set(place(-0.2f, 1f, 0.7f));
    }
    private static Vector3f place(float x, float y, float z) { return Gl.modelView().transformDirection(new Vector3f(x, y, z).normalize()).normalize(); }
    public static void disableStandardItemLighting() { Gl.s.light = false; }
    public static void enableGUIStandardItemLighting() {
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-30f, 0f, 1f, 0f);
        GlStateManager.rotate(165f, 1f, 0f, 0f);
        enableStandardItemLighting();
        GlStateManager.popMatrix();
    }
}
