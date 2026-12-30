package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.Keyboard;
import com.openclient.compat.GL11;
import com.openclient.gl.Project;

import java.io.IOException;

/**
 * Custom Sword preview: the knife in front of the camera, like in the game, with buttons to play the equip, the
 * inspects (each round plays the next one), the 3-hit combo and blocking with block-hits, and to switch knives. Works on the title screen too (then without your arm).
 */
public class KnifePreview extends GuiScreen {
    private final net.minecraft.client.gui.screens.Screen parent;
    private static final String[] LABELS = {"Equip", "Inspect", "Combo", "Block"};
    private static final String[] KNIFE_NAMES = {"Butterfly", "Bayonet", "Katana", "Karambit", "Scythe", "Saber"};
    private int mode = 1;                                   // which button is on
    private final KnifeAnim.Player player = new KnifeAnim.Player();
    private long idleSince = 0L, nextClick = 0L;
    private int clicksLeft = 0;
    private int px, py, pw, ph;

    public KnifePreview(net.minecraft.client.gui.screens.Screen parent) { this.parent = parent; }

    @Override
    public void initGui() {
        pw = 214;
        px = width - pw - 10;
        if (Knives.previewSword < 0) Knives.previewSword = Math.max(0, Knives.heldSword());   // start with the sword you hold
        layout();
    }

    /** One more row when both the skin button and the sword button are there. */
    private void layout() {
        ph = Knives.isScythe() && Knives.perSword() ? 212 : 190;
        py = Math.max(6, (height - ph) / 2);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    @Override
    public void onGuiClosed() { Karambit.blocking = false; Scythe.blocking = false; Saber.blocking = false; Knives.previewSword = -1; Settings.save(); }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        layout();
        if (mc.theWorld == null) drawDefaultBackground();
        Module m = Registry.customSword;
        Knives.Knife k = Knives.knife(Knives.current());
        boolean katana = Knives.isKatana(), karambit = Knives.isKarambit(), scythe = Knives.isScythe(), saber = Knives.isSaber();
        if (saber) {
            if (Saber.data() != null) { saberAutoPlay(); drawKnife(null, null); }
        } else if (scythe) {
            if (Scythe.data() != null) { scytheAutoPlay(); drawKnife(null, null); }
        } else if (karambit) {
            if (Karambit.data() != null) { karambitAutoPlay(); drawKnife(null, null); }
        } else if (katana) {
            if (Katana.data() != null) { katanaAutoPlay(); drawKnife(null, null); }
        } else if (k != null) {
            autoPlay(k);
            drawKnife(k, player.frame(k, mode == 3));
        }

        Ui.round(px, py, pw, ph, 8, Theme.glass ? 0xE6181C2A : Theme.alpha(Theme.BG, 0xE8));
        Ui.outline(px, py, pw, ph, Theme.LINE);
        fontRendererObj.drawString("\u00a7lCustom Sword preview", px + 10, py + 9, Theme.TITLE);
        fontRendererObj.drawString((saber ? Saber.data() == null : scythe ? Scythe.data() == null : karambit ? Karambit.data() == null : katana ? Katana.data() == null : k == null) ? "This knife could not be loaded." : "In game: press " + Keys.name(m.getI("key")) + " to inspect.",
                px + 10, py + 22, Theme.MUTED);

        int y = py + 40, bw = (pw - 20 - 12) / 4;
        for (int i = 0; i < 4; i++) button(px + 10 + i * (bw + 4), y, bw, LABELS[i], i == mode, mx, my);
        y += 28;
        fontRendererObj.drawString("Knife", px + 10, y, Theme.TEXT);
        y += 12;
        int third = (pw - 28) / 3, cur = m.getI("knife");
        for (int i = 0; i < KNIFE_NAMES.length; i++) button(px + 10 + (i % 3) * (third + 4), y + (i / 3) * 22, third, KNIFE_NAMES[i], cur == i, mx, my);
        y += 50;
        boolean per = Knives.perSword();
        if (scythe || per) {
            if (scythe) {                                   // the scythe has skins: click to see the next one
                button(px + 10, y - 3, pw - 20, "Skin: " + Scythe.SKIN_NAMES[Scythe.skin()], false, mx, my);
                y += 22;
            }
            if (per) {                                      // every sword has its own color: click to see the next sword
                button(px + 10, y - 3, pw - 20, "Color: " + Knives.SWORDS[Math.max(0, Knives.previewSword)] + " sword", false, mx, my);
                Ui.round(px + pw - 26, y + 1, 10, 10, 3, 0xFF000000 | Knives.bladeColor());
                y += 22;
            }
            fontRendererObj.drawString("More in the Custom Sword settings.", px + 10, y - 3, Theme.MUTED);
        } else {
            fontRendererObj.drawString("Change size, height, color, speed", px + 10, y, Theme.MUTED);
            fontRendererObj.drawString("in the Custom Sword settings.", px + 10, y + 10, Theme.MUTED);
        }
        button(px + 10, py + ph - 28, pw - 20, "Done", true, mx, my);
    }

