package com.openclient;

import com.openclient.compat.DynamicTexture;
import com.openclient.compat.Minecraft;
import com.openclient.compat.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Loads the little pack.png picture of a resource pack (for Pack Display). Null pack = the default pack. */
public final class PackIcons {
    private static final Map<String, ResourceLocation> CACHE = new HashMap<String, ResourceLocation>();
    private static final ResourceLocation NONE = new ResourceLocation("openclient", "none");

    private PackIcons() {}

    public static ResourceLocation icon(Pack p) {
        String key = p == null ? "<default>" : p.getId();
        ResourceLocation r = CACHE.get(key);
        if (r == null) {
            r = load(p);
            CACHE.put(key, r == null ? NONE : r);
        }
        return r == NONE ? null : r;
    }

    private static ResourceLocation load(Pack p) {
        net.minecraft.server.packs.PackMetadataResources res = null;
        try {
            res = p == null ? Minecraft.real().getVanillaPackResources().fullResources() : p.openMetadata();
            net.minecraft.server.packs.resources.IoSupplier<InputStream> sup = res.getRootResource("pack.png");
            if (sup == null) return null;
            BufferedImage img;
            try (InputStream in = sup.get()) { img = javax.imageio.ImageIO.read(in); }
            if (img == null) return null;
            return Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("packicon", new DynamicTexture(img).smooth());
        } catch (Throwable t) {
            return null;
        } finally {
            if (res != null && p != null) try { res.close(); } catch (Throwable ignored) {}
        }
    }
}
