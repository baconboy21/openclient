package com.openclient;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

/**
 * OpenClient's title screen: a painted sky (Menu Background), the title and buttons on the left, your character on the right,
 * and small buttons at the bottom. Your character walks in when the game starts; click to skip it.
 */
public class OpenMainMenu extends GuiScreen {
    // your skin (loaded once, kept between visits to the menu)
    private static ResourceLocation skin;
    private static boolean slim = false;
    private static boolean skinRequested = false;
    /** For preview(): show everything that is on, seen a bit from above. */
    static final Module ALL = new Module("all", "", "", false);
    private static ModelPlayer modelWide, modelSlim;
    // spinning (drag the character with the mouse)
    private static float yaw = 0f, spinVel = 0f;
    private boolean dragging = false;
    private float dragPrev = 0f;
    private int lastDragX;
    private long lastFrame = 0;
    private float fYaw = 0f, fHead = 0f, fPitch = 0f;
    private long waveT0 = 0L;
    private static final float WAVE_DUR = 2.2f;
    private boolean pressedChar = false;
    private int pressX, pressY;

    // ---- intro: 1 = buttons pop in + character walks in, 2 = normal menu (only once per game start)
    private static int phase = 1;
    private static long introT0 = 0;
    private static final float T_BTN0 = 0.25f, T_WALK0 = 0.2f, T_WALK = 1.5f, T_TURN1 = 2.15f, T_END = 4.35f, WALK_RATE = 18f;

    private static float clamp01(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }

    /** 0 -> 1 with a springy overshoot. */
    static float elastic(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        return (float) (Math.pow(2.0, -10.0 * x) * Math.sin((x * 10.0 - 0.75) * (2.0 * Math.PI / 3.0)) + 1.0);
    }

    // The whole screen is designed 960 x 540 big; u() turns that into your window.
    float unit() { return Math.max(0.62f, Math.min(1.5f, Math.min(width / 960f, height / 540f))); }
    int u(float v) { return Math.round(v * unit()); }
    UIFont font(float size) { return UIFont.get(Math.max(7, Math.round(size * unit()))); }
    int leftX() { return Math.round(width * 0.078f); }
    /** Top of the buttons. */
    int topY() { return Math.round(height * 0.333f); }

    static final int EDGE = 0x38BED0FF, WHITE = 0xFFEEF3FF, SOFT = 0xFFB9CBFF;

    /** A dark see-through box with a thin light edge: what every button here is made of. */
    static void box(float x, float y, float w, float h, float r, int fill, int edge) {
        Ui.round(x, y, w, h, r, edge);
        Ui.round(x + 1, y + 1, w - 2, h - 2, Math.max(1f, r - 1), fill);
    }

    /** Text color that reads well on top of a given fill color. */
    static int textOn(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        return (0.299f * r + 0.587f * g + 0.114f * b) > 160f ? 0xFF16203A : 0xFFFFFFFF;
    }

    /** The plain (non-blue) button fill: dark glass. */
    static int plainFill() { return 0xA80A0F22; }

    private static void cp(ModelRenderer from, ModelRenderer to) {
        to.rotateAngleX = from.rotateAngleX; to.rotateAngleY = from.rotateAngleY; to.rotateAngleZ = from.rotateAngleZ;
    }

    // ---- Menu Background > button colors (every part of the title screen can be recolored)
    static String srvName() {
        String n = Registry.serverBtn == null ? "" : Registry.serverBtn.getS("name").trim();
        return n.isEmpty() ? "Play Hypixel" : n;
    }
    static String srvIp() {
        String n = Registry.serverBtn == null ? "" : Registry.serverBtn.getS("ip").trim();
        return n.isEmpty() ? "mc.hypixel.net" : n;
    }
    /** The Server Button mod on = show the quick-join button next to Mods. */
    static boolean srvShown() { return Registry.serverBtn == null || Registry.serverBtn.isOn(); }

    public static final String[] BTN_KEYS = {"btn_single", "btn_multi", "btn_hyp", "btn_mods", "btn_mcset", "btn_disc", "btn_cape", "btn_theme", "btn_lang", "btn_quit"};

    /** The color picked for one part of the menu (the normal look when nothing was picked). */
    static int bc(String key, int fallback) {
        Module m = Registry.menuSky;
        if (m == null || m.opt(key) == null || Settings.getStr("menusky." + key, "").length() == 0) return fallback;
        return 0xFF000000 | (m.color(key) & 0xFFFFFF);
    }