    // ---- the small preview on the Custom Sword page
    private static KnifePreview box;
    private int[] at = null;                                 // where the small one is, null = this whole screen

    /** The sword in a box of the menu: an inspect, then a combo, and again. */
    static void inBox(int x, int y, int w, int h) {
        if (w < 8 || h < 8) return;
        if (box == null) box = new KnifePreview(null);
        box.at = new int[]{x, y, w, h};
        int now = System.currentTimeMillis() / 7000L % 2L == 0L ? 1 : 2;
        if (now != box.mode) { box.mode = now; box.idleSince = 0L; box.clicksLeft = 0; box.nextClick = 0L; }
        box.play();
    }

    private void play() {
        Knives.Knife k = Knives.knife(Knives.current());
        if (Knives.isSaber()) { if (Saber.data() != null) { saberAutoPlay(); drawKnife(null, null); } }
        else if (Knives.isScythe()) { if (Scythe.data() != null) { scytheAutoPlay(); drawKnife(null, null); } }
        else if (Knives.isKarambit()) { if (Karambit.data() != null) { karambitAutoPlay(); drawKnife(null, null); } }
        else if (Knives.isKatana()) { if (Katana.data() != null) { katanaAutoPlay(); drawKnife(null, null); } }
        else if (k != null) { autoPlay(k); drawKnife(k, player.frame(k, false)); }
    }

    /** Plays the chosen button over and over, with a short pause in between. */
    private void autoPlay(Knives.Knife k) {
        long now = System.currentTimeMillis();
        if (mode == 2 || mode == 3) {                       // combo / block-hits: click like a player would
            if (clicksLeft <= 0 && now > nextClick) { clicksLeft = mode == 2 ? 3 : 2; nextClick = now; }
            if (clicksLeft > 0 && now >= nextClick) {
                player.click(k, mode == 3);
                clicksLeft--;
                nextClick = now + (clicksLeft > 0 ? (mode == 2 ? 260L : 420L) : 1300L);
            }
            return;
        }
        if (player.busy()) { idleSince = 0L; return; }
        if (idleSince == 0L) { idleSince = now; return; }
        if (now - idleSince < 600L) return;
        idleSince = 0L;
        if (mode == 0) player.equip(k); else player.inspect(k);   // inspect: each round plays the next one
    }

    /** The katana has its own moves: replay them on a timer (block is not shown for the katana here). */
    private void katanaAutoPlay() {
        long now = System.currentTimeMillis();
        if (mode == 2) {
            if (clicksLeft <= 0 && now > nextClick) { clicksLeft = 5; nextClick = now; }
            if (clicksLeft > 0 && now >= nextClick) {
                Katana.click();
                clicksLeft--;
                nextClick = now + (clicksLeft > 0 ? 250L : 2600L);
            }
            return;
        }
        if (now < nextClick) return;
        if (mode == 0) { Katana.equip(); nextClick = now + 2200L; }
        else if (mode == 1) { Katana.inspect(); nextClick = now + 5000L; }
    }

