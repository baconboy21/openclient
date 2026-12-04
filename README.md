# OpenClient

A free, open source PvP client for **Minecraft 1.8.9** (Forge), made for Hypixel Bedwars.
White and blue, sharp Minecraft font, no account and no server.

## What's inside

- **HUD mods:** FPS, CPS, keystrokes, coords, armor, potions, ping, combo, reach, target HUD, scoreboard editor and more. Drag them anywhere with *Edit HUD*.
- **PvP and movement:** toggle sprint and sneak, zoom (scroll to zoom more), free look, smooth third person, FOV changer, hit color, hitboxes.
- **Visuals:** blue gradient game sky with stars, custom crosshair, block outline, fullbright, motion blur, 1.7 animations, item physics.
- **Cosmetics (only you see them):** capes (45 Minecraft capes built in), wings, skin changer, emotes, custom 3D models.
- **Hypixel:** Stats Overlay (star, FKDR, WLR, finals and wins of everyone in your Bedwars game, with your own API key), ping numbers in the tab list, Bedwars upgrades and traps, resource display, height limit.
- **Quality of life:** background FPS limit, chat timestamps, compact chat, Auto GG, hide achievement popups.
- **Keybinds page:** a keyboard that shows every key Minecraft and OpenClient use, and which keys are still free.
- **Themes:** Light or Dark, any accent color, and your own colors for the title screen and the sky.

## Privacy

OpenClient has **no server of its own, no accounts, no key system and no tracking**. It never collects anything about
you, and it never sends your computer ID or the server you play on anywhere.

A few features go online, straight to the site they need and nowhere else:

- **Mojang**: skins, and the capes your account really owns.
- **Hypixel**: Stats Overlay and Bedwars stars, only with *your own* API key.
- **Discord**: the voice overlay, only if you set it up with your own Discord app.

Like any website, those sites can see your IP. Discord Status only talks to the Discord app on your own PC.
Cape pictures come inside OpenClient, so nothing is downloaded for them.

## Build it

On Windows, double-click **`build.bat`**. The first build downloads Java 17 and Gradle and takes 10 to 20 minutes. You get `openclient-2.0.jar` in this folder: put it in your instance's
`mods` folder.

Open the menu in game with **Right Shift** or `/openclient` (`/oc`).

## Default profile

In the game, open **Profiles > Make default file**. It saves `default.openclient` to your Desktop. Put that file in this
folder (next to `build.bat`) and build again: every new player then starts with your HUD and settings.

Players can share their own setup with **Profiles > Share** and load a friend's with **Profiles > Import a file**.

## Project layout

- `src/main/java/com/openclient` - all the code (`OpenClient.java` is the start, `ModMenu.java` is the menu, `Registry.java` lists every mod)
- `src/main/resources/assets/openclient` - pictures, emotes, models and shaders

## License

MIT, see `LICENSE`.
