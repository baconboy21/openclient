package com.openclient;

import com.mojang.blaze3d.platform.InputConstants;
import com.openclient.compat.Keyboard;
import com.openclient.compat.Minecraft;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** OpenClient for Minecraft 26.4.1 (Fabric). Starts everything up and runs the things that happen every tick. */
public class OpenClient implements ClientModInitializer {
    public static final String VERSION = "3.9";
    /** The Minecraft version this OpenClient is made for. */
    public static final String MC = "26.4.1";
    /** Your Discord invite link. Leave it empty and every Discord button stays hidden. */
    public static final String DISCORD = "https://discord.gg/uQzRFDnJmD";
    public static long sessionStart = System.currentTimeMillis();
    public static boolean sneakToggled = false;
    public static boolean hitColorOk = false;
    public static volatile boolean openMenuNext = false;

    static KeyMapping menuKey;
    private boolean menuWasDown = false;

    // zoom
    public static boolean zoomHeld = false;
    public static float zoomScroll = 1f;
    /** How zoomed in we are right now (1 = not at all). Smooth Zoom glides this toward the target. */
    public static float zoomNow = 1f;
    private static long zoomFrame = 0L;

    // things we change and put back
    private boolean fbActive = false, fovActive = false;
    private double savedGamma;
    private int savedFov;
    private boolean sneakWasDown = false;
    private int lastHurt = 0;
    private Object lastLevel;

    private static OpenClient INSTANCE;

