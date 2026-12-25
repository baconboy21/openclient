package com.openclient.compat;

/** 1.8.9's MathHelper. */
public final class MathHelper {
    private MathHelper() {}
    public static float sin(float f) { return net.minecraft.util.Mth.sin(f); }
    public static float cos(float f) { return net.minecraft.util.Mth.cos(f); }
    public static float sqrt_float(float f) { return (float) Math.sqrt(f); }
    public static float sqrt_double(double f) { return (float) Math.sqrt(f); }
    public static int floor_double(double d) { return (int) Math.floor(d); }
    public static int floor_float(float d) { return (int) Math.floor(d); }
    public static float clamp_float(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
    public static int clamp_int(int v, int a, int b) { return Math.max(a, Math.min(b, v)); }
    public static float wrapAngleTo180_float(float f) { return net.minecraft.util.Mth.wrapDegrees(f); }
}
