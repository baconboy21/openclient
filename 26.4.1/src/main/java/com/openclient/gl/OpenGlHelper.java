package com.openclient.gl;

/** Which picture slot is meant (0 the picture, 1 the light), and the light of this place. */
public final class OpenGlHelper {
    private OpenGlHelper() {}
    public static final int defaultTexUnit = 33984, lightmapTexUnit = 33985;
    public static float lastBrightnessX = 240f, lastBrightnessY = 240f;
    public static void setActiveTexture(int u) { Gl.unit = u == lightmapTexUnit ? 1 : 0; }
    public static void setLightmapTextureCoords(int u, float x, float y) { Gl.s.lx = lastBrightnessX = x; Gl.s.ly = lastBrightnessY = y; }
}
