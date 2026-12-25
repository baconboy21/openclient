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
        this.addLayer(new Follow(new Wings()));
        this.addLayer(new Follow(new Hats(this)));
        this.addLayer(new PetLayer());
        this.addLayer(new EmoteProp(this));
        // Custom Sword: in F5 your hand holds the knife instead of the sword
        @SuppressWarnings({"rawtypes", "unchecked"})
        java.util.List<Object> layers = (java.util.List) this.layerRenderers;
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i) instanceof net.minecraft.client.renderer.entity.layers.LayerHeldItem) layers.set(i, new KnifeHeldLayer(this));
            else if (layers.get(i) instanceof net.minecraft.client.renderer.entity.layers.LayerCape) layers.set(i, new EmoteCape(this));
            else if (layers.get(i) instanceof net.minecraft.client.renderer.entity.layers.LayerCustomHead) layers.set(i, new Follow((net.minecraft.client.renderer.entity.layers.LayerRenderer<?>) layers.get(i)));
        }
    }

    /** Minecraft skips you when the camera is somewhere else (the TikTok Recorder's path): then you are drawn like everybody else. */
    @Override
    public void doRender(AbstractClientPlayer e, double x, double y, double z, float yaw, float pt) {
        net.minecraft.client.entity.EntityPlayerSP me = Minecraft.getMinecraft().thePlayer;
        if (e != me || !TikTok.filming()) { draw(e, x, y, z, yaw, pt); return; }
        net.minecraft.entity.Entity was = this.renderManager.livingPlayer;
        this.renderManager.livingPlayer = e;
        TikTok.model(me, true);
        try { draw(e, x, y, z, yaw, pt); }
        finally { TikTok.model(me, false); this.renderManager.livingPlayer = was; }
    }

    /** Something you wear (wings, a hat): it leans and turns with your upper body while you do an emote. */
    private final class Follow implements net.minecraft.client.renderer.entity.layers.LayerRenderer<AbstractClientPlayer> {
        private final net.minecraft.client.renderer.entity.layers.LayerRenderer<net.minecraft.entity.EntityLivingBase> worn;

        @SuppressWarnings("unchecked")
        Follow(net.minecraft.client.renderer.entity.layers.LayerRenderer<?> worn) { this.worn = (net.minecraft.client.renderer.entity.layers.LayerRenderer<net.minecraft.entity.EntityLivingBase>) worn; }

        public boolean shouldCombineTextures() { return worn.shouldCombineTextures(); }
        public void doRenderLayer(AbstractClientPlayer p, float limb, float amount, float pt, float age, float headYaw, float headPitch, float scale) {
            if (Emotes.bare(p) && !(((Object) worn) instanceof net.minecraft.client.renderer.entity.layers.LayerCustomHead)) return;      // a real helmet block stays
            Emotes.Model m = Emotes.isActive(p.getUniqueID()) && mainModel instanceof Emotes.Model ? (Emotes.Model) mainModel : null;
            boolean lean = m != null && m.torsoOn;
            if (lean) {
                GlStateManager.pushMatrix();
                m.upperBodyTransform(0.0625f);
            }
            worn.doRenderLayer(p, limb, amount, pt, age, headYaw, headPitch, scale);
            if (lean) GlStateManager.popMatrix();
        }
    }

    /** Takes back a flip or spin of the whole body (Backflip, Breakdance): your aura and pet stay on the ground. */
    private static void level(AbstractClientPlayer p) {
        float[] b = Emotes.bodyNow(p.getUniqueID(), p == Minecraft.getMinecraft().thePlayer);
        if (b == null) return;
        GlStateManager.translate(0f, 1.5078125f, 0f);
        GlStateManager.scale(1f / 0.9375f, 1f / 0.9375f, 1f / 0.9375f);
        GlStateManager.rotate((float) Math.toDegrees(-b[5]), 0f, 0f, 1f);
        GlStateManager.rotate((float) Math.toDegrees(b[4]), 0f, 1f, 0f);
        GlStateManager.rotate((float) Math.toDegrees(b[3]), 1f, 0f, 0f);
        GlStateManager.translate(b[0], b[1], -b[2]);
        GlStateManager.scale(0.9375f, 0.9375f, 0.9375f);
        GlStateManager.translate(0f, -1.5078125f, 0f);
    }

    /** Your aura and your pet, around you in F5 and in your inventory. */
    private static class PetLayer implements net.minecraft.client.renderer.entity.layers.LayerRenderer<AbstractClientPlayer> {
        public boolean shouldCombineTextures() { return false; }
        public void doRenderLayer(AbstractClientPlayer p, float limb, float amount, float pt, float age, float headYaw, float headPitch, float scale) {
            Module m = Registry.pets, a = Registry.auras;
            boolean pet = m != null && m.isOn(), aura = a != null && a.isOn();
            if (!(pet || aura) || Emotes.bare(p) || p != Minecraft.getMinecraft().thePlayer || p.isInvisible() || p.isDead) return;
            int depth = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_MODELVIEW_STACK_DEPTH);
            try {
                GlStateManager.pushMatrix();
                level(p);
                if (aura) Auras.onBody(CosModel.lightAt(p), p.isSneaking());
                if (pet) Wear.petOnBody(age, CosModel.lightAt(p), p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * pt, headYaw, amount > 0.15f);
                GlStateManager.popMatrix();
            } catch (Throwable t) {
                Knives.logOnce("pet", t);
            } finally {
                Knives.restoreStack(depth);
            }
        }
    }

    /** Minecraft's held-item drawing, except your sword becomes your Custom Sword knife. */
    private static class KnifeHeldLayer extends net.minecraft.client.renderer.entity.layers.LayerHeldItem {
        private final RenderPlayer r;

        KnifeHeldLayer(RenderPlayer r) { super(r); this.r = r; }

        @Override
        public void doRenderLayer(net.minecraft.entity.EntityLivingBase e, float a, float b, float pt, float c, float d, float f, float scale) {
            if (!Knives.thirdPerson(e)) {
                super.doRenderLayer(e, a, b, pt, c, d, f, scale);
                return;
            }
            int depth = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_MODELVIEW_STACK_DEPTH);
            try {
                GlStateManager.pushMatrix();
                if (e.isSneaking()) GlStateManager.translate(0f, 0.2f, 0f);
                r.getMainModel().postRenderArm(0.0625f);
                GlStateManager.translate(-0.0625f, 0.4375f, 0.0625f);     // the hand, same spot as Minecraft's
                Knives.drawThirdPerson();
                GlStateManager.popMatrix();
            } catch (Throwable t) {
                Knives.logOnce("knife in F5", t);
            } finally {
                Knives.restoreStack(depth);
            }
        }
    }

    /**
     * Emotes that move the whole player (Sit goes down to the floor, Floss sways): the whole drawing moves and
     * turns around the feet. Here the picture is upside down (down is +y, left is +x), so those flip, and pitch
     * and yaw turn the other way round.
     */
    @Override
    protected void preRenderCallback(AbstractClientPlayer p, float pt) {
        float[] b = Emotes.bodyNow(p.getUniqueID(), p == Minecraft.getMinecraft().thePlayer);
        if (b != null) {
            GlStateManager.translate(-b[0], -b[1], b[2]);
            GlStateManager.rotate((float) Math.toDegrees(-b[3]), 1f, 0f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(-b[4]), 0f, 1f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(b[5]), 0f, 0f, 1f);
        }
        super.preRenderCallback(p, pt);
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
    private void draw(AbstractClientPlayer p, double x, double y, double z, float yaw, float pt) {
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

    /** No shadow while a spawn effect is still putting you together. */
    @Override
    public void doRenderShadowAndFire(net.minecraft.entity.Entity e, double x, double y, double z, float yaw, float pt) {
        if (!SpawnFx.hides(e)) super.doRenderShadowAndFire(e, x, y, z, yaw, pt);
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
        float[] eb = Emotes.bodyNow(p.getUniqueID(), p == Minecraft.getMinecraft().thePlayer);   // emotes that move the whole body
        if (eb != null) {
            GlStateManager.translate(eb[0], eb[1], eb[2]);
            GlStateManager.rotate((float) Math.toDegrees(eb[3]), 1f, 0f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(eb[4]), 0f, 1f, 0f);
            GlStateManager.rotate((float) Math.toDegrees(eb[5]), 0f, 0f, 1f);
        }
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
