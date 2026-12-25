package com.openclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * The cash fans of the Money Spread emote: a fan of green bills in each fist. The emote file says how the fan
 * is turned, how wide it opens ("spread") and how big it is ("scale", so it can pop in). Drawn from shapes, no picture.
 */
public class EmoteProp extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final int BILLS = 9;
    private static final float LEN = 7f, WIDE = 3f;        // one bill, in 1/16 blocks

    @SuppressWarnings({"unchecked", "rawtypes"})
    public EmoteProp(RenderLayerParent parent) { super(parent); }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector c, int light, AvatarRenderState st, float yRot, float xRot) {
        net.minecraft.client.player.LocalPlayer me = com.openclient.compat.Minecraft.real().player;
        if (me == null || st.id != me.getId() || Registry.emotes == null || !Registry.emotes.isOn()) return;
        final float[] pr = Emotes.propNow(me.getUUID(), true);
        if (pr == null) return;
        PlayerModel m = getParentModel();
        for (int side = 0; side < 2; side++) {
            ps.pushPose();
            (side == 0 ? m.rightArm : m.leftArm).translateAndRotate(ps);
            Emotes.elbow(st, side == 0, ps);
            ps.translate((side == 0 ? -1f : 1f) / 16f, 10f / 16f, 0f);          // in the fist
            final boolean left = side == 1;
            c.submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads(),
                    (pose, vc) -> fan(pose, vc, pr, left));
            ps.popPose();
        }
    }

    private static void v(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, int argb) {
        vc.addVertex(pose, x, y, z).setColor(argb);
    }

    /** A flat rectangle seen from both sides. */
    private static void rect(PoseStack.Pose pose, VertexConsumer vc, float x1, float y1, float x2, float y2, float z, int argb) {
        v(pose, vc, x1, y1, z, argb); v(pose, vc, x2, y1, z, argb); v(pose, vc, x2, y2, z, argb); v(pose, vc, x1, y2, z, argb);
        v(pose, vc, x1, y1, z, argb); v(pose, vc, x1, y2, z, argb); v(pose, vc, x2, y2, z, argb); v(pose, vc, x2, y1, z, argb);
    }

    private static void fan(PoseStack.Pose base, VertexConsumer vc, float[] pr, boolean left) {
        float side = left ? -1f : 1f;                     // the left hand is a mirror of the right
        for (int i = 0; i < BILLS; i++) {
            PoseStack ps = new PoseStack();
            ps.last().pose().set(base.pose());
            ps.last().normal().set(base.normal());
            ps.scale(pr[4] / 16f, pr[4] / 16f, pr[4] / 16f);
            ps.mulPose(com.mojang.math.Axis.XP.rotation(pr[0]));
            ps.mulPose(com.mojang.math.Axis.YP.rotation(pr[1] * side));
            ps.mulPose(com.mojang.math.Axis.ZP.rotation(pr[2] * side));
            ps.mulPose(com.mojang.math.Axis.ZP.rotation((i - (BILLS - 1) / 2f) * pr[3] / (BILLS - 1)));   // "spread" is how wide the whole fan opens
            PoseStack.Pose pose = ps.last();
            float z = (i - (BILLS - 1) / 2f) * 0.06f;      // a tiny gap so the bills don't flicker into each other
            rect(pose, vc, -WIDE / 2f, 0f, WIDE / 2f, -LEN, z, 0xFF2E7D32);                       // the bill
            rect(pose, vc, -WIDE / 2f + 0.5f, -0.5f, WIDE / 2f - 0.5f, -LEN + 0.5f, z - 0.02f, 0xFF66BB6A);   // lighter middle
            rect(pose, vc, -WIDE / 2f + 0.5f, -0.5f, WIDE / 2f - 0.5f, -LEN + 0.5f, z + 0.02f, 0xFF66BB6A);
            rect(pose, vc, -0.6f, -LEN / 2f - 0.6f, 0.6f, -LEN / 2f + 0.6f, z - 0.04f, 0xFF1B5E20);        // the dot in the middle
            rect(pose, vc, -0.6f, -LEN / 2f - 0.6f, 0.6f, -LEN / 2f + 0.6f, z + 0.04f, 0xFF1B5E20);
        }
    }
}
