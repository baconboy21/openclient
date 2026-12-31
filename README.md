# OpenClient

A free, open source PvP client for **Minecraft 1.8.9** (Forge), made for Hypixel Bedwars.
Custom swords, wings, pets, kill effects, spawn effects, painted skies and a clean menu. No account and no server.

> **Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.**

**The easy way:** OpenClient Launcher, a free launcher that installs and starts OpenClient for you. Get it from the [Releases](https://github.com/baconboy21/openclient/releases) page. You sign in on Microsoft's own page, and you need to own Minecraft: Java Edition.

**Playing on 1.21.11?** There is a Fabric version too, with the same cosmetics and effects plus its own DonutSMP tab: see the [`1.21.11`](1.21.11) folder.

## Discord

Join the OpenClient Discord for help, updates and to share your setups: **[discord.gg/uQzRFDnJmD](https://discord.gg/uQzRFDnJmD)**

## Install

1. Install Minecraft Forge for 1.8.9.
2. Download `openclient-3.9.jar` from the [Releases](https://github.com/baconboy21/openclient/releases) page.
3. Put it in your `.minecraft/mods` folder and start the game with the Forge 1.8.9 profile.
4. Open the menu with **Right Shift** (or type `/oc`).

### Give Minecraft enough memory

Many launchers only give Minecraft 1 GB. OpenClient has a lot of pictures and models, so set the maximum memory to about **3 GB** (3072 MB) in your launcher's Java settings.
Too little memory can make the game stutter, mostly in busy lobbies.

### Updating from 2.0?

Take the old `openclient-2.0.jar` out of your `mods` folder and put the new one in. Your settings stay.

### Want a lot more FPS? Try Vulkan (beta)

In the OpenClient Launcher: press Play on 1.8.9 and pick **Vulkan**. It draws the game in a new, much faster way. You need a graphics card with Vulkan 1.3
and a new graphics driver. If it can't start, the game draws the normal way. Something looks wrong? Turn it off again.

### Want more FPS? Add OptiFine (optional)

Download **OptiFine 1.8.9 HD U M5** from the official site, [optifine.net/downloads](https://optifine.net/downloads),
and put it in the same `mods` folder. OpenClient sees it and sets OptiFine up for the most FPS by itself the first time
(your render distance stays the same). OptiFine is made by sp614x and is not part of OpenClient, so it is not included here.

## What's inside

- **Mod menu:** sidebar, categories, search and big mod cards. Mods that change the same thing are grouped into one card with a section for each part.
- **Quick stuff:** Quick Play (one key to any Hypixel game), Auto Profile (a setup for every game), Party List, Name Menu (right-click a name in chat for stats and more), Name Alert, FPS Saver, Pack Switcher and Drop Protection.
- **HUD:** FPS, CPS, keystrokes, coords, armor (flashes when almost broken), potions, ping, combo, reach, target HUD, scoreboard editor, Session Stats, W-Tap Trainer, Mouse Trail, Block Counter and more. Drag them anywhere with *Edit HUD*.
- **Hypixel and Bed Wars:** Stats Overlay (star, FKDR, WLR, finals and wins of everyone in your game, with your own API key), Bed Wars stars and ping numbers in the tab list, upgrades and traps, resources, height limit, Duels Opponent, SkyWars Overlay, Bridge Goals, Auto GG and gl, Auto /who and a daily Quest Reminder.
- **PvP:** toggle sprint and sneak, zoom, free look, smooth third person, crosshair in F5, FOV changer, hit color, hit particles, hitboxes, 1.7 animations, Item Position, PvP Looks, Low Fire and Hotbar Numbers.
- **Sounds:** kill sounds, combo sound, respawn beep and a sound mixer (footsteps, hits, explosions and more), with your own `.ogg` or `.wav` files if you want.
- **Chat:** size, width and height with a live preview, timestamps in your own look and color, repeated messages shown once with (x2), right-click to copy a message, right-click a name for their stats, a message, a party invite or a friend request, and chat macros.
- **Screenshots:** an in-game gallery with an editor (crop, draw, arrows, text, blur), auto-copy to paste straight into Discord, Photo Mode and 2K / 4K screenshots.
- **Pause Menu UI:** a clean side bar or card pause menu, with its size and every part adjustable.
- **Performance:** Performance Boost, Memory Saver, background FPS limit, raw input mouse, Fresh Aim (less mouse lag), No-Freeze Mode (Java 25, needs the OpenClient Launcher), FPS settings, Smooth Score (an FPS benchmark with a score and a picture to share), Auto-Tune (finds your smoothest video settings) and Borderless Window.
- **Looks:** Light, Dark or Polyglass menu (with smooth fonts), Glass Everywhere, any accent color, title screens (Space, Ocean sunset, Midnight, Cherry Valley, Neon City and 8 painted skies) or your own picture or GIF, a custom game sky, Simple F3, Colorblind Mode and Reduce Motion.
- **Real Skin Changer:** wear any player's skin or one from your PC. It changes your real Minecraft skin, so everyone sees it and it stays.
- **Cosmetics (only you see them):** a Dressing Room with 8 matching sets, saved outfits and a random outfit, 30 wings (11 big, 19 small), 17 hats, 7 masks, 15 pets, 10 auras, 10 trails, 6 custom swords with skins, 45 Minecraft capes plus 12 OpenClient capes (moving or still) and your own pictures, skin changer, emotes and custom 3D models.
- **Loading screens:** your own character flies around while you join a server or open a world.
- **Effects:** 23 kill effects, 9 spawn effects, 12 hit and 8 win effects, kill streaks, and trails for your blocks, arrows and pearls.
- **HUD Themes:** one click for a matching HUD.
- **TikTok Recorder:** smooth camera moves for your videos with one key.
- **Also:** Keybinds page that shows which keys are free, profiles you can share as a code or file, Discord status and voice overlay, and crash reports you can copy to ask for help.

## Privacy

OpenClient has **no server of its own, no accounts, no key system and no tracking**. It never collects anything about
you, and it never sends your computer ID or the server you play on anywhere.

A few features go online, straight to the site they need and nowhere else:

- **Mojang**: skins, and the capes your account really owns. Changing your real skin uses the login Minecraft is already running with, and it is only ever sent to Mojang. Name Menu also asks Mojang for the ID behind a name, only when you press See stats and they aren't in your lobby.
- **Hypixel**: Stats Overlay, Name Menu and Bedwars stars, only with *your own* API key.
- **Discord**: the voice overlay, only if you set it up with your own Discord app.

Like any website, those sites can see your IP. Discord Status only talks to the Discord app on your own PC: it shows your
friends that you are playing OpenClient and whether you are in the menu, singleplayer, multiplayer or AFK, never the server.
Cape pictures come inside OpenClient, so nothing is downloaded for them.

## Build it

On Windows, double-click **`build.bat`**. The first build downloads Java 17 and Gradle and takes 10 to 20 minutes. You get `openclient-3.9.jar` in this folder: put it in your instance's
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
- `java25` - the helper that lets 1.8.9 run on Java 25 (No-Freeze Mode)

## Credits

- OpenClient Vulkan is based on [Cesium](https://github.com/BrandonHowe/cesium) by Brandon Howe, under the MIT license. It is a separate file, and its code and license are in the `openclient-vulkan` folder.
- All pets are part of OpenClient and use the same MIT license.
- Fonts: Poppins, Rubik and Inter, under the SIL Open Font License 1.1. The license texts are in `src/main/resources/assets/openclient/fonts`.

## License

MIT, see `LICENSE`.

---

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
