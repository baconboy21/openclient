package com.openclient;

import com.openclient.compat.Minecraft;

/**
 * More 1.8.9 mods for 1.21.11: Hit Color, Smooth Third Person, 1.7 Visuals, Ghost Module,
 * Color Saturation, Motion Blur and Game Sky. All of them only change what YOU see.
 */
public final class LooksMods {
    private LooksMods() {}

    private static Module on(Module m) { return m != null && m.isOn() ? m : null; }

    /** Every tick, from OpenClient. */
    public static void tick() {
        try { hitColor(); } catch (Throwable ignored) {}
        try { oldAnimSwing(); } catch (Throwable ignored) {}
        try { postEffects(); } catch (Throwable ignored) {}
    }

    // ====================================================== Hit Color

    private static int lastHit = 0;

    /** The red flash when something is hit uses one small picture. We paint it in your color. */
    private static void hitColor() {
        Module m = on(Registry.hitColor);
        int want = m == null ? 0xB2FF0000
                : (Math.round(Math.max(0.1f, Math.min(1f, m.getF("strength"))) * 255f) << 24) | (m.color("color") & 0xFFFFFF);
        if (want == lastHit) return;
        net.minecraft.client.renderer.texture.OverlayTexture o = Minecraft.real().gameRenderer.overlayTexture();
        net.minecraft.client.renderer.texture.DynamicTexture t = ((com.openclient.mixin.OverlayTextureAccess) o).oc$texture();
        com.mojang.blaze3d.platform.NativeImage img = t.getPixels();
        if (img == null) return;
        for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setPixel(x, y, want);
        t.upload();
        lastHit = want;
    }

    // ====================================================== Smooth Third Person

    private static float smoothBody = Float.NaN;
    private static long smoothLast = 0L;

    /** In F5 your head follows the mouse and your body glides after it. */
    public static void smoothBody(net.minecraft.world.entity.LivingEntity e, net.minecraft.client.renderer.entity.state.LivingEntityRenderState st) {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        Module m = on(Registry.smoothF5);
        if (m == null || e != mc.player || mc.options.getCameraType().isFirstPerson()) { smoothBody = Float.NaN; return; }
        float head = st.bodyRot + st.yRot;                    // where the head looks (yRot is the head turn from the body)
        long now = System.nanoTime();
        float dt = smoothLast == 0L ? 0f : Math.min(0.1f, (now - smoothLast) / 1e9f);
        smoothLast = now;
        if (Float.isNaN(smoothBody)) smoothBody = st.bodyRot;
        float k = 1f - (float) Math.exp(-dt * Math.max(2f, m.getF("speed")));
        smoothBody += net.minecraft.util.Mth.wrapDegrees(st.bodyRot - smoothBody) * k;
        float diff = net.minecraft.util.Mth.wrapDegrees(head - smoothBody);
        if (diff > 75f) smoothBody = head - 75f;                // the neck can only turn so far
        if (diff < -75f) smoothBody = head + 75f;
        st.bodyRot = smoothBody;
        st.yRot = net.minecraft.util.Mth.wrapDegrees(head - smoothBody);
    }

    // ====================================================== 1.7 Visuals

    public static boolean oldAnim() {
        Module m = on(Registry.oldAnim);
        return m != null && m.getB("swinguse");
    }

    /** Clicking while you block, eat or pull a bow swings your arm (only on your screen, nothing is sent). */
    private static void oldAnimSwing() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        net.minecraft.client.player.LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || !oldAnim() || !p.isUsingItem()) return;
        if (mc.options.keyAttack.isDown()) p.swing(p.getUsedItemHand(), false);
    }

    /** 1.7 Visuals: holding right-click with a sword shows the old block pose (only on your screen). */
    public static boolean swordBlocking(net.minecraft.client.player.LocalPlayer p) {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        return p != null && oldAnim() && mc.screen == null && !p.isUsingItem() && mc.options.keyUse.isDown()
                && p.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS);
    }

    /** Which side of the screen the hand you are using is on. */
    public static net.minecraft.world.entity.HumanoidArm usingArm(net.minecraft.client.player.LocalPlayer p) {
        net.minecraft.world.entity.HumanoidArm main = MiscMods.arm(p.getMainArm());
        return p.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? main : main.getOpposite();
    }

    // ====================================================== Ghost Module

    /** Should this player be see-through? */
    public static boolean ghost(Object state) {
        Module m = on(Registry.ghost);
        if (m == null || !(state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState)) return false;
        net.minecraft.client.player.LocalPlayer me = Minecraft.real().player;
        boolean mine = me != null && ((net.minecraft.client.renderer.entity.state.AvatarRenderState) state).id == me.getId();
        return mine || m.getB("others");
    }

    /** Same as ghost(state), but from the player itself (used before Minecraft has filled in the player's id). */
    public static boolean ghostEntity(net.minecraft.world.entity.Entity e) {
        Module m = on(Registry.ghost);
        if (m == null || !(e instanceof net.minecraft.world.entity.player.Player)) return false;
        return e == Minecraft.real().player || m.getB("others");
    }

    /** Ghost: hide armor too (armor would stay solid)? */
    public static boolean ghostHidesArmor(Object state) {
        return ghost(state) && Registry.ghost.getB("hidearmor");
    }

    /** The ghost's color and how see-through it is. */
    public static int ghostColor() {
        Module m = Registry.ghost;
        int a = Math.round(Math.max(0.05f, Math.min(1f, m.getF("vis"))) * 255f);
        int rgb = 0xFFFFFF;
        if (m.getB("rainbow")) {
            float t = (System.currentTimeMillis() % 100000L) / 1000f * m.getF("rspeed") * 0.25f;
            rgb = java.awt.Color.HSBtoRGB(t % 1f, 0.55f, 1f) & 0xFFFFFF;
        }
        return (a << 24) | rgb;
    }

    // ====================================================== Color Saturation + Motion Blur

    private static net.minecraft.resources.Identifier ours = null;

    /** Both use one small screen effect file. We pick the one that matches your sliders. */
    private static void postEffects() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.level == null) { ours = null; return; }
        Module sat = on(Registry.colorSat), blur = on(Registry.motionBlur);
        int s = sat == null ? 4 : Math.max(0, Math.min(8, Math.round(sat.getF("amount") * 4f)));   // quarter steps: 0, 0.25 ... 2
        int b = blur == null ? 0 : Math.max(1, Math.min(9, Math.round(blur.getF("strength") * 10f)));
        net.minecraft.resources.Identifier want = (s == 4 && b == 0) ? null
                : net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "oc_s" + s + "_b" + b);
        net.minecraft.client.renderer.GameRenderer gr = mc.gameRenderer;
        net.minecraft.resources.Identifier cur = gr.currentPostEffect();
        if (want == null) {
            if (ours != null && ours.equals(cur)) gr.clearPostEffect();
            ours = null;
            return;
        }
        if (cur != null && !cur.equals(ours)) return;          // Minecraft's own effect (like spectating a creeper) wins
        if (!want.equals(cur)) ((com.openclient.mixin.GameRendererAccess) gr).oc$setPostEffect(want);
        ours = want;
    }

}
