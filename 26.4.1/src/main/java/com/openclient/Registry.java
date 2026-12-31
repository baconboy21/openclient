package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** The list of everything in the mod menu. */
public class Registry {
    public static final List<Module> ALL = new ArrayList<Module>();
    public static final List<HudElement> HUDS = new ArrayList<HudElement>();

    public static Module toggleSprint, toggleSneak, zoom, fullbright, fov, timeChanger,
            hitbox, freeLook, crosshair, fog, cape, nickMod,
            nametags, hitColor, outline, heightLimit, emotes, killStreak, blockGlow, shotTrails, spawnFx, hudThemes, headless, skinMod, customModel, menuSky, gameSky, capePresets, hideArmor, motionBlur, colorSat, itemPhysics, oldAnim, smoothF5, weather, wings, ghost, ranks, stars, textUi;
    public static CooldownHud cooldowns;
    public static Module loadScreen, handSwitch, menuPic, bossBar, autoSave, smoothSneak, menuFps, fpsBoost, rawInput, hotbarLock, memSaver;
    public static Module quickPlay, partyList, nameAlert, autoProfile, fpsSaver, packSwitch;
    public static Module nameMenu, killFx, perfBoost, discordRpc, chatTime, chat, unfocusedFps, autoGg, noAchieve, serverBtn, hudBorders, chatCopy, gallery, killSound, autoWho, hotbarNums, photoMode, lowFire, itemPos, comboSound, pauseMenu, wtap, simpleF3,
            skipFront, f5Cross, questReminder, chatMacros, autoCopy, benchmark, soundMixer, pvpLooks, afkStatus, borderless,
            christmas, cosmetics, colorblind, reduceMotion, mouseTrail, hitParticles, respawnBeep, bedSounds, crashReports, updateCheck, customSword, hats, masks, pets, auras, trails, hitFx, winFx, polyglass, glassHud, outfits;
    /** The merged mods (each holds a few old mods as sections). */
    public static Module gChat, gSounds, gShots, gF5, gHand, gHypixel, gSky, gHits, gPopups, gSprint, gName, gDiscord, gAccess, gCapes, gFps;
    public static Module tabPing;
    public static Module shulkerPreview, invSearch, streamer, totemHud, duraWarn, chatFilter;            // quality of life (DonutSMP tab)
    public static Module donutMoney, donutAfk, donutCombat, donutAh, donutTpa;
    public static Module skyBars, skyPrices, skySlayer, skyDungeon;                                             // Hypixel Skyblock only
    public static Module chatSearch, blockCounter, dropProtect, pickupFeed, lastStack;                           // Donut SMP only
    public static Module statsOverlay, tiktok, discordOverlay, targetHud, hypixelUtils, bedwarsExtras, trapHud, resourceHud, hurtCam;   // only shown in the Misc tab
    public static HudElement breakProgress, mediaHud, deathSpot;
    public static Module copyCoords;
    public static Elements.ScoreboardHud scoreboard, donutBoard;

    public static final String[] TIME_NAMES = {"Sunrise", "Day", "Noon", "Sunset", "Night", "Midnight"};
    public static final long[] TIME_TICKS = {23000L, 1000L, 6000L, 12500L, 13000L, 18000L};

    private static void hud(HudElement e) {
        HUDS.add(e);
        ALL.add(e);
    }

    /** "Rainbow Text": pick which HUD pieces get rainbow text. */
    private static void buildTextUi() {
        final Module t = new Module("textui", "Rainbow Text", "HUD", false);
        t.section("EVERY HUD PIECE AT ONCE");
        t.action("allrainbow", "Rainbow text on every HUD piece (click again to turn off)", "All rainbow", new Runnable() {
            public void run() {
                boolean allOn = true;
                for (HudElement e : HUDS) if (e.opt("shadow") != null && !t.getB("r_" + e.id)) { allOn = false; break; }
                for (HudElement e : HUDS) if (e.opt("shadow") != null) Settings.set("textui.r_" + e.id, !allOn);
                Settings.set("textui.on", true);
            }
        });
        t.section("PICK WHICH ONES");
        for (HudElement e : HUDS) {
            if (e.opt("shadow") == null) continue;
            t.bool("r_" + e.id, e.name, false);
        }
        t.note = "Turn this on, then pick the HUD pieces that should have rainbow text, or press All rainbow.";
        textUi = mod(t);
    }

    /** A merged mod: a card that holds a few old mods as sections. It goes where its first mod was. */
    private static Module group(String id, String name, String cat, String note, Module... kids) {
        Module g = new Module(id, name, cat, true).holds(kids);
        g.note = note;
        int at = ALL.size();
        for (Module k : kids) { int i = ALL.indexOf(k); if (i >= 0 && i < at) at = i; }
        ALL.add(at, g);
        return g;
    }

    private static void sec(Module m, String title) { if (m != null) m.sectionName = title; }

    /** Puts related mods together (their settings stay exactly the same, so nothing is lost). */
    private static void merge() {
        gCapes = group("g_capes", "Capes", "Cosmetics", "", cape, capePresets);
        gCapes.lockedOn = gCapes.noSwitch = true;
        gCapes.opens(capePresets.opener);
        sec(chat, "CHAT LOOK"); sec(chatTime, "TIMESTAMPS"); sec(chatCopy, "COPY CHAT");
        gChat = group("g_chat", "Chat Settings", "Misc", "", chat, nameMenu, chatTime, chatCopy);
        gSounds = group("g_sounds", "Game Sounds", "Misc", "", killSound, comboSound, respawnBeep, soundMixer);
        sec(gallery, "GALLERY"); sec(autoCopy, "AUTO-COPY");
        gShots = group("g_shots", "Screenshots", "Misc", "Click the card to see your screenshots. The gear in the top right of the gallery opens these settings.", gallery, autoCopy, photoMode);
        gShots.opens(new Runnable() {
            public void run() {
                com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft();
                mc.displayGuiScreen(new GalleryScreen(mc.currentScreen));
            }
        });
        sec(smoothF5, "SMOOTH CAMERA"); sec(f5Cross, "CROSSHAIR IN F5");
        gF5 = group("g_f5", "Third Person (F5)", "Mechanic", "", smoothF5, skipFront, f5Cross);
        gHand = group("g_hand", "Hand View", "Visual", "", itemPos, handSwitch);
        gHypixel = group("g_hypixel", "Hypixel Auto", "Server", "", autoGg, autoWho, questReminder);
        sec(timeChanger, "TIME OF DAY"); sec(fog, "FOG COLOR");
        gSky = group("g_sky", "Sky and World", "Visual", "", gameSky, timeChanger, fog, weather);
        gHits = group("g_hits", "Hits", "Visual", "", hitColor, hurtCam, hitParticles);
        sec(bossBar, "BOSS BAR"); sec(noAchieve, "ACHIEVEMENT POPUPS");
        gPopups = group("g_popups", "Hide Popups", "Misc", "", bossBar, noAchieve);
        gSprint = group("g_sprint", "Toggle Sprint / Sneak", "Mechanic", "", toggleSprint, toggleSneak);
        sec(stars, "HYPIXEL STARS");
        gName = group("g_name", "Name and Rank", "Cosmetics", "", nickMod, ranks, stars);
        sec(perfBoost, "PERFORMANCE BOOST"); sec(menuFps, "MAIN MENU FPS"); sec(unfocusedFps, "BACKGROUND FPS LIMIT"); sec(memSaver, "MEMORY SAVER"); sec(benchmark, "SMOOTH SCORE");
        gFps = group("g_fps", "FPS Boost", "Misc", "Everything that gives you more FPS, in one place. Performance Boost and Main Menu FPS are always on, the others have their own switch.", perfBoost, menuFps, unfocusedFps, memSaver, benchmark);
        gFps.lockedOn = gFps.noSwitch = true;                          // a clean setup must not turn off everything inside it
        menuFps.lockedOn = perfBoost.lockedOn = rawInput.lockedOn = true;                  // these two are always on
        serverBtn.lockedOn = true;
        ALL.remove(fpsBoost);                                          // its page is part of FPS Boost now
        gAccess = group("g_access", "Accessibility", "Misc", "", colorblind, reduceMotion);
    }

    private static Module mod(Module m) {
        ALL.add(m);
        return m;
    }

    /** Sets a sky to one of the ready-made looks. */
    static void skyPreset(Module m, int style, int c0, int c1, int c2) {
        Settings.set(m.id + ".theme", style);
        Settings.set(m.id + ".c0", String.format("#%06X", c0));
        Settings.set(m.id + ".c1", String.format("#%06X", c1));
        Settings.set(m.id + ".c2", String.format("#%06X", c2));
        m.setOn(true);
    }

    /** The nickname to show on YOUR screen, or null if off. */
    public static String nick() {
        if (nickMod == null || !nickMod.isOn()) return null;
        String n = Settings.getStr("nick.name", "").trim();
        if (n.length() == 0) return null;
        return n.replace('&', '\u00a7');
    }

