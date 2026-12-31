package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.client.GuiIngameForge;
import org.lwjgl.input.Keyboard;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;

@Mod(modid = "openclient", name = "OpenClient", version = OpenClient.VERSION, acceptableRemoteVersions = "*")
public class OpenClient {
    public static final String VERSION = "3.9";
    /** Your Discord invite link. Leave it empty and every Discord button stays hidden. */
    public static final String DISCORD = "https://discord.gg/uQzRFDnJmD";
    public static long sessionStart = System.currentTimeMillis();
    public static boolean sneakToggled = false;
    public static boolean hitColorOk = false;   // true once our player renderer is installed

    static KeyBinding menuKey;
    private boolean menuWasDown = false;
    public static volatile boolean openMenuNext = false;

    // zoom / free look
    private boolean zoomHeld = false;
    private float zoomScroll = 1f;   // extra zoom from the mouse wheel while the zoom key is held
    private boolean freeLooking = false;
    private float lockYaw, lockPitch, camYaw, camPitch;

    // saved values so we can put things back
    private boolean fbActive = false, fovActive = false, hbActive = false;
    private float savedGamma, savedFov;
    private boolean sneakWasDown = false;
    private int lastHurt = 0;

    private boolean nickTabApplied = false;

    // cape
    private static boolean capeTried = false;
    /** true when you chose to wear your OptiFine cape: our custom cape then stays out of the way */
    static boolean optiCape = false;
    private static Field optiField = null, optiReload = null;
    private static boolean optiLooked = false;
    private static ResourceLocation capeLoc;
    private static int capeSerial = 0;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Settings.load();
        Wings.updateSettings();
        Theme.refresh();
        Ui.refreshAccent();
        Registry.init();
        if (Settings.fresh) {                                      // the very first start: everything off, small HUD, FPS boost
            PresetStore.firstStart();
        }
        else if (Settings.getStr("loadscreen.on", "").isEmpty()) Settings.set("loadscreen.on", true);      // you already played: show the new loading screen
        if (!Settings.getBool("ui.menu3", false)) {                // the new title screen: a painted sky, unless you had picked something yourself
            String th = Settings.getStr("menusky.theme", "");
            boolean own = Settings.getStr("menusky.c0", "").length() + Settings.getStr("menusky.c1", "").length() + Settings.getStr("menusky.c2", "").length() > 0;
            if (th.isEmpty() || th.equals("3") && !own) { Settings.set("menusky.theme", 13); Settings.set("menusky.on", true); }
            Settings.set("ui.menu3", true);
        }

        menuKey = new KeyBinding("Open OpenClient menu", Keyboard.KEY_RSHIFT, "OpenClient");
        try { org.lwjgl.opengl.Display.setTitle("OpenClient " + VERSION + " | Minecraft 1.8.9"); } catch (Throwable ignored) {}
        ClientRegistry.registerKeyBinding(menuKey);
        MinecraftForge.EVENT_BUS.register(new MediaHud.Clicks());

