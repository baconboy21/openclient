package com.openclient.compat;

import com.mojang.blaze3d.platform.NativeImage;

import java.awt.image.BufferedImage;

/** A picture made in code (from a Java BufferedImage), like 1.8.9's DynamicTexture. */
public final class DynamicTexture {
    private final net.minecraft.client.renderer.texture.DynamicTexture tex;
    private final NativeImage img;
    public final int width, height;
    private int[] data;          // the pixels as 0xAARRGGBB, for code that changes them (1.8.9's getTextureData)

    public DynamicTexture(BufferedImage img) {
        width = img.getWidth();
        height = img.getHeight();
        NativeImage ni = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) ni.setPixel(x, y, img.getRGB(x, y));
        this.img = ni;
        tex = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "openclient", ni);
    }

    public DynamicTexture(int w, int h) { this(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)); }

    public net.minecraft.client.renderer.texture.DynamicTexture real() { return tex; }

    /** Smooth (not blocky) when stretched. */
    public DynamicTexture smooth() {
        try {   // the name of this changed between versions, so it is looked up by name
            java.lang.reflect.Method m = net.minecraft.client.renderer.texture.AbstractTexture.class.getMethod("setFilter", boolean.class, boolean.class);
            m.invoke(tex, true, false);
        } catch (Throwable ignored) {}
        return this;
    }

    /** The pixels (0xAARRGGBB). Change them, then call updateDynamicTexture(). */
    public int[] getTextureData() {
        if (data == null) data = new int[width * height];
        return data;
    }

    public void updateDynamicTexture() {
        if (data != null) {
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++) this.img.setPixel(x, y, data[y * width + x]);
        }
        tex.upload();
    }

    public void deleteGlTexture() { tex.close(); }
}
