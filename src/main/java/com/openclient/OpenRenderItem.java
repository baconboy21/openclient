package com.openclient;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

/**
 * Item Physics: dropped items lie on the ground instead of floating and spinning, and tumble while they fly.
 * It works by canceling the normal bob and spin and laying the item down before the normal drawing runs.
 */
public class OpenRenderItem extends RenderEntityItem {
    private final RenderItem ri;

    public OpenRenderItem(RenderManager rm, RenderItem ri) {
        super(rm, ri);
        this.ri = ri;
    }

    @Override
    public void doRender(EntityItem e, double x, double y, double z, float yaw, float pt) {
        if (PerfBoost.skipItem(e)) return;                  // Performance Boost: too far away to see
        Module m = Registry.itemPhysics;
        ItemStack st = e.getEntityItem();
        if (m == null || !m.isOn() || st == null || st.getItem() == null) {
            super.doRender(e, x, y, z, yaw, pt);
            return;
        }
        boolean block3d;
        try {
            IBakedModel model = ri.getItemModelMesher().getItemModel(st);
            block3d = model.isGui3d();
        } catch (Throwable t) {
            super.doRender(e, x, y, z, yaw, pt);
            return;
        }
        float gscale = block3d ? 0.25f : 0.5f;           // the normal "on the ground" size
        float lift = 0.25f * gscale;                       // the normal lift
        float age = e.ticksExisted + pt;
        float seed = (e.getEntityId() * 47 % 360);
        boolean resting = e.onGround || e.isInWater();
        float oldHover = e.hoverStart;
        // normal spin = (age / 20 + hoverStart) in radians. Pick hoverStart so the spin comes out as 0.
        e.hoverStart = -age / 20f;
        float bob = MathHelper.sin(age / 10f + e.hoverStart) * 0.1f + 0.1f;
        try {
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) x, (float) y, (float) z);
            if (resting) {
                if (block3d) {
                    GlStateManager.translate(0f, 0.5f * gscale - (bob + lift) + 0.01f, 0f);
                    GlStateManager.rotate(seed, 0f, 1f, 0f);
                } else {
                    GlStateManager.translate(0f, 0.5f * gscale / 16f + 0.012f, 0f);
                    GlStateManager.rotate(90f, 1f, 0f, 0f);
                    GlStateManager.rotate(seed, 0f, 0f, 1f);
                    GlStateManager.translate(0f, -(bob + lift), 0f);
                }
            } else if (m.getB("tumble")) {
                GlStateManager.translate(0f, 0.25f, 0f);
                GlStateManager.rotate(age * 24f, 1f, 0f, 0f);
                GlStateManager.rotate(age * 11f + seed, 0f, 0f, 1f);
                GlStateManager.translate(0f, -(bob + lift), 0f);
            } else {
                GlStateManager.translate(0f, -bob, 0f);
            }
            super.doRender(e, 0.0D, 0.0D, 0.0D, yaw, pt);
            GlStateManager.popMatrix();
        } finally {
            e.hoverStart = oldHover;
        }
    }
}
