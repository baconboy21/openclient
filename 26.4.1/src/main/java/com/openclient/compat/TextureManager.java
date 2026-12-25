package com.openclient.compat;

import net.minecraft.resources.Identifier;

/** Stand-in for 1.8.9's TextureManager: bindTexture just remembers which picture the next draw uses. */
public final class TextureManager {
    public void bindTexture(ResourceLocation r) { Gfx.bound = r == null ? null : r.id(); if (r != null) Gfx.boundId = com.openclient.gl.Gl.idOf(r.id()); }

    public void bindTexture(Identifier id) { Gfx.bound = id; if (id != null) Gfx.boundId = com.openclient.gl.Gl.idOf(id); }

    /** Puts a picture you made in code (DynamicTexture) under a name, like 1.8.9's loadTexture. */
    public boolean loadTexture(ResourceLocation r, DynamicTexture t) {
        put(r.id(), t.real());
        DynamicTexture old = made.put(r.id(), t);
        if (old != null && old != t) old.deleteGlTexture();
        return true;
    }

    private static final java.util.Map<Identifier, DynamicTexture> made = new java.util.HashMap<Identifier, DynamicTexture>();

    /** Gives Minecraft's texture list a picture of ours under a name. */
    public static void put(Identifier id, net.minecraft.client.renderer.texture.TextureHandle h) {
        Minecraft.real().getTextureManager().registerProvider(id, new net.minecraft.client.renderer.texture.ExternalTextureProvider(h, (i, dir) -> {}));
    }

    public void deleteTexture(ResourceLocation r) {
        if (r == null) return;
        Minecraft.real().getTextureManager().release(r.id());
        DynamicTexture t = made.remove(r.id());
        if (t != null) t.deleteGlTexture();
    }

    /** Makes a new picture name for a DynamicTexture (like 1.8.9's getDynamicTextureLocation). */
    private static int serial = 0;
    public ResourceLocation getDynamicTextureLocation(String name, DynamicTexture t) {
        String clean = name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
        ResourceLocation r = new ResourceLocation("openclient", "dynamic/" + clean + "_" + (serial++));
        loadTexture(r, t);
        return r;
    }
}
