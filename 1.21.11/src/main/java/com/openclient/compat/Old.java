package com.openclient.compat;

import com.openclient.gl.Gl;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Small answers the 1.8.9 code asks for ("how bright is it here?", "is this a sword?"), given by 1.21.11. */
public final class Old {
    private Old() {}

    public static BlockPos pos(double x, double y, double z) { return BlockPos.containing(x, y, z); }

    // ---- players
    public static ResourceLocation skin(AbstractClientPlayer p) { return new ResourceLocation(p.getSkin().body().texturePath()); }
    public static boolean slim(AbstractClientPlayer p) { return p.getSkin().model() == net.minecraft.world.entity.player.PlayerModelType.SLIM; }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static PlayerModel model(AbstractClientPlayer p) {
        net.minecraft.client.renderer.entity.EntityRenderer r = Minecraft.real().getEntityRenderDispatcher().getPlayerRenderer(p);
        return r instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer ? ((net.minecraft.client.renderer.entity.player.AvatarRenderer<AbstractClientPlayer>) r).getModel() : null;
    }

    /** One arm (with its sleeve) hanging straight down from its shoulder at 0, with the player's skin. */
    public static void drawArm(AbstractClientPlayer p, boolean right, float scale) {
        PlayerModel m = model(p);
        if (m == null) return;
        ModelPart a = right ? m.rightArm : m.leftArm, w = right ? m.rightSleeve : m.leftSleeve;
        float[] k = {a.x, a.y, a.z, a.xRot, a.yRot, a.zRot};
        boolean v = a.visible, sl = w.visible;
        a.x = a.y = a.z = a.xRot = a.yRot = a.zRot = 0f;
        a.visible = true;
        w.visible = p.isModelPartShown(right ? net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE : net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE);
        try {
            Gl.bindTexture(skin(p));
            Gl.part(a, scale);
        } finally {
            a.x = k[0]; a.y = k[1]; a.z = k[2]; a.xRot = k[3]; a.yRot = k[4]; a.zRot = k[5];
            a.visible = v; w.visible = sl;
        }
    }

    public static ItemStack armor(LivingEntity e, int slot) {
        net.minecraft.world.entity.EquipmentSlot s = slot == 3 ? net.minecraft.world.entity.EquipmentSlot.HEAD : slot == 2 ? net.minecraft.world.entity.EquipmentSlot.CHEST
                : slot == 1 ? net.minecraft.world.entity.EquipmentSlot.LEGS : net.minecraft.world.entity.EquipmentSlot.FEET;
        ItemStack i = e.getItemBySlot(s);
        return i.isEmpty() ? null : i;
    }

    // ---- items
    public static boolean isSword(ItemStack s) { return s != null && !s.isEmpty() && s.is(net.minecraft.tags.ItemTags.SWORDS); }

    /** What a sword is made of, with 1.8.9's names. */
    public static String material(ItemStack s) {
        if (s == null || s.isEmpty()) return "";
        String n = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return n.startsWith("wooden") ? "WOOD" : n.startsWith("stone") ? "STONE" : n.startsWith("iron") || n.startsWith("copper") ? "IRON" : n.startsWith("golden") ? "GOLD"
                : n.startsWith("diamond") || n.startsWith("netherite") ? "EMERALD" : "";
    }

    public static boolean blocking(net.minecraft.client.player.LocalPlayer p) {
        return p != null && (com.openclient.LooksMods.swordBlocking(p) || p.isBlocking() || customGuard(p));
    }

    /** 1.21.11 has no sword blocking, so Custom Sword shows its guard while you hold right-click (only on your screen, nothing is sent). */
    private static boolean customGuard(net.minecraft.client.player.LocalPlayer p) {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        com.openclient.Module m = com.openclient.Registry.customSword;
        return m != null && m.isOn() && mc.screen == null && !p.isUsingItem() && mc.options.keyUse.isDown() && isSword(p.getMainHandItem());
    }

