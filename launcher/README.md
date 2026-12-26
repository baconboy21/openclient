# OpenClient Launcher

A free, open source launcher for [OpenClient](https://github.com/baconboy21/openclient). Pick 1.8.9, 1.21.11 or 26.4 and press Play.

![Home](pictures/1.8.9.png)
![Skin](pictures/skin.png)

One small program, nothing to install. It opens in about 0.06 seconds (measured on a gaming PC), because it is a real Windows program and not a web page in a box.

## What it does
- Downloads OpenClient from this project's GitHub Releases and keeps it up to date. Every download is checked before it is used, and updates are looked for while you're on the home screen, so Play doesn't have to wait.
- Sets up Forge 1.8.9 or Fabric and Fabric API for you.
- **Minecraft Launcher:** adds OpenClient to it and opens it. You press Play there.
- **MultiMC and Prism Launcher:** makes an OpenClient instance and starts the game directly. It also gets the right Java if you don't have it.
- Lets you add your own mods, turn them on and off, and warns you if a mod is for the wrong version.
- **Changes your skin for everyone:** type any player's name or pick a picture from your PC, look at it in 3D, and press Play. Your old skin stays in the list.
- **Hides while you play and comes back when you close Minecraft.** While it's hidden it uses nothing from your graphics card. You can turn this off in Settings.
- **Account switcher:** pick who you play as at the top right (MultiMC and Prism). It only uses names: signing in stays inside MultiMC or Prism, and this launcher never opens their account files.
- Shows your own Minecraft skin in 3D. Drag it to spin it. It wears the cape you picked in OpenClient, or your Minecraft cape.

## Your account
You stay signed in to the launcher you already use. This program never sees your password and never opens account files. Your skin is found by your player name, which comes from Minecraft's own log file (or type it in Settings). You need to own Minecraft. This launcher has no login of its own, so it can't change your skin by itself: it leaves the picture in the game's folder, and OpenClient (3.1 or newer) sends it to Mojang with the login the game already has. Direct Microsoft sign-in comes later, once Microsoft approves it.

## What it connects to
Only to download things: GitHub, Fabric (`maven.fabricmc.net`, `meta.fabricmc.net`), Forge (`maven.minecraftforge.net`), Mojang (`libraries.minecraft.net`, and `api.mojang.com`, `sessionserver.mojang.com`, `textures.minecraft.net` for your skin) and Adoptium for Java. No tracking, nothing about you is collected.

## "Windows protected your PC"
The program isn't signed (that costs money every year), so Windows says "unknown publisher" the first time. Click **More info**, then **Run anyway**. You can also read the code here and build it yourself.

## Build it
Get [Zig](https://ziglang.org/download/) (it has everything needed inside), then run `build.bat` on Windows or `sh build.sh` anywhere. The program ends up in `dist`.

- `OpenClient-Launcher-1.0.0.exe --test` sets up all three versions in a temporary folder and checks them.
- `src/shaders.h` is `src/shaders.hlsl` compiled with `fxc /T vs_4_0 /E vs` and `fxc /T ps_4_0 /E ps`.

## The code
| File | What it does |
|---|---|
| `src/app.cpp` | the window, drawing and buttons |
| `src/game.hpp` | updates, mods, Java, MultiMC, Prism, the Minecraft Launcher, skins and capes |
| `src/model.hpp` | the 3D character and its cape |
| `src/net.hpp`, `json.hpp`, `zip.hpp`, `util.hpp` | downloads, files and other small helpers |

MIT license. The Poppins font is under the SIL Open Font License. The pictures were made for OpenClient in Blender. Not made by or connected to Mojang or Microsoft.
