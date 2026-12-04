package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;

/** A normal player renderer, but the red "I got hit" flash can be any color. */
public class OpenRenderPlayer extends RenderPlayer {
    private boolean flash = false;

    public OpenRenderPlayer(RenderManager rm, boolean slimArms) {
        super(rm, slimArms);
        this.mainModel = new Emotes.Model(0.0F, slimArms);
        this.addLayer(new Wings());
        this.addLayer(new Hats(this));
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float lerpYaw(float a, float b, float t) {
        float d = b - a;
        while (d < -180f) d += 360f;
        while (d >= 180f) d -= 360f;
        return a + d * t;
    }

    /** Your own body can be a real 3D model (Blockbench). Everyone else is drawn normally. */
    private static boolean hideArmorFor(AbstractClientPlayer p) {
        if (Emotes.isActive(p.getUniqueID())) return true;                       // armor does not follow the emote, so hide it
        float ga = ghostAlpha(p);
        if (ga >= 0f && ga < 0.95f && Registry.ghost.getB("hidearmor")) return true;
        Module m = Registry.hideArmor;
        if (m == null || !m.isOn()) return false;
        return m.getI("who") == 1 || p == Minecraft.getMinecraft().thePlayer;
    }

    /** How solid this player is drawn (0..1), or -1 when the Ghost Module does not apply to them. */
    private static float ghostAlpha(AbstractClientPlayer p) {
        Module g = Registry.ghost;
        if (g == null || !g.isOn()) return -1f;
        if (p != Minecraft.getMinecraft().thePlayer && !g.getB("others")) return -1f;
        return Math.max(0.05f, Math.min(1f, g.getF("vis")));
    }

    /** Same as the game's own see-through drawing (used for invisible teammates), but with the amount you choose. */
    @Override
    protected void renderModel(AbstractClientPlayer p, float a, float b, float c, float d, float e, float f) {
        float al = ghostAlpha(p);
        if (al < 0f || p.isInvisible()) {
            super.renderModel(p, a, b, c, d, e, f);
            return;
        }
        if (!this.bindEntityTexture(p)) return;
        GlStateManager.pushMatrix();
        float cr = 1f, cg = 1f, cb = 1f;
        if (Registry.ghost.getB("rainbow")) {          // color-changing skin
            float per = 4000f / Math.max(0.2f, Registry.ghost.getF("rspeed"));
            int rgbc = java.awt.Color.HSBtoRGB((System.currentTimeMillis() % (long) per) / per, 0.65f, 1f);
            cr = ((rgbc >> 16) & 255) / 255f; cg = ((rgbc >> 8) & 255) / 255f; cb = (rgbc & 255) / 255f;
        }
        GlStateManager.color(cr, cg, cb, al);
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(770, 771);
        GlStateManager.alphaFunc(516, 0.003921569F);
        this.mainModel.render(p, a, b, c, d, e, f);
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.popMatrix();
        GlStateManager.depthMask(true);
    }

    /** Draws the player; the armor is taken off the picture first when Hide Armor is on or an emote is playing. */
    @Override
    public void doRender(AbstractClientPlayer p, double x, double y, double z, float yaw, float pt) {
        ItemStack[] kept = null;
        if (hideArmorFor(p) && p.inventory != null && p.inventory.armorInventory != null) {
            kept = p.inventory.armorInventory.clone();
            for (int i = 0; i < p.inventory.armorInventory.length; i++) p.inventory.armorInventory[i] = null;
        }
        try {
            drawPlayer(p, x, y, z, yaw, pt);
        } finally {
            if (kept != null) System.arraycopy(kept, 0, p.inventory.armorInventory, 0, kept.length);
        }
    }

    private void drawPlayer(AbstractClientPlayer p, double x, double y, double z, float yaw, float pt) {
        CustomModel cm = CustomModel.activeFor(p);
        if (cm == null) {
            super.doRender(p, x, y, z, yaw, pt);
            return;
        }
        if (p.isUser() && this.renderManager.livingPlayer != p) return;   // same rule as vanilla (no first-person body)
        if (MinecraftForge.EVENT_BUS.post(new RenderPlayerEvent.Pre(p, this, pt, x, y, z))) return;
        CustomModel.Anim a = new CustomModel.Anim();
        float body = lerpYaw(p.prevRenderYawOffset, p.renderYawOffset, pt);
        float head = lerpYaw(p.prevRotationYawHead, p.rotationYawHead, pt);
        a.headYaw = head - body;
        a.headPitch = lerp(p.prevRotationPitch, p.rotationPitch, pt);
        a.limbAmount = lerp(p.prevLimbSwingAmount, p.limbSwingAmount, pt);
        a.limbSwing = p.limbSwing - p.limbSwingAmount * (1f - pt);
        a.pose = Emotes.poseOf(p);
        double yy = y - (p.isSneaking() ? 0.125 : 0.0);
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) yy, (float) z);
        GlStateManager.rotate(180f - body, 0f, 1f, 0f);
        float blocks = Registry.customModel.getB("orig") ? 0f : Registry.customModel.getF("height");
        cm.draw(a, blocks);
        GlStateManager.popMatrix();
        if (canRenderName(p)) renderName(p, x, yy, z);
        MinecraftForge.EVENT_BUS.post(new RenderPlayerEvent.Post(p, this, pt, x, y, z));
    }

    @Override
    protected boolean setBrightness(AbstractClientPlayer p, float partialTicks, boolean combineTextures) {
        if (Registry.hitColor != null && Registry.hitColor.isOn() && p.hurtTime > 0 && p.deathTime <= 0) {
            int saved = p.hurtTime;
            p.hurtTime = 0;          // hide the vanilla red, use our color instead
            flash = true;
            try {
                return super.setBrightness(p, partialTicks, combineTextures);
            } finally {
                flash = false;
                p.hurtTime = saved;
            }
        }
        return super.setBrightness(p, partialTicks, combineTextures);
    }

    @Override
    protected int getColorMultiplier(AbstractClientPlayer p, float brightness, float partialTicks) {
        if (flash) {
            int a = (int) (Registry.hitColor.getF("strength") * 255f) & 255;
            return (a << 24) | (Registry.hitColor.color("color") & 0xFFFFFF);
        }
        return super.getColorMultiplier(p, brightness, partialTicks);
    }
}