    public static void init() {
        scoreboard = new Elements.ScoreboardHud();
        hud(scoreboard);
        donutBoard = new Elements.DonutBoardHud();
        hud(donutBoard);
        hud(new Elements.Fps());
        hud(new Elements.Cps());
        hud(new Elements.Coords());
        hud(new Elements.Keystrokes());
        hud(new Elements.Armor());
        hud(new Elements.Potions());
        hud(new Elements.ComboHud());
        hud(new Elements.ReachHud());
        hud(new Elements.Ping());
        hud(new Elements.Mem());
        hud(new Elements.Playtime());
        hud(new Elements.Day());
        hud(new Elements.Saturation());
        hud(new Elements.PackHud());
        hud(new Elements.ToggleState());
        breakProgress = new Elements2.BreakProgress();
        hud((HudElement) breakProgress);
        hud(new Elements2.JumpReset());
        hud(new Elements2.Clock());
        hud(new Elements2.Cpu());
        hud(new Elements2.HeightLeft());
        buildTextUi();
        cooldowns = new CooldownHud();
        hud(cooldowns);
        mediaHud = new MediaHud();
        hud(mediaHud);
        targetHud = new TargetHud();
        hud((HudElement) targetHud);
        discordOverlay = new DiscordOverlay();
        hud((HudElement) discordOverlay);
        statsOverlay = new StatsOverlay();
        hud((HudElement) statsOverlay);
        trapHud = new TrapHud();
        hud((HudElement) trapHud);
        resourceHud = new ResourceHud();
        hud((HudElement) resourceHud);
        hud(new GameEvents.SessionStats());
        wtap = new GameEvents.WTap();
        hud((HudElement) wtap);
        hud(new Extras.Duels());
        hud(new Extras.SkyWars());
        hud(new Extras.Bridge());
        hud(new Waypoints());
        deathSpot = new Waypoints(true);
        hud(deathSpot);
        hud(new ExtraHuds.Speed());
        hud(new ExtraHuds.Compass());

        emotes = mod(new Module("emotes", "Emotes", "Cosmetics", true)
                .bool("wheel", "Emote wheel", true)
                .cycle("view", "Emote view", new String[]{"Front (see your face)", "Back"}, 0)
                .bool("cam", "Move the camera while I emote", true)
                .bool("emotecancel", "Moving cancels my emote", false)
                .bool("nocosmetics", "Hide my cosmetics while I do an emote", true)
                .key("emotekey", "Emote wheel key", com.openclient.compat.Keyboard.KEY_B));
        emotes.note = "Press your emote key (default B) to open the emote wheel. With the wheel off you can still type /emote name. You can keep walking while the wheel is open. Emotes only play on your own screen. While you emote, your mouse moves the camera around you and you keep facing the same way. Your cape, wings, hat, mask, pet, aura and trail are hidden while an emote plays. Turn that off to keep them on.";

        toggleSprint = mod(new Module("togglesprint", "Toggle Sprint", "Mechanic", false));
        toggleSneak = mod(new Module("togglesneak", "Toggle Sneak", "Mechanic", false));
        zoom = mod(new Module("zoom", "Zoom", "Mechanic", true)
                .key("key", "Hold this key to zoom", com.openclient.compat.Keyboard.KEY_C)
                .num("amount", "Zoom strength", 2f, 10f, 1f, 4f)
                .bool("scroll", "Scroll the mouse wheel while zooming to zoom more or less", true)
                .bool("smooth", "Smooth zoom (glides in and out)", false)
                .num("speed", "Zoom speed (lower = slower and smoother)", 1f, 30f, 1f, 8f));
        menuPic = mod(new Module("menupic", "Mod Menu Background", "Visual", true)
                .action("choose", "Picture or animated GIF", "Choose...", new Runnable() {
                    public void run() { CustomBg.choose(menuPic); }
                })
                .action("remove", "Go back to the normal colors", "Remove", new Runnable() {
                    public void run() { Settings.set("menupic.file", ""); }
                })
                .num("cover", "Menu color over the picture (%)", 0f, 95f, 5f, 55f)
                .textLen("file", "Picture file", "", 400));
        menuPic.opt("file").hidden = true;
        menuPic.note = "Puts your own picture or GIF behind this menu. It is stretched to always fill the whole menu, whatever its shape. Raise \"Menu color over the picture\" if the text is hard to read.";
        autoSave = mod(new Module("autosave", "Auto Save Modules", "Misc", true));
        autoSave.note = "Every time you change a mod, a setting or a HUD spot, it is saved to your PC right away (a moment after you stop changing it). "
                + "So if the game crashes or your PC restarts, nothing is lost: your mods come back exactly how you left them, and Profiles > Save or Share "
                + "still has your newest setup. Turn it off and settings only save when you close the menu or quit the game.";
        bossBar = mod(new Module("bossbar", "Hide Boss Bar", "Visual", false));
        bossBar.note = "Hides the big text and bar at the top of the screen, like \"Playing TNT Run on MC.HYPIXEL.NET\" on Hypixel (and a real boss's health bar too).";
        handSwitch = mod(new Module("handswitch", "Hand Switch", "Mechanic", false));
        handSwitch.note = "Shows your hand and the item you hold on the left side of the screen instead of the right (first person). Only you see it: other players still see your normal hand.";
        smoothSneak = mod(new Module("smoothsneak", "Smooth Sneak", "Mechanic", true)
                .num("speed", "Speed (lower = slower and smoother)", 4f, 40f, 1f, 12f));
        smoothSneak.note = "Your view glides down when you crouch and back up when you stand, like in Lunar, instead of snapping. It only changes how the camera looks in first person. How high you are for hitting and placing does not change.";
        freeLook = mod(new Module("freelook", "Free Look", "Mechanic", true)
                .key("key", "Hold this key to look around", com.openclient.compat.Keyboard.KEY_RMENU)
                .cycle("persp", "Camera view", new String[]{"First person", "Third person (back)", "Third person (front)"}, 1));
        if (!Settings.getBool("freelook.ralt", false)) {            // move everyone to Right Alt once
            freeLook.setOpt(freeLook.opt("key"), com.openclient.compat.Keyboard.KEY_RMENU);
            Settings.set("freelook.ralt", true);
        }
        freeLook.note = "Hold the key (Right Alt) to look around your character without turning. You keep walking the same way. Let go and the camera snaps back.";
        smoothF5 = mod(new Module("smoothf5", "Smooth Third Person", "Mechanic", true)
                .num("speed", "How smooth (lower = smoother and slower, higher = snappier)", 2f, 30f, 1f, 10f));
        smoothF5.note = "On = in F5 your head follows the mouse every frame and your body glides after it, so your character always faces where you look. Off = the normal Minecraft F5.";
        tiktok = mod(new Module("tiktok", "TikTok Recorder", "Mechanic", false)
                .cycle("move", "Camera move", TikTok.MOVES, 0)
                .key("start", "Start and stop filming", com.openclient.compat.Keyboard.KEY_K)
                .action("go", "Try it now (close the menu and film)", "Start", new Runnable() { public void run() { tiktok.setOn(true); TikTok.start(); } })
                .section("CAMERA")
                .num("speed", "Speed (%)", 20f, 300f, 10f, 100f)
                .num("smooth", "Smoothness (%)", 0f, 100f, 5f, 60f)
                .num("dist", "Distance (blocks, on servers 4 at most)", 1.5f, 12f, 0.5f, 4f)
                .num("tilt", "Height angle (higher = looks down more)", -20f, 60f, 1f, 12f)
                .cycle("dir", "Direction", new String[]{"Left", "Right"}, 0)
                .bool("ramp", "Slow-motion look (fast, then slow)", false)
                .bool("lockmouse", "Lock the mouse while filming", false)
                .section("RECORDING")
                .num("count", "Countdown (seconds)", 0f, 10f, 1f, 3f)
                .num("length", "Stop by itself after (seconds, 0 = never)", 0f, 60f, 1f, 0f)
                .bool("hide", "Hide the HUD, chat and name tags", true)
                .bool("frame", "Show the 9:16 frame while filming too", false)
                .section("FLY PATH")
                .key("point", "Set a camera spot here", com.openclient.compat.Keyboard.KEY_O)
                .action("clear", "Forget all camera spots", "Clear", new Runnable() { public void run() { TikTok.clearPath(); } }));
        tiktok.note = "Turn this on, press K in the game and the camera moves by itself while you film with OBS or your PC's recorder. The 9:16 frame shows during the countdown, so you know what fits on a phone. Effects are on High while you film, and everything goes back to normal when you press P again. Follow glides behind you while you play. Fly path (singleplayer): stand where the camera should be, press O, do that a few times, then press P. On servers the camera never goes further away than normal F5.";
        fov = mod(new Module("fovchanger", "FOV Changer", "Mechanic", false)
                .num("fov", "Field of view", 30f, 130f, 1f, 90f)
                .bool("nodyn", "Remove dynamic FOV (no zoom-out when sprinting, speed or drawing a bow)", true));

        hypixelUtils = mod(new Module("hypixelutils", "Hypixel Utils", "Server", false)
                .bool("joins", "Hide lobby join/leave messages", true)
                .bool("tickets", "Hide ticket machine messages", true));
        bedwarsExtras = mod(new Module("bedwarsextras", "Bedwars Extras", "Server", false)
                .bool("bowdist", "Show bow shot distance on 'X is on N HP!'", true));
        bedwarsExtras.note = "Distance is measured when the message arrives, so it is close but not exact.";

        fullbright = mod(new Module("fullbright", "Fullbright", "Visual", false));
        hitbox = mod(new Module("hitboxes", "Show Hitboxes", "Visual", false));
        hitbox.note = "A white box around every real player, so you can see exactly where you can hit them. NPCs and mobs get no box. Only you see it.";
        timeChanger = mod(new Module("timechanger", "Time Changer", "Visual", false)
                .cycle("time", "Time of day", TIME_NAMES, 1));
        timeChanger.note = "Pick the time of day your sky shows. Only you see it: the real time on the server does not change.";
        fog = mod(new Module("fog", "Fog Color", "Visual", false)
                .col("color", "Fog color", 0x5577FF));
        fog.note = "Only changes the color of the far-away fog. For the moving sky use Game Sky.";
        crosshair = mod(new Module("crosshair", "Custom Crosshair", "Visual", false)
                .cycle("style", "Style", Crosshair.NAMES, 0)
                .num("scale", "Overall size", 0.2f, 3f, 0.05f, 0.7f)
                .num("pixel", "Pixel size (other styles)", 1f, 6f, 1f, 2f)
                .num("size", "Arm length (Classic)", 1f, 12f, 1f, 4f)
                .num("gap", "Center gap (Classic)", 0f, 8f, 1f, 2f)
                .num("thick", "Thickness (Classic)", 1f, 4f, 1f, 1f)
                .bool("dot", "Center dot (Classic)", false)
                .bool("outline", "Black outline", false)
                .action("edit", "Draw your own", "Open editor", new Runnable() {
                    public void run() { com.openclient.compat.Minecraft.getMinecraft().displayGuiScreen(new CrosshairEditor()); }
                })
                .textLen("grid", "Saved drawing", "", 225)
                .section("COLOR")
                .col("color", "Color", 0xFFFFFF));
        crosshair.opt("grid").hidden = true;

        nametags = mod(new Module("nametags", "Name Tags", "Server", false)
                .bool("self", "Show on yourself (3rd person)", true)
                .bool("keeprank", "Keep rank next to nickname", true)
                .bool("star", "Show Bedwars star", true)
                .bool("ping", "Show ping", true)
                .text("apikey", "Hypixel API key (shared with Stats Overlay, optional, for stars)", "")
                .bool("bg", "Background", true)
                .bool("shadow", "Text shadow", true)
                .bool("under", "Score under name", false)
                .num("scale", "Size", 0.5f, 2.0f, 0.1f, 1.0f));
        nametags.opt("bg").hidden = true;                              // 1.21.11 uses Minecraft's own tag background (Text Background Opacity)
        nametags.opt("shadow").hidden = true;
        hurtCam = mod(new Module("hurtcam", "Hurt Cam", "Visual", false)
                .num("strength", "Shake strength (0 = no shake)", 0f, 1f, 0.05f, 0f));
        hurtCam.note = "The screen tilt you get when you take damage. 0 turns it off, 1 is the normal game shake.";
        nametags.note = "Ping and star show above other players too, you do not need OpenClient to see theirs. Star is read from the tab list and chat when the server shows it; otherwise it can be looked up straight from Hypixel with your own Hypixel API key (paste it above). Nothing goes through any OpenClient server.";
        hitColor = mod(new Module("hitcolor", "Hit Color", "Visual", false)
                .col("color", "Flash color", 0xFFFF55)
                .num("strength", "Strength", 0.1f, 1.0f, 0.1f, 0.5f));
        outline = mod(new Module("outline", "Block Outline", "Visual", false)
                .col("color", "Color", 0x55FFFF)
                .num("thick", "Thickness", 1f, 6f, 1f, 2f)
                .num("fill", "Fill", 0f, 0.6f, 0.05f, 0f)
                .bool("walls", "Show through walls", false));
        heightLimit = mod(new Module("heightlimit", "Height Limit", "Server", false)
                .num("limit", "Limit Y level", 1f, 255f, 1f, 100f)
                .num("range", "Show when within", 2f, 30f, 1f, 10f)
                .bool("plane", "Draw grid at the limit", true)
                .col("color", "Color", 0xFF5555));
        heightLimit.note = "Set Limit Y to the highest block you can build on your map. A grid shows when you are close to it, and the \"Height Limit Number\" element shows how many blocks you have left. Move it anywhere in HUD Layout.";
        nickMod = mod(new Module("nick", "Nickname", "Cosmetics", true)
                .text("name", "Your nickname", ""));
        nickMod.note = "Only YOU see this name (chat, tab list, scoreboard, your nametag). Use & for colors, like &a. Leave empty for none.";
        cape = mod(new Module("cape", "Cape", "Cosmetics", true));          // only its switch: the cape you wear (the card is Capes)
        capePresets = mod(new Module("capepresets", "Capes", "Cosmetics", true)
                .opens(new Runnable() {
                    public void run() {
                        com.openclient.compat.Minecraft m = com.openclient.compat.Minecraft.getMinecraft();
                        m.displayGuiScreen(new CapeScreen(m.currentScreen));
                    }
                }));
        capePresets.note = "OpenClient's own capes, every Minecraft cape and your own pictures. Click one to wear it. Only you see it.";
        headless = mod(new Module("headless", "Headless", "Cosmetics", false));
        headless.note = "Hides your head (and hat layer). You see it in third person and on the title screen. Other players still see your real head.";
        skinMod = mod(new Module("skinchanger", "Skin Changer", "Cosmetics", true)
                .opens(new Runnable() {
                    public void run() {
                        com.openclient.compat.Minecraft m = com.openclient.compat.Minecraft.getMinecraft();
                        m.displayGuiScreen(new SkinScreen(m.currentScreen));
                    }
                }));
        skinMod.note = "Type any Minecraft name or pick a skin from your PC. Wear it for everyone (your real Minecraft skin, it stays) or only on your screen.";
        customModel = mod(new Module("custommodel", "Custom 3D Model", "Cosmetics", false)
                .action("choose", "Model file (.bbmodel from Blockbench)", "Choose...", new Runnable() {
                    public void run() { CustomModel.chooseFile(); }
                })
                .action("next", "Switch to the next saved model", "Next", new Runnable() {
                    public void run() { CustomModel.next(); }
                })
                .action("clear", "Go back to the normal body", "Normal", new Runnable() {
                    public void run() { CustomModel.clear(); }
                })
                .num("height", "Height (blocks)", 0.5f, 4f, 0.1f, 1.8f)
                .bool("orig", "Keep the model's own size", false)
                .bool("menu", "Show it on the title screen", true)
                .bool("fparm", "Tung Tung Sahur: its arm in first person, and a bat instead of swords", true));
        customModel.note = "Pick a .bbmodel file (a Blockbench project with its texture inside) or a smooth .obj model (very big ones are shrunk when loading, so a small file loads much faster). It replaces your body in third person. Name bones head, left_arm, right_arm, left_leg, right_leg to make it walk. Only you see it.";
        loadScreen = mod(new Module("loadscreen", "Loading Screen", "Visual", false)
                .cycle("style", "Style", LoadScreen.STYLES, 0));
        loadScreen.note = "Your own character while you join a server or open a world, instead of the dirt background. It uses your Menu Background, your wings and the rest of your outfit.";
        menuSky = mod(new Module("menusky", "Menu Background", "Visual", true)
                .cycle("layout", "Main menu style", new String[]{"New (buttons left)", "Classic (buttons in the middle)"}, 0)
                .bool("logomatch", "Logo color matches the background", true)
                .cycle("theme", "Background style", SkyPic.plus(new String[]{"Swirl (my 3 colors)", "Nebula", "My picture / GIF", "Gradient (my 3 colors)", "Space (animated)", "Ocean sunset (animated)", "Midnight (dark blue)", "Cherry Valley", "Neon City"}, SkyPic.SKIES), 13)
                .action("choose", "My picture or GIF (.png .jpg .gif)", "Choose...", new Runnable() {
                    public void run() { CustomBg.choose(menuSky); }
                })
                .text("file", "Picture / GIF file path", "")
                .col("tint", "Nebula color (any color you like)", 0x3D5AFE)
                .col("c0", "Color 1 (gradient: top left)", 0x2D5BFF)
                .col("c1", "Color 2 (gradient: middle)", 0x86A8FF)
                .col("c2", "Color 3 (gradient: bottom right)", 0xF3F7FF)
                .num("speed", "Speed", 0.1f, 3f, 0.1f, 1f)
                .num("bright", "Brightness", 0.4f, 1.6f, 0.05f, 1f)
                .action("presetblue", "Blue and white (the normal look)", "Use", new Runnable() {
                    public void run() { skyPreset(menuSky, 3, 0x2D5BFF, 0x86A8FF, 0xF3F7FF); }
                })
                .action("presetdark", "Dark blue", "Use", new Runnable() {
                    public void run() { skyPreset(menuSky, 3, 0x040A22, 0x12307F, 0x3F6BFF); }
                })
                .section("BUTTON COLORS")
                .col("allcolor", "One color for everything", 0x3D5AFE)
                .action("applyall", "Use that color on every button", "Apply to all", new Runnable() {
                    public void run() { OpenMainMenu.applyAllColors(menuSky.color("allcolor")); }
                })
                .action("resetcolors", "Go back to the normal colors", "Reset", new Runnable() {
                    public void run() { OpenMainMenu.resetColors(); }
                })
                .col("btn_single", "Singleplayer button", 0xFFFFFF)
                .col("btn_multi", "Multiplayer button", 0xFFFFFF)
                .col("btn_hyp", "Server button", 0xFFFFFF)
                .col("btn_mods", "Mods button", 0x3D5AFE)
                .col("btn_mcset", "Minecraft Settings button", 0xFFFFFF)
                .col("btn_disc", "Discord box", 0x5865F2)
                .col("btn_cape", "Capes button (bottom)", 0x3D5AFE)
                .col("btn_theme", "Themes button (bottom)", 0x3D5AFE)
                .col("btn_lang", "Language button (bottom)", 0x3D5AFE)
                .col("btn_quit", "Close button (top right)", 0xFFFFFF));
        menuSky.note = "The background behind the title screen. Sakura Sunset is the normal one, and you can also switch it with the button at the top right of the title screen. Gradient is the blue and white look; pick your own three colors to change it. Swirl uses the same three colors in a moving swirl, Nebula is a glowing cloud in the one color you pick, and \"My picture / GIF\" uses your own .png, .jpg or animated .gif (videos like .mp4 cannot be played, turn them into a .gif first). Speed and brightness work for every style. Space and Ocean sunset are ready-made animated scenes (their colors are built in). Midnight is a calm dark blue night sky. Cherry Valley and Neon City are block worlds that slowly drift, and the painted game skies (Galaxy, Aurora, Blood Moon, Anime Day, Sakura Sunset, Ringed Planet, Deep Space and Emerald Storm) work here too.";
        gameSky = mod(new Module("gamesky", "Game Sky", "Visual", true)
                .cycle("theme", "Sky style", SkyPic.plus(new String[]{"Swirl (my 3 colors)", "Nebula", "My picture / GIF", "Gradient (my 3 colors)", "One color (my sky color)"}, SkyPic.SKIES), 3)
                .action("choose", "My picture or GIF (.png .jpg .gif)", "Choose...", new Runnable() {
                    public void run() { CustomBg.choose(gameSky); }
                })
                .text("file", "Picture / GIF file path", "")
                .col("tint", "Nebula color (any color you like)", 0x3D5AFE)
                .col("solid", "My sky color (One color style)", 0x6FA0FF)
                .col("c0", "Color 1 (gradient: top of the sky)", 0x040A22)
                .col("c1", "Color 2 (gradient: middle)", 0x12307F)
                .col("c2", "Color 3 (gradient: near the ground)", 0x3F6BFF)
                .num("speed", "Speed", 0.1f, 3f, 0.1f, 1f)
                .num("bright", "Brightness", 0.4f, 1.6f, 0.05f, 1f)
                .bool("sun", "Show the sun and moon", true)
                .bool("noclouds", "Hide Minecraft's clouds with a painted sky", true)
                .bool("stars", "Twinkling stars (Gradient style)", true)
                .action("presetdark", "Dark blue (the normal look)", "Use", new Runnable() {
                    public void run() { skyPreset(gameSky, 3, 0x040A22, 0x12307F, 0x3F6BFF); }
                })
                .action("presetday", "Light blue day", "Use", new Runnable() {
                    public void run() { skyPreset(gameSky, 3, 0x2D5BFF, 0x7FA2FF, 0xDCE7FF); }
                }));
        gameSky.note = "Painted skies (Galaxy, Aurora, Blood Moon, Anime Day, Sakura Sunset, Ringed Planet, Deep Space, Emerald Storm) are pictures all around you, so they cost no FPS. Gradient is a smooth dark blue sky with little stars (change the three colors for your own look, or press Light blue day). Pick \"My picture / GIF\" to wrap your own picture or GIF around the sky like a panorama (a wide picture looks best). Sky style: Nebula is a soft glowing sky that flows and swirls. Change \"Nebula color\" with the hue wheel and the whole sky changes to that color (red, blue, anything). Swirl is the old title-screen sky with its own three colors. It turns as you look around and the far-away ground fades into it too.";
        cosmetics = mod(Cosmetics.build());
        polyglass = mod(new Module("polyglass", "Polyglass", "Misc", true)
                .cycle("font", "Font", Ttf.NAMES, 0)
                .num("blur", "Blur (%)", 0f, 100f, 5f, 70f)
                .num("see", "How see-through (%)", 20f, 100f, 5f, 70f)
                .num("corners", "Round corners (%)", 0f, 150f, 10f, 100f)
                .col("tint", "Glass color", 0x1A2440));
        polyglass.lockedOn = polyglass.noSwitch = true;
        polyglass.note = "The glass look of the menu (Themes > Glass). Pick Minecraft as the font for the normal letters. With Effects quality on Low there is no blur, only see-through panels.";
        glassHud = mod(new Module("glasshud", "Glass Everywhere", "HUD", false)
                .bool("hud", "HUD pieces and the scoreboard", true)
                .bool("hotbar", "Hotbar", true)
                .bool("chat", "Chat", true)
                .bool("inventory", "Inventory and chests", true)
                .bool("invkeys", "Show your hotbar keys in the inventory", true)
                .bool("pause", "Pause menu", true)
                .num("blur", "Blur (%)", 0f, 100f, 5f, 60f)
                .num("see", "How see-through (%)", 20f, 100f, 5f, 75f)
                .col("tint", "Glass color", 0x1A2440));
        glassHud.note = "Frosted glass on your HUD, hotbar, chat, scoreboard, inventory, chests and pause menu. HUD pieces need \"Show background\" on, and the scoreboard needs the Scoreboard mod on. For this menu, pick Glass on the Themes page.";
        outfits = mod(new Module("outfits", "Dressing Room", "Cosmetics", true)
                .key("key", "Next favorite outfit", 0)
                .opens(new Runnable() {
                    public void run() { Minecraft mc = Minecraft.getMinecraft(); mc.displayGuiScreen(new OutfitScreen(mc.currentScreen)); }
                }));
        outfits.lockedOn = outfits.noSwitch = true;
        wings = mod(new Module("wings", "Wings", "Cosmetics", false)
                .cycle("wing", "Wing style", Wings.STYLES, 0)
                .bool("auto", "Use the wings' own colors", true)
                .col("color", "Color 1 (when their own colors are off)", 0xB45AFF)
                .col("color2", "Color 2 (when their own colors are off)", 0x0D0912)
                .bool("rainbow", "Rainbow effect", false)
                .num("size", "Size", 0.5f, 2f, 0.1f, 1f)
                .num("speed", "Flap speed", 0.2f, 3f, 0.1f, 1f)
                .bool("glow", "Glow", true)
                .num("glowamt", "Glow strength", 0.2f, 3f, 0.1f, 1f)
                .bool("eager", "Flap harder when you move or jump", true)
                .bool("fold", "Fold them more when you sneak", true)
                .bool("chest", "Hide them when you wear a chestplate", false)
                .section("PLACE")
                .num("up", "Up or down", -6f, 6f, 0.5f, 0f)
                .num("back", "Closer or further from your back", -2f, 5f, 0.5f, 0f)
                .num("open", "How far they open", -25f, 30f, 1f, 0f));
        wings.note = "Wings on your back, 30 styles made in Blender: 11 big ones, and 19 small ones that don't cover your screen in F5. Turn off \"their own colors\" to use your own two, or turn on Rainbow. Only you see them.";
        customSword = mod(new Module("customsword", "Custom Sword", "Cosmetics", false)
                .cycle("knife", "Knife", new String[]{"Butterfly", "Bayonet", "Katana", "Karambit", "Scythe", "Saber"}, 0)
                .cycle("katanaskin", "Katana skin (click to change)", KnifeSkins.KATANA, 0)
                .cycle("karambitskin", "Karambit skin (click to change)", KnifeSkins.KARAMBIT, 0)
                .cycle("scytheskin", "Scythe skin (click to change)", Scythe.SKIN_NAMES, 0)
                .cycle("saberskin", "Saber skin (click to change)", KnifeSkins.SABER, 0)
                .key("key", "Inspect key", com.openclient.compat.Keyboard.KEY_V)
                .col("color", "Blade color (white = its own look)", 0xFFFFFF)
                .bool("persword", "Different color for each sword", false)
                .col("cwood", "Wood sword color", 0xB9763A)
                .col("cstone", "Stone sword color", 0x9AA0A8)
                .col("ciron", "Iron sword color (white = its own look)", 0xFFFFFF)
                .col("cgold", "Gold sword color", 0xFFC928)
                .col("cdiamond", "Diamond sword color", 0x35DDE6)
                .num("size", "Size", 0.6f, 1.5f, 0.05f, 1f)
                .num("speed", "Animation speed", 0.5f, 2f, 0.1f, 1f)
                .num("lower2", "Height (higher number = lower, less arm)", 0f, 0.4f, 0.01f, 0.18f)
                .bool("arm", "Show your arm holding it", true)
                .bool("fp", "Show it in first person", true)
                .bool("third", "Hold it in F5 too", true)
                .cycle("combo", "Combo length (Katana, Karambit, Scythe, Saber)", new String[]{"3 hits", "4 hits", "5 hits"}, 2)
                .bool("trail", "Katana light trail", true)
                .action("preview", "Watch the animations", "Preview", new Runnable() {
                    public void run() { Minecraft.getMinecraft().displayGuiScreen(new KnifePreview(Minecraft.getMinecraft().currentScreen)); }
                }));
        // only show what matters right now: the skin button for the Scythe, and one color or five
        customSword.opt("katanaskin").showIf = new Module.ShowIf() { public boolean show() { return Knives.isKatana(); } };
        customSword.opt("karambitskin").showIf = new Module.ShowIf() { public boolean show() { return Knives.isKarambit(); } };
        customSword.opt("saberskin").showIf = new Module.ShowIf() { public boolean show() { return Knives.isSaber(); } };
        customSword.opt("scytheskin").showIf = new Module.ShowIf() { public boolean show() { return Knives.isScythe(); } };
        customSword.opt("color").showIf = new Module.ShowIf() { public boolean show() { return !Knives.perSword(); } };
        for (String k : Knives.SWORD_KEYS)
            customSword.opt(k).showIf = new Module.ShowIf() { public boolean show() { return Knives.perSword(); } };
        customSword.note = "The Katana, Karambit, Scythe and Saber each have 8 skins: pick the knife first and its skin button shows up right below. Every sword you hold becomes a knife: the Butterfly (its handles flip open), the Bayonet, the Sakura Katana (held with both hands, with its own 3/4/5-hit combo and a light trail), the Karambit (spins out on its ring, with its own 3/4/5-hit combo and two inspects), the Scythe (a one-handed grim reaper scythe with a glowing edge, its own 3/4/5-hit combo and a two-hand spin inspect; it has 8 skins), or the Green Saber (a curved green blade with black cracks, a silver edge and gold parts, its own 3/4/5-hit combo and a one-handed spin inspect). Turn on \"Different color for each sword\" to give your wood, stone, iron, gold and diamond swords their own color. It pulls out when you switch to it, does a smooth 3-hit combo when you hit (spam clicking never makes it go crazy), blocks flat across the screen like a Minecraft sword (with block-hit taps), and press V to inspect it. Only you see it.";
        hats = mod(new Module("hats", "Hats", "Cosmetics", false)
                .cycle("hat", "Hat", Wear.HATS, 0)
                .num("hsize", "Size", 1f, 3.5f, 0.05f, 2.5f)
                .num("hup", "Height (slide up or down the side of your head)", -3f, 3f, 0.25f, 0f)
                .num("spread", "Spread (further out or closer in)", -2f, 3f, 0.25f, 0f)
                .bool("fire", "Fire between the horns", true)
                .num("fsize", "Fire size", 0.5f, 2f, 0.05f, 1f)
                .col("fcolor", "Fire color (white = real fire)", 0xFFFFFF)
                .num("hspeed", "Animation speed", 0f, 3f, 0.1f, 1f)
                .bool("helmet", "Show it with a helmet on too", true)
                .section("PLACE")
                .num("tilt", "Tilt back or forward", -40f, 40f, 1f, 0f)
                .num("hback", "Forward or back on your head", -4f, 4f, 0.5f, 0f));
        Wear.place(CosModel.options(hats.section("SETTINGS").num("wsize", "Size", 0.6f, 1.6f, 0.05f, 1f).num("wspeed", "Animation speed", 0f, 3f, 0.1f, 1f)));
        for (String k : new String[]{"hsize", "hup", "spread", "fire", "fsize", "fcolor", "hspeed", "tilt", "hback"})          // the horns have their own settings
            hats.opt(k).showIf = new Module.ShowIf() { public boolean show() { return hats.getI("hat") == 0; } };
        for (String k : new String[]{"wsize", "wspeed", "wup", "wfwd", "wtilt", "cmode", "cglow"})
            hats.opt(k).showIf = new Module.ShowIf() { public boolean show() { return hats.getI("hat") != 0; } };
        for (final String k : new String[]{"cc1", "cc2"}) {
            final Module.ShowIf was = hats.opt(k).showIf;
            hats.opt(k).showIf = new Module.ShowIf() { public boolean show() { return hats.getI("hat") != 0 && was.show(); } };
        }
        masks = mod(Wear.place(CosModel.options(new Module("masks", "Masks", "Cosmetics", false)
                .cycle("mask", "Mask", Wear.MASKS, 1)
                .num("wsize", "Size", 0.6f, 1.6f, 0.05f, 1f)
                .num("wspeed", "Animation speed", 0f, 3f, 0.1f, 1f)
                .bool("helmet", "Show it with a helmet on too", true))));
        masks.note = "A mask on your face. You can wear it together with a hat. You see it in F5, in your inventory and on the title screen, never in first person, so it cannot block your view. Only you see it.";
        pets = mod(CosModel.options(new Module("pets", "Pets", "Cosmetics", false)
                .cycle("pet", "Pet", Wear.PETS, 5)
                .cycle("side", "Where it floats", new String[]{"Right shoulder", "Left shoulder", "Behind you"}, 0)
                .num("wsize", "Size", 0.4f, 2f, 0.05f, 1f)
                .num("far", "How far away", 0.7f, 2f, 0.05f, 1f)
                .num("wup", "Up or down", -10f, 10f, 0.5f, 0f)
                .num("wspeed", "Animation speed", 0f, 3f, 0.1f, 1f)
                .bool("bob", "Float up and down", true)
                .bool("spin", "Coins, the black hole and the UFO turn around", true)
                .bool("look", "Looks where you look", true))
                .section("FIRST PERSON")
                .bool("fp", "Show in first person", true)
                .num("fpfar", "How far away", 0.8f, 2.5f, 0.05f, 1.2f)
                .num("fpup", "Up or down", -8f, 8f, 0.5f, 0f));
        pets.note = "A little friend that floats next to you. In first person it stays at the edge of your screen. Only you see it.";
        auras = mod(CosModel.options(new Module("auras", "Auras", "Cosmetics", false)
                .cycle("aura", "Aura", Auras.AURAS, 0)
                .num("size", "Ring size", 0.6f, 1.8f, 0.05f, 1f)
                .num("tall", "Height", 0.4f, 1.8f, 0.05f, 1f)
                .num("many", "How much floats around", 0f, 1.5f, 0.1f, 1f)
                .num("speed", "Animation speed", 0.2f, 2.5f, 0.1f, 1f)
                .bool("still", "Only while you stand still", false))
                .section("FIRST PERSON")
                .bool("fp", "Show in first person (when you look down)", true)
                .bool("fpbridge", "Hide it while you bridge (holding blocks or sneaking)", true)
                .num("fpstrength", "Strength in first person (%)", 10f, 100f, 5f, 60f));
        auras.note = "A ring around your feet: fire, lightning, petals, runes, darkness, ice, light, a galaxy, a water dragon or money. In first person you see it when you look down, but it hides while you bridge. Only you see it.";
        trails = mod(CosModel.options(new Module("trails", "Trails", "Cosmetics", false)
                .cycle("trail", "Trail", Auras.TRAILS, 0)
                .num("len", "Length (seconds)", 0.3f, 4f, 0.1f, 1.2f)
                .num("width", "Width", 0.4f, 1.6f, 0.05f, 1f)
                .num("strength", "Strength (%)", 10f, 100f, 5f, 100f)
                .bool("sprint", "Only while you sprint", false))
                .section("FIRST PERSON")
                .bool("fp", "Show in first person", true)
                .bool("fpbridge", "Hide it while you bridge (holding blocks or sneaking)", true));
        trails.note = "What you leave behind while you run: petals, fire, lightning, a galaxy, a rainbow, shadows of yourself, money, water, pixels or glowing footprints. In first person you see it when you turn around, and nothing shows close to your eyes. Only you see it.";
        hats.note = "A hat on your head (you see it in F5, in your inventory and on the title screen, never in first person). Pick one of 17: horns with fire between them, helmets, crowns, a halo and more. Only you see it.";
        ghost = mod(new Module("ghost", "Ghost Module", "Cosmetics", false)
                .num("vis", "How solid you look (low = more see-through)", 0.05f, 1f, 0.05f, 0.35f)
                .bool("others", "Also make other players see-through (only on your screen)", false)
                .bool("hidearmor", "Hide armor while ghost (armor would stay solid)", true)
                .bool("rainbow", "Rainbow effect (also colors the floating ghost)", false)
                .num("rspeed", "Rainbow speed", 0.2f, 3f, 0.1f, 1f)
                .bool("floater", "Floating ghost that flies around me", true)
                .col("floatcolor", "Floating ghost color (hue wheel)", 0xA8C0FF)
                .num("floatsize", "Floating ghost size", 0.5f, 3f, 0.1f, 1f)
                .cycle("fpmode", "Floating ghost in first person", new String[]{"Comes and goes", "Always visible", "Never on screen"}, 0)
                .num("wait", "Seconds between visits (Comes and goes)", 5f, 180f, 5f, 45f)
                .bool("tpshow", "Show the floating ghost in third person", true));
        ghost.note = "Makes your player see-through like a ghost. Slide it to choose how clear you are: low = almost invisible, high = almost solid. Turn on Rainbow for color-changing skin. A small floating ghost can also fly around you. Only changes how YOU see things; other people see nothing.";
        ranks = mod(new Module("ranks", "Ranks", "Cosmetics", false)
                .cycle("rank", "Rank", Ranks.RANKS, 5)
                .cycle("plus", "Plus color (MVP+ and MVP++)", Ranks.PLUS_NAMES, 0)
                .cycle("bracket", "MVP++ rank color", new String[]{"Gold", "Aqua"}, 0)
                .bool("chat", "Also change my rank in my chat messages", true)
                .bool("hiderank", "Hide the rank in the tab list while in a game (lobbies keep it)", false));
        ranks.note = "Puts a rank in front of your name: VIP, VIP+, MVP, MVP+ or MVP++, colored like Hypixel. For MVP+ and MVP++ you choose the plus color, and MVP++ can be gold or aqua. Only you see it (above your head in third person and in your own chat messages); other players still see your real rank. The \"Hide the rank\" switch removes the rank (and keeps the name color) in the tab list only, and only while you are in a game, not in lobbies.";
        stars = mod(new Module("stars", "Change Hypixel Stars", "Cosmetics", false)
                .textLen("count", "Your stars (type a number, 0 to 5000)", "100", 6)
                .bool("rainbow", "Rainbow stars", false)
                .bool("xp", "Also show it as the green level number above the hotbar", true)
                .bool("tab", "Show it in the tab list (player list)", true)
                .bool("board", "Show it on the leaderboard (scoreboard Level line)", true)
                .bool("hidestar", "Hide the star in the tab list while in a game (lobbies keep it)", false));
        stars.note = "Type the Bedwars star number you want in front of your name. It follows Hypixel's prestige colors and symbols and shows in your name tag, your chat, the tab list and the leaderboard (scoreboard), each with its own on/off switch, together with your Rank (order: star, rank, name). The highest Hypixel has is 5000; anything above it shows a warning and nothing changes. Colors from 3100 stars up are our best guess of Hypixel's. The \"Hide the star\" switch removes the star from the tab list only, and only while you are in a game, not in lobbies. Only you see it.";
        menuFps = mod(new Module("menufps", "Main Menu FPS", "Visual", true)
                .bool("unlimited", "Unlimited", true)
                .num("limit", "FPS limit (when Unlimited is off)", 30f, 360f, 5f, 144f));
        menuFps.note = "Minecraft limits the title screen to 60 FPS. This lifts that. It is always on, and Unlimited unless you set a limit yourself.";
        hideArmor = mod(new Module("hidearmor", "Hide Armor", "Visual", false)
                .cycle("who", "Whose armor", new String[]{"Only mine", "Everyone"}, 0));
        hideArmor.note = "Takes the armor off the picture so you can see your skin (like on Hypixel). It is only how it looks: you are still protected. Armor is also hidden by itself while an emote plays.";
        motionBlur = mod(new Module("motionblur", "Motion Blur", "Visual", false)
                .num("strength", "Blur amount", 0.1f, 0.9f, 0.05f, 0.5f));
        motionBlur.note = "Blends the last picture into the new one so quick turning looks smooth. The HUD stays sharp. It looks the same at any FPS.";
        colorSat = mod(new Module("colorsat", "Color Saturation", "Visual", false)
                .num("amount", "Saturation (1 = normal)", 0f, 2f, 0.05f, 1.3f));
        colorSat.note = "Makes colors stronger (above 1) or paler (below 1, 0 = black and white) in the game world.";
        itemPhysics = mod(new Module("itemphysics", "Item Physics", "Visual", false)
                .bool("tumble", "Tumble in the air", true));
        itemPhysics.note = "Dropped items lie on the ground instead of floating and spinning, and tumble while they fly.";
        oldAnim = mod(new Module("oldanim", "1.7 Visuals", "Visual", false)
                .bool("swinguse", "Swing your arm while blocking, eating or drawing a bow", true));
        oldAnim.note = "Brings back the old 1.7 look in first person: hold right-click with a sword to block like in 1.8 (the sword turns across your screen), and your arm still swings when you click while blocking, eating, drinking or pulling a bow. Only you see it.";
        weather = mod(new Module("celestialweather", "Celestial Weather", "Visual", true)
                .bool("dust", "Stardust around you", true)
                .num("amount", "Stardust amount", 20f, 300f, 10f, 120f)
                .bool("meteors", "Meteor showers", true)
                .num("rate", "Meteor how often", 0.3f, 3f, 0.1f, 1f)
                .bool("rain", "Glowing rain", true)
                .bool("night", "Only at night", false)
                .col("c1", "Main color", 0x8FA8FF)
                .col("c2", "Second color", 0x55FFFF));
        weather.note = "Soft glowing effects in the world: stardust floats around you, meteors streak across the sky (sometimes a whole shower) and when it rains the drops glow in your colors. It looks best at night.";
        fpsBoost = mod(new Module("fpsboost", "FPS", "Misc", false)
                .opens(new Runnable() { public void run() { com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft(); mc.displayGuiScreen(new FpsScreen(mc.currentScreen)); } }));
        rawInput = mod(new Module("rawinput", "Raw Input Mouse", "Misc", true));
        rawInput.note = "Reads your mouse straight from the hardware, so Windows pointer acceleration cannot change your aim. This Minecraft version always does that by itself, so it is always on.";
        hotbarLock = mod(new Module("hotbarlock", "Disable Hotbar Scrolling", "Misc", false)
                .section("SLOTS THE WHEEL SKIPS")
                .bool("s1", "Slot 1", true).bool("s2", "Slot 2", true).bool("s3", "Slot 3", true)
                .bool("s4", "Slot 4", true).bool("s5", "Slot 5", true).bool("s6", "Slot 6", true)
                .bool("s7", "Slot 7", true).bool("s8", "Slot 8", true).bool("s9", "Slot 9", true)
                .section("SETTINGS")
                .bool("marks", "Mark the skipped slots on your hotbar in the game", true));
        hotbarLock.note = "Pick the slots the mouse wheel must skip. Scrolling jumps over them and lands only on the other slots (for example skip 1 and 2, scroll through 3 to 9). Number keys still select any slot. Red slots in the preview are skipped. With every slot picked the wheel does nothing. Menus still scroll.";
        memSaver = mod(new Module("memsaver", "Memory Saver", "Misc", true)
                .num("limit", "Clean when memory use is above (%)", 40f, 90f, 5f, 40f)
                .num("gap", "At least this many seconds between cleans", 15f, 300f, 5f, 60f)
                .bool("menus", "Also clean when you open a menu or leave a world", true)
                .bool("tell", "Tell me in chat when it cleans (so you can see it work)", true));
        memSaver.note = "Asks Java to throw away memory the game no longer uses. It waits for a calm moment (a menu is open) so you do not get a stutter in a fight. If memory gets nearly full it cleans right away. The game can only use the RAM you gave it in the launcher, so also check that slider.";
        perfBoost = mod(new Module("perfboost", "Performance Boost", "Misc", true)
                .section("SODIUM")
                .action("sodium", "Sodium is not installed (free, the most FPS)", "Get it", new Runnable() {
                    public void run() { FpsBoost.openSodiumPage(); }
                })
                .section("HIDE THINGS THAT ARE FAR AWAY (128 = never hide)")
                .num("mobs", "Mobs and animals farther than (blocks)", 16f, 128f, 4f, 48f)
                .num("players", "Other players farther than (blocks)", 32f, 128f, 4f, 128f)
                .num("stands", "Holograms and NPC stands farther than (blocks)", 16f, 128f, 4f, 48f)
                .num("names", "Name tags farther than (blocks)", 16f, 128f, 4f, 64f)
                .num("items", "Dropped items farther than (blocks)", 8f, 128f, 4f, 32f)
                .section("PARTICLES")
                .num("particles", "Most particles at once (4000 = no limit)", 100f, 4000f, 100f, 1000f)
                .section("MINECRAFT SETTINGS")
                .action("boost", "Set Minecraft's settings for the most FPS", "Boost", new Runnable() {
                    public void run() { FpsBoost.boostSettings(); }
                })
                .action("undo", "Put my old Minecraft settings back", "Undo", new Runnable() {
                    public void run() { FpsBoost.undoSettings(); }
                })
                .action("fpsscreen", "All the settings that raise FPS, one by one", "Open", new Runnable() {
                    public void run() { com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft(); mc.displayGuiScreen(new FpsScreen(mc.currentScreen)); }
                }));
        perfBoost.opt("sodium").hidden = FpsBoost.sodium();              // only shown when Sodium is missing
        perfBoost.note = "More FPS without changing how close-up things look: the game stops drawing things that are too far away to matter, and big piles of particles (explosions, bed breaks) are trimmed. Everything you can hit is much closer than these limits, so fights are not affected. Turn a slider to 128 and that thing is never hidden. Boost turns off clouds, entity shadows, biome blend and VSync and unlocks your FPS; Undo puts your old settings back."
                + (FpsBoost.sodium() ? " Sodium is installed, so you already get its big FPS boost too." : " For the biggest boost, put Sodium in your mods folder (press Get it).");
        discordRpc = mod(new Module("discordrpc", "Discord Status", "Misc", true)
                .text("appid", "Discord app ID (leave it as it is)", DiscordRpc.DEFAULT_APP));
        discordRpc.note = "Shows that you are playing OpenClient, with a timer, on your Discord profile. Just have the Discord app open on your PC. It only talks to the Discord app on your own computer, and the server you play on is never shown.";
        ALL.remove(discordRpc);                                        // always on: it has no card and no switch
        unfocusedFps = mod(new Module("unfocusedfps", "Background FPS Limit", "Misc", true)
                .num("limit", "FPS while the game is in the background", 5f, 60f, 5f, 15f));
        unfocusedFps.note = "When you click away from the game (alt-tab), it drops to this FPS so your PC stays cool and other apps run smoother. Your normal FPS comes back the moment you click into the game again.";
        chatTime = mod(new Module("chattime", "Chat Timestamps", "Misc", false)
                .cycle("format", "Clock", new String[]{"24 hour (14:05)", "12 hour (2:05 PM)"}, 0)
                .bool("seconds", "Show seconds", false)
                .cycle("look", "Look", QolMods.STAMP_LOOKS, 0)
                .cycle("color", "Time color", QolMods.STAMP_COLOR_NAMES, 0));
        chatTime.note = "Puts the time in front of every chat message, so you know when it was sent. Pick how it looks and its color (Minecraft chat only has its 16 colors).";
        chat = mod(new Module("chat", "Chat Settings", "Misc", true)
                .bool("compact", "Compact chat: the same message again shows once with (x2)", true)
                .bool("colors", "Colors in chat", true)
                .section("SIZE")
                .num("scale", "Text size (%) (over 100 = bigger than normal)", 25f, 150f, 5f, 100f)
                .num("width", "Width (pixels)", 40f, 320f, 10f, 320f)
                .num("hopen", "Height when chat is open (pixels)", 20f, 180f, 10f, 180f)
                .num("hclosed", "Height when chat is closed (pixels)", 20f, 180f, 10f, 90f)
                .num("opacity", "Background (%)", 10f, 100f, 5f, 100f)
                .action("reset", "Back to the normal Minecraft chat", "Reset", new Runnable() {
                    public void run() { QolMods.resetChat(); }
                }));
        chat.note = "Changes Minecraft's own chat: text size, how wide and tall it is, and the background. Compact chat: when the server sends the exact same message again, it is shown once with a counter like (x3) instead of filling your chat. The first time you turn this on it copies your current chat settings.";
        serverBtn = mod(new Module("serverbtn", "Server Button", "Misc", true)
                .textLen("name", "Button text (any name you want)", "Play Hypixel", 24)
                .textLen("ip", "Server address", "mc.hypixel.net", 60));
        serverBtn.note = "The quick-join button on the title screen, next to Mods. Change what it says and which server it joins. It is always there.";
        // older versions kept these in Menu Background: carry them over once
        if (Settings.getStr("serverbtn.name", "").isEmpty() && !Settings.getStr("menusky.srvname", "").isEmpty())
            Settings.set("serverbtn.name", Settings.getStr("menusky.srvname", ""));
        if (Settings.getStr("serverbtn.ip", "").isEmpty() && !Settings.getStr("menusky.srvip", "").isEmpty())
            Settings.set("serverbtn.ip", Settings.getStr("menusky.srvip", ""));
        hudBorders = mod(new Module("hudborders", "HUD Borders", "HUD", true)
                .opens(new Runnable() {
                    public void run() {
                        com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft();
                        mc.displayGuiScreen(new BordersScreen(mc.currentScreen));
                    }
                }));
        hudBorders.note = "Turn a border on and pick its color for every HUD piece in one place. Turn this mod off to hide every border at once.";
        hudThemes = mod(new Module("hudthemes", "HUD Themes", "HUD", true)
                .bool("follow", "Always match my outfit", false)
                .opens(new Runnable() {
                    public void run() {
                        com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft();
                        mc.displayGuiScreen(new HudThemeScreen(mc.currentScreen));
                    }
                }));
        hudThemes.lockedOn = hudThemes.noSwitch = true;
        hudThemes.note = "One click gives your whole HUD matching colors, borders and backgrounds.";
        autoGg = mod(new Module("autogg", "Auto GG", "Server", false)
                .textLen("msg", "Message", "gg", 30)
                .num("delay", "Wait (seconds)", 0f, 5f, 0.5f, 1f)
                .section("GAME START")
                .bool("gl", "Also say a message when a game starts", false)
                .textLen("glmsg", "Start message", "gl", 30)
                .num("gldelay", "Wait after the game starts (seconds)", 0f, 5f, 0.5f, 1f));
        autoGg.note = "Says your message in chat once when a Hypixel game ends (when the game shows the winner or the reward summary). Turn on \"Also say a message when a game starts\" to say gl (or anything you like) when a game begins. Only once per game each.";
        noAchieve = mod(new Module("noachieve", "Hide Achievement Popups", "Misc", false)
                .bool("recipes", "Also hide \"new recipe unlocked\" popups", true)
                .bool("tutorial", "Also hide tutorial hints (like \"move with WASD\")", true));
        noAchieve.note = "Stops the achievement box from popping up at the top right of your screen (and, if you want, the new recipe and tutorial boxes). OpenClient's own popups still show.";
        chatCopy = mod(new Module("chatcopy", "Copy Chat", "Misc", true)
                .bool("notime", "Leave out the time (from Chat Timestamps)", true));
        chatCopy.note = "Open chat (T) and right-click any message to copy it (on a name it opens the Name Menu instead). Hold Shift while you right-click to copy it with its color codes (like &a), handy for nicknames and ranks. It only goes to your own clipboard.";
        gallery = mod(new Module("gallery", "Screenshot Gallery", "Misc", true)
                .opens(new Runnable() {
                    public void run() {
                        com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft();
                        mc.displayGuiScreen(new GalleryScreen(mc.currentScreen));
                    }
                }));
        gallery.note = "See your screenshots (F2) right in the game. Click one to see it big, use the arrow keys to flip through, copy it to paste in Discord, or delete it. Nothing is ever uploaded.";
        KillAudio.migrate();
        killFx = mod(new Module("killfx", "Kill Effects", "Cosmetics", false)
                .cycle("effect", "Effect (click to change)", KillFx.NAMES, 0)
                .cycle("which", "Play it for", KillFx.WHICH, 0)
                .bool("bigfinal", "Bigger effect on final kills", true)
                .col("color", "Effect color (white = its own colors)", 0xFFFFFF)
                .num("size", "Size", 0.6f, 1.6f, 0.05f, 1f)
                .num("speed", "Speed", 0.5f, 2f, 0.1f, 1f)
                .action("test", "See it now (closes this menu)", "Test", new Runnable() {
                    public void run() { KillFx.test(false); }
                })
                .action("testfinal", "See the final kill version", "Test final", new Runnable() {
                    public void run() { KillFx.test(true); }
                }));
        killFx.note = "Plays an effect where the player you killed was, with their own skin. It reads the kill messages in chat on Hypixel. If you play nicked, it can't tell it was you. Only you see it, and it never changes how you hit.";
        hitFx = mod(MoreFx.options(new Module("hitfx", "Hit Effects", "Cosmetics", false)
                .cycle("effect", "Effect (click to change)", MoreFx.HITS, 0), 1f)
                .bool("combo", "Only while you have a combo", false)
                .bool("players", "Only on players", false)
                .action("test", "See it now (closes this menu)", "Test", new Runnable() {
                    public void run() { MoreFx.test(hitFx); }
                }));
        hitFx.note = "A small burst where you hit someone. It fades in half a second, so you can still see who you are fighting. Only you see it, and it never changes how you hit.";
        winFx = mod(MoreFx.options(new Module("winfx", "Win Effects", "Cosmetics", false)
                .cycle("effect", "Effect (click to change)", MoreFx.WINS, 0), 1f)
                .action("test", "See it now (closes this menu)", "Test", new Runnable() {
                    public void run() { MoreFx.test(winFx); }
                }));
        winFx.note = "Plays around you when the VICTORY title shows up at the end of a game: fireworks, a golden dragon, gold rain, a sakura storm, a ring of swords, a galaxy, a stage with a crowd or a meteor shower. Only you see it.";
        killStreak = mod(CosModel.options(new Module("killstreak", "Kill Streaks", "Cosmetics", false)
                .num("k1", "Kills for level 1", 1f, 20f, 1f, 3f)
                .num("k2", "Kills for level 2", 2f, 30f, 1f, 5f)
                .num("k3", "Kills for level 3", 3f, 50f, 1f, 10f)
                .num("grow", "How much your aura grows (%)", 0f, 150f, 10f, 100f)
                .num("strength", "Burst strength (%)", 10f, 100f, 5f, 100f)
                .bool("text", "Show \"5 KILL STREAK!\" above your hotbar", true)
                .bool("sound", "Play a sound", false)
                .action("test", "See it now: level 1, then 2, then 3 (closes this menu)", "Test", new Runnable() {
                    public void run() { KillStreak.test(); }
                })));
        killStreak.note = "At 3, 5 and 10 kills without dying a burst goes off around you and your aura gets bigger and brighter. It goes back to normal when you die. No aura on? Then you only get the burst. It counts kills and final kills in Hypixel Bed Wars.";
        blockGlow = mod(CosModel.options(new Module("blockglow", "Block Trails", "Cosmetics", false)
                .cycle("style", "Style", BlockGlow.STYLES, 0)
                .num("time", "How long it glows (seconds)", 0.3f, 3f, 0.1f, 1f)
                .num("strength", "Strength (%)", 10f, 100f, 5f, 80f)));
        blockGlow.note = "Every block you place glows for about a second, so you leave a line of light while you bridge. Its own colors = the color of the block (red wool glows red). Only you see it, and it never places blocks for you.";
        shotTrails = mod(CosModel.options(new Module("shottrails", "Bow and Pearl Trails", "Cosmetics", false)
                .bool("bow", "Behind my arrows", true)
                .cycle("bowstyle", "Arrow trail", ShotTrails.STYLES, 1)
                .bool("pearl", "Behind my ender pearls", true)
                .cycle("pearlstyle", "Pearl trail", ShotTrails.STYLES, 3)
                .num("len", "Length (seconds)", 0.3f, 3f, 0.1f, 1f)
                .num("width", "Size", 0.4f, 2f, 0.05f, 1f)
                .num("strength", "Strength (%)", 10f, 100f, 5f, 100f)));
        shotTrails.note = "A trail behind the arrows you shoot and the pearls you throw. Other players' arrows and pearls never get one. Only you see it.";
        spawnFx = mod(new Module("spawnfx", "Spawn Effects", "Cosmetics", false)
                .cycle("effect", "Effect (click to change)", SpawnFx.NAMES, 0)
                .cycle("when", "Play it", SpawnFx.WHEN, 0)
                .col("color", "Effect color (white = its own colors)", 0xFFFFFF)
                .num("speed", "Speed", 0.5f, 2f, 0.1f, 1f)
                .num("strength", "Strength of the lights (%)", 20f, 100f, 5f, 100f)
                .action("preview", "Watch the effects", "Preview", new Runnable() {
                    public void run() { com.openclient.compat.Minecraft.getMinecraft().displayGuiScreen(new SpawnPreview(com.openclient.compat.Minecraft.getMinecraft().currentScreen)); }
                })
                .action("test", "See it in the game (closes this menu)", "Test", new Runnable() {
                    public void run() { SpawnFx.test(); }
                }));
        spawnFx.note = "You arrive with a show every time you spawn in: when you join a world, a server or a lobby, when a Bed Wars game starts and when you respawn. The camera looks at you from the front for about a second, then you are back in first person by itself. Walking, clicking or getting hit ends it right away, and it doesn't play if you are already running when you spawn. Only you see it.";
        killSound = mod(new Module("killsound", "Kill Sounds", "Server", false)
                .bool("finals", "Final kills", true)
                .bool("kills", "Normal kills", false)
                .bool("beds", "Beds you break", true)
                .cycle("sound", "Sound", KillAudio.CHOICES, 0)
                .action("choose", "Your own sound (.ogg or .wav)", "Choose...", new Runnable() {
                    public void run() { KillAudio.choose("killsound"); }
                })
                .num("volume", "Volume (%)", 10f, 100f, 10f, 70f)
                .action("test", "Hear it", "Test", new Runnable() {
                    public void run() { GameEvents.testSound(); }
                }));
        killSound.note = "Plays a little sound when YOU get a final kill in Bed Wars on Hypixel (and, if you want, normal kills and beds). It reads the kill messages in chat. If you play nicked, it can't tell it was you. Want your own sound? Press Choose... and pick a short .ogg or .wav file (an .mp3 has to be turned into .ogg first). It is copied into your OpenClient folder and never uploaded.";
        KillAudio.note(killSound);
        comboSound = mod(new Module("combosound", "Combo Sound", "Mechanic", false)
                .num("min", "Start at this many hits in a row", 1f, 10f, 1f, 2f)
                .bool("rise", "Higher sound for every hit", true)
                .cycle("sound", "Sound", KillAudio.COMBO_CHOICES, 0)
                .action("choose", "Your own sound (.ogg or .wav)", "Choose...", new Runnable() {
                    public void run() { KillAudio.choose("combosound"); }
                })
                .num("volume", "Volume (%)", 10f, 100f, 10f, 50f)
                .action("test", "Hear it", "Test", new Runnable() {
                    public void run() { KillAudio.playCombo(comboSound, 4); }
                }));
        comboSound.note = "Plays a little sound for every hit in your combo, a bit higher each time, so you can hear your combo grow. Want your own sound? Press Choose... and pick a short .ogg or .wav file (an .mp3 has to be turned into .ogg first). It is copied into your OpenClient folder and never uploaded.";
        KillAudio.note(comboSound);
        simpleF3 = mod(new Module("simplef3", "Simple F3", "Misc", false)
                .bool("light", "Show light level", false)
                .bool("ping", "Show ping", true)
                .bool("time", "Show time of day", false));
        simpleF3.note = "Press F3 and you get a short, clean list instead of Minecraft's wall of text: FPS, your coordinates, the block you stand on, which way you face and the biome (plus light, ping and time if you want). Turn this off for Minecraft's normal F3.";
        skipFront = mod(new Module("skipfront", "Skip Front View", "Mechanic", false));
        skipFront.note = "F5 only switches between first person and the view from behind you. The front view (looking at your own face) is skipped.";
        f5Cross = mod(new Module("f5crosshair", "Crosshair in F5", "Visual", false));
        f5Cross.note = "Shows your crosshair in third person too, so you can still aim. Uses your Custom Crosshair when that mod is on.";
        questReminder = mod(new Module("questreminder", "Quest Reminder", "Server", false));
        questReminder.note = "Once a day, the first time you are in a Hypixel Bed Wars lobby, a chat message reminds you to do your daily Bed Wars quests. Only you see it.";
        chatMacros = mod(new Module("chatmacros", "Chat Macros", "Server", false)
                .section("READY-MADE")
                .key("k_rejoin", "/rejoin (back into the game you left)", 0)
                .key("k_lobby", "/l (go to the lobby)", 0)
                .key("k_warp", "/p warp (bring your party to you)", 0)
                .key("k_party", "/chat p (switch to party chat)", 0)
                .key("k_all", "/chat a (back to all chat)", 0)
                .key("k_gl", "Say gl", 0)
                .section("YOUR OWN")
                .textLen("m1", "Message 1", "", 100).key("c1", "Key for message 1", 0)
                .textLen("m2", "Message 2", "", 100).key("c2", "Key for message 2", 0)
                .textLen("m3", "Message 3", "", 100).key("c3", "Key for message 3", 0)
                .textLen("m4", "Message 4", "", 100).key("c4", "Key for message 4", 0)
                .textLen("m5", "Message 5", "", 100).key("c5", "Key for message 5", 0));
        chatMacros.note = "Pick a key and pressing it sends that message or command, just like typing it and pressing Enter. One message per key press (at most once a second each), so it follows Hypixel's rules. Type anything you want in Your own: a message or a command like /p list.";
        autoCopy = mod(new Module("autocopy", "Auto-Copy Screenshots", "Misc", false)
                .bool("tell", "Tell me in chat when it is copied", true));
        autoCopy.note = "After you take a screenshot (F2, or Photo Mode's keys), the picture is put on your clipboard right away, ready to paste in Discord. Nothing is uploaded.";
        benchmark = mod(new Module("benchmark", "Smooth Score", "Misc", true)
                .action("start", "Run the smoothness test", "Start", new Runnable() {
                    public void run() { SmoothScore.startFromMenu(); }
                })
                .cycle("len", "Test length", new String[]{"15 seconds", "30 seconds", "60 seconds"}, 1)
                .bool("pic", "Save a picture to share (no name, no server)", true)
                .bool("screen", "Show the result when it is done", true)
                .action("tune", "Try settings and keep the smoothest (asks first)", "Auto-Tune", new Runnable() {
                    public void run() { com.openclient.compat.Minecraft mc = com.openclient.compat.Minecraft.getMinecraft(); mc.displayGuiScreen(new AutoTuneScreen(mc.currentScreen)); }
                }));
        benchmark.note = "Join a world, press Start and play or look around normally. It times every frame and gives one score from 0 to 100: "
                + "your average FPS, your 1% and 0.1% lows (the dips you feel as stutters), your longest freeze, and how many frames were slower than 60, 30 and 20 FPS. "
                + "A picture you can share is saved with your screenshots. It has no player name and no server on it.";
        SmoothScore.baseNote = benchmark.note;
        Extras.baseBenchNote = benchmark.note;
        soundMixer = mod(new Module("soundmixer", "Sound Mixer", "Misc", false)
                .num("steps", "Footsteps (%)", 0f, 100f, 5f, 100f)
                .num("hits", "Hits and hurt sounds (%)", 0f, 100f, 5f, 100f)
                .num("boom", "Explosions: TNT and fireballs (%)", 0f, 100f, 5f, 100f)
                .num("bows", "Bow shots (%)", 0f, 100f, 5f, 100f)
                .num("blocks", "Breaking and placing blocks (%)", 0f, 100f, 5f, 100f)
                .num("eat", "Eating and drinking (%)", 0f, 100f, 5f, 100f)
                .num("fire", "Fire (%)", 0f, 100f, 5f, 100f)
                .action("quiet", "Quiet explosions (TNT and fireballs at 30%)", "Use", new Runnable() {
                    public void run() { soundMixer.setOpt(soundMixer.opt("boom"), 30f); }
                }));
        soundMixer.note = "Separate volume for kinds of sounds, on top of Minecraft's own sound settings. Quiet explosions turns TNT and fireballs down so Bed Wars is easier on your ears.";
        pvpLooks = mod(new Module("pvplooks", "PvP Looks", "Visual", false)
                .action("preview", "See it live on your hand", "Preview", new Runnable() {
                    public void run() { HandPreview.opener(pvpLooks).run(); }
                })
                .num("sword", "Sword size in your hand", 0.4f, 1.2f, 0.05f, 0.75f)
                .num("block", "Block size in your hand", 0.4f, 1.2f, 0.05f, 0.85f)
                .num("bow", "Bow size in your hand", 0.4f, 1.2f, 0.05f, 0.9f)
                .num("tool", "Pickaxe / axe size in your hand", 0.4f, 1.2f, 0.05f, 0.85f)
                .num("other", "Everything else", 0.4f, 1.2f, 0.05f, 1f));
        pvpLooks.note = "The look of most PvP packs, built in: smaller swords, blocks and tools in your hand so you see more of the fight. Works together with Item Position and Low Fire. Only you see it.";
        afkStatus = mod(new Module("afkstatus", "AFK Status", "Misc", false)
                .num("minutes", "Show AFK after this many minutes without moving", 1f, 15f, 1f, 3f));
        afkStatus.note = "When you don't move, look around or click for a while, your Discord status changes to AFK. It goes back the moment you move. It only talks to the Discord app on your own PC.";
        copyCoords = mod(new Module("copycoords", "Copy My Coords", "Utility", false)
                .key("key", "Copy where I am", com.openclient.compat.Keyboard.KEY_J));
        copyCoords.note = "Press the key and your coordinates are copied, ready to paste to a friend (Ctrl + V). Only you see it. /oc coords does the same.";
        tabPing = mod(new Module("tabping", "Tab Ping Numbers", "Misc", false));
        tabPing.note = "In the tab list (player list) each player's ping shows as a number in ms instead of the little bars. Green is good, red is laggy.";

        // ---- quality of life (any server), shown in the DonutSMP tab
        shulkerPreview = mod(new Module("shulkerpreview", "Shulker Preview", "Misc", true)
                .bool("color", "Use the shulker box's color", true));
        shulkerPreview.note = "Point at a shulker box in your inventory or a chest and see the 27 slots inside, without placing it. Works on any server.";
        invSearch = mod(new Module("invsearch", "Inventory Search", "Misc", true));
        invSearch.note = "A search box above your inventory and every chest. Type (like \"diamond\") and everything else goes dark, so what you look for stands out. Shulker boxes that have it inside light up too. Enter or Esc stops typing. Works on any server.";
        streamer = mod(new Module("streamer", "Streamer Mode", "Misc", false)
                .bool("coords", "Hide coordinates (F3, Coordinates HUD, Waypoints)", true)
                .bool("ip", "Hide the server IP on the scoreboard", true)
                .text("iptext", "Show this instead of the IP", "OpenClient"));
        streamer.note = "One switch so people watching your stream can't find your base: F3 stops showing where you are, the Coordinates HUD and waypoint numbers go away, and the server IP on the scoreboard is replaced. Works on any server.";
        totemHud = new QolExtra.TotemHud();
        hud((HudElement) totemHud);
        duraWarn = mod(new Module("durawarn", "Durability Warning", "Misc", true)
                .num("percent", "Warn when this much is left (%)", 2f, 30f, 1f, 10f)
                .bool("tools", "Also your held items (tools, swords, elytra in hand)", true)
                .bool("sound", "Play a sound", true)
                .bool("popup", "Show a popup", true));
        duraWarn.note = "A sound and a little popup when your armor, elytra or tool is almost broken, so you can fix it in time. Works on any server.";
        chatFilter = mod(new Module("chatfilter", "Chat Filter", "Misc", false)
                .text("words", "Hide messages with these words (split with commas)", "discord.gg, giveaway, /vote"));
        chatFilter.note = "Chat messages that have any of your words in them are hidden. Split the words with commas. Works on any server.";

        // ---- Donut SMP only (they do nothing on other servers)
        donutMoney = new DonutMods.MoneyHud();
        hud((HudElement) donutMoney);
        donutAfk = new DonutMods.AfkHud();
        hud((HudElement) donutAfk);
        donutCombat = new DonutMods.CombatHud();
        hud((HudElement) donutCombat);
        donutAh = mod(new Module("donutah", "Auction House Helper", "Misc", false)
                .bool("each", "Show the price for one item on stacks", true)
                .key("key", "Search /ah for the item in your hand", 0));
        donutAh.note = "Only on Donut SMP. In /ah, a stack also shows what one item costs. Set a key to search the auction house for the item in your hand.";
        donutTpa = mod(new Module("donuttpa", "TPA Alert", "Misc", true)
                .bool("sound", "Play a sound", true)
                .bool("popup", "Show a popup with who sent it", true)
                .bool("highlight", "Put a bright [TPA] in front of it in chat", true));
        donutTpa.note = "Only on Donut SMP. A sound and a popup when someone sends you a teleport request, so you never miss it.";

        // ---- Hypixel Skyblock only (they do nothing anywhere else)
        skyBars = new SkyblockMods.BarsHud();
        hud((HudElement) skyBars);
        skySlayer = new SkyblockMods.SlayerHud();
        hud((HudElement) skySlayer);
        skyDungeon = new SkyblockMods.DungeonHud();
        hud((HudElement) skyDungeon);
        skyPrices = mod(new Module("skyprices", "Item Prices", "Misc", false)
                .bool("bazaar", "Show what it costs and sells for on the Bazaar", true)
                .bool("npc", "Show what a shop pays for it", true));
        skyPrices.note = "Only in Hypixel Skyblock. Point at an item to see its price, for one and for the whole stack. The prices come from Hypixel's own public list and update every 2 minutes. Items that are only sold in the Auction House have no price here.";

        // ---- more quality of life
        chatSearch = mod(new Module("chatsearch", "Chat Search", "Misc", true));
        chatSearch.note = "Open chat (T) and press Ctrl+F: a search box appears and chat only shows the messages with your words. Close chat to see everything again.";
        blockCounter = new QolHold.BlockHud();
        hud((HudElement) blockCounter);
        dropProtect = mod(new Module("dropprotect", "Drop Protection", "Misc", true)
                .bool("swords", "All swords", true)
                .bool("netherite", "Netherite gear", true)
                .bool("elytra", "Elytra", true)
                .bool("shulker", "Shulker boxes", true)
                .bool("totem", "Totems", true)
                .bool("enchanted", "Enchanted tools, weapons and armor", true)
                .bool("rare", "Rare items (god apples, beacons, spawners, tridents, maces...)", true)
                .text("extra", "More items (names split with commas, like diamond_block)", ""));
        dropProtect.note = "Valuable items need two presses to drop (Q twice, or throwing them out of your inventory twice), so you never lose them by accident. Works on any server.";
        pickupFeed = new QolHold.PickupHud();
        hud((HudElement) pickupFeed);
        lastStack = mod(new Module("laststack", "Last Stack Warning", "Misc", false)
                .bool("pearls", "Ender pearls (4 or less)", true)
                .bool("blocks", "Blocks (32 or less)", true)
                .bool("food", "Food (5 or less)", true)
                .bool("arrows", "Arrows (16 or less)", false)
                .bool("rockets", "Firework rockets (8 or less)", false)
                .bool("totems", "Totems (your last one)", true)
                .bool("sound", "Play a sound", true));
        lastStack.note = "A sound and a popup when you are about to run out of pearls, blocks, food and more, so you can restock in time. Works on any server.";
        borderless = mod(new Module("borderless", "Borderless Window", "Misc", false));
        borderless.note = "The game window fills your whole screen with no border, like fullscreen, but alt-tab is instant with no black flash. Turn it off for a normal window. (F11 still gives Minecraft's own fullscreen.)";
        colorblind = mod(new Module("colorblind", "Colorblind Mode", "Misc", false));
        colorblind.note = "Red and green in OpenClient (ping numbers, Stats Overlay ping, W-Tap Trainer, the armor warning, reach colors) change to aqua, yellow, orange and pink, which are easy to tell apart.";
        reduceMotion = mod(new Module("reducemotion", "Reduce Motion", "Misc", false));
        reduceMotion.note = "For anyone who gets dizzy: the moving title screen backgrounds become still pictures, the title screen walk-in is skipped and the mod menu stops gliding when you scroll.";
        MouseTrail trailHud = new MouseTrail();
        hud(trailHud);
        mouseTrail = trailHud;
        mouseTrail.note = "A box that shows a line moving with your mouse, so people watching your video can see your aim. Move it in Edit HUD. Turn off \"Show background\" for just the line.";
        pauseMenu = mod(new Module("pausemenu", "Pause Menu UI", "Misc", true)
                .cycle("style", "Style", new String[]{"Side bar (game stays visible)", "Card (small box in the middle)", "Slant (anime style panel)", "Showcase (your character in the middle)"}, 2)
                .num("size", "Size (%)", 50f, 150f, 5f, 100f)
                .num("dim", "How dark the game gets behind it (%)", 0f, 80f, 5f, 30f)
                .bool("chips", "Show your ping and time played", true)
                .bool("menulabel", "Show the MENU label (side bar)", true)
                .bool("you", "Show your name card at the bottom (side bar)", true));
        pauseMenu.note = "";                                    // the preview shows how it looks
        updateCheck = mod(new Module("updatecheck", "Update Checker", "Misc", true)
                .action("page", "Open the download page", "Open", new Runnable() {
                    public void run() { UpdateCheck.open(); }
                }));
        updateCheck.note = "Tells you on the title screen when a new OpenClient is out. When the game starts it reads the public release list on GitHub. It sends nothing about you, and it never downloads or installs anything by itself.";
        crashReports = mod(new Module("crashreports", "Crash Reports", "Misc", true)
                .action("copy", "Copy the newest crash report", "Copy", new Runnable() {
                    public void run() { CrashReports.tell(CrashReports.copyNewest()); }
                })
                .action("folder", "Open the crash reports folder", "Open", new Runnable() {
                    public void run() { CrashReports.openFolder(); }
                }));
        crashReports.note = "If the game crashes, the title screen tells you next time and you can copy the crash report to paste in the OpenClient Discord for help. Nothing is ever sent: the report stays on your computer unless you paste it somewhere yourself. (It has your Minecraft name and folder paths in it, like every Minecraft crash report.)";
        hitParticles = mod(new Module("hitparticles", "Hit Particles", "Visual", false)
                .cycle("style", "Hit particles", new String[]{"White spark", "Off (none at all)"}, 0));
        hitParticles.note = "Changes the little sparks you see when you hit someone (critical and sharpness hits). White spark makes them clean white, Off removes them so you can see better. Only you see this.";
        respawnBeep = mod(new Module("respawnbeep", "Respawn Beep", "Server", false)
                .num("volume", "Volume (%)", 10f, 100f, 5f, 60f)
                .bool("back", "A higher beep when you are back in the game", true));
        respawnBeep.note = "When you die in Bed Wars, a small beep counts down 3, 2, 1 before you respawn, so you are ready to move. Reads Hypixel's own respawn message.";
        bedSounds = mod(new Module("bedsounds", "Bed Break Sounds", "Server", true)
                .bool("mine", "When YOUR bed is broken (wither sound)", true)
                .bool("others", "When another team's bed is broken (dragon roar)", true)
                .num("volume", "Volume (%)", 10f, 100f, 5f, 100f)
                .action("test", "Hear them", "Test", new Runnable() {
                    public void run() { GameEvents.testBedSounds(); }
                }));
        bedSounds.note = "Hypixel plays a wither sound when your bed is broken and a dragon roar for other beds. Minecraft files those under Hostile Creatures, so with that slider down you heard nothing. OpenClient now plays them at your Master volume, whatever the Hostile slider says.";
        autoWho = mod(new Module("autowho", "Auto /who", "Server", true)
                .num("delay", "Extra wait after the game starts (seconds)", 0f, 5f, 0.5f, 1f)
                .bool("bwonly", "Only in Bed Wars", false));
        autoWho.note = "Types /who for you once when a Hypixel game starts, so you can see everyone in your game. Only once per game.";
        hotbarNums = mod(new Module("hotbarnums", "Hotbar Numbers", "Visual", false)
                .num("size", "Size", 0.5f, 1f, 0.05f, 0.6f)
                .bool("shadow", "Text shadow", true)
                .col("color", "Number color", 0xBBBBBB)
                .bool("selected", "Different color for the slot you hold", true)
                .col("selcol", "Held slot color", 0xFFFFFF));
        hotbarNums.note = "Shows the key that picks each hotbar slot, in the corner of the slot. It reads your own keys from Minecraft's Controls, so if you changed slot 1 to Q it shows Q. Slots with no key show nothing.";
        photoMode = mod(new Module("photomode", "Photo Mode", "Misc", true)
                .key("key", "Photo mode on / off", com.openclient.compat.Keyboard.KEY_F6)
                .key("snap", "Clean screenshot (one press)", com.openclient.compat.Keyboard.KEY_F7)
                .key("hires", "High quality screenshot (bigger than your screen)", com.openclient.compat.Keyboard.KEY_F9)
                .cycle("hiresize", "High quality size", new String[]{"2K (1440p)", "4K (2160p)"}, 1)
                .bool("nametags", "Also hide name tags", true));
        photoMode.note = "Photo mode hides the HUD, your hand and (if you want) name tags, so you can set up a nice shot, then press F2. Press the key again to get everything back. The clean screenshot key takes a picture without the HUD in one press and saves it with your other screenshots (see Screenshot Gallery). The high quality key takes a 2K or 4K picture (bigger than your screen) for thumbnails: the screen blinks once while it does. 4K can be too much for weak graphics cards, then use 2K.";
        lowFire = mod(new Module("lowfire", "Low Fire", "Visual", false)
                .action("preview", "See it live in the game (no need to burn)", "Preview", new Runnable() {
                    public void run() { HandPreview.opener(lowFire).run(); }
                })
                .num("height", "How much lower (%)", 0f, 60f, 5f, 30f)
                .num("opacity", "How see-through (100 = solid)", 10f, 100f, 5f, 60f)
                .bool("hide", "Hide the fire completely", false));
        lowFire.note = "When you are on fire, the flames on your screen are drawn lower and see-through, so you can still see what is going on. Other players still see you burning normally.";
        itemPos = mod(new Module("itempos", "Item Position", "Visual", false)
                .action("preview", "See it live on your hand", "Preview", new Runnable() {
                    public void run() { HandPreview.opener(itemPos).run(); }
                })
                .section("MOVE")
                .num("x", "Left / right", -0.6f, 0.6f, 0.02f, 0f)
                .num("y", "Down / up", -0.6f, 0.6f, 0.02f, 0f)
                .num("z", "Closer / further", -0.6f, 0.6f, 0.02f, 0f)
                .section("TURN")
                .num("rx", "Tilt forward / back", -90f, 90f, 5f, 0f)
                .num("ry", "Turn left / right", -90f, 90f, 5f, 0f)
                .num("rz", "Roll", -90f, 90f, 5f, 0f)
                .section("SIZE")
                .num("size", "Size", 0.3f, 1.5f, 0.05f, 1f)
                .action("reset", "Put everything back to normal", "Reset", new Runnable() {
                    public void run() { itemPos.resetOptions(); }
                }));
        itemPos.note = "Move, turn and resize the item you hold in first person (swords, blocks, bows, food). A smaller sword lets you see more. Only you see this, it does not change anything for other players.";
        // ---- 3.7
        quickPlay = mod(QuickPlay.build());
        nameMenu = mod(NameMenu.build());
        partyList = new Party.Hud();
        hud((HudElement) partyList);
        nameAlert = mod(NameAlert.build());
        autoProfile = mod(AutoProfile.build());
        fpsSaver = mod(FpsSaver.build());
        packSwitch = mod(PackSwitch.build());
        merge();
        for (Module c : new Module[]{wings, hats, masks, pets, auras, trails, customSword, killFx, hitFx, winFx, killStreak, blockGlow, shotTrails, spawnFx, ghost, weather}) c.cosmetic = true;   // the hide key takes these away
        Desc.apply();

    }
}