    @Override
    public void onInitializeClient() {
        INSTANCE = this;
        Settings.load();
        if (!Settings.fresh && Settings.getStr("loadscreen.on", "").isEmpty()) Settings.set("loadscreen.on", true);      // you already played: show the new loading screen
        if (!Settings.getBool("ui.menu3", false)) {                // the new title screen: a painted sky, unless you had picked something yourself
            String th = Settings.getStr("menusky.theme", "");
            boolean own = Settings.getStr("menusky.c0", "").length() + Settings.getStr("menusky.c1", "").length() + Settings.getStr("menusky.c2", "").length() > 0;
            if (th.isEmpty() || th.equals("3") && !own) { Settings.set("menusky.theme", 13); Settings.set("menusky.on", true); }
            Settings.set("ui.menu3", true);
        }
        Theme.refresh();
        Ui.refreshAccent();
        Registry.init();
        if (Settings.fresh) PresetStore.firstStart();              // the very first start: everything off, small HUD, FPS boost (needs the list of mods, so after it)
        Wings.updateSettings();
        Skins.fromLauncher();        // a skin you picked in the OpenClient Launcher
        LauncherCapes.start();       // the capes you own, and one you picked there
        DiscordRpc.start();          // Discord Status (always on; never shows the server)

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("openclient", "openclient"));
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("Open OpenClient menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, cat));

        // our HUD pieces are drawn just under the chat
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("openclient", "hud"),
                g -> Hud.renderAll(g));
        // Hotbar Numbers and the Disable Hotbar Scrolling marks go on top of the hotbar
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.fromNamespaceAndPath("openclient", "hotbar"), g -> {
            com.openclient.compat.Gfx.begin(g);
            try { GameEvents.drawHotbar(g.guiWidth(), g.guiHeight()); } finally { com.openclient.compat.Gfx.end(); }
        });

        // every hit you land: Combo Counter, Reach Display, Combo Sound, W-Tap Trainer
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide() && player == Minecraft.real().player && entity instanceof net.minecraft.world.entity.LivingEntity) onAttack(entity);
            return net.minecraft.world.InteractionResult.PASS;
        });

        // our own scoreboard replaces Minecraft's while it is on
        // Ghost Module: the little floating ghost
        net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
            try { GhostFloat.render(ctx); } catch (Throwable ignored) {}
            try { GlowRain.render(ctx); } catch (Throwable ignored) {}
        });
        // Wings: an extra layer on the player picture
        // DonutSMP tab: Shulker Preview, Inventory Search, Auction House Helper, Combat Timer, TPA Alert
        net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback.EVENT.register(data ->
                data instanceof QolExtra.ShulkerTip t ? new QolExtra.ShulkerTipDraw(t) : null);
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, ctx, flag, lines) -> {
            try { DonutMods.tooltip(stack, lines); } catch (Throwable ignored) {}
            try { SkyblockMods.tooltip(stack, lines); } catch (Throwable ignored) {}
        });
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            try { DonutMods.onGameMessage(msg, overlay); } catch (Throwable ignored) {}
            try { SkyblockMods.onGameMessage(msg, overlay); } catch (Throwable ignored) {}
        });
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.MODIFY_GAME.register((msg, overlay) -> {
            try { return SkyblockMods.modify(msg, overlay); } catch (Throwable e) { return msg; }
        });
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide()) { try { DonutMods.onAttack(entity); } catch (Throwable ignored) {} }
            return net.minecraft.world.InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            try { QolExtra.afterInit(screen); } catch (Throwable ignored) {}
            try { Rejoin.afterInit(screen); } catch (Throwable ignored) {}
            try { QolHold.chatInit(screen); } catch (Throwable ignored) {}
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.beforeExtract(screen).register((sc, g) -> {
                try { QolExtra.beforeRender(sc); Rejoin.place(sc); } catch (Throwable ignored) {}
            });
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterExtract(screen).register((sc, g) -> {
                try { QolExtra.afterRender(sc, g); } catch (Throwable ignored) {}
            });
            net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.beforeMouseClick(screen).register((sc, e) -> {
                try { QolExtra.click(sc, e.x(), e.y()); } catch (Throwable ignored) {}
            });
        });
        // Custom 3D Model on the title screen
        net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry.register(ctx -> new CustomModel.MenuRenderer());
        net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry.register(ctx -> new Scene3D.Renderer());
        com.openclient.gl.GlFeature.register();
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer) { helper.register(new Worn(renderer)); helper.register(new SantaHat(renderer)); helper.register(new EmoteProp(renderer)); }
        });
        HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, old -> g -> {
            if (!ViewMods.hideBossBar()) old.extractRenderState(g);       // Hide Boss Bar
        });
        HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, old -> g -> {
            boolean donut = DonutMods.onDonut() && Registry.donutBoard != null && Registry.donutBoard.isOn();
            boolean ours = donut || (Registry.scoreboard != null && Registry.scoreboard.isOn());
            if (!ours) old.extractRenderState(g);                          // Minecraft's own scoreboard only when neither of ours is drawn
        });
        // Stats Overlay: in Bed Wars our player list replaces Minecraft's tab list
        HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, old -> g -> {
            boolean hide = false;
            try { hide = StatsOverlay.hidesTab(com.openclient.compat.Minecraft.getMinecraft()); } catch (Throwable ignored) {}
            if (!hide) old.extractRenderState(g);
        });

        // Custom Crosshair
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, old -> g -> {
            boolean f5 = !Minecraft.real().options.getCameraType().isFirstPerson();
            boolean f5Cross = Registry.f5Cross != null && Registry.f5Cross.isOn() && Minecraft.real().gui.screen() == null;
            if (Registry.crosshair == null || !Registry.crosshair.isOn()) {
                if (f5 && f5Cross) {     // Crosshair in F5: Minecraft's own one, also in third person
                    g.blitSprite(net.minecraft.client.gui.GuiPipeline.CROSSHAIR, Identifier.withDefaultNamespace("hud/crosshair"), g.guiWidth() / 2 - 7, g.guiHeight() / 2 - 7, 15, 15);
                } else old.extractRenderState(g);
                return;
            }
            if (f5 && !f5Cross) return;
            com.openclient.compat.Gfx.begin(g);
            try {
                Crosshair.draw(Registry.crosshair, g.guiWidth() / 2f, g.guiHeight() / 2f);
            } finally {
                com.openclient.compat.Gfx.end();
            }
        });

        // /openclient (or /oc) opens the menu (handled on your PC only, never sent to the server)
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> {
            dispatcher.register(ClientCommands.literal("openclient").executes(c -> { openMenuNext = true; return 1; }));
            dispatcher.register(ClientCommands.literal("oc").executes(c -> { openMenuNext = true; return 1; })
                    .then(ClientCommands.literal("coords").executes(c -> { Waypoints.copyCoords(); return 1; })));
            dispatcher.register(ClientCommands.literal("emote")
                    .then(ClientCommands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
                        if (!Registry.emotes.isOn()) return 0;
                        Emotes.reloadUser();
                        String n = Emotes.find(com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name"));
                        if (n != null) Emotes.playMine(n);
                        return 1;
                    })));
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> { onTick(); Fx3D.tick(); });
        Fx3D.register();

        // a Mods button on Minecraft's own pause menu and title screen (Shift + Esc, or with Pause Menu UI off)
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen.getClass() != net.minecraft.client.gui.screens.PauseScreen.class
                    && screen.getClass() != net.minecraft.client.gui.screens.TitleScreen.class) return;
            net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(
                    net.minecraft.client.gui.components.Button.builder(net.minecraft.network.chat.Component.literal("Mods"),
                            b -> client.gui.setScreen(new ModMenu())).bounds(w / 2 - 102, h - 28, 204, 20).build());
        });
    }

    /** The game's key picked for "Open OpenClient menu", as an old (1.8.9) key number, or 0. */
    private static int menuKeyCode() {
        InputConstants.Key k = ((com.openclient.mixin.KeyMappingAccess) menuKey).oc$key();
        if (k == null || k.getType() != InputConstants.Type.KEYBOARD) return 0;
        return Keyboard.fromGlfw(k.getValue());
    }

    // ---------------- every game tick ----------------
    private void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        mc.refresh();
        net.minecraft.client.Minecraft real = Minecraft.real();
        Settings.autoSaveTick();
        Rejoin.tick(real);
        try { FpsMore.load(); } catch (Throwable t) { Knives.logOnce("fps settings", t); }
        if (Settings.getBool("ui.freshboost", false) && real.options != null) { Settings.remove("ui.freshboost"); try { FpsMore.firstBoost(); } catch (Throwable ignored) {} }

        // open the menu: Right Shift (checked two ways so servers/other mods can't swallow it) or /openclient
        int mk = menuKeyCode();
        boolean menuDown = mk > 0 && Keyboard.isKeyDown(mk);
        boolean menuPressed = menuKey.consumeClick() || (menuDown && !menuWasDown);
        while (menuKey.consumeClick()) { /* empty the queue */ }
        menuWasDown = menuDown;
        if ((menuPressed || openMenuNext) && real.gui.screen() == null) {
            openMenuNext = false;
            mc.displayGuiScreen(new ModMenu());
        }
        if (real.level != lastLevel) {               // joined (or left) a world
            if (real.level != null) GameEvents.joinedAt = System.currentTimeMillis();
            lastLevel = real.level;
        }
        try { SmoothScore.tick(); AutoTune.tick(); } catch (Throwable t) { Knives.logOnce("smooth score", t); }
        if (real.player == null || real.level == null) return;
        net.minecraft.client.Options gs = real.options;

        // ----- toggle sneak -----
        int sneakKey = keyOf(gs.keyShift);
        if (Registry.toggleSneak.isOn() && (real.gui.screen() == null || real.gui.screen() instanceof EmoteScreen) && sneakKey != 0) {
            boolean down = Keys.down(sneakKey);
            if (down && !sneakWasDown) sneakToggled = !sneakToggled;
            sneakWasDown = down;
            gs.keyShift.setDown(sneakToggled || down);
        } else if (sneakToggled) {
            sneakToggled = false;
            gs.keyShift.setDown(false);
        }

        // ----- toggle sprint -----
        int sprintKey = keyOf(gs.keySprint);
        if (Registry.toggleSprint.isOn() && (real.gui.screen() == null || real.gui.screen() instanceof EmoteScreen)) {
            boolean physical = sprintKey != 0 && Keys.down(sprintKey);
            gs.keySprint.setDown(physical || (gs.keyUp.isDown() && !real.player.isShiftKeyDown()));
        }

        // ----- zoom -----
        zoomHeld = Registry.zoom.isOn() && real.gui.screen() == null && Keys.down(Registry.zoom.getI("key"));
        if (!zoomHeld) zoomScroll = 1f;

        // ----- media keys -----
        if (Registry.mediaHud != null && Registry.mediaHud.isOn() && real.gui.screen() == null) {
            if (Keys.pressed("kp", Registry.mediaHud.getI("kplay"))) MediaPlayer.send("toggle");
            if (Keys.pressed("kn", Registry.mediaHud.getI("knext"))) MediaPlayer.send("next");
            if (Keys.pressed("kv", Registry.mediaHud.getI("kprev"))) MediaPlayer.send("prev");
        }

        // ----- break block progress -----
        Elements2.breakProgress = gs.keyAttack.isDown() && real.gui.screen() == null ? Elements2.readBreak(mc) : 0f;
        Elements2.trackBreak(mc);

        // ----- fullbright -----
        if (Registry.fullbright.isOn()) {
            if (!fbActive) { savedGamma = gs.gamma().get(); fbActive = true; }
            ((com.openclient.mixin.OptionInstanceAccess) (Object) gs.gamma()).oc$setValue(100.0);
        } else if (fbActive) {
            ((com.openclient.mixin.OptionInstanceAccess) (Object) gs.gamma()).oc$setValue(savedGamma);
            fbActive = false;
        }

        // ----- FOV changer -----
        if (Registry.fov.isOn()) {
            if (!fovActive) { savedFov = gs.fov().get(); fovActive = true; }
            int want = Math.max(30, Math.min(110, Math.round(Registry.fov.getF("fov"))));
            if (gs.fov().get() != want) gs.fov().set(want);
        } else if (fovActive) {
            gs.fov().set(savedFov);
            fovActive = false;
        }

        // ----- small quality-of-life mods -----
        try { QuickPlay.key(); PackSwitch.key(); AutoProfile.tick(); } catch (Throwable t) { Knives.logOnce("3.7 mods", t); }
        QolMods.tick();
        ViewMods.tick();
        VisualMods.tick();
        LooksMods.tick();
        Weather.tick();
        Waypoints.tick();
        if (Registry.copyCoords.isOn() && real.gui.screen() == null && Keys.pressed("copycoords", Registry.copyCoords.getI("key"))) Waypoints.copyCoords();
        GameEvents.tick();
        Extras.tick();
        MiscMods.tick();
        try { QolExtra.tick(); DonutMods.tick(); SkyblockMods.tick(); QolHold.tick(); } catch (Throwable ignored) {}
        Emotes.tick();
        if (Keys.pressed("emote", Registry.emotes.getI("emotekey")) && real.gui.screen() == null && Registry.emotes.isOn() && Registry.emotes.getB("wheel")) mc.displayGuiScreen(new EmoteScreen());
        CooldownHud.tick(mc);
        try { Bedwars.tickTab(mc); } catch (Throwable ignored) {}
        if (Registry.resourceHud != null && Registry.resourceHud.isOn()) ResourceHud.tick(mc);

        // ----- animated cape -----
        Capes.tick();

        // ----- combo reset when you get hit -----
        int hurt = real.player.hurtTime;
        trackJumpReset(real.player, hurt > lastHurt && hurt > 0);
        if (hurt > lastHurt && hurt > 0) Elements.combo = 0;
        lastHurt = hurt;
        if (Elements.combo > 0 && System.currentTimeMillis() - Elements.lastHit > 3000L) Elements.combo = 0;
    }

    /** Fullbright goes above the normal brightness limit; Minecraft must never save that, so the real value is put back while it saves. */
    public static void beforeOptionsSave() {
        OpenClient oc = INSTANCE;
        if (oc != null && oc.fbActive) ((com.openclient.mixin.OptionInstanceAccess) (Object) Minecraft.real().options.gamma()).oc$setValue(oc.savedGamma);
    }

    public static void afterOptionsSave() {
        OpenClient oc = INSTANCE;
        if (oc != null && oc.fbActive) ((com.openclient.mixin.OptionInstanceAccess) (Object) Minecraft.real().options.gamma()).oc$setValue(100.0);
    }

    // ---------------- our own screens instead of Minecraft's ----------------
    private static net.minecraft.client.gui.screens.Screen title() { return Settings.getBool("ui.setup", false) ? new SetupScreen() : OpenMainMenu.make(); }

    /** Called every time Minecraft opens a screen: gives back the screen to really open. */
    public static net.minecraft.client.gui.screens.Screen swapScreen(net.minecraft.client.gui.screens.Screen s) {
        try {
            // nothing to show and no world: Minecraft would make its own title screen right after this, so ours goes there instead
            if (s == null && Minecraft.real().level == null) return title();
            if (s != null && s.getClass() == net.minecraft.client.gui.screens.TitleScreen.class) return title();
            if (s != null && s.getClass() == net.minecraft.client.gui.screens.PauseScreen.class
                    && ((net.minecraft.client.gui.screens.PauseScreen) s).showsPauseMenu()) {
                if (PauseScreen.vanillaOnce) { PauseScreen.vanillaOnce = false; return s; }          // Minecraft's own one, once
                if (Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT)) return s;   // Shift + Esc: Minecraft's own menu
                if (Registry.pauseMenu != null && Registry.pauseMenu.isOn() || GlassHud.on("pause")) return new PauseScreen();
            }
        } catch (Throwable t) {
            System.out.println("[OpenClient] could not open our screen: " + t);
        }
        return s;
    }

    /** Someone on your team: Minecraft says so, the same team color, or the same color of leather armor (Hypixel). */
    static boolean teammate(net.minecraft.world.entity.LivingEntity t) {
        net.minecraft.client.player.LocalPlayer me = Minecraft.real().player;
        if (!(t instanceof net.minecraft.world.entity.player.Player) || me == null) return false;
        try {
            if (me.isAlliedTo(t)) return true;
            net.minecraft.world.scores.PlayerTeam a = me.getTeam(), b = t.getTeam();
            if (a != null && b != null) {
                char ca = teamColor(a), cb = teamColor(b);
                if (ca != 0 && ca == cb && ca != 'f' && ca != '7') return true;   // white / gray = no team color
            }
            int am = armorColor(me), bm = armorColor(t);
            if (am != -1 && am == bm) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private static char teamColor(net.minecraft.world.scores.PlayerTeam t) {
        String s = G.legacy(t.getPlayerPrefix());
        char c = 0;
        for (int i = 0; i + 1 < s.length(); i++) if (s.charAt(i) == '\u00a7') {
            char k = Character.toLowerCase(s.charAt(i + 1));
            if (k >= '0' && k <= '9' || k >= 'a' && k <= 'f') c = k;
        }
        return c != 0 ? c : t.getColor().map(x -> "0123456789abcdef".charAt(x.ordinal())).orElse((char) 0);
    }

    /** The dye of leather armor (chestplate, else helmet, leggings, boots), or -1. */
    private static int armorColor(net.minecraft.world.entity.LivingEntity e) {
        for (net.minecraft.world.entity.EquipmentSlot s : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
            net.minecraft.world.item.component.DyedItemColor d = e.getItemBySlot(s).get(net.minecraft.core.component.DataComponents.DYED_COLOR);
            if (d != null) return d.rgb();
        }
        return -1;
    }

    // ---- Jump Reset Counter
    private static int jrWatch = -1;
    private static boolean jrJumped = false;
    private static double jrLastY = 0;

    private static void trackJumpReset(net.minecraft.client.player.LocalPlayer p, boolean newHit) {
        if (newHit) { jrWatch = 6; jrJumped = false; }
        if (jrWatch >= 0) {
            if (p.getDeltaMovement().y > 0.3 && !p.onGround() && p.getY() > jrLastY) jrJumped = true;
            if (--jrWatch < 0) {
                Elements2.jumpTotal++;
                if (jrJumped) Elements2.jumpHits++;
                Elements2.jumpResult = jrJumped ? "\u00a7aHit" : "\u00a7cMiss";
            }
        }
        jrLastY = p.getY();
    }

    private static void onAttack(net.minecraft.world.entity.Entity target) {
        if (!(target instanceof net.minecraft.world.entity.LivingEntity) || teammate((net.minecraft.world.entity.LivingEntity) target)) return;    // hitting a teammate is not part of a combo
        Elements.combo++;
        Elements.lastHit = System.currentTimeMillis();
        GameEvents.onHit();
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        net.minecraft.world.phys.HitResult hr = Minecraft.real().hitResult;
        if (p != null && hr != null && hr.getType() == net.minecraft.world.phys.HitResult.Type.ENTITY)
            Elements.reach = hr.getLocation().distanceTo(p.getEyePosition(1.0F));
    }

    /** A game key as an old (1.8.9) key number: keyboard keys as before, mouse buttons as -100, -99... (0 = none). */
    public static boolean isMenuKey(KeyMapping km) { return km == menuKey; }

    public static int keyOf(KeyMapping km) {
        InputConstants.Key k = ((com.openclient.mixin.KeyMappingAccess) km).oc$key();
        if (k == null) return 0;
        if (k.getType() == InputConstants.Type.MOUSE) return com.openclient.compat.Mouse.old(k.getValue()) - 100;
        if (k.getType() == InputConstants.Type.KEYBOARD) return Keyboard.fromGlfw(k.getValue());
        return 0;
    }

    // ---------------- zoom (called by the FOV mixin every frame) ----------------
    /** Changes the field of view: zoom, and "no FOV change while sprinting". */
    public static float fov(float fov) {
        fov = TikTok.fov(fov);
        Module z = Registry.zoom;
        if (z == null) return fov;
        float target = zoomHeld ? Math.max(1f, z.getF("amount") * zoomScroll) : 1f;
        if (z.getB("smooth")) {
            long now = System.nanoTime();
            float dt = zoomFrame == 0L ? 0f : Math.min(0.1f, (now - zoomFrame) / 1e9f);
            zoomFrame = now;
            float k = 1f - (float) Math.exp(-z.getF("speed") * dt);
            zoomNow += (target - zoomNow) * k;
            if (Math.abs(zoomNow - target) < 0.002f) zoomNow = target;
        } else {
            zoomNow = target;
            zoomFrame = 0L;
        }
        return fov / zoomNow;
    }

    /** While zooming, the mouse wheel zooms in and out (instead of changing your hotbar slot). True = used up. */
    public static boolean zoomScrolled(double dwheel) {
        if (!zoomHeld || dwheel == 0 || !Registry.zoom.getB("scroll")) return false;
        float amount = Math.max(1f, Registry.zoom.getF("amount"));
        float next = zoomScroll * (dwheel > 0 ? 1.25f : 0.8f);
        zoomScroll = Math.max(1.1f / amount, Math.min(50f / amount, next));
        return true;
    }

    // ---------------- capes (see Capes) ----------------
    public static void chooseCape() { Capes.chooseCape(); }
    public static void chooseAnimCape() { Capes.chooseAnimCape(); }
    public static void removeCape() { Capes.removeCape(); }
    public static void applyCapeFile(java.io.File f) { Capes.applyCapeFile(f); }
    public static void showRealCape(com.openclient.compat.ResourceLocation tex) { Capes.showRealCape(tex); }
}
