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
        if (p.isInvisible() || p.isDead) return;
        if (p != Minecraft.getMinecraft().thePlayer || Registry.wings == null || !Registry.wings.isOn() || covered(p)) return;      // only yours: there is no server
        body(p.isSneaking(), limbSwingAmount > 0.1f || !p.onGround, age, CosModel.lightAt(p));
    }

    /** Everything about how a pair of wings looks. */
    private static final class Look {
        final int rgb, rgb2, style;
        final float size, speed, glow;            // glow: 0 = none, 1 = normal
        final boolean rainbow;
        float up, back, open;                     // moved (1/16 blocks) and opened further (degrees)
        boolean fold = true, eager = true, front = false, own = true;
        float light = 1f;                         // how bright it is around you
        float reach;                              // first person: how far the tips come into your view (0 to 1)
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

    /** Your wings on a body (F5, the title screen, the preview). The drawing space must be the player model's. */
    static void body(boolean sneak, boolean busy, float age, float light) {
        Look l = mineLook();
        l.light = light;
        model(l, sneak, busy, age, 0.0625f);
    }

    /**
     * First person: the same wings on your own back, but opened forward so the tips come into the sides of your view.
     * Flapping swings them in further. The camera is at your eyes, looking along -z, with up as +y.
     */
    static void firstPerson(net.minecraft.entity.player.EntityPlayer p, float age, float pitch, float limb) {
        Look l = mineLook();
        l.front = true;
        l.light = CosModel.lightAt(p);
        l.reach = Registry.wings.getF("fpreach") / 100f;
        GlStateManager.rotate(pitch * 0.6f, 1f, 0f, 0f);               // your back does not tilt when you look up or down (softened, so they stay near)
        GlStateManager.translate(0f, -0.21f, 0f);                      // your shoulders are a bit under your eyes
        GlStateManager.scale(-0.9375f, -0.9375f, 0.9375f);
        model(l, p.isSneaking(), limb > 0.1f || !p.onGround, age, 0.0625f);
    }

    private static final float FP_MORE = 34f;

    static final String[] STYLES = {"Seraph", "Void Dragon", "Inferno", "Sakura Tree", "Ice Crystal", "Saber Blades", "Sakura Butterfly", "Thunder", "Skeleton", "Cyber Mech", "Blood Moon",
            "Small Angel", "Small Raven", "Little Dragon", "Small Crystal", "Small Cyber", "Small Sakura", "White Bat"};      // from here on: one small wing on each side, close to your back
    /** How the Blender wings move: how fast, how far (degrees), the up and down roll, and how far forward they open in first person. */
    private static final float[][] MOVES = {{0.8f, 13f, 5f, 64f}, {0.7f, 17f, 7f, 62f}, {1f, 12f, 4f, 62f}, {0.55f, 6f, 2f, 62f}, {0.6f, 7f, 2f, 60f}, {0.6f, 9f, 3f, 60f}, {1.5f, 26f, 3f, 47f}, {1f, 10f, 4f, 66f}, {0.8f, 15f, 6f, 60f}, {0.5f, 6f, 2f, 76f}, {0.75f, 14f, 6f, 64f},
            {0.8f, 6f, 2f, 48f}, {0.75f, 6f, 2f, 48f}, {0.8f, 6f, 2f, 62f}, {0.6f, 4f, 1f, 68f}, {0.6f, 4f, 1f, 68f}, {0.7f, 5f, 2f, 57f}, {1f, 6f, 2f, 52f}};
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
        if (l.front) swing = mv[3] + FP_MORE * l.reach + l.open * 0.3f - amp * 0.35f * w;
        else {
            swing = (l.style >= SMALL ? -12f : -6f) + l.open - amp * w - (sneak ? (l.style >= SMALL ? (l.fold ? 12f : 5f) : l.fold ? 22f : 8f) : 0f);
            if (sneak) { dy += 3.2f; dz += 0.6f; }
        }
        CosModel.Paint p = new CosModel.Paint();
        p.mode = l.rainbow ? 3 : l.own ? 0 : 2; p.c1 = l.rgb; p.c2 = l.rgb2; p.glow = Math.min(2f, l.glow); p.light = l.light;
        GlStateManager.pushMatrix();
        GlStateManager.scale(unit, unit, unit);
        GlStateManager.translate(0f, dy + 3f, dz + 2f);
        GlStateManager.scale(l.size, l.size, l.size);
        GlStateManager.translate(0f, -3f, -2f);
        md.draw(p, new CosModel.Mover() {
            public void move(int g) {
                if (g == 0) { if (l.front) GL11.glScalef(0f, 0f, 0f); return; }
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
