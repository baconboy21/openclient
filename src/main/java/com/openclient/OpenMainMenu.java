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
 * OpenClient's title screen: a soft blue and white gradient (Menu Background), the buttons in the middle,
 * your character on the right, with the OPENCLIENT title above the buttons. Your character walks in when the game starts; click to skip it.
 */
public class OpenMainMenu extends GuiScreen {
    // your skin (loaded once, kept between visits to the menu)
    private static ResourceLocation skin;
    private static boolean slim = false;
    private static boolean skinRequested = false;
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

    /** Top of the button block: the buttons (and the Discord bar, if any) sit in the middle of the screen. */
    private int topY() { return height / 2 - (OpenClient.DISCORD.length() > 0 ? 68 : 52); }

    /** Text color that reads well on top of a given fill color. */
    static int textOn(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        return (0.299f * r + 0.587f * g + 0.114f * b) > 160f ? 0xFF16203A : 0xFFFFFFFF;
    }

    /** The plain (non-blue) button fill: white glass on the light theme, navy glass on the dark one. */
    static int plainFill() { return Theme.dark ? 0xE6141A2C : 0xEFFFFFFF; }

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

    private static class FlatButton extends GuiButton {
        private final boolean accent;
        private final String ckey;
        float k = 1f, ox = 0f, oy = 0f;   // k: 0..1 pop-in progress; (ox, oy): where it pops out from

