package com.openclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Wings on your back (1.21.11 version of the 1.8.9 mod): Bat, Angel or Dragon. Drawn from shapes (no picture),
 * they flap by themselves. Only you see your wings.
 */
public class Wings extends RenderLayer<AvatarRenderState, PlayerModel> {
    // outline of one wing, {outward, up} in 1/16 blocks, measured from the shoulder (same shapes as 1.8.9)
    private static final float[][] OUT = {{0.0f, 0.8f}, {6.0f, 7.5f}, {13.5f, 12.0f}, {20.2f, 12.8f}, {15.9f, 5.6f}, {23.2f, 3.8f}, {15.2f, -1.5f}, {18.8f, -4.5f}, {10.4f, -6.8f}, {11.2f, -9.0f}, {4.5f, -7.4f}, {4.5f, -6.0f}, {0.0f, -4.5f}};
    private static final float PX = 8f;
    private static final float[][] ANGEL = {{0f, 2f}, {5.6f, 8.0f}, {11.0f, 11.7f}, {16.2f, 14.2f}, {20.9f, 15.6f}, {25.1f, 15.9f}, {28.7f, 15.3f}, {31.5f, 13.8f}, {33.5f, 11.6f}, {34.7f, 8.8f}, {35.0f, 5.6f}, {35f, 5f}, {34.0f, 5.5f}, {33f, -3f}, {31.0f, -1.5f}, {29f, -9f}, {27.0f, -6.5f}, {25f, -13f}, {22.5f, -9.5f}, {20f, -15f}, {17.5f, -10.0f}, {15f, -14f}, {12.5f, -8.0f}, {10f, -11f}, {7.5f, -4.5f}, {5f, -7f}, {1.5f, -2f}};
    private static final float[][] DRAGON = {{0f, 1f}, {8f, 10f}, {20f, 17f}, {37f, 10f}, {32.0f, 6.0f}, {33f, -3f}, {25.5f, -5.0f}, {24f, -12f}, {15.5f, -9.5f}, {13f, -12f}, {6.0f, -6.5f}, {5f, -6f}, {0f, -2f}};
    private static final float[][] DRAGON_BONES = {{0f, 1f, 8f, 10f}, {8f, 10f, 20f, 17f}, {20f, 17f, 37f, 10f}, {20f, 17f, 33f, -3f}, {20f, 17f, 24f, -12f}, {20f, 17f, 13f, -12f}, {20f, 17f, 5f, -6f}};
    private static final int[][] STYLE_COLORS = {{0x8A8A94, 0x17171B}, {0xD7EAFF, 0xB9D4F2}, {0xB45AFF, 0x0D0912}};