    /** The karambit has its own moves too: replay them on a timer. */
    private void karambitAutoPlay() {
        long now = System.currentTimeMillis();
        Karambit.blocking = mode == 3;
        if (mode == 2 || mode == 3) {                       // combo / block-hits: click like a player would
            if (clicksLeft <= 0 && now > nextClick) { clicksLeft = mode == 2 ? 5 : 2; nextClick = now + (mode == 3 ? 500L : 0L); }
            if (clicksLeft > 0 && now >= nextClick) {
                Karambit.click();
                clicksLeft--;
                nextClick = now + (clicksLeft > 0 ? (mode == 2 ? 200L : 450L) : (mode == 2 ? 2400L : 900L));
            }
            return;
        }
        if (now < nextClick) return;
        if (mode == 0) { Karambit.equip(); nextClick = now + 2200L; }
        else { Karambit.inspect(); nextClick = now + 5600L; }
    }

    /** The scythe has its own moves too: replay them on a timer. */
    private void scytheAutoPlay() {
        long now = System.currentTimeMillis();
        Scythe.blocking = mode == 3;
        if (mode == 2 || mode == 3) {                       // combo / block-hits: click like a player would
            if (clicksLeft <= 0 && now > nextClick) { clicksLeft = mode == 2 ? 5 : 2; nextClick = now + (mode == 3 ? 500L : 0L); }
            if (clicksLeft > 0 && now >= nextClick) {
                Scythe.click();
                clicksLeft--;
                nextClick = now + (clicksLeft > 0 ? (mode == 2 ? 280L : 450L) : (mode == 2 ? 3200L : 900L));
            }
            return;
        }
        if (now < nextClick) return;
        if (mode == 0) { Scythe.equip(); nextClick = now + 2200L; }
        else { Scythe.inspect(); nextClick = now + 6400L; }
    }

    /** The saber has its own moves too: replay them on a timer. */
    private void saberAutoPlay() {
        long now = System.currentTimeMillis();
        Saber.blocking = mode == 3;
        if (mode == 2 || mode == 3) {                       // combo / block-hits: click like a player would
            if (clicksLeft <= 0 && now > nextClick) { clicksLeft = mode == 2 ? 5 : 2; nextClick = now + (mode == 3 ? 500L : 0L); }
            if (clicksLeft > 0 && now >= nextClick) {
                Saber.click();
                clicksLeft--;
                nextClick = now + (clicksLeft > 0 ? (mode == 2 ? 280L : 450L) : (mode == 2 ? 3200L : 900L));
            }
            return;
        }
        if (now < nextClick) return;
        if (mode == 0) { Saber.equip(); nextClick = now + 2200L; }
        else { Saber.inspect(); nextClick = now + 6200L; }
    }

    private void drawKnife(final Knives.Knife k, final KnifeAnim.Pose pose) {
        final int[] at = this.at;
        if (at != null) Scene3D.camera(at[0], at[1], at[0] + at[2], at[1] + at[3], "knife preview", () -> knife3d(k, pose, at));
        else Scene3D.camera(0, 0, width, height, "knife preview", () -> knife3d(k, pose, null));
    }