        // /openclient (or /oc) opens the menu (handled on your PC only, never sent to the server)
        net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(new net.minecraft.command.CommandBase() {
            public String getCommandName() { return "openclient"; }
            public java.util.List<String> getCommandAliases() { return java.util.Arrays.asList("oc"); }
            public String getCommandUsage(net.minecraft.command.ICommandSender s) { return "/openclient"; }
            public int getRequiredPermissionLevel() { return 0; }
            public boolean canCommandSenderUseCommand(net.minecraft.command.ICommandSender s) { return true; }
            public void processCommand(net.minecraft.command.ICommandSender s, String[] a) { openMenuNext = true; }
        });
        net.minecraftforge.client.ClientCommandHandler.instance.registerCommand(new net.minecraft.command.CommandBase() {
            public String getCommandName() { return "emote"; }
            public String getCommandUsage(net.minecraft.command.ICommandSender s) { return "/emote <name>   (" + Emotes.names() + ")"; }
            public int getRequiredPermissionLevel() { return 0; }
            public boolean canCommandSenderUseCommand(net.minecraft.command.ICommandSender s) { return true; }
            public void processCommand(net.minecraft.command.ICommandSender s, String[] a) {
                if (a.length == 0 || !Registry.emotes.isOn()) return;
                Emotes.reloadUser();
                String n = Emotes.find(a[0]);
                if (n != null) Emotes.playMine(n);
            }
        });
        Skins.fromLauncher();        // a skin you picked in the OpenClient Launcher
        LauncherCapes.start();       // the capes you own, and one you picked there
        MinecraftForge.EVENT_BUS.register(new InvBinds());
        DropGuard guard = new DropGuard();
        MinecraftForge.EVENT_BUS.register(guard);
        FMLCommonHandler.instance().bus().register(guard);         // Drop Protection
        MinecraftForge.EVENT_BUS.register(new CpsEvents());
        MinecraftForge.EVENT_BUS.register(new InvCenter());
        MinecraftForge.EVENT_BUS.register(new Hud());
        HandRender hand = new HandRender();
        MinecraftForge.EVENT_BUS.register(hand);
        FMLCommonHandler.instance().bus().register(hand);     // RenderTickEvent lives on this bus
        FMLCommonHandler.instance().bus().register(new TabPing());
        MinecraftForge.EVENT_BUS.register(new NameTags());
        FMLCommonHandler.instance().bus().register(new HurtCam());
        NewMods nm = new NewMods();
        MinecraftForge.EVENT_BUS.register(nm);
        FMLCommonHandler.instance().bus().register(nm);
        MinecraftForge.EVENT_BUS.register(new Ranks());
        RankHide rankHide = new RankHide();
        FMLCommonHandler.instance().bus().register(rankHide);
        MinecraftForge.EVENT_BUS.register(rankHide);
        Stars starsHandler = new Stars();
        FMLCommonHandler.instance().bus().register(starsHandler);
        MinecraftForge.EVENT_BUS.register(starsHandler);
        MiscMods miscMods = new MiscMods();
        FMLCommonHandler.instance().bus().register(miscMods);
        MinecraftForge.EVENT_BUS.register(miscMods);
        MinecraftForge.EVENT_BUS.register(new GhostFloat());
        Cosmetics cosmetics = new Cosmetics();
        MinecraftForge.EVENT_BUS.register(cosmetics);
        MinecraftForge.EVENT_BUS.register(new Auras());
        MinecraftForge.EVENT_BUS.register(new Loading());
        FMLCommonHandler.instance().bus().register(cosmetics);
        FMLCommonHandler.instance().bus().register(new Outfits());
        GlassHud glass = new GlassHud();
        MinecraftForge.EVENT_BUS.register(glass);
        FMLCommonHandler.instance().bus().register(glass);
        MoreFx moreFx = new MoreFx();
        MinecraftForge.EVENT_BUS.register(moreFx);
        FMLCommonHandler.instance().bus().register(moreFx);
        MinecraftForge.EVENT_BUS.register(new Fade());
        BlockGlow blockGlow = new BlockGlow();
        MinecraftForge.EVENT_BUS.register(blockGlow);
        FMLCommonHandler.instance().bus().register(blockGlow);
        ShotTrails shotTrails = new ShotTrails();
        MinecraftForge.EVENT_BUS.register(shotTrails);
        FMLCommonHandler.instance().bus().register(shotTrails);
        KillFx killFx = new KillFx();
        MinecraftForge.EVENT_BUS.register(killFx);
        FMLCommonHandler.instance().bus().register(killFx);
        SpawnFx spawnFx = new SpawnFx();
        MinecraftForge.EVENT_BUS.register(spawnFx);
        FMLCommonHandler.instance().bus().register(spawnFx);
        MinecraftForge.EVENT_BUS.register(new PauseHooks());
        MinecraftForge.EVENT_BUS.register(new FolderButtons());
        MinecraftForge.EVENT_BUS.register(new Render3D());
        MinecraftForge.EVENT_BUS.register(new PostFx());
        MinecraftForge.EVENT_BUS.register(new CelestialWeather());
        MinecraftForge.EVENT_BUS.register(new ChatCopy());
        MinecraftForge.EVENT_BUS.register(new HandView());
        SmoothScore smooth = new SmoothScore();
        MinecraftForge.EVENT_BUS.register(smooth);
        FMLCommonHandler.instance().bus().register(smooth);
        AutoTune autoTune = new AutoTune();
        MinecraftForge.EVENT_BUS.register(autoTune);
        FMLCommonHandler.instance().bus().register(autoTune);
        Extras extras = new Extras();
        MinecraftForge.EVENT_BUS.register(extras);
        FMLCommonHandler.instance().bus().register(extras);
        GameEvents gameEvents = new GameEvents();
        MinecraftForge.EVENT_BUS.register(gameEvents);
        FMLCommonHandler.instance().bus().register(gameEvents);
        MinecraftForge.EVENT_BUS.register(this);
        // in 1.8.9 tick events are on the FML bus
        FMLCommonHandler.instance().bus().register(this);
        FMLCommonHandler.instance().bus().register(new MenuFps());
        FMLCommonHandler.instance().bus().register(new FreshAim());
        FMLCommonHandler.instance().bus().register(new TikTok());
        PerfBoost perf = new PerfBoost();
        MinecraftForge.EVENT_BUS.register(perf);
        FMLCommonHandler.instance().bus().register(perf);
        QolMods qol = new QolMods();
        MinecraftForge.EVENT_BUS.register(qol);
        FMLCommonHandler.instance().bus().register(qol);
        DiscordRpc.start();
    }

    // ---------------- title screen ----------------
    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent e) {
        if (e.gui instanceof GuiMainMenu) {
            e.gui = Settings.getBool("ui.setup", false) ? new SetupScreen() : OpenMainMenu.make();
        } else if (e.gui != null && e.gui.getClass() == net.minecraft.client.gui.GuiIngameMenu.class) {
            if (PauseScreen.vanillaOnce) PauseScreen.vanillaOnce = false;        // Minecraft's own one, once
            else if (org.lwjgl.input.Keyboard.isKeyDown(org.lwjgl.input.Keyboard.KEY_LSHIFT) || org.lwjgl.input.Keyboard.isKeyDown(org.lwjgl.input.Keyboard.KEY_RSHIFT)) { /* Shift + Esc: Minecraft's own menu */ }
            else if (Registry.pauseMenu != null && Registry.pauseMenu.isOn() || GlassHud.on("pause")) e.gui = new PauseScreen();
        }
    }

    // ---------------- every game tick ----------------
    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        Settings.autoSaveTick();
        Loading.install(mc);

        // open the menu: Right Shift (checked two ways so servers/other mods can't swallow it) or /openclient
        boolean menuDown = menuKey.getKeyCode() > 0 && Keyboard.isKeyDown(menuKey.getKeyCode());
        boolean menuPressed = menuKey.isPressed() || (menuDown && !menuWasDown);
        menuWasDown = menuDown;
        if ((menuPressed || openMenuNext) && mc.currentScreen == null) {
            openMenuNext = false;
            mc.displayGuiScreen(new ModMenu());
        }
        if (mc.thePlayer == null || mc.theWorld == null) return;
        GameSettings gs = mc.gameSettings;

        // hide the vanilla scoreboard when ours is on
        GuiIngameForge.renderObjective = !Registry.scoreboard.isOn();

        // ----- toggle sneak -----
        int sneakKey = gs.keyBindSneak.getKeyCode();
        if (Registry.toggleSneak.isOn() && (mc.currentScreen == null || mc.currentScreen instanceof EmoteScreen) && sneakKey > 0) {
            boolean down = Keyboard.isKeyDown(sneakKey);
            if (down && !sneakWasDown) sneakToggled = !sneakToggled;
            sneakWasDown = down;
            KeyBinding.setKeyBindState(sneakKey, sneakToggled || down);
        } else if (sneakToggled) {
            sneakToggled = false;
            if (sneakKey > 0) KeyBinding.setKeyBindState(sneakKey, false);
        }

        // ----- emotes -----
        EmoteScreen.tick(mc);
        Emotes.tick();
        try { Knives.tick(); } catch (Throwable ignored) {}
        if (Keys.pressed("emote", Registry.emotes.getI("emotekey")) && mc.currentScreen == null && Registry.emotes.isOn() && Registry.emotes.getB("wheel")) mc.displayGuiScreen(new EmoteScreen());

        // ----- media keys -----
        if (Registry.mediaHud.isOn()) {
            if (mc.currentScreen == null && Keys.pressed("kp", Registry.mediaHud.getI("kplay"))) MediaPlayer.send("toggle");
            if (mc.currentScreen == null && Keys.pressed("kn", Registry.mediaHud.getI("knext"))) MediaPlayer.send("next");
            if (mc.currentScreen == null && Keys.pressed("kv", Registry.mediaHud.getI("kprev"))) MediaPlayer.send("prev");
        }

        // ----- toggle sprint -----
        int sprintKey = gs.keyBindSprint.getKeyCode();
        if (Registry.toggleSprint.isOn() && (mc.currentScreen == null || mc.currentScreen instanceof EmoteScreen) && sprintKey > 0) {
            boolean physical = Keyboard.isKeyDown(sprintKey);
            KeyBinding.setKeyBindState(sprintKey, physical || (gs.keyBindForward.isKeyDown() && !mc.thePlayer.isSneaking()));
        }

        // ----- zoom -----
        zoomHeld = Registry.zoom.isOn() && mc.currentScreen == null && Keys.down(Registry.zoom.getI("key"));
        if (!zoomHeld) zoomScroll = 1f;

        // ----- free look -----
        boolean emoteCam = Emotes.camera();                          // while you emote the camera is free too
        boolean held = emoteCam || Registry.freeLook.isOn() && mc.currentScreen == null && Keys.down(Registry.freeLook.getI("key"));
        if (freeLooking && flEmote != emoteCam) held = false;         // from one to the other: put everything back first
        if (held && !freeLooking) {
            flEmote = emoteCam;
            lockYaw = mc.thePlayer.rotationYaw;
            lockPitch = mc.thePlayer.rotationPitch;
            camYaw = lockYaw;
            camPitch = lockPitch;
            freeLooking = true;
        } else if (!held && freeLooking) {
            freeLooking = false;
        }

        // ----- break block progress -----
        Elements2.breakProgress = mc.gameSettings.keyBindAttack.isKeyDown() && mc.currentScreen == null
                ? Elements2.readBreak(mc) : 0f;
        Elements2.trackBreak(mc);

        // ----- jump reset tracking -----
        trackJumpReset(mc);

        // ----- swap in our player renderer (for hit color) -----
        installRenderer(mc);

        // ----- fullbright -----
        if (Registry.fullbright.isOn()) {
            if (!fbActive) { savedGamma = gs.gammaSetting; fbActive = true; }
            gs.gammaSetting = 100f;
        } else if (fbActive) {
            gs.gammaSetting = savedGamma;
            fbActive = false;
        }

        // ----- FOV changer -----
        if (Registry.fov.isOn()) {
            if (!fovActive) { savedFov = gs.fovSetting; fovActive = true; }
            gs.fovSetting = Registry.fov.getF("fov");
        } else if (fovActive) {
            gs.fovSetting = savedFov;
            fovActive = false;
        }

        // ----- time changer (only changes what YOU see) -----
        if (Registry.timeChanger.isOn()) {
            mc.theWorld.setWorldTime(Registry.TIME_TICKS[Registry.timeChanger.getI("time")]);
        }

        // ----- hitboxes: we draw our own white boxes (Render3D); make sure the vanilla debug boxes are off -----
        if (hbActive) {
            mc.getRenderManager().setDebugBoundingBox(false);
            hbActive = false;
        }

        // ----- combo reset when you get hit -----
        int hurt = mc.thePlayer.hurtTime;
        if (hurt > lastHurt && hurt > 0) Elements.combo = 0;
        lastHurt = hurt;
        if (Elements.combo > 0 && System.currentTimeMillis() - Elements.lastHit > 3000L) Elements.combo = 0;

        // ----- nickname in the tab list -----
        updateNickTab(mc);

        // ----- cape -----
        updateCape(mc);
        Skins.tick(mc);
        CooldownHud.tick(mc);
    }

    // ---------------- jump reset ----------------
    private int jrWatch = -1;        // ticks left to watch for a jump after being hit
    private boolean jrJumped = false;
    private double jrLastY = 0;

    private void trackJumpReset(Minecraft mc) {
        EntityPlayerSP p = mc.thePlayer;
        // lastHurt is updated later in the tick, so compare here
        if (p.hurtTime > lastHurt && p.hurtTime > 0) {
            jrWatch = 6;
            jrJumped = false;
        }
        if (jrWatch >= 0) {
            if (p.motionY > 0.3 && !p.onGround && p.posY > jrLastY) jrJumped = true;
            jrWatch--;
            if (jrWatch < 0) {
                Elements2.jumpTotal++;
                if (jrJumped) {
                    Elements2.jumpHits++;
                    Elements2.jumpResult = "\u00a7aHit";
                } else {
                    Elements2.jumpResult = "\u00a7cMiss";
                }
            }
        }
        jrLastY = p.posY;
    }

    // ---------------- hit color renderer ----------------
    private boolean rendererSwapped = false;

    @SuppressWarnings("unchecked")
    private void installRenderer(Minecraft mc) {
        if (rendererSwapped) return;
        try {
            java.util.Map<String, net.minecraft.client.renderer.entity.RenderPlayer> map =
                    (java.util.Map<String, net.minecraft.client.renderer.entity.RenderPlayer>)
                    net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                            net.minecraft.client.renderer.entity.RenderManager.class, mc.getRenderManager(),
                            "skinMap", "field_178636_l");
            map.put("default", new OpenRenderPlayer(mc.getRenderManager(), false));
            map.put("slim", new OpenRenderPlayer(mc.getRenderManager(), true));
            hitColorOk = true;
        } catch (Throwable t) {
            // hit color just won't work; everything else is fine
        }
        try {
            java.util.Map<Class<?>, net.minecraft.client.renderer.entity.Render> em =
                    (java.util.Map<Class<?>, net.minecraft.client.renderer.entity.Render>)
                    net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                            net.minecraft.client.renderer.entity.RenderManager.class, mc.getRenderManager(),
                            "entityRenderMap", "field_78729_o");
            em.put(net.minecraft.entity.item.EntityItem.class, new OpenRenderItem(mc.getRenderManager(), mc.getRenderItem()));
        } catch (Throwable t) {
            System.out.println("[OpenClient] item physics could not be installed: " + t);
        }
        rendererSwapped = true;
    }

    // ---------------- combo + reach ----------------
    /**
     * True when the player you hit is on your team: the same scoreboard team (how Hypixel colors names),
     * the same name color, or the same color leather armor (Bed Wars teams).
     */
    static boolean teammate(Minecraft mc, EntityLivingBase t) {
        if (!(t instanceof net.minecraft.entity.player.EntityPlayer) || mc.thePlayer == null) return false;
        try {
            if (mc.thePlayer.isOnSameTeam(t)) return true;
            net.minecraft.scoreboard.ScorePlayerTeam a = (net.minecraft.scoreboard.ScorePlayerTeam) mc.thePlayer.getTeam();
            net.minecraft.scoreboard.ScorePlayerTeam b = (net.minecraft.scoreboard.ScorePlayerTeam) t.getTeam();
            if (a != null && b != null) {
                char ca = lastColor(a.getColorPrefix()), cb = lastColor(b.getColorPrefix());
                if (ca != 0 && ca == cb && ca != 'f' && ca != '7') return true;   // white / gray = no team color
            }
            int am = armorColor(mc.thePlayer), bm = armorColor(t);
            if (am != -1 && am != 10511680 && am == bm) return true;   // 10511680 = plain undyed leather
        } catch (Throwable ignored) {}
        return false;
    }

    private static char lastColor(String s) {
        char c = 0;
        if (s == null) return 0;
        for (int i = 0; i + 1 < s.length(); i++) {
            if (s.charAt(i) == '\u00a7') {
                char k = Character.toLowerCase(s.charAt(i + 1));
                if ((k >= '0' && k <= '9') || (k >= 'a' && k <= 'f')) c = k;
            }
        }
        return c;
    }

    /** The color of leather armor (chestplate, else helmet, leggings, boots), or -1. */
    private static int armorColor(EntityLivingBase e) {
        for (int slot : new int[]{3, 4, 2, 1}) {
            net.minecraft.item.ItemStack st = e.getEquipmentInSlot(slot);
            if (st != null && st.getItem() instanceof net.minecraft.item.ItemArmor) {
                net.minecraft.item.ItemArmor ar = (net.minecraft.item.ItemArmor) st.getItem();
                if (ar.getArmorMaterial() == net.minecraft.item.ItemArmor.ArmorMaterial.LEATHER) return ar.getColor(st);
            }
        }
        return -1;
    }
    @SubscribeEvent
    public void onAttack(AttackEntityEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.entityPlayer != mc.thePlayer || !(e.target instanceof EntityLivingBase)) return;
        if (teammate(mc, (EntityLivingBase) e.target)) return;    // hitting a teammate is not part of a combo
        Elements.combo++;
        Elements.lastHit = System.currentTimeMillis();
        GameEvents.onHit(mc);
        if (mc.objectMouseOver != null
                && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && mc.objectMouseOver.hitVec != null) {
            Elements.reach = mc.objectMouseOver.hitVec.distanceTo(mc.thePlayer.getPositionEyes(1.0F));
        }
    }


    // ---------------- smooth zoom + smooth sneak (each frame) ----------------
    public static int frameNo = 0;
    private float zoomLn = 0f, zoomP = 0f, sneakCur = 0f;
    private long lastRenderNs = 0L;
    private boolean fovApplied = false, camApplied = false;
    private float fovSaved;
    private double sY, sPrevY, sLastY;
    private Entity camEntity;

    // F5 like Lunar: the head follows the mouse on every frame, the body glides after it (own smoothing, vanilla's 20/s stepping ignored)
    private float bodyYaw = Float.NaN;
    private long bodyLast = 0L;

    @SubscribeEvent
    public void onRenderBody(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        frameNo++;
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.client.entity.EntityPlayerSP p = mc.thePlayer;
        if (p == null || mc.theWorld == null || Registry.smoothF5 == null || !Registry.smoothF5.isOn() || freeLooking || mc.gameSettings.thirdPersonView == 0
                || mc.currentScreen != null || p.isRiding() || p.isPlayerSleeping()) {
            bodyYaw = Float.NaN;
            return;
        }
        long now = System.nanoTime();
        float dt = bodyLast == 0L ? 0.016f : Math.min(0.1f, (now - bodyLast) / 1.0e9f);
        bodyLast = now;
        float head = p.rotationYaw;
        p.rotationYawHead = head;
        p.prevRotationYawHead = head;
        if (Float.isNaN(bodyYaw)) bodyYaw = p.renderYawOffset;
        boolean moving = Math.abs(p.moveForward) > 0.01f || Math.abs(p.moveStrafing) > 0.01f
                || p.motionX * p.motionX + p.motionZ * p.motionZ > 0.0004;
        float target = bodyYaw;
        float diff = MathHelper.wrapAngleTo180_float(head - bodyYaw);
        if (moving) target = head;
        else target = head;
        float k = 1f - (float) Math.exp(-dt * (moving ? Registry.smoothF5.getF("speed") * 1.2f : Registry.smoothF5.getF("speed") * 0.8f));
        bodyYaw += MathHelper.wrapAngleTo180_float(target - bodyYaw) * k;
        float after = MathHelper.wrapAngleTo180_float(head - bodyYaw);
        if (Math.abs(after) > 75f) bodyYaw = head - (after > 0 ? 75f : -75f);
        p.renderYawOffset = bodyYaw;
        p.prevRenderYawOffset = bodyYaw;
    }

    @SubscribeEvent
    public void onRenderSmooth(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase == TickEvent.Phase.END) {
            if (fovApplied) { mc.gameSettings.fovSetting = fovSaved; fovApplied = false; }
            if (camApplied && camEntity != null) {
                camEntity.posY = sY; camEntity.prevPosY = sPrevY; camEntity.lastTickPosY = sLastY;
            }
            camApplied = false;
            camEntity = null;
            return;
        }
        long now = System.nanoTime();
        float dt = lastRenderNs == 0L ? 0.016f : Math.min(0.1f, (now - lastRenderNs) / 1.0e9f);
        lastRenderNs = now;
        try {
            Module z = Registry.zoom;
            // the zoom key is checked every frame and the zoom is put straight on the FOV, so it works even when
            // another mod (like OptiFine) changes how Minecraft works out the FOV
            boolean held = z != null && z.isOn() && mc.thePlayer != null && mc.currentScreen == null && Keys.down(z.getI("key"));
            zoomHeld = held;
            if (!held) zoomScroll = 1f;
            if (z != null && z.isOn() && mc.thePlayer != null) {
                float target = held ? (float) Math.log(Math.max(1f, z.getF("amount") * zoomScroll)) : 0f;
                if (z.getB("smooth")) {
                    // glides in and out
                    float k = 1f - (float) Math.exp(-dt * Math.max(0.5f, z.getF("speed")));
                    zoomLn += (target - zoomLn) * k;
                    if (Math.abs(target - zoomLn) < 0.002f) zoomLn = target;
                } else {
                    zoomLn = target;   // instant
                }
                if (zoomLn > 0.003f) {
                    fovSaved = mc.gameSettings.fovSetting;
                    mc.gameSettings.fovSetting = fovSaved / (float) Math.exp(zoomLn);
                    fovApplied = true;
                }
            } else {
                zoomLn = 0f; zoomP = 0f;
            }
        } catch (Throwable t) {
            fovApplied = false;
        }
        try {
            Module s = Registry.smoothSneak;
            Entity v = mc.getRenderViewEntity();
            if (s != null && s.isOn() && mc.thePlayer != null && v == mc.thePlayer && mc.gameSettings.thirdPersonView == 0 && !mc.thePlayer.isPlayerSleeping()) {
                float target = mc.thePlayer.isSneaking() ? 1f : 0f;
                float k = 1f - (float) Math.exp(-dt * Math.max(3f, s.getF("speed")));
                sneakCur += (target - sneakCur) * k;
                if (Math.abs(target - sneakCur) < 0.003f) sneakCur = target;
                double dy = 0.08 * (target - sneakCur);   // the game already moved the camera the whole way; this puts back the part that has not glided yet
                if (dy != 0.0) {
                    camEntity = v;
                    sY = v.posY; sPrevY = v.prevPosY; sLastY = v.lastTickPosY;
                    v.posY += dy; v.prevPosY += dy; v.lastTickPosY += dy;
                    camApplied = true;
                }
            } else if (mc.thePlayer != null) {
                sneakCur = mc.thePlayer.isSneaking() ? 1f : 0f;
            }
        } catch (Throwable t) {
            camApplied = false;
        }
    }

    // ---------------- zoom ----------------
    @SubscribeEvent
    public void onFov(FOVUpdateEvent e) {
        if (Registry.fov.isOn() && Registry.fov.getB("nodyn")) e.newfov = 1.0f;
    }

    /** While zooming, the mouse wheel zooms in and out (instead of changing your hotbar slot). */
    @SubscribeEvent
    public void onMouse(net.minecraftforge.client.event.MouseEvent e) {
        if (!zoomHeld || e.dwheel == 0 || !Registry.zoom.getB("scroll")) return;
        float amount = Math.max(1f, Registry.zoom.getF("amount"));
        float next = zoomScroll * (e.dwheel > 0 ? 1.25f : 0.8f);
        zoomScroll = Math.max(1.1f / amount, Math.min(50f / amount, next));
        e.setCanceled(true);
    }

    // ---------------- free look camera ----------------
    // While you hold the key the real body direction stays locked. Right before each frame we hand the
    // player the "camera" direction (so mouse movement turns the camera), and right after the frame we
    // put the locked body direction back.
    private boolean flSwapped = false;
    private int flSavedPersp = 0;
    private boolean flEmote = false, flView = false;     // flEmote: free because you emote; flView: free look changed the view

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.thePlayer;
        if (e.phase == TickEvent.Phase.START) {
            // the server re-sends the real time about once a second; set ours again before every frame so the sky never flashes
            if (mc.theWorld != null && Registry.timeChanger.isOn())
                mc.theWorld.setWorldTime(Registry.TIME_TICKS[Registry.timeChanger.getI("time")]);
            if (!freeLooking || p == null) return;
            if (!flSwapped) {
                flView = !flEmote;                                   // an emote picks its own view
                if (flView) {
                    flSavedPersp = mc.gameSettings.thirdPersonView;
                    mc.gameSettings.thirdPersonView = Registry.freeLook.getI("persp");
                }
            } else {                                                 // the server turned you (a teleport): keep that
                lockYaw = p.rotationYaw;
                lockPitch = p.rotationPitch;
            }
            p.rotationYaw = p.prevRotationYaw = camYaw;
            p.rotationPitch = p.prevRotationPitch = camPitch;
            flSwapped = true;
        } else if (flSwapped && p != null) {
            if (flPosed) flUnpose(p);
            camYaw = p.rotationYaw;
            camPitch = MathHelper.clamp_float(p.rotationPitch, -90f, 90f);
            p.rotationYaw = p.prevRotationYaw = lockYaw;
            p.rotationPitch = p.prevRotationPitch = lockPitch;
            if (!freeLooking) {
                if (flView) mc.gameSettings.thirdPersonView = flSavedPersp;
                flSwapped = false;
            }
        }
    }

    // The camera borrows your look direction, so your character would nod along with it. While he is being drawn he
    // gets his own direction back: the camera moves, he doesn't.
    private boolean flPosed = false;
    private float flYaw, flPitch, flHead, flPrevHead;

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.HIGHEST)
    public void onFreeLookPose(net.minecraftforge.client.event.RenderPlayerEvent.Pre e) {
        EntityPlayerSP p = Minecraft.getMinecraft().thePlayer;
        if (!flSwapped || flPosed || p == null || e.entityPlayer != p) return;
        flYaw = p.rotationYaw; flPitch = p.rotationPitch; flHead = p.rotationYawHead; flPrevHead = p.prevRotationYawHead;
        p.rotationYaw = p.prevRotationYaw = p.rotationYawHead = p.prevRotationYawHead = lockYaw;
        p.rotationPitch = p.prevRotationPitch = lockPitch;
        flPosed = true;
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void onFreeLookPosed(net.minecraftforge.client.event.RenderPlayerEvent.Post e) {
        if (flPosed && e.entityPlayer == Minecraft.getMinecraft().thePlayer) flUnpose(Minecraft.getMinecraft().thePlayer);
    }

    private void flUnpose(EntityPlayerSP p) {
        p.rotationYaw = p.prevRotationYaw = flYaw;
        p.rotationPitch = p.prevRotationPitch = flPitch;
        p.rotationYawHead = flHead;
        p.prevRotationYawHead = flPrevHead;
        flPosed = false;
    }

    // ---------------- fog tint ----------------
    @SubscribeEvent
    public void onFog(EntityViewRenderEvent.FogColors e) {
        if (!Registry.fog.isOn()) { SkyHook.fog(e); return; }
        int c = Registry.fog.color("color");
        e.red = ((c >> 16) & 255) / 255f;
        e.green = ((c >> 8) & 255) / 255f;
        e.blue = (c & 255) / 255f;
    }

    // ---------------- nickname (client-side only) ----------------
    private static IChatComponent swap(IChatComponent c, String from, String to) {
        IChatComponent out = null;
        if (c instanceof ChatComponentText) {
            out = new ChatComponentText(((ChatComponentText) c).getChatComponentText_TextValue().replace(from, to));
        } else if (c instanceof ChatComponentTranslation) {
            ChatComponentTranslation t = (ChatComponentTranslation) c;
            Object[] args = t.getFormatArgs();
            Object[] fixed = new Object[args.length];
            for (int i = 0; i < args.length; i++) {
                Object a = args[i];
                if (a instanceof IChatComponent) fixed[i] = swap((IChatComponent) a, from, to);
                else if (a instanceof String) fixed[i] = ((String) a).replace(from, to);
                else fixed[i] = a;
            }
            out = new ChatComponentTranslation(t.getKey(), fixed);
        }
        if (out == null) return c;
        out.setChatStyle(c.getChatStyle().createShallowCopy());
        for (Object sib : c.getSiblings()) out.appendSibling(swap((IChatComponent) sib, from, to));
        return out;
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        String nick = Registry.nick();
        if (nick == null || e.message == null) return;
        String real = Minecraft.getMinecraft().getSession().getUsername();
        if (real == null || real.length() == 0) return;
        e.message = swap(e.message, real, nick);
    }

    @SubscribeEvent
    public void onNameFormat(PlayerEvent.NameFormat e) {
        String nick = Registry.nick();
        if (nick != null && e.entityPlayer == Minecraft.getMinecraft().thePlayer) {
            e.displayname = nick;
        }
    }

    private void updateNickTab(Minecraft mc) {
        if (mc.getNetHandler() == null) return;
        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        if (info == null) return;
        String nick = Registry.nick();
        if (nick != null || SelfName.active()) {
            String real = mc.getSession().getUsername();
            SelfName.setTab(info, SelfName.applyTab(SelfName.tabBase(info, real), real, nick != null ? nick : real, true));
            nickTabApplied = true;
        } else if (nickTabApplied) {
            SelfName.clearTab(info);
            nickTabApplied = false;
        }
    }

    // ---------------- cape chooser (works inside the game) ----------------
    public static void chooseCape() {
        new Thread(new Runnable() {
            public void run() {
                try {
                    javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {}
                javax.swing.JFileChooser fc = new javax.swing.JFileChooser();
                fc.setDialogTitle("Choose a cape (any picture or GIF works)");
                fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Pictures and GIFs", "png", "jpg", "jpeg", "gif"));
                if (fc.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
                    final File f = fc.getSelectedFile();
                    Minecraft.getMinecraft().addScheduledTask(new Runnable() {
                        public void run() { CapePresets.addMine(f); }
                    });
                }
            }
        }).start();
    }

    public static void applyAnimCape(File f) {
        optiCape = false;
        ensureCapePart();
        Minecraft mc = Minecraft.getMinecraft();
        String err = AnimCape.load(f);
        if (err != null) { Registry.cape.note = err; return; }
        OwnCapes.saved().delete();
        try {
            File dir = new File(mc.mcDataDir, "openclient");
            dir.mkdirs();
            new File(dir, "cape_anim.gif").delete();
            new File(dir, "cape_anim.png").delete();
            String ext = f.getName().toLowerCase().endsWith(".gif") ? "gif" : "png";
            java.nio.file.Files.copy(f.toPath(), new File(dir, "cape_anim." + ext).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            new File(dir, "cape.png").delete();
        } catch (Exception ignored) {}
        capeLoc = AnimCape.location();
        capeTried = true;
        Registry.cape.note = "Animated cape set: " + f.getName();
    }

    /** One of OpenClient's own moving capes. */
    static void applyOwnCape(String file) {
        optiCape = false;
        ensureCapePart();
        if (!ownCape(file)) { Registry.cape.note = "Could not load that cape."; return; }
        try {
            File dir = new File(Minecraft.getMinecraft().mcDataDir, "openclient");
            dir.mkdirs();
            for (String n : new String[]{"cape.png", "cape_anim.gif", "cape_anim.png"}) new File(dir, n).delete();
            java.nio.file.Files.write(OwnCapes.saved().toPath(), file.getBytes("UTF-8"));
        } catch (Exception ignored) {}
        capeTried = true;
        Registry.cape.note = "Moving cape on.";
    }

    private static boolean ownCape(String file) {
        try {
            java.util.List<BufferedImage> l = OwnCapes.frames(file);
            java.util.List<Long> d = new java.util.ArrayList<Long>();
            for (int i = 0; i < l.size(); i++) d.add(Long.valueOf(100L));
            if (l.isEmpty() || AnimCape.use(l, d) != null) return false;
            capeLoc = AnimCape.location();
            return true;
        } catch (Throwable t) { return false; }
    }

    public static void applyCapeFile(File f) {
        optiCape = false;
        ensureCapePart();
        Minecraft mc = Minecraft.getMinecraft();
        try {
            BufferedImage img = ImageIO.read(f);
            if (img == null) {
                Registry.cape.note = "That file is not an image.";
                return;
            }
            boolean fitted = false;
            if (!CapeTools.isCapeShape(img)) {      // any picture: the client fits it onto the cape
                img = CapeTools.autoFit(img, 4);
                fitted = true;
            }
            File dir = new File(mc.mcDataDir, "openclient");
            dir.mkdirs();
            ImageIO.write(img, "png", new File(dir, "cape.png"));
            OwnCapes.saved().delete();
            AnimCape.clear();
            new File(dir, "cape_anim.gif").delete();
            new File(dir, "cape_anim.png").delete();
            capeSerial++;
            capeLoc = mc.getTextureManager().getDynamicTextureLocation("occape" + capeSerial, new DynamicTexture(img));
            capeTried = true;
            Registry.cape.note = "Cape set: " + f.getName() + (fitted ? " (fitted onto the cape for you)" : "");
        } catch (Exception e) {
            Registry.cape.note = "Could not load that file.";
        }
    }

    public static void removeCape() {
        Minecraft mc = Minecraft.getMinecraft();
        OwnCapes.saved().delete();
        new File(mc.mcDataDir, "openclient/cape.png").delete();
        new File(mc.mcDataDir, "openclient/cape_anim.gif").delete();
        new File(mc.mcDataDir, "openclient/cape_anim.png").delete();
        AnimCape.clear();
        capeLoc = null;
        capeTried = true;
        if (mc.thePlayer != null && mc.getNetHandler() != null) {
            NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
            if (info != null) setCape(info, null);
        }
        Registry.cape.note = "Cape removed. Rejoin the server to get your normal cape back.";
    }

    // ---------------- cape (client-side only) ----------------
    private static boolean capePartChecked = false;

    /** The "Cape" switch in Skin Customization hides every cape when it is off. Turn it on (once per start, and when you pick a cape). */
    static void ensureCapePart() {
        try {
            net.minecraft.client.settings.GameSettings gs = Minecraft.getMinecraft().gameSettings;
            if (gs != null && !gs.getModelParts().contains(net.minecraft.entity.player.EnumPlayerModelParts.CAPE)) {
                gs.setModelPartEnabled(net.minecraft.entity.player.EnumPlayerModelParts.CAPE, true);
                gs.saveOptions();
            }
        } catch (Throwable ignored) {}
    }

    private void updateCape(Minecraft mc) {
        if (!capePartChecked) { capePartChecked = true; ensureCapePart(); }
        if (optiCape || !Registry.cape.isOn()) return;
        AnimCape.tick();
        loadSavedCape(mc);
        if (capeLoc == null) return;
        if (capeLoc.equals(mc.thePlayer.getLocationCape())) return;
        setOptiCape(mc.thePlayer, capeLoc);          // OptiFine keeps its own cape on the player and it wins over the tab-list one
        if (capeLoc.equals(mc.thePlayer.getLocationCape())) return;
        if (mc.getNetHandler() == null) return;
        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        if (info != null) setCape(info, capeLoc);
        NetworkPlayerInfo own = ownInfo(mc.thePlayer);          // servers can send you to the tab list again; the player keeps the old entry, and that one is drawn
        if (own != null && own != info) setCape(own, capeLoc);
    }

    private static Field infoField = null;
    private static boolean infoLooked = false;

    private static NetworkPlayerInfo ownInfo(net.minecraft.client.entity.AbstractClientPlayer p) {
        if (!infoLooked) {
            infoLooked = true;
            for (Field f : net.minecraft.client.entity.AbstractClientPlayer.class.getDeclaredFields()) if (f.getType() == NetworkPlayerInfo.class) { f.setAccessible(true); infoField = f; break; }
        }
        try { return infoField == null ? null : (NetworkPlayerInfo) infoField.get(p); } catch (Throwable t) { return null; }
    }

    private static void findOpti() {
        if (optiLooked) return;
        optiLooked = true;
        try {
            optiField = net.minecraft.client.entity.AbstractClientPlayer.class.getDeclaredField("locationOfCape");
            optiField.setAccessible(true);
        } catch (Throwable t) { optiField = null; }
        try {
            optiReload = net.minecraft.client.entity.AbstractClientPlayer.class.getDeclaredField("reloadCapeTimeMs");
            optiReload.setAccessible(true);
        } catch (Throwable t) { optiReload = null; }
    }

    /** Puts a cape on the player itself (this is where OptiFine keeps its cape). Does nothing when OptiFine is not installed. */
    static void setOptiCape(net.minecraft.client.entity.AbstractClientPlayer p, ResourceLocation loc) {
        findOpti();
        if (optiField == null || p == null) return;
        try { optiField.set(p, loc); } catch (Throwable ignored) {}
    }

    /** "OptiFine cape": stop wearing the custom cape and get the OptiFine one back right now. */
    public static String useOptiFineCape() {
        Minecraft mc = Minecraft.getMinecraft();
        findOpti();
        if (optiField == null) return "OptiFine is not installed, so there is no OptiFine cape to bring back.";
        removeCape();
        optiCape = true;
        if (mc.thePlayer != null) {
            setOptiCape(mc.thePlayer, null);
            try { if (optiReload != null) optiReload.setLong(mc.thePlayer, 1L); } catch (Throwable ignored) {}   // OptiFine downloads its cape again by itself
            try {
                Class<?> cu = Class.forName("net.optifine.player.CapeUtils");
                try { cu.getMethod("reloadCape", net.minecraft.client.entity.AbstractClientPlayer.class).invoke(null, mc.thePlayer); }
                catch (NoSuchMethodException e) { cu.getMethod("downloadCape", net.minecraft.client.entity.AbstractClientPlayer.class).invoke(null, mc.thePlayer); }
            } catch (Throwable ignored) {}
        }
        return "Your OptiFine cape is back. Pick any custom cape to switch again.";
    }

    /** Shows a cape you just equipped on your real account right away (until you rejoin and the server sends it). */
    public static void showRealCape(final ResourceLocation tex) {
        final Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(new Runnable() {
            public void run() {
                removeCape();
                optiCape = false;
                ensureCapePart();
                Registry.cape.setOn(true);
                capeLoc = tex;
                capeTried = true;
                Registry.cape.note = "Your real cape is on.";
            }
        });
    }

    /** Loads your saved custom cape from disk (once). Also used by the title screen. */
    static void loadSavedCape(Minecraft mc) {
        if (capeTried) return;
        capeTried = true;
        File f = new File(mc.mcDataDir, "openclient/cape.png");
        File af = new File(mc.mcDataDir, "openclient/cape_anim.gif");
        if (!af.exists()) af = new File(mc.mcDataDir, "openclient/cape_anim.png");
        if (OwnCapes.saved().exists()) {
            try { if (ownCape(new String(java.nio.file.Files.readAllBytes(OwnCapes.saved().toPath()), "UTF-8").trim())) return; } catch (Exception ignored) {}
        }
        if (af.exists() && AnimCape.load(af) == null) {
            capeLoc = AnimCape.location();
        } else if (f.exists()) {
            try {
                BufferedImage img = ImageIO.read(f);
                if (img != null) {
                    capeLoc = mc.getTextureManager().getDynamicTextureLocation("occape", new DynamicTexture(img));
                }
            } catch (Exception ignored) {}
        }
    }

    /** The custom cape you picked, or null. */
    public static ResourceLocation menuCape(Minecraft mc) {
        loadSavedCape(mc);
        return capeLoc;
    }

    static void setCape(NetworkPlayerInfo info, ResourceLocation loc) {
        try {
            Field target = null;
            String[] names = {"locationCape", "field_178862_f"};
            for (int i = 0; i < names.length && target == null; i++) {
                try {
                    target = NetworkPlayerInfo.class.getDeclaredField(names[i]);
                } catch (NoSuchFieldException ignored) {}
            }
            if (target == null) {
                // fall back: the 2nd ResourceLocation field is the cape (1st is the skin)
                int count = 0;
                for (Field f : NetworkPlayerInfo.class.getDeclaredFields()) {
                    if (f.getType() == ResourceLocation.class) {
                        count++;
                        if (count == 2) { target = f; break; }
                    }
                }
            }
            if (target != null) {
                target.setAccessible(true);
                target.set(info, loc);
            }
        } catch (Exception ignored) {}
    }
}
