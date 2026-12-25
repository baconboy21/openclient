package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.gl.GlStateManager;
import com.openclient.gl.OpenGlHelper;
import com.openclient.compat.ResourceLocation;
import com.openclient.gl.GL11;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The skins of the four weapons: skin 0 is how the weapon always looked, the others are pictures (some with glowing parts). */
final class KnifeSkins {
    private KnifeSkins() {}

    static String[] plus(String[] a, String[] b) {
        String[] o = java.util.Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, o, a.length, b.length);
        return o;
    }

    static final String[] KATANA = {"Sakura", "Frost", "Blood", "Midnight", "Golden", "Galaxy", "Toxic", "Inferno"};
    static final String[] KARAMBIT = {"Steel", "Sunset Fade", "Ocean", "Red Web", "Golden", "Emerald", "Galaxy", "Inferno"};
    static final String[] SABER = {"Green", "Lava", "Ice", "Gold Cracks", "Amethyst", "Ruby", "Galaxy", "Neon"};
    static final String[] SCYTHE_MORE = {"Inferno", "Soul", "Toxic", "Golden", "Sakura"};

    private static final Set<String> GLOW = new HashSet<String>(java.util.Arrays.asList("karambit5", "karambit6", "karambit7", "katana1", "katana3", "katana5", "katana6", "katana7",
            "saber1", "saber2", "saber3", "saber6", "saber7", "scythe3", "scythe4", "scythe5", "scythe6", "scythe7"));
    /** Katana skins: handle wrap, gold parts, flowers and the round guard, and the light trail. */
    private static final int[][] PARTS = {null, {0xDDF1FF, 0xC9D6E2, 0x9BE0FF, 0x2A5A86, 0x9BE0FF}, {0x9A1624, 0xB08A3A, 0xD81E32, 0x26100F, 0xFF3048}, {0x6A35C8, 0x8C8FA8, 0xB06BFF, 0x1D1A2C, 0xB06BFF},
            {0xF0C860, 0xF2C24A, 0xFFE9A0, 0x5A3A10, 0xFFE28A}, {0x8A46E0, 0xC8B8F0, 0xFF7FD8, 0x1E1546, 0xC890FF}, {0x4FE03A, 0x8AA08A, 0x7BFF4A, 0x14301A, 0x8CFF5A}, {0xD8480A, 0x7A5A48, 0xFF8A20, 0x2A1410, 0xFF9A3A}};

    static int pick(String weapon) {
        Module m = Registry.customSword;
        return m == null || m.opt(weapon + "skin") == null ? 0 : m.getI(weapon + "skin");
    }

    private static final Map<String, ResourceLocation> LOC = new HashMap<String, ResourceLocation>();
    private static final Set<String> smooth = new HashSet<String>();

    /** Binds a skin's picture (smooth, not blocky). part: "" = the colors, "_g" = the glow, or a katana part. */
    static void bind(String name) {
        ResourceLocation r = LOC.get(name);
        if (r == null) {
            LOC.put(name, r = new ResourceLocation("openclient", "textures/knives/" + name + ".jpg"));
            // 1.21.11 only reads .png by itself, so we read the .jpg
            try (java.io.InputStream in = KnifeSkins.class.getResourceAsStream("/assets/openclient/textures/knives/" + name + ".jpg")) {
                com.openclient.compat.Minecraft.getMinecraft().getTextureManager().loadTexture(r, new com.openclient.compat.DynamicTexture(javax.imageio.ImageIO.read(in)));
            } catch (Throwable t) { Knives.logOnce("skin " + name, t); }
        }
        com.openclient.gl.Gl.bindTexture(r);
        if (smooth.add(name)) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        }
    }

    static boolean glows(String weapon, int skin) { return GLOW.contains(weapon + skin); }

    /** The glowing parts on top, at full brightness (also at night). Call while drawing added light. */
    static void glow(String weapon, int skin, int... lists) {
        if (!glows(weapon, skin) || Cosmetics.quality() == Cosmetics.LOW && "scythe".equals(weapon)) return;
        float lx = OpenGlHelper.lastBrightnessX, ly = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);
        bind(weapon + "_s" + skin + "_g");
        float p = 0.82f + 0.18f * (float) Math.sin(System.currentTimeMillis() % 100000L / 450.0);        // it breathes a little
        GlStateManager.color(p, p, p, 1f);
        for (int l : lists) GL11.glCallList(l);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lx, ly);
    }

    /** A katana part in this skin: binds its picture and sets its color. False = this part looks the same in every skin. */
    static boolean katanaPart(int skin, String part) {
        int c;
        if ("blade".equals(part)) { bind("katana_s" + skin); GlStateManager.color(1f, 1f, 1f, 1f); return true; }
        if ("silk".equals(part)) c = PARTS[skin][0];
        else if ("gold".equals(part)) c = PARTS[skin][1];
        else if ("enamel".equals(part)) c = PARTS[skin][2];
        else if ("iron".equals(part)) c = PARTS[skin][3];
        else return false;
        bind("katana_" + part + "_gray");
        GlStateManager.color(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, 1f);
        return true;
    }

    /** The color of the shine on a katana part, or null for its normal one. */
    static float[] katanaShine(int skin, String part) {
        if (skin == 0) return null;
        int c = "gold".equals(part) ? PARTS[skin][1] : "silk".equals(part) ? PARTS[skin][0] : "enamel".equals(part) ? PARTS[skin][2] : "blade".equals(part) ? 0xF2F4FF : -1;
        return c < 0 ? null : new float[]{0.35f + 0.65f * ((c >> 16) & 255) / 255f, 0.35f + 0.65f * ((c >> 8) & 255) / 255f, 0.35f + 0.65f * (c & 255) / 255f};
    }

    static int trail(int skin) { return skin == 0 ? 0xFF6BAD : PARTS[skin][4]; }
}