    private void knife3d(Knives.Knife k, KnifeAnim.Pose pose, int[] at) {
        com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft();
        int mv = com.openclient.gl.GL11.glGetInteger(com.openclient.gl.GL11.GL_MODELVIEW_STACK_DEPTH), pr = com.openclient.gl.GL11.glGetInteger(com.openclient.gl.GL11.GL_PROJECTION_STACK_DEPTH);
        try {
            com.openclient.gl.GL11.glClear(com.openclient.gl.GL11.GL_DEPTH_BUFFER_BIT);
            com.openclient.gl.GlStateManager.matrixMode(com.openclient.gl.GL11.GL_PROJECTION);
            com.openclient.gl.GlStateManager.pushMatrix();
            com.openclient.gl.GlStateManager.loadIdentity();
            Project.gluPerspective(at != null ? 58f : 70f, at != null ? at[2] / (float) at[3] : mc.displayWidth / (float) Math.max(1, mc.displayHeight), 0.02f, 10f);
            com.openclient.gl.GlStateManager.matrixMode(com.openclient.gl.GL11.GL_MODELVIEW);
            com.openclient.gl.GlStateManager.pushMatrix();
            com.openclient.gl.GlStateManager.loadIdentity();
            if (at == null) com.openclient.gl.GlStateManager.translate(-0.25f, 0f, 0f);              // a bit to the left, away from the settings box
            com.openclient.gl.GlStateManager.enableTexture2D();
            if (Knives.isSaber()) Saber.drawScene(Saber.data(), mc.thePlayer);
            else if (Knives.isScythe()) Scythe.drawScene(Scythe.data(), mc.thePlayer);
            else if (Knives.isKarambit()) Karambit.drawScene(Karambit.data(), mc.thePlayer);
            else if (k == null) Katana.drawScene(Katana.data(), mc.thePlayer);
            else Knives.drawScene(k, pose, Registry.customSword.getF("size"), mc.thePlayer);
            com.openclient.gl.GlStateManager.popMatrix();
            com.openclient.gl.GlStateManager.matrixMode(com.openclient.gl.GL11.GL_PROJECTION);
            com.openclient.gl.GlStateManager.popMatrix();
            com.openclient.gl.GlStateManager.matrixMode(com.openclient.gl.GL11.GL_MODELVIEW);
            com.openclient.gl.GlStateManager.disableDepth();
            com.openclient.gl.GlStateManager.disableLighting();
            com.openclient.gl.GlStateManager.enableBlend();
        } catch (Throwable t) {
            Knives.logOnce("knife preview", t);
        } finally {
            // put both saved-position stacks back to how they were, even if something failed
            com.openclient.gl.GlStateManager.matrixMode(com.openclient.gl.GL11.GL_PROJECTION);
            for (int i = com.openclient.gl.GL11.glGetInteger(com.openclient.gl.GL11.GL_PROJECTION_STACK_DEPTH); i > pr && i > 1; i--) com.openclient.gl.GlStateManager.popMatrix();
            Knives.restoreStack(mv);
            com.openclient.gl.GlStateManager.disableDepth();
            com.openclient.gl.GlStateManager.disableLighting();
            com.openclient.gl.GlStateManager.enableBlend();
        }
    }

    private void button(int x, int y, int w, String t, boolean main, int mx, int my) {
        boolean hv = Ui.in(mx, my, x, y, w, 18);
        Ui.round(x, y, w, 18, 4, main ? (hv ? Ui.accentHot() : Ui.ACCENT) : (hv ? Theme.FIELD_HOT : Theme.FIELD));
        fontRendererObj.drawString(t, x + (w - fontRendererObj.getStringWidth(t)) / 2, y + 5, main ? 0xFFFFFFFF : Theme.TEXT);
    }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn != 0) return;
        layout();
        int y = py + 40, bw = (pw - 20 - 12) / 4;
        for (int i = 0; i < 4; i++) {
            if (Ui.in(mx, my, px + 10 + i * (bw + 4), y, bw, 18)) { mode = i; idleSince = 0L; clicksLeft = 0; nextClick = 0L; return; }
        }
        y += 40;
        int third = (pw - 28) / 3;
        Module m = Registry.customSword;
        for (int i = 0; i < KNIFE_NAMES.length; i++) {
            if (Ui.in(mx, my, px + 10 + (i % 3) * (third + 4), y + (i / 3) * 22, third, 18)) { m.setOpt(m.opt("knife"), i); idleSince = 0L; clicksLeft = 0; nextClick = 0L; return; }
        }
        y += 47;
        if (Knives.isScythe()) {
            if (Ui.in(mx, my, px + 10, y, pw - 20, 18)) {
                m.setOpt(m.opt("scytheskin"), (Scythe.skin() + 1) % Scythe.SKIN_NAMES.length);
                return;
            }
            y += 22;
        }
        if (Knives.perSword() && Ui.in(mx, my, px + 10, y, pw - 20, 18)) {
            Knives.previewSword = (Knives.previewSword + 1) % Knives.SWORDS.length;
            return;
        }
        if (Ui.in(mx, my, px + 10, py + ph - 28, pw - 20, 18)) mc.displayGuiScreen(parent);
    }

    @Override
    protected void keyTyped(char c, int k) throws IOException {
        if (k == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
    }
}
