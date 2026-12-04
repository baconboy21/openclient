package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.opengl.GL11;

/**
 * First-person hand extras:
 *  - Hand Switch: the hand and held item are drawn on the left (the picture is mirrored).
 *  - Tung Tung Sahur: its wooden arm instead of yours, and its bat instead of any sword, with Minecraft's own swing.
 */
public class HandRender {
    private boolean flipped = false;

    @SubscribeEvent
    public void onHand(RenderHandEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.thePlayer;
        if (p == null || mc.gameSettings.thirdPersonView != 0 || mc.gameSettings.hideGUI || p.isPlayerSleeping()
                || mc.playerController == null || mc.playerController.isSpectator()) return;

        if (Registry.handSwitch != null && Registry.handSwitch.isOn()) {
            // mirror the camera picture left to right just for the hand; the faces flip too, so cull the other side
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.scale(-1f, 1f, 1f);
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.cullFace(GL11.GL_FRONT);
            flipped = true;
        }

        if (!CustomModel.tungFirstPerson()) return;
        ItemStack held = p.getHeldItem();
        boolean sword = held != null && held.getItem() instanceof ItemSword;
        if (held != null && !sword) return;              // other items: Minecraft draws them as normal
        if (p.isInvisible() && held == null) return;
        e.setCanceled(true);
        try {
            mc.entityRenderer.enableLightmap();
            draw(mc, p, e.partialTicks, sword);
        } catch (Throwable ignored) {
        } finally {
            mc.entityRenderer.disableLightmap();
        }
    }

    /** Same steps as Minecraft's ItemRenderer.renderItemInFirstPerson, with our arm / bat in place of the real ones. */
    private void draw(Minecraft mc, EntityPlayerSP p, float pt, boolean sword) {
        float equip = 1f - equipProgress(mc.getItemRenderer(), pt);
        float swing = p.getSwingProgress(pt);
        float pitch = p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * pt;
        float yaw = p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * pt;
        GlStateManager.pushMatrix();
        GlStateManager.rotate(pitch, 1f, 0f, 0f);
        GlStateManager.rotate(yaw, 0f, 1f, 0f);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.popMatrix();
        int light = mc.theWorld.getCombinedLight(new BlockPos(p.posX, p.posY + p.getEyeHeight(), p.posZ), 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light & 65535), (float) (light >> 16));
        float armPitch = p.prevRenderArmPitch + (p.renderArmPitch - p.prevRenderArmPitch) * pt;
        float armYaw = p.prevRenderArmYaw + (p.renderArmYaw - p.prevRenderArmYaw) * pt;
        GlStateManager.rotate((p.rotationPitch - armPitch) * 0.1f, 1f, 0f, 0f);
        GlStateManager.rotate((p.rotationYaw - armYaw) * 0.1f, 0f, 1f, 0f);
        GlStateManager.enableRescaleNormal();
        GlStateManager.pushMatrix();
        if (sword) {
            if (p.getItemInUseCount() > 0 && p.getHeldItem().getItemUseAction() == EnumAction.BLOCK) {
                itemTransform(equip, OldAnimHook.swing(pt));
                blockTransform();
            } else {
                usedTransform(swing);
                itemTransform(equip, swing);
            }
            batTransform();
            GlStateManager.disableCull();
            CustomModel.bat().draw();
            GlStateManager.enableCull();
        } else {
            armTransform(equip, swing);
            GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
            GlStateManager.disableCull();
            CustomModel.arm().draw();
            GlStateManager.enableCull();
        }
        GlStateManager.popMatrix();
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
    }

    private static float equipProgress(ItemRenderer r, float pt) {
        try {
            float now = (Float) ReflectionHelper.getPrivateValue(ItemRenderer.class, r, "equippedProgress", "field_78454_c");
            float prev = (Float) ReflectionHelper.getPrivateValue(ItemRenderer.class, r, "prevEquippedProgress", "field_78451_d");
            return prev + (now - prev) * pt;
        } catch (Throwable t) {
            return 1f;
        }
    }

    // ---- Minecraft's own first-person moves (copied so the bat and arm swing exactly like the real ones)
    private static void itemTransform(float equip, float swing) {
        GlStateManager.translate(0.56f, -0.52f, -0.71999997f);
        GlStateManager.translate(0f, equip * -0.6f, 0f);
        GlStateManager.rotate(45f, 0f, 1f, 0f);
        float a = MathHelper.sin(swing * swing * (float) Math.PI);
        float b = MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI);
        GlStateManager.rotate(a * -20f, 0f, 1f, 0f);
        GlStateManager.rotate(b * -20f, 0f, 0f, 1f);
        GlStateManager.rotate(b * -80f, 1f, 0f, 0f);
        GlStateManager.scale(0.4f, 0.4f, 0.4f);
    }

    private static void usedTransform(float swing) {
        float x = -0.4f * MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI);
        float y = 0.2f * MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI * 2f);
        float z = -0.2f * MathHelper.sin(swing * (float) Math.PI);
        GlStateManager.translate(x, y, z);
    }

    private static void blockTransform() {
        GlStateManager.translate(-0.5f, 0.2f, 0f);
        GlStateManager.rotate(30f, 0f, 1f, 0f);
        GlStateManager.rotate(-80f, 1f, 0f, 0f);
        GlStateManager.rotate(60f, 0f, 1f, 0f);
    }

    /** Where a sword picture sits in the hand (the "handheld" first-person look). The bat is built in that picture's space. */
    private static void batTransform() {
        GlStateManager.scale(2f, 2f, 2f);
        GlStateManager.translate(0f, 0.25f, 0.125f);
        GlStateManager.rotate(-135f, 0f, 1f, 0f);
        GlStateManager.rotate(25f, 0f, 0f, 1f);
        GlStateManager.scale(1.7f, 1.7f, 1.7f);
        GlStateManager.scale(0.5f, 0.5f, 0.5f);
    }

    private static void armTransform(float equip, float swing) {
        float x = -0.3f * MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI);
        float y = 0.4f * MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI * 2f);
        float z = -0.4f * MathHelper.sin(swing * (float) Math.PI);
        GlStateManager.translate(x, y, z);
        GlStateManager.translate(0.64000005f, -0.6f, -0.71999997f);
        GlStateManager.translate(0f, equip * -0.6f, 0f);
        GlStateManager.rotate(45f, 0f, 1f, 0f);
        float a = MathHelper.sin(swing * swing * (float) Math.PI);
        float b = MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI);
        GlStateManager.rotate(b * 70f, 0f, 1f, 0f);
        GlStateManager.rotate(a * -20f, 0f, 0f, 1f);
        GlStateManager.translate(-1f, 3.6f, 3.5f);
        GlStateManager.rotate(120f, 0f, 0f, 1f);
        GlStateManager.rotate(200f, 1f, 0f, 0f);
        GlStateManager.rotate(-135f, 0f, 1f, 0f);
        GlStateManager.translate(5.6f, 0f, 0f);
    }

    // ---- put the face culling back before anything else draws
    private void unflip() {
        if (!flipped) return;
        flipped = false;
        GlStateManager.cullFace(GL11.GL_BACK);
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Pre e) {
        if (e.type == RenderGameOverlayEvent.ElementType.ALL) unflip();
    }

    @SubscribeEvent
    public void onFrame(TickEvent.RenderTickEvent e) { unflip(); }
}
