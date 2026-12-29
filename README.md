# OpenClient

A free, open source PvP client for **Minecraft 1.8.9** (Forge), made for Hypixel Bedwars.
Custom swords, wings, pets, kill effects, spawn effects, painted skies and a clean menu. No account and no server.

> **Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.**

## OpenClient Launcher (the easiest way to play)

Get `OpenClient-Launcher-1.4.0.exe` on the [Releases](https://github.com/baconboy21/openclient/releases) page. It is one small file: pick a version, press Play, and it sets up everything for you. You need to own Minecraft: Java Edition.

- **Sign in with Microsoft:** no other launcher needed. MultiMC, Prism and the Minecraft Launcher still work too.
- **Account switcher:** add your accounts and pick who you play as.
- **Skins and capes:** change them right in the launcher.
- **Find mods by name:** search Modrinth and add a mod with one click.
- **Play Hypixel button:** starts the game and joins the server.
- **Crash help:** tells you what broke in simple words, and copies a log that is safe to share.
- **You decide about updates:** when something new is out, pick *Open GitHub* to download it yourself or *Auto update* and it's done for you.
- **Uninstall:** remove only the launcher, or press *REMOVE ALL* and everything from OpenClient is gone. It can save your worlds to the desktop first.
- **Play time** for every version.
- **Keep launcher open while I play:** a switch in Settings.

The code is in the [`launcher`](launcher) folder.

![OpenClient Launcher](launcher/pictures/1.8.9.png)

**Playing on 1.21.11?** There is a Fabric version too, with the same cosmetics and effects plus its own DonutSMP tab: see the [`1.21.11`](1.21.11) folder.

**Playing on 26.4.1, or want to play Hypixel Skyblock?** There is a Fabric version for the newest Minecraft too, with a Skyblock tab: see the [`26.4.1`](26.4.1) folder.

## Discord

Join the OpenClient Discord for help, updates and to share your setups: **[discord.gg/uQzRFDnJmD](https://discord.gg/uQzRFDnJmD)**

## Install by hand

1. Install Minecraft Forge for 1.8.9.
2. Download `openclient-3.4.jar` from the [Releases](https://github.com/baconboy21/openclient/releases) page.
3. Put it in your `.minecraft/mods` folder and start the game with the Forge 1.8.9 profile.
4. Open the menu with **Right Shift** (or type `/oc`).

### Give Minecraft enough memory

Many launchers only give Minecraft 1 GB. OpenClient has a lot of pictures and models, so set the maximum memory to about **3 GB** (3072 MB) in your launcher's Java settings.
Too little memory can make the game stutter, mostly in busy lobbies.

### Updating from an older version?

Take the old OpenClient file (like `openclient-3.1.jar` or `openclient-3.1.1.jar`) out of your `mods` folder and put the new one in. Two at once can crash the game. Your settings stay.

### Want more FPS? Add OptiFine (optional)

Download **OptiFine 1.8.9 HD U M5** from the official site, [optifine.net/downloads](https://optifine.net/downloads),
and put it in the same `mods` folder. OpenClient sees it and sets OptiFine up for the most FPS by itself the first time
(your render distance stays the same). OptiFine is made by sp614x and is not part of OpenClient, so it is not included here.

## What's inside

- **Mod menu:** sidebar, categories, search and big mod cards. Mods that change the same thing are grouped into one card with a section for each part.
- **HUD:** FPS, CPS, keystrokes, coords, armor (flashes when almost broken), potions, ping, combo, reach, target HUD, scoreboard editor, Session Stats, W-Tap Trainer, Mouse Trail, Block Counter and more. Drag them anywhere with *Edit HUD*.
- **Hypixel and Bed Wars:** Stats Overlay (star, FKDR, WLR, finals and wins of everyone in your game, with your own API key), Bed Wars stars and ping numbers in the tab list, upgrades and traps, resources, height limit, Duels Opponent, SkyWars Overlay, Bridge Goals, Auto GG and gl, Auto /who and a daily Quest Reminder.
- **PvP:** toggle sprint and sneak, zoom, free look, smooth third person, crosshair in F5, FOV changer, hit color, hit particles, hitboxes, 1.7 animations, Item Position, PvP Looks, Low Fire and Hotbar Numbers.
- **Sounds:** kill sounds, combo sound, respawn beep and a sound mixer (footsteps, hits, explosions and more), with your own `.ogg` or `.wav` files if you want.
- **Chat:** size, width and height with a live preview, timestamps in your own look and color, repeated messages shown once with (x2), right-click to copy a message, and chat macros.
- **Screenshots:** an in-game gallery, auto-copy to paste straight into Discord, Photo Mode and 2K / 4K screenshots.
- **Pause Menu UI:** a clean side bar or card pause menu, with its size and every part adjustable.
- **Performance:** Performance Boost, Memory Saver, background FPS limit, raw input mouse, FPS settings, FPS Benchmark and Borderless Window.
- **Looks:** Light, Dark or Polyglass menu (with smooth fonts), Glass Everywhere, any accent color, title screens (Space, Ocean sunset, Midnight, Cherry Valley, Neon City and 8 painted skies) or your own picture or GIF, a custom game sky, Simple F3, Colorblind Mode and Reduce Motion.
- **Real Skin Changer:** wear any player's skin or one from your PC. It changes your real Minecraft skin, so everyone sees it and it stays.
- **Cosmetics (only you see them):** a Dressing Room with 8 matching sets, saved outfits and a random outfit, 18 wings (11 big, 7 small), 17 hats, 7 masks, 15 pets, 7 auras, 6 trails, 6 custom swords with skins, 45 Minecraft capes plus 12 OpenClient capes (moving or still) and your own pictures, skin changer, emotes and custom 3D models.
- **Loading screens:** your own character flies around while you join a server or open a world.
- **Effects:** 17 kill effects, 6 spawn effects, hit, bed break and win effects, kill streaks, and trails for your blocks, arrows and pearls.
- **HUD Themes:** one click for a matching HUD.
- **TikTok Recorder:** smooth camera moves for your videos with one key.
- **Also:** Keybinds page that shows which keys are free, profiles you can share as a code or file, Discord status and voice overlay, and crash reports you can copy to ask for help.

## Privacy

OpenClient has **no server of its own, no accounts, no key system and no tracking**. It never collects anything about
you, and it never sends your computer ID or the server you play on anywhere.

**If you sign in with the launcher:** you type your password only on Microsoft's own page, so OpenClient never sees it. The launcher keeps a sign-in pass on your PC, locked to your Windows user, and only sends it to Microsoft, Xbox and Minecraft. The X next to an account deletes it.

A few features in the game go online, straight to the site they need and nowhere else:

- **Mojang**: skins, and the capes your account really owns. Changing your real skin uses the login Minecraft is already running with, and it is only ever sent to Mojang.
- **GitHub**: the Update Checker reads the public release list when the game starts, to tell you when a new version is out. It sends nothing about you, and you can turn it off.
- **Hypixel**: Stats Overlay and Bedwars stars, only with *your own* API key. The 26.4.1 version also downloads Hypixel's public price list for Item Prices, only while you are in Skyblock with it on.
- **Discord**: the voice overlay, only if you set it up with your own Discord app.

Like any website, those sites can see your IP. Discord Status only talks to the Discord app on your own PC: it shows your
friends that you are playing OpenClient and whether you are in the menu, singleplayer, multiplayer or AFK, never the server.
Cape pictures come inside OpenClient, so nothing is downloaded for them.

## Build it

On Windows, double-click **`build.bat`**. The first build downloads Java 17 and Gradle and takes 10 to 20 minutes. You get `openclient-3.4.jar` in this folder: put it in your instance's
`mods` folder.

Open the menu in game with **Right Shift** or `/openclient` (`/oc`).

## Share your setup

Open **Profiles** in the menu:

- **Code** copies your whole setup as a short piece of text you can paste in Discord. A friend uses **Paste a code** to load it.
- **File** saves your setup as a `.openclient` file. A friend loads it with **Import a file**.
- **Clean Profile** makes a profile with every mod turned off and the smallest HUD, so you can turn on only what you want. New players start like this too.

Codes and files never include your API keys, secrets or nickname.

## Project layout

- `src/main/java/com/openclient` - all the code (`OpenClient.java` is the start, `ModMenu.java` is the menu, `Registry.java` lists every mod)
- `src/main/resources/assets/openclient` - pictures, emotes, models and shaders

## Credits

- All pets are part of OpenClient and use the same MIT license.
- Fonts: Poppins, Rubik and Inter, under the SIL Open Font License 1.1. The license texts are in `src/main/resources/assets/openclient/fonts`.

## License

MIT, see `LICENSE`.

---

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