    // ---- light
    /** 0 to 1, like 1.8.9's getLightBrightness. */
    public static float bright(Level l, BlockPos p) {
        int b = l.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p), s = l.getBrightness(net.minecraft.world.level.LightLayer.SKY, p) - l.getSkyDarken();
        float f = 1f - Math.max(b, Math.max(0, s)) / 15f;
        return (1f - f) / (f * 3f + 1f);
    }

    public static float gamma() { return Math.min(1f, Minecraft.real().options.gamma().get().floatValue()); }

    /** The packed light of a place (for the light map). */
    public static int light(Entity e) {
        BlockPos p = BlockPos.containing(e.getEyePosition());
        return net.minecraft.client.renderer.LightTexture.pack(e.level().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p), e.level().getBrightness(net.minecraft.world.level.LightLayer.SKY, p));
    }

    // ---- small things
    /** The short message above the hotbar. */
    public static void actionBar(String s) { if (Minecraft.real().gui != null) Minecraft.real().gui.setOverlayMessage(net.minecraft.network.chat.Component.literal(s), false); }

    public static float limb(LivingEntity e, float pt) { return e.walkAnimation.speed(pt); }
    public static float limbSwing(LivingEntity e, float pt) { return e.walkAnimation.position(pt); }

    public static void sound(String name, float vol, float pitch) {
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        if (p != null) p.playSound(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.Identifier.withDefaultNamespace(name)), vol, pitch);
    }

    public static boolean spectator() { return Minecraft.real().player == null || Minecraft.real().player.isSpectator(); }

    /** The camera's directions, like 1.8.9's ActiveRenderInfo: right (x y z), then up (x y z). */
    public static float[] camera() {
        net.minecraft.client.Camera c = Minecraft.real().gameRenderer.getMainCamera();
        org.joml.Vector3fc l = c.leftVector(), u = c.upVector();
        return new float[]{-l.x(), -l.y(), -l.z(), u.x(), u.y(), u.z()};
    }

    /** True while the game only shows Steve or Alex for you (your skin is still loading). */
    public static boolean isDefault(AbstractClientPlayer p) { return p.getSkin().body().id().getPath().contains("entity/player/"); }

    /** Another player model, for drawing copies of a body. */
    public static PlayerModel body(boolean slim) {
        return new PlayerModel(Minecraft.real().getEntityModels().bakeLayer(slim ? net.minecraft.client.model.geom.ModelLayers.PLAYER_SLIM : net.minecraft.client.model.geom.ModelLayers.PLAYER), slim);
    }

    /** 0 = first person, 1 = behind you, 2 = in front of you. */
    public static void view(int v) {
        Minecraft.real().options.setCameraType(v == 0 ? net.minecraft.client.CameraType.FIRST_PERSON : v == 1 ? net.minecraft.client.CameraType.THIRD_PERSON_BACK : net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
    }

    // ---- your own skin, also in the menus
    public static net.minecraft.world.entity.player.PlayerSkin menuSkin() { return com.openclient.G.mySkin(); }
    public static ResourceLocation mySkin() { return new ResourceLocation(menuSkin().body().texturePath()); }
    public static boolean mySlim() { return menuSkin().model() == net.minecraft.world.entity.player.PlayerModelType.SLIM; }
    public static boolean isDefaultSkin(net.minecraft.world.entity.player.PlayerSkin s) { return s.body().id().getPath().contains("entity/player/"); }

    /** The button click sound. */
    public static void click() { Minecraft.real().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f)); }

    /** A cape hanging down from (0, 0), like 1.8.9's renderCape: 10 x 16 pixels, 1 thick. The picture must be picked already. */
    public static void cape(float f) {
        com.openclient.gl.Tessellator t = com.openclient.gl.Tessellator.getInstance();
        com.openclient.gl.WorldRenderer w = t.getWorldRenderer();
        w.begin(com.openclient.gl.GL11.GL_QUADS, com.openclient.gl.DefaultVertexFormats.POSITION_TEX_NORMAL);
        float x0 = -5f * f, x1 = 5f * f, y0 = 0f, y1 = 16f * f, z0 = -1f * f, z1 = 0f;
        side(w, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 1, 1, 11, 17, 0, 0, -1);        // the picture side
        side(w, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 12, 1, 22, 17, 0, 0, 1);
        side(w, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0, 1, 1, 17, 1, 0, 0);
        side(w, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 11, 1, 12, 17, -1, 0, 0);
        side(w, x1, y0, z1, x0, y0, z1, x0, y0, z0, x1, y0, z0, 1, 0, 11, 1, 0, -1, 0);
        side(w, x1, y1, z0, x0, y1, z0, x0, y1, z1, x1, y1, z1, 11, 0, 21, 1, 0, 1, 0);
        t.draw();
    }
    private static void side(com.openclient.gl.WorldRenderer w, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        w.pos(ax, ay, az).tex(u0 / 64f, v0 / 32f).normal(nx, ny, nz).endVertex();
        w.pos(bx, by, bz).tex(u1 / 64f, v0 / 32f).normal(nx, ny, nz).endVertex();
        w.pos(cx, cy, cz).tex(u1 / 64f, v1 / 32f).normal(nx, ny, nz).endVertex();
        w.pos(dx, dy, dz).tex(u0 / 64f, v1 / 32f).normal(nx, ny, nz).endVertex();
    }
}
