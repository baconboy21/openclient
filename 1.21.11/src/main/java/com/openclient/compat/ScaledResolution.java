package com.openclient.compat;

/** Stand-in for 1.8.9's ScaledResolution: the screen size in GUI pixels. */
public final class ScaledResolution {
    private final int w, h, f;

    public ScaledResolution(Minecraft mc) {
        net.minecraft.client.Minecraft r = Minecraft.real();
        w = r.getWindow().getGuiScaledWidth();
        h = r.getWindow().getGuiScaledHeight();
        f = Minecraft.guiScale();
    }

    public int getScaledWidth() { return w; }
    public int getScaledHeight() { return h; }
    public double getScaledWidth_double() { return Minecraft.real().getWindow().getWidth() / (double) f; }
    public double getScaledHeight_double() { return Minecraft.real().getWindow().getHeight() / (double) f; }
    public int getScaleFactor() { return f; }
}
