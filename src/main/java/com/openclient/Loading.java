package com.openclient;

import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Puts the loading screens where Minecraft shows its dirt background: joining a server, opening a world, changing worlds. */
public class Loading {
    private static List<GuiButton> buttons = new ArrayList<GuiButton>();
    private static long started = 0, last = 0;
    private static float shown = 0f;
    private static boolean joining = false;

    static boolean on() { return Registry.loadScreen != null && Registry.loadScreen.isOn(); }

    /** Called every tick: makes sure Minecraft uses ours. */
    static void install(Minecraft mc) {
        Smooth.install(mc);
        if (mc.loadingScreen != null && !(mc.loadingScreen instanceof Screen)) mc.loadingScreen = new Screen(mc);
    }

    /** The bar never jumps back: it slides to where it should be. */
    private static float to(float goal) {
        long now = System.currentTimeMillis();
        if (now - last > 4000L) { started = now; shown = 0f; joining = false; LoadScreen.nextTip(); }
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        shown = Math.max(shown, shown + (goal - shown) * (1f - (float) Math.exp(-dt * 7f)));
        return shown;
    }

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post e) {
        if (!(e.gui instanceof GuiConnecting)) return;
        buttons = new ArrayList<GuiButton>(e.buttonList);
        if (on()) for (GuiButton b : buttons) { b.width = 74; b.height = 20; b.xPosition = e.gui.width - 84; b.yPosition = 10; }      // Cancel: out of the way, in the corner
    }

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Pre e) {
        boolean con = e.gui instanceof GuiConnecting, ter = e.gui instanceof GuiDownloadTerrain;
        if (!con && !ter) return;
        Smooth.drawn();
        if (!on()) return;
        Minecraft mc = Minecraft.getMinecraft();
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        try {
            float wait = (System.currentTimeMillis() - started) / 1000f, done;
            if (con) { done = to(0.6f * (1f - (float) Math.exp(-wait / 1.6f))); joining = true; }      // the server does not say how far it is, so this is a guess that slows down
            else done = to(1f);
            ServerData s = mc.getCurrentServerData();
            String title = con || joining ? "Joining " + (s == null || s.serverIP == null ? "the server" : s.serverIP) : mc.isSingleplayer() ? "Loading your world" : "Changing worlds";
            LoadScreen.paint(mc, e.gui.width, e.gui.height, done, title, "", Registry.loadScreen.getI("style"));
            if (con) for (GuiButton b : buttons) {
                boolean hot = e.mouseX >= b.xPosition && e.mouseX < b.xPosition + b.width && e.mouseY >= b.yPosition && e.mouseY < b.yPosition + b.height;
                Ui.round(b.xPosition, b.yPosition, b.width, b.height, 6, hot ? 0xE0232C4A : 0xB00A0F22);
                mc.fontRendererObj.drawString(b.displayString, b.xPosition + (b.width - mc.fontRendererObj.getStringWidth(b.displayString)) / 2f, b.yPosition + 6, 0xFFFFFFFF, true);
            }
            e.setCanceled(true);
        } catch (Throwable t) {
            Knives.logOnce("loading screen", t);
            Knives.restoreStack(depth);
        }
    }

    /** Opening a singleplayer world: Minecraft calls this while its server starts, outside the normal frames. */
    private static final class Screen extends LoadingScreenRenderer {
        private final Minecraft mc;
        private String title = "", line = "";
        private boolean broken = false;

        Screen(Minecraft mc) { super(mc); this.mc = mc; }

        private boolean mine() { return on() && !broken && mc.theWorld == null && Display.isCreated(); }

        @Override public void resetProgressAndMessage(String m) { if (mine()) { title = m; line = ""; frame(-1f); } else super.resetProgressAndMessage(m); }
        @Override public void displaySavingString(String m) { if (mine()) { title = m; line = ""; frame(-1f); } else super.displaySavingString(m); }

        @Override
        public void displayLoadingString(String m) {
            if (!mine()) { super.displayLoadingString(m); return; }
            line = m;
            IntegratedServer s = mc.getIntegratedServer();
            if (s == null || s.serverIsInRunLoop()) { frame(-1f); return; }
            long until = System.currentTimeMillis() + 5000L;
            while (!s.serverIsInRunLoop() && !s.isServerStopped() && System.currentTimeMillis() < until && !Display.isCloseRequested() && mine()) {      // moves smoothly until the world is there
                String u = s.getUserMessage();
                line = u == null ? "" : I18n.format(u) + (s.percentDone > 0 ? " (" + s.percentDone + "%)" : "");
                frame(0.9f * s.percentDone / 100f);
            }
        }

        @Override
        public void setLoadingProgress(int p) { if (mine()) { if (p >= 0) frame(p / 100f); } else super.setLoadingProgress(p); }

        private void frame(float goal) {
            try {
                ScaledResolution sr = new ScaledResolution(mc);
                int w = sr.getScaledWidth(), h = sr.getScaledHeight();
                boolean fb = OpenGlHelper.isFramebufferEnabled();
                if (fb) mc.getFramebuffer().bindFramebuffer(true);
                GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
                GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_COLOR_BUFFER_BIT);
                GlStateManager.matrixMode(GL11.GL_PROJECTION);
                GlStateManager.loadIdentity();
                GlStateManager.ortho(0, w, h, 0, 1000, 3000);
                GlStateManager.matrixMode(GL11.GL_MODELVIEW);
                GlStateManager.loadIdentity();
                GlStateManager.translate(0f, 0f, -2000f);
                boolean stop = title.toLowerCase().contains("stop") || title.toLowerCase().contains("sav");
                LoadScreen.paint(mc, w, h, goal < 0 ? to(shown) : to(goal), stop ? "Leaving the world" : "Loading your world", stop ? "" : line, Registry.loadScreen.getI("style"));
                if (fb) {
                    mc.getFramebuffer().unbindFramebuffer();
                    mc.getFramebuffer().framebufferRender(mc.displayWidth, mc.displayHeight);
                }
                mc.updateDisplay();
                Display.sync(60);
            } catch (Throwable t) {
                broken = true;                                    // back to Minecraft's own one
                Knives.logOnce("world loading screen", t);
            }
        }
    }
}
