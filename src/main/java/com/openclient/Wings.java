package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import org.lwjgl.opengl.GL11;

/** Wings on your back, made in Blender. They flap by themselves. Only you see them. */
public class Wings implements LayerRenderer<AbstractClientPlayer> {
    /** {outline, fill} for when the wings do not use their own colors. */
    private static int[] colors(Module m) { return new int[]{m.color("color") & 0xFFFFFF, m.color("color2") & 0xFFFFFF}; }

    /**
     * Wings used to have three more styles in front (Bat, Angel, Dragon) and were saved as "wings.style". Those are gone:
     * whoever wore one gets Seraph, everybody else keeps theirs.
     */
    static void update(java.util.Map<String, String> v) {
        String s = v.remove("wings.style");
        if (s == null || v.containsKey("wings.wing")) return;
        int i = 0;
        try { i = (int) Float.parseFloat(s.trim()); } catch (Exception ignored) {}
        v.put("wings.wing", String.valueOf(Math.max(0, i - 3)));
    }

    /** The same for the settings that are in use now. */
    static void updateSettings() {
        if (Settings.getStr("wings.style", "").length() == 0) return;
        java.util.Map<String, String> m = new java.util.HashMap<String, String>();
        m.put("wings.style", Settings.getStr("wings.style", ""));
        update(m);
        if (Settings.getStr("wings.wing", "").length() == 0) Settings.set("wings.wing", m.get("wings.wing"));
        Settings.remove("wings.style");
    }

    @Override
    public boolean shouldCombineTextures() { return false; }

    @Override
    public void doRenderLayer(AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float pt, float age,
                              float headYaw, float headPitch, float scale) {
        if (!worn(p)) return;
        body(p.isSneaking(), limbSwingAmount > 0.1f || !p.onGround, age, CosModel.lightAt(p));
    }

    /** Does this player wear wings right now? Only yours: there is no server. */
    static boolean worn(AbstractClientPlayer p) {
        return !p.isInvisible() && !p.isDead && p == Minecraft.getMinecraft().thePlayer && Registry.wings != null && Registry.wings.isOn() && !covered(p);
    }

    /** Everything about how a pair of wings looks. */
    private static final class Look {
        final int rgb, rgb2, style;
        final float size, speed, glow;            // glow: 0 = none, 1 = normal
        final boolean rainbow;
        float up, back, open;                     // moved (1/16 blocks) and opened further (degrees)
        boolean fold = true, eager = true, own = true;
        float cape = Float.NaN, capeY, capeZ;     // the cape under them: how far it hangs (degrees) and where it starts
        float light = 1f;                         // how bright it is around you
            Look(int rgb, int rgb2, float size, float speed, float glow, int style, boolean rainbow) {
            this.rgb = rgb; this.rgb2 = rgb2; this.size = size; this.speed = speed; this.glow = glow; this.style = style; this.rainbow = rainbow;
        }
    }

    /** Your own wings, the way your settings say. */
    private static Look mineLook() {
        Module m = Registry.wings;
        int[] c = colors(m);
        Look l = new Look(c[0], c[1], m.getF("size"), m.getF("speed"), m.getB("glow") ? m.getF("glowamt") : 0f, m.getI("wing"), m.getB("rainbow"));
        l.up = m.getF("up"); l.back = m.getF("back"); l.open = m.getF("open");
        l.fold = m.getB("fold"); l.eager = m.getB("eager"); l.own = m.getB("auto");
        return l;
    }

    /** "Hide with a chestplate" is on and you wear one. */
    static boolean covered(net.minecraft.entity.player.EntityPlayer p) {
        return p != null && Registry.wings.getB("chest") && p.getCurrentArmor(2) != null;
    }

    /** Your cape under the wings, set right before the wings are drawn: how far it hangs from your back (degrees, NaN = no cape), and where it starts (1/16 blocks). */
    private static float capeA = Float.NaN, capeY, capeZ;

    /** With wings on, the cape stays calm and close to your back, like the wings hold it down. It lifts a bit when you run, so your legs don't poke through. */
    static float hang(float natural, float run) { return Math.max(4f + 11f * Math.min(1f, Math.max(0f, run)), Math.min(18f, natural)); }

    /** The next wings go on top of a cape that hangs like this. */
    static void overCape(float angle, float y, float z) { capeA = angle; capeY = y; capeZ = z; }

    /** Your wings on a body (F5, the title screen, the preview). The drawing space must be the player model's. */
    static void body(boolean sneak, boolean busy, float age, float light) {
        Look l = mineLook();
        l.light = light;
        l.cape = capeA; l.capeY = capeY; l.capeZ = capeZ;
        capeA = Float.NaN;
        model(l, sneak, busy, age, 0.0625f);
    }

