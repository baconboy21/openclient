package com.openclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.openclient.gl.Gl;
import com.openclient.gl.GlStateManager;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Everything you wear, drawn on your own player: wings, a hat, a mask, an aura and a pet. Nobody else sees it. */
public final class Worn extends RenderLayer<AvatarRenderState, PlayerModel> {
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Worn(RenderLayerParent parent) { super(parent); }

    /** Runs old 3D code at a place that Minecraft hands over, at the right moment of the frame. */
    static void at(PoseStack ps, SubmitNodeCollector c, int light, String what, Runnable r) {
        c.submitCustomGeometry(ps, RenderTypes.debugQuads(), (pose, vc) -> {
            Gl.begin(pose, light);
            try { r.run(); } catch (Throwable t) { Knives.logOnce(what, t); } finally { Gl.end(); }
        });
    }

    private static boolean on(Module m) { return m != null && m.isOn(); }

    /** While you wear wings, your cape stays calm and close to your back, so the wings are on top of it. */
    public static void calmCape(Object who, AvatarRenderState st) {
        LocalPlayer me = com.openclient.compat.Minecraft.real().player;
        if (me == null || who != me || !on(Registry.wings) || Wings.covered(me)) return;
        st.capeFlap = Wings.hang(6f + st.capeLean / 2f + st.capeFlap, st.walkAnimationSpeed) - 6f;
        st.capeLean = st.capeLean2 = 0f;
    }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector c, int light, AvatarRenderState st, float yRot, float xRot) {
        Emotes.inPicture(st, () -> worn(ps, c, light, st, yRot, xRot));
    }

    private void worn(PoseStack ps, SubmitNodeCollector c, int light, AvatarRenderState st, float yRot, float xRot) {
        final LocalPlayer me = com.openclient.compat.Minecraft.real().player;
        if (me == null || st.id != me.getId() || st.isInvisible || me.isRemoved()) return;
        boolean emote = Emotes.isActive(me.getUUID());
        if (emote) Emotes.drawBent(getParentModel(), st, ps, c, light, me);
        if (Emotes.bare(me)) return;
        final float age = st.ageInTicks, limb = st.walkAnimationSpeed;
        final boolean sneak = st.isCrouching;
        if (on(Registry.wings) && !Wings.covered(me)) {
            ps.pushPose();
            final boolean cape = FpsMore.capes && st.showCape && st.skin.cape() != null && !st.chestEquipment.has(net.minecraft.core.component.DataComponents.GLIDER);
            final float lean = 6f + st.capeLean / 2f + st.capeFlap, out = st.chestEquipment.isEmpty() ? 2f : 3.1f, up = st.chestEquipment.isEmpty() ? 0f : -0.85f;      // Minecraft moves a cape out for a chestplate
            if (emote || cape) getParentModel().body.translateAndRotate(ps);         // they lean with your upper body
            at(ps, c, light, "wings", () -> { if (cape) Wings.overCape(lean, up, out); Wings.body(sneak, limb > 0.1f || !me.onGround(), age, CosModel.lightAt(me)); });
            ps.popPose();
        }
        if ((on(Registry.hats) || on(Registry.masks)) && !VisualMods.headless(st)) {
            ps.pushPose();
            getParentModel().head.translateAndRotate(ps);
            at(ps, c, light, "hat", () -> Hats.worn(me, age));
            ps.popPose();
        }
        if (on(Registry.auras)) at(ps, c, light, "aura", () -> Auras.onBody(CosModel.lightAt(me), sneak));
        if (on(Registry.pets)) {
            final float body = st.bodyRot, head = yRot;
            at(ps, c, light, "pet", () -> Wear.petOnBody(age, CosModel.lightAt(me), body, head, limb > 0.15f));
        }
    }

    /** Custom Sword in F5: your hand holds it instead of the sword. The place must be the hand (after translateToHand). True = drawn. */
    public static boolean held(PlayerModel m, AvatarRenderState st, net.minecraft.world.entity.HumanoidArm arm, PoseStack ps, SubmitNodeCollector c, int light) {
        LocalPlayer me = com.openclient.compat.Minecraft.real().player;
        if (me == null || st.id != me.getId() || arm != me.getMainArm() || !Knives.thirdPerson(me)) return false;
        ps.pushPose();
        m.translateToHand(st, arm, ps);
        at(ps, c, light, "knife in F5", () -> {
            GlStateManager.translate((arm == net.minecraft.world.entity.HumanoidArm.LEFT ? 0.0625f : -0.0625f), 0.4375f, 0.0625f);     // the hand
            Knives.drawThirdPerson();
        });
        ps.popPose();
        return true;
    }
}
