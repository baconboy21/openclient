package com.openclient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * The Christmas Santa hat (Christmas Mode), same boxes as 1.8.9. Units are 1/16 block, like the player model:
 * the head spans x -4..4, y -8..0 (up is negative), z -4..4 and the face looks toward -z. Only on your own player.
 */
public class SantaHat extends RenderLayer<AvatarRenderState, PlayerModel> {
    @SuppressWarnings({"unchecked", "rawtypes"})
    public SantaHat(RenderLayerParent parent) { super(parent); }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector c, int light, AvatarRenderState st, float yRot, float xRot) {
        net.minecraft.client.player.LocalPlayer me = com.openclient.compat.Minecraft.real().player;
        if (!Christmas.santa() || me == null || st.id != me.getId() || st.isInvisible) return;
        if (VisualMods.headless(st)) return;                       // no head, no hat
        final float age = st.ageInTicks;
        ps.pushPose();
        getParentModel().head.translateAndRotate(ps);
        ps.scale(0.0625f, 0.0625f, 0.0625f);
        c.submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads(), (pose, vc) -> santa(pose, vc, 0xC8102E, age));
        ps.popPose();
    }

    /** White fur band, a red cone of 8 thin layers that curves back and to the side, a floppy tip and a swinging pom-pom. */
    private static void santa(PoseStack.Pose p, VertexConsumer w, int red, float age) {
        box(p, w, -4.7f, -9.0f, -4.7f, 4.7f, -6.8f, 4.7f, 0xF4F6FF);
        float y = -9.0f, x = 0f, z = 0f, hw;
        for (int i = 0; i < 8; i++) {
            hw = 4.1f - i * 0.4f;
            x = 0.045f * i * i;
            z = 0.07f * i * i;
            box(p, w, x - hw, y - 1f, z - hw, x + hw, y, z + hw, red);
            y -= 1f;
        }
        box(p, w, x + 0.6f, y - 0.2f, z - 1.1f, x + 2.6f, y + 1.6f, z + 1.1f, red);
        box(p, w, x + 2.2f, y + 1.0f, z - 0.9f, x + 3.8f, y + 3.0f, z + 0.9f, red);
        float sw = (float) Math.sin(age * 0.15f) * 0.3f;
        box(p, w, x + 2.6f + sw, y + 2.8f, z - 1.5f, x + 5.4f + sw, y + 5.6f, z + 1.5f, 0xF4F6FF);
    }

    static void box(PoseStack.Pose p, VertexConsumer w, float x0, float y0, float z0, float x1, float y1, float z1, int rgb) {
        quad(p, w, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, rgb, 1f);
        quad(p, w, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, rgb, 0.5f);
        quad(p, w, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, rgb, 0.82f);
        quad(p, w, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, rgb, 0.82f);
        quad(p, w, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, rgb, 0.66f);
        quad(p, w, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, rgb, 0.66f);
    }

    static void quad(PoseStack.Pose p, VertexConsumer w, float ax, float ay, float az, float bx, float by, float bz,
                     float cx, float cy, float cz, float dx, float dy, float dz, int rgb, float shade) {
        int r = Math.round(((rgb >> 16) & 255) * shade), g = Math.round(((rgb >> 8) & 255) * shade), b = Math.round((rgb & 255) * shade);
        int argb = 0xFF000000 | (r << 16) | (g << 8) | b;
        w.addVertex(p, ax, ay, az).setColor(argb);
        w.addVertex(p, bx, by, bz).setColor(argb);
        w.addVertex(p, cx, cy, cz).setColor(argb);
        w.addVertex(p, dx, dy, dz).setColor(argb);
    }
}
