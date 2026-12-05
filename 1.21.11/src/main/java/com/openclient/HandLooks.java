package com.openclient;

import com.openclient.compat.Minecraft;

/** Item Position, PvP Looks, Low Fire and Hit Particles (how things look in first person). Only you see these. */
public final class HandLooks {
    private HandLooks() {}

    /** True while the Low Fire preview is open: the fire shows on your screen without burning. */
    public static boolean previewFire = false;
    /** True while "Show the normal look" is on in a preview. */
    public static boolean compare = false;

    private static Module on(Module m) { return m != null && m.isOn() && !compare ? m : null; }

    /** Is the player burning (or is the Low Fire preview open)? */
    public static boolean onFire(net.minecraft.client.player.LocalPlayer p) {
        return p.isOnFire() || previewFire;
    }

    // ====================================================== Item Position + PvP Looks

    /** Called right after Minecraft puts the held item in place: move, turn and resize it. */
    public static void item(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.world.entity.HumanoidArm arm) {
        Module ip = on(Registry.itemPos), pv = on(Registry.pvpLooks);
        if (ip == null && pv == null) return;
        float side = arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1f : -1f;   // mirror for the left hand
        if (ip != null) {
            ps.translate(ip.getF("x") * side, ip.getF("y"), -ip.getF("z"));
            ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(ip.getF("rx")));
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(ip.getF("ry") * side));
            ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(ip.getF("rz") * side));
            float s = ip.getF("size");
            if (Math.abs(s - 1f) > 0.001f) ps.scale(s, s, s);
        }
        if (pv != null) {
            float s = pv.getF(kind(held(arm)));
            if (Math.abs(s - 1f) > 0.001f) ps.scale(s, s, s);
        }
    }

    /** The item in the hand on that side of the screen. */
    private static net.minecraft.world.item.ItemStack held(net.minecraft.world.entity.HumanoidArm arm) {
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        if (p == null) return net.minecraft.world.item.ItemStack.EMPTY;
        net.minecraft.world.entity.HumanoidArm mainSide = MiscMods.arm(p.getMainArm());   // Hand Switch moves it
        return arm == mainSide ? p.getMainHandItem() : p.getOffhandItem();
    }

    private static String kind(net.minecraft.world.item.ItemStack st) {
        if (st == null || st.isEmpty()) return "other";
        if (st.is(net.minecraft.tags.ItemTags.SWORDS)) return "sword";
        net.minecraft.world.item.Item it = st.getItem();
        if (it instanceof net.minecraft.world.item.BowItem || it instanceof net.minecraft.world.item.CrossbowItem) return "bow";
        if (st.is(net.minecraft.tags.ItemTags.PICKAXES) || st.is(net.minecraft.tags.ItemTags.AXES)
                || st.is(net.minecraft.tags.ItemTags.SHOVELS) || st.is(net.minecraft.tags.ItemTags.HOES)) return "tool";
        if (it instanceof net.minecraft.world.item.BlockItem) return "block";
        return "other";
    }

    // ====================================================== Low Fire

    /** True = don't draw the fire on your screen at all. */
    public static boolean hideFire() {
        Module m = on(Registry.lowFire);
        return m != null && m.getB("hide");
    }

    /** How far down to move the fire (0 = normal). */
    public static float fireDrop() {
        Module m = on(Registry.lowFire);
        return m == null ? 0f : m.getF("height") / 100f * 0.6f;
    }

    /** How solid the fire is (Minecraft's own is 0.9). */
    public static float fireAlpha(float normal) {
        Module m = on(Registry.lowFire);
        return m == null ? normal : normal * m.getF("opacity") / 100f;
    }

    // ====================================================== Hit Particles

    /** 0 = normal, 1 = make sharpness sparks white like crit sparks, 2 = no hit sparks at all. */
    public static int hitStyle() {
        Module m = on(Registry.hitParticles);
        return m == null ? 0 : (m.getI("style") == 0 ? 1 : 2);
    }
}