        FlatButton(int id, int x, int y, int w, int h, String text, boolean accent, String ckey) {
            super(id, x, y, w, h, text);
            this.accent = accent;
            this.ckey = ckey;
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
            else bg = hovered ? (Theme.dark ? lighten(base, 0.08f) : darken(base, 0.05f) | 0xFF000000) : base;
            Ui.round(xPosition + 0.5f, yPosition + 1.5f, width, height, 6, 0x22000000);          // soft shadow
            Ui.round(xPosition, yPosition, width, height, 6, bg);
            if (hovered && !accent) Ui.round(xPosition, yPosition + height - 2, width, 2, 1, Ui.ACCENT);
            UIFont f = UIFont.get(9);
            f.drawCentered(displayString, xPosition + width / 2f, yPosition + (height - f.height()) / 2f, textOn(bg), false);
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
        int w = 200, h = 20, gap = 5;
        int x = width / 2 - w / 2;
        int y = topY();
        int half = (w - gap) / 2;
        buttonList.add(new FlatButton(0, x, y, w, h, "Singleplayer", false, "btn_single"));
        buttonList.add(new FlatButton(1, x, y + (h + gap), w, h, "Multiplayer", false, "btn_multi"));
        if (srvShown()) {
            buttonList.add(new FlatButton(2, x, y + 2 * (h + gap), half, h, srvName(), false, "btn_hyp"));
            buttonList.add(new FlatButton(3, x + half + gap, y + 2 * (h + gap), half, h, "Mods", true, "btn_mods"));
        } else {
            buttonList.add(new FlatButton(3, x, y + 2 * (h + gap), w, h, "Mods", true, "btn_mods"));
        }
        buttonList.add(new FlatButton(4, x, y + 3 * (h + gap), w, h + 6, "Minecraft Settings", false, "btn_mcset"));
        for (GuiButton gb : buttonList) gb.visible = phase == 2;

        if (!skinRequested) {
            skinRequested = true;
            GameProfile gp = mc.getSession().getProfile();
            skin = gp.getId() != null ? DefaultPlayerSkin.getDefaultSkin(gp.getId()) : DefaultPlayerSkin.getDefaultSkinLegacy();
            try {
                mc.getSkinManager().loadProfileTextures(gp, new SkinManager.SkinAvailableCallback() {
                    public void skinAvailable(MinecraftProfileTexture.Type type, ResourceLocation loc, MinecraftProfileTexture tex) {
                        if (type == MinecraftProfileTexture.Type.SKIN) {
                            skin = loc;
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
    private int charX() { return (int) (width * 0.86f); }
    private int feetY() { return (int) (height * 0.90f); }
    private float charScale() { return height * 0.29f; }

    private float headTop() {
        return CustomModel.forMenu() != null ? CustomModel.menuHeightBlocks() * charScale() * 0.95f : 1.875f * charScale();
    }

    private void drawCharacter(float px, float yawDeg, float swing, float swingAmt, float waveT, float waveK, float headYaw, float headPitch) {
        CustomModel cm = CustomModel.forMenu();
        if (cm != null) {
            cm.drawMenu(px, feetY(), charScale(), yawDeg);
            return;
        }
        ResourceLocation worn = Skins.current();
        ResourceLocation skin = worn != null ? worn : OpenMainMenu.skin;
        boolean slim = worn != null ? Skins.currentSlim() : OpenMainMenu.slim;
        boolean headless = false;     // the title screen always shows your whole character, head included
        if (skin == null) return;
        ModelPlayer m;
        if (slim) {
            if (modelSlim == null) modelSlim = new ModelPlayer(0.0F, true);
            m = modelSlim;
        } else {
            if (modelWide == null) modelWide = new ModelPlayer(0.0F, false);
            m = modelWide;
        }
        float s = charScale();
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        float bob = swingAmt > 0.001f ? (1f - Math.abs((float) Math.cos(swing * 0.6662f))) * s * 0.03f * swingAmt : 0f;   // body rises a little between steps
        GlStateManager.translate(px, (float) feetY() - bob, 100.0F);
        GlStateManager.scale(-s, s, s);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.rotate(yawDeg, 0.0F, 1.0F, 0.0F);
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        GlStateManager.scale(0.9375F, 0.9375F, 0.9375F);
        GlStateManager.translate(0.0F, -1.5078125F, 0.0F);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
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
        if (Christmas.santa()) {                            // Christmas Mode: the Santa hat on your title screen character too
            GlStateManager.pushMatrix();
            m.bipedHead.postRender(f);
            Hats.drawOnHead(System.currentTimeMillis() / 50f);
            GlStateManager.popMatrix();
            GlStateManager.disableCull();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
        ResourceLocation cape = OpenClient.menuCape(mc);
        if (cape != null) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, 0.0F, 0.125F);
            GlStateManager.rotate(6.0F, 1.0F, 0.0F, 0.0F);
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
    private void fallbackBackground() {
        Ui.gradH(0, 0, width, height, 0x2D5BFF, 0xD9E4FF);
        drawGradientRect(0, 0, width, height, 0x00FFFFFF, 0x66FFFFFF);
    }

    private void drawInner(int mouseX, int mouseY, float partialTicks) {
        if (!SkyShader.draw(mc, width, height)) fallbackBackground();
        Christmas.drawSnow(width, height);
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
        float cx = width / 2f;
        {   // the buttons spring out of the middle of their column one after another
            float ox = cx, oy = topY() + 50f;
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

        drawCharacter(px, yawDraw, sw, sa, wt, wk, fHead, fPitch);
        drawDust(dt);

        UIFont small = UIFont.get(9);
        if (phase == 2) small.drawCentered("drag to spin", charX(), feetY() + 6, Theme.dark ? 0xFF8A94AD : 0xFF4A5A80, false);
        float fade = phase == 2 ? 1f : clamp01((T - 0.6f) / 0.5f);
        if (fade > 0.01f) {
            drawAccountTab(mouseX, mouseY, 10);
            drawTopRight(mouseX, mouseY);
            drawDiscord(mouseX, mouseY);
            drawBottomBar(mouseX, mouseY);
            UIFont title = UIFont.get(18);                // the OPENCLIENT title above the buttons
            title.drawCentered("OPENCLIENT", width / 2f, topY() - 44, 0xFFFFFFFF, true);
            UIFont tiny = UIFont.get(7, false);
            String ver = "OpenClient " + OpenClient.VERSION + "  |  Minecraft 1.8.9";
            tiny.draw(ver, 8, height - tiny.height() - 6, Theme.dark ? 0xAAFFFFFF : 0xCC24345C, false);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (fade > 0.01f) Christmas.drawCaps(buttonList, width / 2f + 78f, topY() - 8f);
        if (fade > 0.01f) try { CrashReports.drawBanner(mouseX, mouseY, width); } catch (Throwable ignored) {}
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
    private int[] quitBox() { return new int[]{width - 15 - 20, 10, 20, 20}; }

    private void drawTopRight(int mx, int my) {
        int[] q = quitBox();
        boolean h = Ui.in(mx, my, q[0], q[1], q[2], q[3]);
        int qc = bc("btn_quit", plainFill());
        Ui.round(q[0], q[1], q[2], q[3], 6, h ? lighten(qc, 0.12f) : qc);
        Icons.draw(Icons.named("close"), q[0] + 3, q[1] + 3, 14, h ? 0xFFFF5A6A : textOn(qc));
    }

    // ---- bottom buttons: Capes Preset, Themes, Language
    private static final String[] BAR = {"Capes Preset", "Themes", "Language"};
    private static final String[] BAR_SUB = {"Pick a Minecraft cape", "Light or dark, and your colors", "Change the game language"};
    private static final String[] BAR_KEYS = {"btn_cape", "btn_theme", "btn_lang"};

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
        tabX = 36;                      // the pill spans tabX-21 .. tabX-21+tabW+42 (so it starts 15 px from the left)
        tabY = y;
        boolean hov = Ui.in(mx, my, tabX - 21, tabY, tabW + 42, 20);
        Ui.round(tabX - 21, tabY, tabW + 42, 20, 6, hov || accOpen ? (Theme.dark ? 0xF0252D42 : 0xFFFFFFFF) : plainFill());
        if (skin != null) {                                       // your skin's face (and hat layer)
            mc.getTextureManager().bindTexture(skin);
            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
            Gui.drawScaledCustomSizeModalRect(tabX - 17, tabY + 3, 8f, 8f, 8, 8, 14, 14, 64f, 64f);
            Gui.drawScaledCustomSizeModalRect(tabX - 17, tabY + 3, 40f, 8f, 8, 8, 14, 14, 64f, 64f);
        }
        f.draw(cur, tabX + 1, tabY + (20 - f.height()) / 2f, hov || accOpen ? Ui.accentText() : Theme.TITLE, false);
        f.draw(accOpen ? "^" : "v", tabX - 21 + tabW + 42 - 12, tabY + (20 - f.height()) / 2f, Theme.MUTED, false);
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

    // little pixel pictures (2 px per pixel): a Minecraft-style cape and a pair of wings
    private static final String[] CAPE_PX = {
            "LLLLLLLLLLLL",
            "LLLLLLLLLLLL",
            "CLLLLLLLLDDC",
            "CLLLLLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CLLLRLLLLDDC",
            "CCCCCCCCCCCC"};
    private static final int[] CAPE_COL = {'C', 0xFFFFFFFF, 'L', 0xFFF2F2F6, 'R', 0xFFD9D9E2, 'D', 0xFFBDBDCB};
    private static final String[] WING_PX = {
            "....KKKK...",
            "..KKWWWWKK.",
            ".KWWWWWWWWK",
            "KWWGWWGWWWK",
            "KWGWWGWWGWK",
            "KGWWGWWGWWK",
            "KWWGWWGWWK.",
            "KWGWKWGWK..",
            "KGW.KGW.K..",
            "KK..KK..K.."};
    private static final int[] WING_COL = {'K', 0xFF0E0E0E, 'W', 0xFFF2F2F2, 'G', 0xFFB4B4B4};

    private static int pxColor(int[] pal, char c) {
        for (int i = 0; i < pal.length; i += 2) if (pal[i] == c) return pal[i + 1];
        return 0;
    }

    /** Draws a pixel picture centered on (cx, cy); mirror = also draw its mirror image next to it (for wings). */
    private static void drawPx(String[] rows, int[] pal, boolean mirror, float cx, float cy, int cell) {
        int w = rows[0].length(), h = rows.length;
        int total = mirror ? w * 2 : w;
        float x0 = cx - total * cell / 2f, y0 = cy - h * cell / 2f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                char c = rows[y].charAt(x);
                if (c == '.') continue;
                int col = pxColor(pal, c);
                if (mirror) {
                    Ui.rect(Math.round(x0 + (w - 1 - x) * cell), Math.round(y0 + y * cell), cell, cell, col);
                    Ui.rect(Math.round(x0 + (w + x) * cell), Math.round(y0 + y * cell), cell, cell, col);
                } else {
                    Ui.rect(Math.round(x0 + x * cell), Math.round(y0 + y * cell), cell, cell, col);
                }
            }
        }
    }

    // the Capes Preset button shows the real MINECON 2016 cape (the Enderman one, the back of it) in black and white
    private static final String ICON_CAPE = "MINECON_2016_Cape.png";
    private static ResourceLocation capeIcon = null;
    private static int capeIconW = 10, capeIconH = 16;
    private static boolean capeIconBuilt = false;

    private boolean drawCapeIcon(float cx, float cy) {
        if (!capeIconBuilt) {
            CapePresets.Preset p = CapePresets.byFile(ICON_CAPE);
            if (p == null) { capeIconBuilt = true; return false; }
            if (p.state == 0) CapePresets.ensureOne(ICON_CAPE);
            if (p.state == 2 && p.cacheFile().isFile()) {
                capeIconBuilt = true;
                try {
                    java.awt.image.BufferedImage src = javax.imageio.ImageIO.read(p.cacheFile());
                    int k = Math.max(1, src.getWidth() / 64);
                    int w = 10 * k, h = 16 * k;
                    java.awt.image.BufferedImage g = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            int argb = src.getRGB(k + x, k + y);
                            int a = (argb >>> 24) & 255, r = (argb >> 16) & 255, gg = (argb >> 8) & 255, b = argb & 255;
                            int l = Math.round(0.299f * r + 0.587f * gg + 0.114f * b);       // black and white
                            g.setRGB(x, y, (a << 24) | (l << 16) | (l << 8) | l);
                        }
                    }
                    capeIconW = w; capeIconH = h;
                    capeIcon = mc.getTextureManager().getDynamicTextureLocation("oc_capeicon", new net.minecraft.client.renderer.texture.DynamicTexture(g));
                } catch (Throwable t) { capeIcon = null; }
            } else if (p.state == 3) {
                capeIconBuilt = true;
            }
        }
        if (capeIcon == null) return false;
        mc.getTextureManager().bindTexture(capeIcon);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        float dw = 12f, dh = 19f;
        Gui.drawScaledCustomSizeModalRect(Math.round(cx - dw / 2f), Math.round(cy - dh / 2f), 0f, 0f, capeIconW, capeIconH, (int) dw, (int) dh, (float) capeIconW, (float) capeIconH);
        return true;
    }

    private int[] barBox(int i) {
        int s = 28, gap = 8, total = BAR.length * s + (BAR.length - 1) * gap;
        float mid = buttonList.isEmpty() ? width / 2f : buttonList.get(0).xPosition + buttonList.get(0).width / 2f;
        return new int[]{Math.round(mid - total / 2f) + i * (s + gap), height - 14 - s, s, s};
    }

    private void drawBottomBar(int mx, int my) {
        int hovered = -1;
        for (int i = 0; i < BAR.length; i++) {
            int[] b = barBox(i);
            boolean h = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
            if (h) hovered = i;
            int fc = bc(BAR_KEYS[i], Ui.ACCENT) | 0xFF000000;
            int fill = h ? lighten(fc, 0.14f) : fc;
            Ui.round(b[0] + 0.5f, b[1] + 1.5f, b[2], b[3], 7, 0x26000000);
            Ui.round(b[0], b[1], b[2], b[3], 7, fill);
            int col = textOn(fill);
            float cx = b[0] + b[2] / 2f, cy = b[1] + b[3] / 2f;
            if (i == 0) {
                if (col == 0xFFFFFFFF) drawPx(CAPE_PX, CAPE_COL, false, cx, cy, 1);
                else Icons.draw(Icons.named("cape"), Math.round(cx - 8), Math.round(cy - 8), 16, col);
            } else if (i == 1) {
                Icons.draw(Icons.named("palette"), Math.round(cx - 8), Math.round(cy - 8), 16, col);
            } else {             // a globe: ring, a vertical oval, and the equator
                int hole = fill;
                Ui.round(cx - 7, cy - 7, 14, 14, 7, col);
                Ui.round(cx - 6, cy - 6, 12, 12, 6, hole);
                Ui.round(cx - 3, cy - 6, 6, 12, 3, col);
                Ui.round(cx - 2, cy - 5, 4, 10, 2, hole);
                Ui.rect((int) (cx - 6), (int) cy, 12, 1, col);
                Ui.rect((int) cx, (int) (cy - 6), 1, 12, col);
            }
        }
        if (hovered >= 0) {      // label box above the hovered button: name + one line about it
            UIFont f = UIFont.get(9, true), sf = UIFont.get(8, false);
            int[] b = barBox(hovered);
            String name = BAR[hovered], sub = BAR_SUB[hovered];
            float tw = Math.max(f.width(name), sf.width(sub)) + 20, th = 14 + f.height() + sf.height();
            float tx = Math.max(6, Math.min(width - tw - 6, b[0] + b[2] / 2f - tw / 2f)), ty = b[1] - th - 6;
            Ui.round(tx - 1, ty - 1, tw + 2, th + 2, 8, Theme.LINE);
            Ui.round(tx, ty, tw, th, 7, Theme.dark ? 0xFF121826 : 0xFFFFFFFF);
            f.draw(name, tx + 10, ty + 6, Theme.TITLE, false);
            sf.draw(sub, tx + 10, ty + 8 + f.height(), Theme.MUTED, false);
        }
    }

    private boolean clickBars(int mx, int my) throws IOException {
        int[] q = quitBox();
        if (Ui.in(mx, my, q[0], q[1], q[2], q[3])) { mc.shutdown(); return true; }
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
    private static final ResourceLocation DISCORD = new ResourceLocation("openclient", "textures/gui/discord.png");
    private long copiedT0 = 0L;

    private int[] discBox() {
        int y = topY() + 4 * 25 + 6 + 6;
        y = Math.min(y, height - 14 - 28 - 8 - 28);       // always above the bottom buttons
        return new int[]{width / 2 - 100, y, 200, 28};
    }

    private void drawDiscord(int mx, int my) {
        if (OpenClient.DISCORD.length() == 0) return;
        int[] b = discBox();
        boolean h = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
        int dc = bc("btn_disc", 0xFF5865F2);
        Ui.round(b[0], b[1], b[2], b[3], 6, h ? lighten(dc, 0.1f) : dc);
        mc.getTextureManager().bindTexture(DISCORD);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        Gui.drawScaledCustomSizeModalRect(b[0] + 5, b[1] + 6, 0f, 0f, 128, 128, 16, 16, 128f, 128f);
        UIFont f = UIFont.get(8, true), f2 = UIFont.get(8, false);
        boolean copied = System.currentTimeMillis() - copiedT0 < 2000L;
        float line1 = f.height() + 3f, total = line1 + f2.height();          // a little gap between the two lines
        float ty = b[1] + (b[3] - total) / 2f;
        f.draw(copied ? "Copied! Paste it in Discord" : "Join our Discord", b[0] + 26, ty, 0xFFFFFFFF, false);
        f2.draw(OpenClient.DISCORD.replace("https://", ""), b[0] + 26, ty + line1, 0xFFE4E7FF, false);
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
        super.mouseClicked(mx, my, btn);
        if (btn == 0 && clickAccountTab(mx, my)) return;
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