    @SuppressWarnings({"unchecked", "rawtypes"})
    public Wings(RenderLayerParent parent) { super(parent); }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector c, int light, AvatarRenderState st, float yRot, float xRot) {
        Module m = Registry.wings;
        net.minecraft.client.player.LocalPlayer me = com.openclient.compat.Minecraft.real().player;
        if (m == null || !m.isOn() || me == null || st.id != me.getId() || st.isInvisible && !LooksMods.ghost(st)) return;
        int style = Math.max(0, Math.min(2, m.getI("style")));
        int rgb = m.getB("auto") ? STYLE_COLORS[style][0] : m.color("color") & 0xFFFFFF;
        int rgb2 = m.getB("auto") ? STYLE_COLORS[style][1] : m.color("color2") & 0xFFFFFF;
        final float size = m.getF("size"), speed = m.getF("speed");
        final boolean glow = m.getB("glow"), rainbow = m.getB("rainbow");
        final boolean busy = st.walkAnimationSpeed > 0.1f || !me.onGround();
        final boolean crouch = st.isCrouching;
        final float age = st.ageInTicks;
        c.submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads(),
                (pose, vc) -> draw(pose, vc, rgb, rgb2, size, speed, glow, style, rainbow, age, busy, crouch));
    }

    private static int rainbowAt(float hueT, float u) {
        return java.awt.Color.HSBtoRGB((hueT + u * 0.012f) % 1f, 0.8f, 1f) & 0xFFFFFF;
    }

    /** One color for a point: your color (or rainbow), a little whiter, darker or see-through. */
    private static int col(int rgb, float mul, float alpha, boolean rb, float hueT, float u, float white) {
        if (rb) rgb = rainbowAt(hueT, u);
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        r = (r + (1f - r) * white) * mul; g = (g + (1f - g) * white) * mul; b = (b + (1f - b) * white) * mul;
        return (Math.round(Math.min(1f, alpha) * 255f) << 24) | (Math.round(Math.min(1f, r) * 255f) << 16)
                | (Math.round(Math.min(1f, g) * 255f) << 8) | Math.round(Math.min(1f, b) * 255f);
    }

    private static void v(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, int argb) {
        vc.addVertex(pose, x, y, z).setColor(argb);
    }

    /** A thin strip along a line (lines are drawn as flat strips, like the 1.8.9 outline). */
    private static void strip(PoseStack.Pose pose, VertexConsumer vc, float x1, float y1, float x2, float y2, float w, int a1, int a2) {
        float dx = x2 - x1, dy = y2 - y1, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float nx = -dy / len * w * 0.5f, ny = dx / len * w * 0.5f;
        v(pose, vc, x1 + nx, y1 + ny, -0.01f, a1);
        v(pose, vc, x1 - nx, y1 - ny, -0.01f, a1);
        v(pose, vc, x2 - nx, y2 - ny, -0.01f, a2);
        v(pose, vc, x2 + nx, y2 + ny, -0.01f, a2);
    }

    private static void draw(PoseStack.Pose base, VertexConsumer vc, int rgb, int rgb2, float size, float speed, boolean glow,
                             int style, boolean rainbow, float age, boolean busy, boolean crouch) {
        float rate = (busy ? 0.32f : 0.1f) * speed * (style == 2 ? 0.75f : 1f);
        float amp = busy ? 24f : 13f;
        float baseSweep = style == 1 ? 22f : style == 2 ? 30f : 32f;
        if (style == 1) amp *= 0.7f;
        if (style == 2) amp *= 1.2f;
        float sweep = baseSweep + amp * (float) Math.sin(age * rate);
        float dy = 1.0f, dz = 2.6f;
        if (crouch) { sweep += 12f; dy += 3.2f; dz += 0.6f; }
        float hueT = (System.currentTimeMillis() % 4000L) / 4000f;
        float[][] out = style == 1 ? ANGEL : style == 2 ? DRAGON : OUT;
        float cx = style == 1 ? 13f : style == 2 ? 14f : PX, cy = style == 1 ? 4f : 2f;
        float k = size * (style == 1 ? 0.72f : style == 2 ? 0.66f : 1f);
        float fillMul = rainbow ? (style == 1 ? 0.95f : 0.45f) : 1f, fillA = style == 1 ? 0.95f : 0.82f, fillWhite = rainbow && style == 1 ? 0.55f : 0f;
        float white = style == 1 ? 0.7f : 0f;
        final float U = 1f / 16f;                               // the shapes are in 1/16 blocks, like the player model

        for (int side = -1; side <= 1; side += 2) {
            PoseStack ps = new PoseStack();
            ps.last().pose().set(base.pose());
            ps.last().normal().set(base.normal());
            ps.scale(U, U, U);
            ps.translate(side * 1.5f, dy, dz);
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-side * sweep));
            PoseStack.Pose pose = ps.last();

            // membrane / feathers: a fan from the middle (drawn as quads: middle, a, b, b)
            float mx = side * cx * k, my = -cy * k;
            int cm = col(rgb2, fillMul, fillA, rainbow, hueT, cx, fillWhite);
            for (int i = 0; i < out.length; i++) {
                float[] a = out[i], b = out[(i + 1) % out.length];
                int ca = col(rgb2, fillMul, fillA, rainbow, hueT, a[0], fillWhite), cb = col(rgb2, fillMul, fillA, rainbow, hueT, b[0], fillWhite);
                v(pose, vc, mx, my, 0f, cm);
                v(pose, vc, side * a[0] * k, -a[1] * k, 0f, ca);
                v(pose, vc, side * b[0] * k, -b[1] * k, 0f, cb);
                v(pose, vc, side * b[0] * k, -b[1] * k, 0f, cb);
            }
            if (style == 1) {                                    // angel feather lines
                for (int i = 7; i < out.length; i += 2)
                    strip(pose, vc, mx, my, side * out[i][0] * k, -out[i][1] * k, 0.35f,
                            col(rgb, 0.75f, 0.55f, rainbow, hueT, cx, 0.3f), col(rgb, 0.75f, 0.55f, rainbow, hueT, out[i][0], 0.3f));
            }
            if (style == 2) {                                    // dragon bones
                for (float[] bn : DRAGON_BONES)
                    strip(pose, vc, side * bn[0] * k, -bn[1] * k, side * bn[2] * k, -bn[3] * k, 0.8f,
                            col(rgb, 0.9f, 1f, rainbow, hueT, bn[0], 0.1f), col(rgb, 0.9f, 1f, rainbow, hueT, bn[2], 0.1f));
            }
            for (int pass = glow ? 0 : 1; pass < 2; pass++) {   // glow (wide and faint) then the sharp outline
                float w = pass == 0 ? 1.6f : 0.6f, alpha = pass == 0 ? 0.18f : 1f;
                for (int i = 0; i < out.length; i++) {
                    float[] a = out[i], b = out[(i + 1) % out.length];
                    strip(pose, vc, side * a[0] * k, -a[1] * k, side * b[0] * k, -b[1] * k, w,
                            col(rgb, 1f, alpha, rainbow, hueT, a[0], white), col(rgb, 1f, alpha, rainbow, hueT, b[0], white));
                }
            }
        }
    }
}