    /** Mixes a color toward white (t = 0..1): used for hover and outlines. */
    static int lighten(int argb, float t) {
        int a = argb >>> 24, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        r += (int) ((255 - r) * t); g += (int) ((255 - g) * t); b += (int) ((255 - b) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Mixes a color toward black (t = 0..1). */
    static int darken(int argb, float t) {
        int a = argb >>> 24, r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        r -= (int) (r * t); g -= (int) (g * t); b -= (int) (b * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** "Apply to all": every button, box and icon gets this one color. */
    public static void applyAllColors(int rgb) {
        String hex = String.format("#%06X", rgb & 0xFFFFFF);
        for (String k : BTN_KEYS) Settings.set("menusky." + k, hex);
    }

    /** Back to the normal colors. */
    public static void resetColors() {
        for (String k : BTN_KEYS) Settings.set("menusky." + k, "");
    }

    static class FlatButton extends GuiButton {
        final boolean accent;
        final String ckey, icon;
        private final float unit;
        float k = 1f, ox = 0f, oy = 0f;   // k: 0..1 pop-in progress; (ox, oy): where it pops out from

        FlatButton(int id, int x, int y, int w, int h, String text, boolean accent, String ckey, String icon, float unit) {
            super(id, x, y, w, h, text);
            this.accent = accent;
            this.ckey = ckey;
            this.icon = icon;
            this.unit = unit;
        }

        @Override
        public void drawButton(Minecraft mc, int mx, int my) {
            if (!visible) return;
            boolean anim = k < 1f;
            float ccx = xPosition + width / 2f, ccy = yPosition + height / 2f;
            if (anim) {   // springs out of the middle of the button column
                float sp = OpenMainMenu.elastic(k);
                GlStateManager.pushMatrix();
                GlStateManager.translate(ox + (ccx - ox) * sp, oy + (ccy - oy) * sp, 0f);
                GlStateManager.scale(sp, sp, 1f);
                GlStateManager.translate(-ccx, -ccy, 0f);
            }
            hovered = !anim && Ui.in(mx, my, xPosition, yPosition, width, height);
            int base = accent ? bc(ckey, Ui.ACCENT) : bc(ckey, plainFill());
            int bg;
            if (accent) bg = hovered ? (Settings.getStr("menusky." + ckey, "").length() == 0 ? Ui.accentHot() : lighten(base, 0.18f)) : base;
            else bg = hovered ? lighten(base, 0.14f) : base;
            float r = 7 * unit;
            box(xPosition, yPosition, width, height, r, bg, accent ? lighten(base, 0.3f) : hovered ? 0x90BED0FF : EDGE);
            int is = Math.round(16 * unit), ix = xPosition + Math.round(12 * unit), iy = yPosition + (height - is) / 2, tc = textOn(bg | 0xFF000000), ic = accent ? tc : tc == 0xFFFFFFFF ? SOFT : tc;
            if (icon.equals("users")) {                                                        // two people
                Icons.draw(Icons.named("user"), ix + Math.round(5 * unit), iy, is, lighten(darken(ic, 0.25f), 0f));
                Icons.draw(Icons.named("user"), ix - Math.round(3 * unit), iy, is, ic);
            } else Icons.draw(Icons.named(icon), ix, iy, is, ic);
            UIFont f = UIFont.get(Math.max(7, Math.round(11 * unit)));
            f.draw(displayString, ix + is + Math.round(10 * unit), yPosition + (height - f.height()) / 2f, tc, true);
            if (anim) GlStateManager.popMatrix();
        }
    }

    @Override
    public void initGui() {
        // every time you come back to the menu, your character faces you again
        yaw = 0f;
        spinVel = 0f;
        dragging = false;
        buttonList.clear();
        addButtons();
        for (GuiButton gb : buttonList) gb.visible = phase == 2;

        loadSkin();
    }

    void addButtons() {
        int w = u(280), h = u(38), gap = u(7), x = leftX(), y = topY(), big = Math.round((w - gap) * 0.575f);
        float un = unit();
        buttonList.add(new FlatButton(0, x, y, w, h, "Singleplayer", false, "btn_single", "user", un));
        buttonList.add(new FlatButton(1, x, y + (h + gap), w, h, "Multiplayer", false, "btn_multi", "users", un));
        if (srvShown()) {
            buttonList.add(new FlatButton(2, x, y + 2 * (h + gap), big, h, srvName(), true, "btn_hyp", "play", un));
            buttonList.add(new FlatButton(3, x + big + gap, y + 2 * (h + gap), w - big - gap, h, "Mods", false, "btn_mods", "sliders", un));
        } else {
            buttonList.add(new FlatButton(3, x, y + 2 * (h + gap), w, h, "Mods", true, "btn_mods", "sliders", un));
        }
        buttonList.add(new FlatButton(4, x, y + 3 * (h + gap), w, h, "Minecraft Settings", false, "btn_mcset", "gear", un));
    }

    /** The middle of the buttons (they pop out of there). */
    float midX() { return leftX() + u(140); }
    float midY() { return topY() + u(82); }

    /** Colors of the account box. */
    int fill() { return plainFill(); }
    int edge() { return EDGE; }
    int ink() { return WHITE; }

    /** The title screen in the style you picked. */
    static OpenMainMenu make() { return classic() ? new ClassicMenu() : new OpenMainMenu(); }
    static boolean classic() { return Registry.menuSky != null && Registry.menuSky.getI("layout") == 1; }

    /** 0 = new, 1 = classic. The background changes with it, unless you picked one yourself. */
    static void layout(int i) {
        Module m = Registry.menuSky;
        m.setOpt(m.opt("layout"), i);
        int t = m.getI("theme");
        if (t == 3 || t == 13) m.setOpt(m.opt("theme"), i == 1 ? 3 : 13);
        m.setOn(true);
    }

    /** Your real skin (asked for once): for the title screen, the mod menu's little face and every preview with a character. */
    /** Your real skin has arrived (until then you see Steve or Alex). */
    static boolean skinCame = false;

    static void loadSkin() {
        if (!skinRequested) {
            skinRequested = true;
            Minecraft mc = Minecraft.getMinecraft();
            GameProfile gp = mc.getSession().getProfile();
            skin = gp.getId() != null ? DefaultPlayerSkin.getDefaultSkin(gp.getId()) : DefaultPlayerSkin.getDefaultSkinLegacy();
            try {
                mc.getSkinManager().loadProfileTextures(gp, new SkinManager.SkinAvailableCallback() {
                    public void skinAvailable(MinecraftProfileTexture.Type type, ResourceLocation loc, MinecraftProfileTexture tex) {
                        if (type == MinecraftProfileTexture.Type.SKIN) {
                            skin = loc;
                            skinCame = true;
                            slim = "slim".equals(tex.getMetadata("model"));
                        }
                    }
                }, true);
            } catch (Exception ignored) {}
        }
    }

    @Override
    protected void actionPerformed(GuiButton b) throws IOException {
        switch (b.id) {
            case 0: mc.displayGuiScreen(new GuiSelectWorld(this)); break;
            case 1: mc.displayGuiScreen(new GuiMultiplayer(this)); break;
            case 2: mc.displayGuiScreen(new GuiConnecting(this, mc, new ServerData(srvName(), srvIp(), false))); break;
            case 3: mc.displayGuiScreen(new ModMenu()); break;
            case 4: mc.displayGuiScreen(new GuiOptions(this, mc.gameSettings)); break;
            default: break;
        }
    }

    // your character stands on the RIGHT, facing you, not moving
    int charX() { return (int) (width * 0.72f); }
    int feetY() { return (int) (height * 0.79f); }
    float charScale() { return height * 0.29f; }

    /** The skin you wear right now: the Skin Changer's, else your real one (Steve or Alex until it has loaded). */
    static ResourceLocation mySkin() {
        ResourceLocation worn = Skins.current();
        if (worn != null) return worn;
        loadSkin();
        return skin;
    }

    /** Thin arms? (for the skin that mySkin() gives) */
    static boolean mySlim() { return Skins.current() != null ? Skins.currentSlim() : slim; }

    /** Your character standing still, for previews: feet at (x, y), one block = s, turned by yaw. forced: this cosmetic shows even while it is off. */
    static void preview(float x, float y, float s, float yaw, Module forced) {
        if (mySkin() == null) return;
        boolean run = forced == Registry.trails && forced != null;          // a trail needs somebody who runs
        body(Minecraft.getMinecraft(), x, y, s, yaw, run ? (System.currentTimeMillis() % 600000L) / 1000f * 11f : 0f, run ? 0.8f : 0f, -1f, 0f, 0f, 0f, forced);
    }

    /** The Ghost Module's preview: as see-through (and rainbow) as you picked. */
    private static void seeThrough(Module forced) {
        if (forced == null || forced != Registry.ghost) return;
        float a = Math.max(0.05f, Math.min(1f, forced.getF("vis")));
        int c = forced.getB("rainbow") ? java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 100000L) / 1000f * forced.getF("rspeed") * 0.25f % 1f, 0.6f, 1f) : 0xFFFFFF;
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(770, 771);
        GlStateManager.alphaFunc(516, 0.004f);
        GlStateManager.color((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, a);
    }

    /** You, running, with everything you wear (the loading screen). */
    static void running(float x, float y, float s, float yaw, float swing) {
        if (mySkin() == null) return;
        runTrail = true;
        try { body(Minecraft.getMinecraft(), x, y, s, yaw, swing, 0.9f, -1f, 0f, 0f, 0f, null); } finally { runTrail = false; }
    }
    private static boolean runTrail = false;
    private static float wind = -1f;

    private static float[] fly = null;
    /** Flying like a superhero: no wings and no cape (the very first start). */
    static boolean plain = false;

    /** You, flying: tilted forward by pitch and leaning to the side by lean. Your own wings, or the normal ones when you wear none. */
    static void flying(float x, float y, float s, float yaw, float pitch, float lean) {
        if (mySkin() == null) return;
        wind = 12f;
        fly = new float[]{pitch, lean};
        try { body(Minecraft.getMinecraft(), x, y + s, s, yaw, 0f, 0f, -1f, 0f, 0f, -pitch * 0.7f, null); } finally { wind = -1f; fly = null; }
    }

    /** You, standing still in the wind (the lookout loading screen). */
    static void lookingOut(float x, float y, float s, float yaw, float time) {
        if (mySkin() == null) return;
        wind = 26f + 9f * (float) Math.sin(time * 1.9) + 5f * (float) Math.sin(time * 4.3 + 1);
        try { body(Minecraft.getMinecraft(), x, y, s, yaw, 0f, 0f, -1f, 0f, 0f, -8f, null); } finally { wind = -1f; }
    }

    private float headTop() {
        return CustomModel.forMenu() != null ? CustomModel.menuHeightBlocks() * charScale() * 0.95f : 1.875f * charScale();
    }

    private void drawCharacter(float px, float yawDeg, float swing, float swingAmt, float waveT, float waveK, float headYaw, float headPitch) {
        CustomModel cm = CustomModel.forMenu();
        if (cm != null) {
            cm.drawMenu(px, feetY(), charScale(), yawDeg);
            return;
        }
        body(mc, px, feetY(), charScale(), yawDeg, swing, swingAmt, waveT, waveK, headYaw, headPitch, null);
    }

    // your cape, moving like in a game: it hangs behind the spot you were a moment ago
    private static float capeLag = 0f, capeSide = 0f, capeYaw = 0f;
    private static long capeAt = 0;

    private static float[] capeMove(float yaw, float swing, float amt) {
        long now = System.nanoTime();
        float dt = (now - capeAt) / 1e9f;
        if (dt > 0.0005f) {
            if (dt > 0.5f) { capeLag = amt * 56f; capeSide = 0f; capeYaw = yaw; dt = 0f; }
            capeAt = now;
            float k = 1f - (float) Math.pow(0.75, dt * 20f), turn = yaw - capeYaw;      // Minecraft moves it a quarter of the way every tick
            while (turn > 180f) turn -= 360f;
            while (turn < -180f) turn += 360f;
            capeYaw = yaw;
            capeLag += (amt * 56f - capeLag) * k;
            capeSide += (Math.max(-1f, Math.min(1f, dt > 0f ? turn / dt / 360f : 0f)) * 28f - capeSide) * k;
        }
        if (wind >= 0f) return new float[]{wind, (float) Math.sin(System.nanoTime() / 1e9 * 2.3) * 3f};
        float bounce = (float) Math.sin(swing * 0.6662f * 2f) * 5f * amt;
        return new float[]{Math.min(95f, capeLag + bounce + Math.abs(capeSide) * 0.6f), capeSide / 2f};
    }

    private static void body(Minecraft mc, float px, float feetY, float s, float yawDeg, float swing, float swingAmt, float waveT, float waveK,
                             float headYaw, float headPitch, Module forced) {
        ResourceLocation worn = Skins.current();
        ResourceLocation skin = worn != null ? worn : OpenMainMenu.skin;
        boolean slim = worn != null ? Skins.currentSlim() : OpenMainMenu.slim;
        boolean headless = forced != null && forced == Registry.headless;     // the title screen always shows your whole character, head included
        if (skin == null) return;
        ModelPlayer m;
        if (slim) {
            if (modelSlim == null) modelSlim = new ModelPlayer(0.0F, true);
            m = modelSlim;
        } else {
            if (modelWide == null) modelWide = new ModelPlayer(0.0F, false);
            m = modelWide;
        }
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        float bob = swingAmt > 0.001f ? (1f - Math.abs((float) Math.cos(swing * 0.6662f))) * s * 0.03f * swingAmt : 0f;   // body rises a little between steps
        GlStateManager.translate(px, feetY - bob, 100.0F);
        GlStateManager.scale(-s, s, s);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        if (forced != null && (forced == Registry.auras || forced == Registry.trails || forced == ALL)) GlStateManager.rotate(16f, 1f, 0f, 0f);      // seen a bit from above, so the ring shows
        if (fly != null) { GlStateManager.translate(0f, 1f, 0f); GlStateManager.rotate(24f, 1f, 0f, 0f); GlStateManager.translate(0f, -1f, 0f); }      // from above, so you see the wings
        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.rotate(yawDeg, 0.0F, 1.0F, 0.0F);
        if (fly != null) {                                          // around the middle of your body
            GlStateManager.translate(0f, 1f, 0f);
            GlStateManager.rotate(fly[1], 0f, 0f, 1f);
            GlStateManager.rotate(-fly[0], 1f, 0f, 0f);
            GlStateManager.translate(0f, -1f, 0f);
        }
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
        GlStateManager.translate(0.0F, -1.5078125F, 0.0F);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.clear(256);        // the background must never hide wings, pets or trails that reach behind you
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.disableBlend();
        GlStateManager.disableCull();     // draw both sides of every box: the flipped drawing space was showing the inside faces (the "broken arm")
        mc.getTextureManager().bindTexture(skin);
        float f = 0.0625F;
        // put every part back in a plain standing pose (arms hanging, nothing rotated)
        try {
            m.isSneak = false;
            m.isRiding = false;
            m.setRotationAngles(swing, swingAmt, 0f, 0f, 0f, f, null);
        } catch (Throwable ignored) {
            ModelRenderer[] all = {m.bipedHead, m.bipedHeadwear, m.bipedBody, m.bipedBodyWear, m.bipedRightArm, m.bipedLeftArm,
                    m.bipedRightArmwear, m.bipedLeftArmwear, m.bipedRightLeg, m.bipedLeftLeg, m.bipedRightLegwear, m.bipedLeftLegwear};
            for (ModelRenderer r : all) { r.rotateAngleX = 0f; r.rotateAngleY = 0f; r.rotateAngleZ = 0f; }
        }
        m.bipedLeftArm.rotateAngleZ = 0f; m.bipedRightArm.rotateAngleZ = 0f;
        if (swingAmt > 0.001f) {   // Minecraft's walk: opposite arm and leg swing together
            float ph = swing * 0.6662f, pi = 3.1415927f;
            m.bipedRightLeg.rotateAngleX = (float) Math.cos(ph) * 1.4f * swingAmt;
            m.bipedLeftLeg.rotateAngleX = (float) Math.cos(ph + pi) * 1.4f * swingAmt;
            m.bipedRightArm.rotateAngleX = (float) Math.cos(ph + pi) * swingAmt;
            m.bipedLeftArm.rotateAngleX = (float) Math.cos(ph) * swingAmt;
        }
        if (fly != null) {                                          // arms back, legs together and swinging a little
            float q = (float) Math.sin(System.nanoTime() / 1e9 * 5.0);
            m.bipedRightArm.rotateAngleX = m.bipedLeftArm.rotateAngleX = 0.35f + q * 0.05f;
            m.bipedRightArm.rotateAngleZ = 0.32f; m.bipedLeftArm.rotateAngleZ = -0.32f;
            m.bipedRightLeg.rotateAngleX = 0.12f + q * 0.12f; m.bipedLeftLeg.rotateAngleX = 0.12f - q * 0.12f;
            if (plain) { m.bipedRightArm.rotateAngleX = -3.0f + q * 0.06f; m.bipedRightArm.rotateAngleZ = 0.06f; }      // one fist forward
        }
        if (waveT >= 0f) {   // waving: right arm up, wobbling side to side
            m.bipedRightArm.rotateAngleX = m.bipedRightArm.rotateAngleX * (1f - waveK) - 2.75f * waveK;
            m.bipedRightArm.rotateAngleY = 0f;
            m.bipedRightArm.rotateAngleZ = (float) Math.sin(waveT * 9.0) * 0.35f * waveK;
        }
        m.bipedHead.rotateAngleY = headYaw / 57.29578f;
        m.bipedHead.rotateAngleX = headPitch / 57.29578f;
        cp(m.bipedHead, m.bipedHeadwear); cp(m.bipedBody, m.bipedBodyWear);
        cp(m.bipedRightArm, m.bipedRightArmwear); cp(m.bipedLeftArm, m.bipedLeftArmwear);
        cp(m.bipedRightLeg, m.bipedRightLegwear); cp(m.bipedLeftLeg, m.bipedLeftLegwear);
        seeThrough(forced);
        m.bipedBody.render(f);
        if (!headless) m.bipedHead.render(f);
        m.bipedRightArm.render(f);
        m.bipedLeftArm.render(f);
        m.bipedRightLeg.render(f);
        m.bipedLeftLeg.render(f);
        if (!headless) m.bipedHeadwear.render(f);
        m.bipedBodyWear.render(f);
        m.bipedRightArmwear.render(f);
        m.bipedLeftArmwear.render(f);
        m.bipedRightLegwear.render(f);
        m.bipedLeftLegwear.render(f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        float age = (System.currentTimeMillis() % 3600000L) / 50f;
        boolean under = Registry.wings != null && (forced == Registry.wings || ((forced == null || forced == ALL) && (fly != null && !plain || fly == null && Registry.wings.isOn())));
        ResourceLocation cape = fly != null && plain ? null : OpenClient.menuCape(mc);
        float[] sw = null;
        if (cape != null) {
            sw = capeMove(yawDeg, swing, swingAmt);           // the same three turns Minecraft uses for a cape in a game
            if (under) { sw[0] = Wings.hang(6f + sw[0], swingAmt) - 6f; sw[1] = 0f; Wings.overCape(6f + sw[0], 0f, 2f); }
        }
        if (under) {      // your wings and hat too
            GlStateManager.pushMatrix();
            Wings.body(false, fly != null || swingAmt > 0.1f, age, 1f);
            GlStateManager.popMatrix();
            GlStateManager.disableCull();
        }
        if (Registry.hats != null && (forced == Registry.hats || ((forced == null || forced == ALL) && Registry.hats.isOn()))) {
            GlStateManager.pushMatrix();
            m.bipedHead.postRender(f);
            Hats.hat(age, 1f);
            GlStateManager.popMatrix();
            GlStateManager.disableCull();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
        if (Registry.masks != null && (forced == Registry.masks || ((forced == null || forced == ALL) && Registry.masks.isOn()))) {
            GlStateManager.pushMatrix();
            m.bipedHead.postRender(f);
            Wear.head(Registry.masks, "mask" + Registry.masks.getI("mask"), age, 1f);
            GlStateManager.popMatrix();
        }
        if (forced == ALL && Registry.customSword != null && Registry.customSword.isOn()) {          // your sword, in the dressing room
            int depth = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_MODELVIEW_STACK_DEPTH);
            GlStateManager.pushMatrix();
            m.bipedRightArm.postRender(f);
            GlStateManager.translate(-0.0625f, 0.4375f, 0.0625f);
            try { Knives.drawThirdPerson(); } catch (Throwable t) { Knives.logOnce("sword in the preview", t); }
            Knives.restoreStack(depth);
            GlStateManager.disableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
        if (Registry.auras != null && (forced == Registry.auras || ((forced == null || forced == ALL) && Registry.auras.isOn()))) Auras.onBody(1f, false);
        if (Registry.trails != null && (forced == Registry.trails || ((forced == ALL || runTrail) && Registry.trails.isOn()))) Auras.trailOnBody(skin, slim);
        if (Registry.pets != null && (forced == Registry.pets || ((forced == null || forced == ALL) && Registry.pets.isOn()))) Wear.petOnBody(age, 1f, yawDeg, 0f, false);
        if (cape != null) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, 0.0F, 0.125F);
            GlStateManager.rotate(6.0F + sw[0], 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(sw[1], 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(-sw[1], 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            mc.getTextureManager().bindTexture(cape);
            m.renderCape(f);
            GlStateManager.popMatrix();
        }
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
        GlStateManager.clear(256);
    }

    // The whole title screen is drawn like at GUI scale 2, even when your game GUI scale is bigger (then everything is huge).
    private float uiK = 1f;

    @Override
    public void setWorldAndResolution(Minecraft m, int w, int h) {
        int sf = Math.max(1, new net.minecraft.client.gui.ScaledResolution(m).getScaleFactor());
        uiK = sf > 2 ? 2f / sf : 1f;
        super.setWorldAndResolution(m, Math.round(w / uiK), Math.round(h / uiK));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        GlStateManager.pushMatrix();
        GlStateManager.scale(uiK, uiK, 1f);
        UIFont.menuK = uiK;                       // so the text is drawn at the size it is shown (sharp, not stretched)
        try { drawInner(Math.round(mouseX / uiK), Math.round(mouseY / uiK), partialTicks); }
        finally { UIFont.menuK = 1f; GlStateManager.popMatrix(); }
    }

    /** Plain blue and white gradient, used if the moving background cannot be drawn. */
    void fallbackBackground() {
        Ui.gradH(0, 0, width, height, 0x2D5BFF, 0xD9E4FF);
        drawGradientRect(0, 0, width, height, 0x00FFFFFF, 0x66FFFFFF);
    }

    /** Makes the left side and the bottom darker, so the text is easy to read on every background. */
    void shade() {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        float m = width * 0.55f, d = height * 0.7f;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glColor4f(0.016f, 0.027f, 0.078f, 0.62f); GL11.glVertex2f(0, 0); GL11.glVertex2f(0, height);
        GL11.glColor4f(0.016f, 0.027f, 0.078f, 0.05f); GL11.glVertex2f(m, height); GL11.glVertex2f(m, 0);
        GL11.glVertex2f(m, 0); GL11.glVertex2f(m, height); GL11.glVertex2f(width, height); GL11.glVertex2f(width, 0);
        GL11.glColor4f(0.016f, 0.027f, 0.078f, 0f); GL11.glVertex2f(0, d);
        GL11.glColor4f(0.016f, 0.027f, 0.078f, 0.55f); GL11.glVertex2f(0, height); GL11.glVertex2f(width, height);
        GL11.glColor4f(0.016f, 0.027f, 0.078f, 0f); GL11.glVertex2f(width, d);
        GL11.glEnd();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
    }

    int hintGap() { return u(20); }
    int hintColor() { return 0xB0DBE4FF; }

    int logo = LogoColor.NORMAL;

    /** Finds the color for CLIENT, before anything is drawn over the background. */
    void logoBox() {
        float tw = u(280), th = UIFont.fitHeight("OPENCLIENT", tw);
        logo = LogoColor.get(mc, leftX(), topY() - u(24) - th, tw, th, width, height);
    }

    void title() {
        // the title: OPEN in white, CLIENT in light blue
        float tw = u(280), th = UIFont.fitHeight("OPENCLIENT", tw), ty = topY() - u(24) - th, left = leftX();
        LogoColor.draw(left, ty, tw, logo);
        UIFont tiny = font(8);
        String ver = "OpenClient " + OpenClient.VERSION + " | Minecraft 1.8.9";
        tiny.draw(ver, width - u(20) - tiny.width(ver), height - tiny.height() - u(16), 0xE0DBE4FF, true);
    }

    /** The soft shadow your character stands on. */
    void shadow(float cx, float cy) {
        float rx = charScale() * 0.72f, ry = charScale() * 0.11f;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glColor4f(0f, 0f, 0f, 0.5f); GL11.glVertex2f(cx, cy);
        GL11.glColor4f(0f, 0f, 0f, 0f);
        for (int i = 0; i <= 32; i++) { double a = Math.PI * 2 * i / 32; GL11.glVertex2f(cx + (float) Math.cos(a) * rx, cy + (float) Math.sin(a) * ry); }
        GL11.glEnd();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
    }

    private void drawInner(int mouseX, int mouseY, float partialTicks) {
        if (!SkyShader.draw(mc, width, height)) fallbackBackground();
        shade();
        logoBox();
        if (phase == 1 && Registry.reduceMotion != null && Registry.reduceMotion.isOn()) phase = 2;   // Reduce Motion: skip the walk-in

        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (phase == 1 && introT0 == 0L) introT0 = now;
        float T = 0f;
        if (phase == 1) {
            T = (now - introT0) / 1e9f;
            if (T >= T_END) phase = 2;
        }
        float cx = midX();
        {   // the buttons spring out of the middle of their column one after another
            float ox = cx, oy = midY();
            for (int i = 0; i < buttonList.size(); i++) {
                GuiButton gb = buttonList.get(i);
                if (!(gb instanceof FlatButton)) continue;
                FlatButton fb = (FlatButton) gb;
                fb.k = phase == 2 ? 1f : clamp01((T - T_BTN0 - i * 0.09f) / 0.8f);
                fb.ox = ox; fb.oy = oy;
                fb.visible = fb.k > 0.001f;
            }
        }

        // spin physics (drag to spin, keeps coasting a little)
        AnimCape.tick();
        if (dragging) {
            if (!org.lwjgl.input.Mouse.isButtonDown(0)) dragging = false;
            else {
                float dx = mouseX - dragPrev;
                dragPrev = mouseX;
                yaw += dx * 1.6f;
                if (dt > 0f) spinVel = Math.max(-900f, Math.min(900f, spinVel * 0.6f + (dx * 1.6f / dt) * 0.4f));
            }
        }
        if (!dragging) {
            yaw += spinVel * dt;
            spinVel *= (float) Math.pow(0.04, dt);
            if (Math.abs(spinVel) < 2f) spinVel = 0f;
        }

        // the intro: walk in from the right, turn, wave
        float px = charX(), yawDraw = yaw, sw = 0f, sa = 0f, wt = -1f, wk = 1f;
        boolean walking = false;
        if (phase == 1) {
            float startX = width + 60f, w0 = T_WALK0, w1 = T_WALK0 + T_WALK;
            if (T < w0) { px = startX; yawDraw = -90f; sw = 2.36f; }
            else if (T < w1) {
                float u = (T - w0) / T_WALK, e, spd;
                if (u < 0.8f) { e = u / 0.9f; spd = 1f; }
                else { float d = u - 0.8f; e = (0.8f + d - d * d / 0.4f) / 0.9f; spd = 1f - d / 0.2f; }
                px = startX + (charX() - startX) * e;
                yawDraw = -90f;
                sw = 2.36f + (T - w0) * WALK_RATE;
                sa = 1.0f * (0.35f + 0.65f * spd);
                walking = true;
            } else if (T < T_TURN1) {
                float u = clamp01((T - w1) / (T_TURN1 - w1));
                yawDraw = -90f * (1f - u * u * (3f - 2f * u));
                sw = 2.36f + T_WALK * WALK_RATE;
                sa = 0.35f * (1f - u);
            } else { yawDraw = 0f; wt = T - T_TURN1; wk = clamp01(Math.min(wt / 0.25f, (T_END - T) / 0.25f)); }
        }
        if (phase == 2 && waveT0 != 0L) {                // click on him: wave again
            float w = (now - waveT0) / 1e9f;
            if (w < WAVE_DUR) { wt = w; wk = clamp01(Math.min(w / 0.25f, (WAVE_DUR - w) / 0.25f)); } else waveT0 = 0L;
        }
        if (walking && sa > 0.25f) {
            int step = (int) Math.floor(sw * 0.6662f / Math.PI);
            if (step != lastStep) { if (lastStep != -1) spawnDust(px); lastStep = step; }
        }

        // once the intro is over, his head and body follow the mouse
        float tY = 0f, tH = 0f, tP = 0f;
        if (phase == 2 && !dragging) {
            float k = height * 0.18f;
            float ex = (charX() - mouseX) / k;
            float ey = (feetY() - 1.7f * charScale() - mouseY) / k;
            tY = (float) Math.atan(ex) * 20f;
            tH = (float) Math.atan(ex) * 20f;
            tP = -(float) Math.atan(ey) * 22f;
        }
        float kf = Math.min(1f, dt * 7f);
        fYaw += (tY - fYaw) * kf; fHead += (tH - fHead) * kf; fPitch += (tP - fPitch) * kf;
        if (phase == 2) yawDraw = yaw - fYaw;

        shadow(px, feetY() + 2);
        drawCharacter(px, yawDraw, sw, sa, wt, wk, fHead, fPitch);
        drawDust(dt);

        UIFont small = UIFont.get(9);
        if (phase == 2) small.drawCentered("drag to spin", charX(), feetY() + hintGap(), hintColor(), !classic());
        float fade = phase == 2 ? 1f : clamp01((T - 0.6f) / 0.5f);
        if (fade > 0.01f) {
            drawTopRight(mouseX, mouseY);
            drawDiscord(mouseX, mouseY);
            drawBottomBar(mouseX, mouseY);
            title();
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (fade > 0.01f) drawAccountTab(mouseX, mouseY, 10);          // last, so its list opens over everything
        if (fade > 0.01f) try { CrashReports.drawBanner(mouseX, mouseY, width); UpdateCheck.draw(mouseX, mouseY, width); } catch (Throwable ignored) {}
    }

    // ---- dust puffs under his feet when he walks
    private static class Dust { float x, y, vx, vy, age, life; int size, col; }
    private final java.util.ArrayList<Dust> dust = new java.util.ArrayList<Dust>();
    private final java.util.Random rnd = new java.util.Random();
    private int lastStep = -1;

    private void spawnDust(float px) {
        for (int i = 0; i < 6; i++) {
            Dust d = new Dust();
            d.x = px + (rnd.nextFloat() - 0.4f) * charScale() * 0.35f;
            d.y = feetY() - 1f;
            d.vx = 12f + rnd.nextFloat() * 45f;          // he walks left, so the dust is kicked back to the right
            d.vy = -(8f + rnd.nextFloat() * 32f);
            d.life = 0.45f + rnd.nextFloat() * 0.4f;
            d.size = 1 + rnd.nextInt(3);
            d.col = rnd.nextBoolean() ? 0xFFFFFF : 0xC8D6FF;
            dust.add(d);
        }
    }

    private void drawDust(float dt) {
        for (int i = dust.size() - 1; i >= 0; i--) {
            Dust d = dust.get(i);
            d.age += dt;
            if (d.age >= d.life) { dust.remove(i); continue; }
            d.x += d.vx * dt;
            d.y += d.vy * dt;
            d.vy += 70f * dt;
            int a = (int) (200 * (1f - d.age / d.life));
            Gui.drawRect((int) d.x, (int) d.y, (int) d.x + d.size, (int) d.y + d.size, (a << 24) | d.col);
        }
    }

    // ---- top right: quit (X)
    int[] quitBox() { return new int[]{width - 15 - 20, 10, 20, 20}; }

    // ---- top right: the background. Click = the next one, right click = the one before.
    private static final int[] SKY_ORDER = {13, 9, 10, 11, 12, 14, 15, 16, 7, 8, 3};
    int[] skyBox() { int w = Math.round(font(9).width(skyName())) + 40; return new int[]{quitBox()[0] - 6 - w, 10, w, 20}; }

    private static String skyName() {
        Module m = Registry.menuSky;
        int t = m.getI("theme");
        return !m.isOn() || t == 3 ? "Blue" : t == 2 ? "My picture" : m.opt("theme").choices[t].replaceAll(" \\(.*\\)", "");
    }

    private static void nextSky(int d) {
        Module m = Registry.menuSky;
        int at = -1, t = m.isOn() ? m.getI("theme") : 3, n = SKY_ORDER.length;
        for (int i = 0; i < n; i++) if (SKY_ORDER[i] == t) at = i;
        m.setOpt(m.opt("theme"), SKY_ORDER[at < 0 ? 0 : (at + d + n) % n]);
        m.setOn(true);
    }

    void drawTopRight(int mx, int my) {
        int[] q = quitBox();
        boolean h = Ui.in(mx, my, q[0], q[1], q[2], q[3]);
        int qc = bc("btn_quit", plainFill());
        box(q[0], q[1], q[2], q[3], 6, h ? lighten(qc, 0.12f) : qc, EDGE);
        int[] p = skyBox();
        h = Ui.in(mx, my, p[0], p[1], p[2], p[3]);
        box(p[0], p[1], p[2], p[3], 6, h ? lighten(plainFill(), 0.14f) : plainFill(), EDGE);
        UIFont f = font(9);
        Icons.draw(Icons.named("sun"), p[0] + 6, p[1] + 4, 12, SOFT);
        f.draw(skyName(), p[0] + 23, p[1] + (20 - f.height()) / 2f, WHITE, true);
        f.draw(">", p[0] + p[2] - 11, p[1] + (20 - f.height()) / 2f, SOFT, true);
        Icons.draw(Icons.named("close"), q[0] + 3, q[1] + 3, 14, h ? 0xFFFF5A6A : textOn(qc));
    }

    // ---- bottom buttons: Capes Preset, Themes, Language
    static final String[] BAR = {"Capes", "Themes", "Language"};
    static final String[] BAR_SUB = {"Pick a cape or add your own", "Light or dark, and your colors", "Change the game language"};
    static final String[] BAR_KEYS = {"btn_cape", "btn_theme", "btn_lang"};

    // ---- account switcher (tab above the character)
    private boolean accOpen = false;
    private String accConfirm = null;
    private String accMsg = "";
    private int tabX, tabY, tabW;
    private int tabCx = 0;   // the name bubble is centered here (it follows him while he walks in)

    private int[] accRow(int i) { return new int[]{tabX - 15, tabY + 24 + i * 20, tabW + 30, 18}; }

    private void drawAccountTab(int mx, int my, int y) {
        y = Math.max(8, y);
        UIFont f = UIFont.get(10), sf = UIFont.get(8);
        String cur = mc.getSession().getUsername();
        java.util.List<String> names = Accounts.list();
        boolean multi = !names.isEmpty() || Accounts.canSwitch();
        tabW = (int) Math.max(90, f.width(cur) + 28);
        if (accOpen) {                                             // the list must be wide enough for its text
            if (names.isEmpty()) tabW = Math.max(tabW, (int) sf.width(Accounts.problem) - 14);
            if (accConfirm != null) tabW = Math.max(tabW, (int) sf.width("Restart the game as " + accConfirm + "?") - 14);
            tabW = Math.max(tabW, (int) sf.width(accMsg) - 14);
        }
        tabX = 36;                      // the pill spans tabX-21 .. tabX-21+tabW+42 (so it starts 15 px from the left)
        tabY = y;
        boolean hov = Ui.in(mx, my, tabX - 21, tabY, tabW + 42, 20);
        box(tabX - 21, tabY, tabW + 42, 20, 6, hov || accOpen ? lighten(fill(), 0.14f) : fill(), edge());
        if (skin != null) {                                       // your skin's face (and hat layer)
            mc.getTextureManager().bindTexture(skin);
            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
            Gui.drawScaledCustomSizeModalRect(tabX - 17, tabY + 3, 8f, 8f, 8, 8, 14, 14, 64f, 64f);
            Gui.drawScaledCustomSizeModalRect(tabX - 17, tabY + 3, 40f, 8f, 8, 8, 14, 14, 64f, 64f);
        }
        f.draw(cur, tabX + 1, tabY + (20 - f.height()) / 2f, ink(), !classic());
        f.draw(accOpen ? "^" : "v", tabX - 21 + tabW + 42 - 12, tabY + (20 - f.height()) / 2f, classic() ? Theme.MUTED : SOFT, !classic());
        if (!accOpen) return;

        int rows = names.size() + 1 + (names.isEmpty() ? 1 : 0);
        int ph = 28 + rows * 20 + (accConfirm != null ? 44 : 0) + (accMsg.length() > 0 ? 14 : 0);
        Ui.round(tabX - 21, tabY + 22, tabW + 42, ph, 8, Theme.dark ? 0xF2101522 : 0xFAFFFFFF);
        for (int i = 0; i < names.size(); i++) {
            int[] r = accRow(i);
            String n = names.get(i);
            boolean is = n.equalsIgnoreCase(cur), h = Ui.in(mx, my, r[0], r[1], r[2], r[3]);
            if (h) Ui.round(r[0], r[1], r[2], r[3], 5, Theme.FIELD);
            if (is) Ui.round(r[0] + 6, r[1] + 7, 5, 5, 2.5f, Ui.ACCENT);
            sf.draw(n, r[0] + 16, r[1] + (r[3] - sf.height()) / 2f, is ? Theme.TITLE : Theme.TEXT, false);
        }
        int addIdx = names.size();
        if (names.isEmpty()) {
            sf.draw(Accounts.problem.length() > 0 ? Accounts.problem : "No accounts.", tabX - 15 + 6, tabY + 24 + 5, Theme.MUTED, false);
            addIdx = 1;
        }
        int[] ar = accRow(addIdx);
        boolean ah = Ui.in(mx, my, ar[0], ar[1], ar[2], ar[3]);
        if (ah) Ui.round(ar[0], ar[1], ar[2], ar[3], 5, Theme.FIELD);
        sf.draw("+ Add account", ar[0] + 8, ar[1] + (ar[3] - sf.height()) / 2f, Ui.accentText(), false);
        int yy = tabY + 24 + (addIdx + 1) * 20;
        if (accConfirm != null) {
            sf.draw("Restart the game as " + accConfirm + "?", tabX - 15 + 6, yy + 2, Theme.TITLE, false);
            int[] yb = {tabX - 15 + 6, yy + 16, 70, 18}, nb = {tabX - 15 + 82, yy + 16, 60, 18};
            Ui.round(yb[0], yb[1], yb[2], yb[3], 5, Ui.in(mx, my, yb[0], yb[1], yb[2], yb[3]) ? Ui.accentHot() : Ui.ACCENT);
            sf.drawCentered("Switch", yb[0] + yb[2] / 2f, yb[1] + (yb[3] - sf.height()) / 2f, 0xFFFFFFFF, false);
            Ui.round(nb[0], nb[1], nb[2], nb[3], 5, Ui.in(mx, my, nb[0], nb[1], nb[2], nb[3]) ? Theme.FIELD_HOT : Theme.FIELD);
            sf.drawCentered("Cancel", nb[0] + nb[2] / 2f, nb[1] + (nb[3] - sf.height()) / 2f, Theme.TEXT, false);
            yy += 44;
        }
        if (accMsg.length() > 0) sf.draw(accMsg, tabX - 15 + 6, yy + 1, 0xFFE0A030, false);
    }

    private boolean clickAccountTab(int mx, int my) {
        java.util.List<String> names = Accounts.list();
        if (Ui.in(mx, my, tabX - 21, tabY, tabW + 42, 20)) {
            accOpen = !accOpen;
            accConfirm = null;
            accMsg = "";
            if (accOpen) Accounts.refresh();
            return true;
        }
        if (!accOpen) return false;
        for (int i = 0; i < names.size(); i++) {
            int[] r = accRow(i);
            if (Ui.in(mx, my, r[0], r[1], r[2], r[3])) {
                if (names.get(i).equalsIgnoreCase(mc.getSession().getUsername())) { accOpen = false; return true; }
                if (!Accounts.canSwitch()) { accMsg = "Launcher not found."; return true; }
                accConfirm = names.get(i);
                accMsg = "";
                return true;
            }
        }
        int addIdx = names.isEmpty() ? 1 : names.size();
        int[] ar = accRow(addIdx);
        if (Ui.in(mx, my, ar[0], ar[1], ar[2], ar[3])) {
            accMsg = Accounts.openPrism() ? "Add it in the launcher." : "Launcher not found.";
            return true;
        }
        if (accConfirm != null) {
            int yy = tabY + 24 + (addIdx + 1) * 20;
            if (Ui.in(mx, my, tabX - 15 + 6, yy + 16, 70, 18)) {
                if (!Accounts.switchTo(accConfirm)) accMsg = "Could not restart the game.";
                return true;
            }
            if (Ui.in(mx, my, tabX - 15 + 82, yy + 16, 60, 18)) { accConfirm = null; return true; }
        }
        // clicked somewhere else: close the list
        int rows = names.size() + 1 + (names.isEmpty() ? 1 : 0);
        int ph = 28 + rows * 20 + (accConfirm != null ? 44 : 0) + (accMsg.length() > 0 ? 14 : 0);
        if (!Ui.in(mx, my, tabX - 21, tabY + 22, tabW + 42, ph)) { accOpen = false; accConfirm = null; return false; }
        return true;
    }

    private static final String[] BAR_TEXT = {"Capes", "Themes", "Language"};

    int[] barBox(int i) {
        return rowBox(i + 1);
    }

    /**
     * The bottom row: 0 = Discord, 1 to 3 = Capes, Themes, Language. Together they are exactly as wide as the big buttons above.
     * In a small window Discord is only its logo, and the others are only their word.
     */
    private int[] rowBox(int i) {
        UIFont f = font(9);
        int h = u(30), gap = u(7), all = u(280);
        boolean disc = OpenClient.DISCORD.length() > 0;
        float words = 0f;
        for (String s : BAR_TEXT) words += f.width(s);
        float room = all - gap * (disc ? 3 : 2), pad = (room - words - (disc ? f.width("Discord") : 0f)) / (disc ? 4 : 3), first = disc ? f.width("Discord") + pad : 0f;
        if (disc && pad < u(24)) { first = h; pad = (room - words - h) / 3f; }
        float x = leftX(), w = first;
        for (int k = 1; k <= i; k++) { x += k == 1 && !disc ? 0f : w + gap; w = f.width(BAR_TEXT[k - 1]) + pad; }
        int a = Math.round(x), b = i == 3 ? leftX() + all : Math.round(x + w);
        return new int[]{a, height - u(30) - h, b - a, h};
    }

    /** Where the picture of a bottom button starts, so picture and word sit in the middle together. */
    private float inside(int[] b, int pic, String word, UIFont f) { return b[0] + (b[2] - pic - u(5) - f.width(word)) / 2f; }

    void drawBottomBar(int mx, int my) {
        UIFont f = font(9);
        int hovered = -1;
        for (int i = 0; i < BAR.length; i++) {
            int[] b = barBox(i);
            boolean h = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
            if (h) hovered = i;
            int fc = bc(BAR_KEYS[i], plainFill()), fill = h ? lighten(fc, 0.14f) : fc, tc = textOn(fill | 0xFF000000), ic = tc == 0xFFFFFFFF ? SOFT : tc;
            box(b[0], b[1], b[2], b[3], 6 * unit(), fill, h ? 0x90BED0FF : EDGE);
            int s = u(13), ix = Math.round(inside(b, s, BAR_TEXT[i], f)), iy = b[1] + (b[3] - s) / 2;
            if (b[2] - f.width(BAR_TEXT[i]) < s + u(11)) {          // small window: only the word
                f.drawCentered(BAR_TEXT[i], b[0] + b[2] / 2f, b[1] + (b[3] - f.height()) / 2f, tc, true);
                continue;
            }
            if (i < 2) Icons.draw(Icons.named(i == 0 ? "cape" : "palette"), ix, iy, s, ic);
            else {                                                  // a globe: a ring, an oval and the equator
                ring(ix + s / 2f, iy + s / 2f, s / 2f - 0.5f, s / 2f - 0.5f, ic);
                ring(ix + s / 2f, iy + s / 2f, s / 4f, s / 2f - 0.5f, ic);
                Ui.round(ix, iy + s / 2f - 0.5f, s, 1f, 0.5f, ic);
            }
            f.draw(BAR_TEXT[i], ix + s + u(5), b[1] + (b[3] - f.height()) / 2f, tc, true);
        }
        if (hovered >= 0) {      // one line about it above the row
            UIFont sf = font(8);
            int[] b = barBox(hovered);
            sf.draw(BAR_SUB[hovered], b[0], b[1] - sf.height() - 5, 0xE0DBE4FF, true);
        }
    }

    private static void ring(float cx, float cy, float rx, float ry, int c) {
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GL11.glColor4f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        for (int i = 0; i <= 28; i++) {
            float a = (float) (Math.PI * 2 * i / 28), co = (float) Math.cos(a), si = (float) Math.sin(a);
            GL11.glVertex2f(cx + co * (rx + 0.5f), cy + si * (ry + 0.5f));
            GL11.glVertex2f(cx + co * (rx - 0.5f), cy + si * (ry - 0.5f));
        }
        GL11.glEnd();
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
    }

    private boolean clickBars(int mx, int my) throws IOException {
        int[] q = quitBox();
        if (Ui.in(mx, my, q[0], q[1], q[2], q[3])) { mc.shutdown(); return true; }
        q = skyBox();
        if (Ui.in(mx, my, q[0], q[1], q[2], q[3])) { nextSky(1); return true; }
        for (int i = 0; i < BAR.length; i++) {
            int[] b = barBox(i);
            if (!Ui.in(mx, my, b[0], b[1], b[2], b[3])) continue;
            switch (i) {
                case 0: mc.displayGuiScreen(new CapeScreen(this)); break;
                case 1: mc.displayGuiScreen(ModMenu.atPage(ModMenu.P_THEMES)); break;
                default: mc.displayGuiScreen(new net.minecraft.client.gui.GuiLanguage(this, mc.gameSettings, mc.getLanguageManager())); break;
            }
            return true;
        }
        return false;
    }

    // ---- small Discord invite bar under the buttons (only when OpenClient.DISCORD has a link)
    static final ResourceLocation DISCORD = new ResourceLocation("openclient", "textures/gui/discord.png");
    long copiedT0 = 0L;

    int[] discBox() {
        return rowBox(0);
    }

    void drawDiscord(int mx, int my) {
        if (OpenClient.DISCORD.length() == 0) return;
        int[] b = discBox();
        boolean h = Ui.in(mx, my, b[0], b[1], b[2], b[3]), copied = System.currentTimeMillis() - copiedT0 < 2000L;
        int dc = bc("btn_disc", 0xFF5865F2);
        box(b[0], b[1], b[2], b[3], 6 * unit(), h ? lighten(dc, 0.1f) : dc, lighten(dc, 0.3f));
        mc.getTextureManager().bindTexture(DISCORD);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        int s = u(14);
        UIFont f = font(9), sf = font(8);
        boolean logo = b[2] <= b[3] + 1;                            // no room for the word
        String word = copied ? "Copied!" : "Discord";
        int ix = logo ? b[0] + (b[2] - s) / 2 : Math.round(inside(b, s, word, f));
        Gui.drawScaledCustomSizeModalRect(ix, b[1] + (b[3] - s) / 2, 0f, 0f, 128, 128, s, s, 128f, 128f);
        if (!logo) f.draw(word, ix + s + u(5), b[1] + (b[3] - f.height()) / 2f, 0xFFFFFFFF, true);
        if (h || logo && copied) sf.draw(copied ? "Link copied! Paste it in Discord" : "Join our Discord: click to copy " + OpenClient.DISCORD.replace("https://", ""), b[0], b[1] - sf.height() - 5, 0xE0DBE4FF, true);
    }

    private boolean clickDiscord(int mx, int my) {
        if (OpenClient.DISCORD.length() == 0) return false;
        int[] b = discBox();
        if (!Ui.in(mx, my, b[0], b[1], b[2], b[3])) return false;
        setClipboardString(OpenClient.DISCORD);          // just copies the invite, nothing opens
        copiedT0 = System.currentTimeMillis();
        return true;
    }

    private boolean overCharacter(int mx, int my) {
        float s = charScale();
        return mx > charX() - s * 0.7f && mx < charX() + s * 0.7f && my > feetY() - 1.9f * s && my < feetY() + 2;
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (phase == 1) { phase = 2; return; }   // click to skip the intro
        if (btn == 0 && CrashReports.click(mx, my, width)) return;
        if (btn == 0 && UpdateCheck.click(mx, my, width)) return;
        if (btn == 0 && clickAccountTab(mx, my)) return;
        super.mouseClicked(mx, my, btn);
        int[] sb = skyBox();
        if (btn == 1 && Ui.in(mx, my, sb[0], sb[1], sb[2], sb[3])) { nextSky(-1); return; }
        if (btn == 0 && clickBars(mx, my)) return;
        if (btn == 0 && clickDiscord(mx, my)) return;
        if (btn == 0 && overCharacter(mx, my)) {
            pressedChar = true; pressX = mx; pressY = my;
            dragging = true;
            dragPrev = mx;
            lastDragX = mx;
            spinVel = 0f;
        }
    }

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long time) {
        // dragging is followed every frame in drawScreen
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        if (state == 0 && pressedChar && phase == 2 && Math.abs(mx - pressX) <= 3 && Math.abs(my - pressY) <= 3) waveT0 = System.nanoTime();
        pressedChar = false;
        dragging = false;
        super.mouseReleased(mx, my, state);
    }

    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (phase == 1) { phase = 2; return; }
        if (code == org.lwjgl.input.Keyboard.KEY_RSHIFT) {
            mc.displayGuiScreen(new ModMenu());
            return;
        }
        super.keyTyped(c, code);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