    private static final float CAPE_GAP = 1.9f;                       // a cape is 1 thick, and the rest is room to flap

    static final String[] STYLES = {"Seraph", "Void Dragon", "Inferno", "Sakura Tree", "Ice Crystal", "Saber Blades", "Sakura Butterfly", "Thunder", "Skeleton", "Cyber Mech", "Blood Moon",
            "Small Angel", "Small Raven", "Little Dragon", "Small Crystal", "Small Cyber", "Small Sakura", "White Bat",
            "White Bat (3D)", "Crystal Bat", "Cyber Bat", "Sakura Bat", "Galaxy", "Lightning", "Emerald", "Gold King", "Phoenix", "Shadow", "Ocean", "Aurora"};      // from here on: one small wing on each side, close to your back
    /** How the Blender wings move: how fast, how far (degrees) and the up and down roll. */
    private static final float[][] MOVES = {{0.8f, 13f, 5f}, {0.7f, 17f, 7f}, {1f, 12f, 4f}, {0.55f, 6f, 2f}, {0.6f, 7f, 2f}, {0.6f, 9f, 3f}, {1.5f, 26f, 3f}, {1f, 10f, 4f}, {0.8f, 15f, 6f}, {0.5f, 6f, 2f}, {0.75f, 14f, 6f},
            {0.8f, 6f, 2f}, {0.75f, 6f, 2f}, {0.8f, 6f, 2f}, {0.6f, 4f, 1f}, {0.6f, 4f, 1f}, {0.7f, 5f, 2f}, {1f, 6f, 2f},
            {1f, 6f, 2f}, {0.65f, 5f, 2f}, {0.6f, 4f, 1f}, {0.75f, 6f, 2f}, {0.6f, 5f, 2f}, {1f, 6f, 2f}, {0.65f, 5f, 2f}, {0.7f, 5f, 2f}, {0.9f, 7f, 3f}, {0.8f, 6f, 2f}, {0.5f, 7f, 3f}, {0.5f, 6f, 2f}};
    private static final int SMALL = 11;                              // the first small one

    /** The wings, made in Blender. */
    private static void model(final Look l, boolean sneak, boolean moving, float age, float unit) {
        CosModel md = CosModel.get("wing" + l.style);
        if (md == null) return;                                         // still being read
        final float[] mv = MOVES[l.style];
        boolean busy = moving && l.eager;
        float w = (float) Math.sin(age * (busy ? 0.30f : 0.09f) * l.speed * mv[0]), amp = mv[1] * (busy ? 1.5f : 1f);
        final float swing, roll = mv[2] * w * (busy ? 1.6f : 1f);
        float dy = -l.up, dz = l.back;
        swing = (l.style >= SMALL ? -12f : -6f) + l.open - amp * w - (sneak ? (l.style >= SMALL ? (l.fold ? 12f : 5f) : l.fold ? 22f : 8f) : 0f);
        if (l.cape == l.cape) { dz += CAPE_GAP; if (sneak) dy += 2.5f; }      // outside of the cape, never under it; a bit lower when you lean forward
        else if (sneak) { dy += 3.2f; dz += 0.6f; }
        CosModel.Paint p = new CosModel.Paint();
        p.mode = l.rainbow ? 3 : l.own ? 0 : 2; p.c1 = l.rgb; p.c2 = l.rgb2; p.glow = Math.min(2f, l.glow); p.light = l.light;
        GlStateManager.pushMatrix();
        GlStateManager.scale(unit, unit, unit);
        if (l.cape == l.cape) {                             // they lie on the cape and tilt with it
            GlStateManager.translate(0f, l.capeY, l.capeZ);
            GlStateManager.rotate(l.cape, 1f, 0f, 0f);
            GlStateManager.translate(0f, 0f, -2f);
        }
        GlStateManager.translate(0f, dy + 3f, dz + 2f);
        GlStateManager.scale(l.size, l.size, l.size);
        GlStateManager.translate(0f, -3f, -2f);
        md.draw(p, new CosModel.Mover() {
            public void move(int g) {
                if (g == 0) return;
                float s = g == 2 ? 1f : -1f;
                GL11.glTranslatef(s * 0.9f, 3f, 2f);
                GL11.glRotatef(s * swing, 0f, 1f, 0f);
                GL11.glRotatef(-s * roll, 0f, 0f, 1f);
                GL11.glTranslatef(-s * 0.9f, -3f, -2f);
            }
        });
        GlStateManager.popMatrix();
    }
}
