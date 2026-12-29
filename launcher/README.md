# OpenClient Launcher

A free, open source launcher for [OpenClient](https://github.com/baconboy21/openclient). Pick 1.8.9, 1.21.11 or 26.4 and press Play.

![Home](pictures/1.8.9.png)
![Skin](pictures/skin.png)
![Cape](pictures/cape.png)
![Sign in](pictures/signin.png)

One small program, nothing to install. It opens in about 0.06 seconds (measured on a gaming PC), because it is a real Windows program and not a web page in a box.

## What it does
- Downloads OpenClient from this project's GitHub Releases. Every download is checked before it is used.
- Sets up Forge 1.8.9 or Fabric and Fabric API for you.
- **Minecraft Launcher:** adds OpenClient to it and opens it. You press Play there.
- **MultiMC and Prism Launcher:** makes an OpenClient instance and starts the game directly. It also gets the right Java if you don't have it.
- Lets you add your own mods, turn them on and off, and warns you if a mod is for the wrong version.
- **Sign in with Microsoft and press Play.** No other launcher needed: it gets Minecraft, Java, Forge or Fabric and OpenClient by itself. Every file is checked against the list of the people who made it.
- **As many accounts as you want.** Switch at the top right.
- **Bring your stuff over:** copies your worlds, settings, packs and mods from MultiMC, Prism or the Minecraft Launcher. It only copies.
- **MultiMC, Prism and the Minecraft Launcher still work** if you like those better.
- **Find mods by name:** search on modrinth.com inside the launcher and add a mod with one click. Mods it needs come with it.
- **Play Hypixel:** one button starts the game and joins the server.
- **Says what broke** when the game crashes, in simple words, with a button to copy the log. Sign-ins and your Windows name are taken out of the copy. Nothing is sent by itself.
- **You decide about updates.** When a new launcher or OpenClient is out, it asks: *Open GitHub* to download it yourself, or *Auto update* and it does it for you. It stays in the same place, so your shortcuts keep working. Close the question and you stay on the version you have.
- **Uninstall in Settings:** *Just the launcher* keeps your files. *REMOVE ALL* deletes the launcher, its shortcuts, sign-ins, settings, skins, capes, downloaded games and the OpenClient entries in MultiMC, Prism and the Minecraft Launcher, and it can save your worlds and screenshots to the desktop first. Other mods, worlds and accounts are never touched. Forge and Fabric stay in the Minecraft Launcher, because other games may use them.
- **Play time** for every version. It stays on your PC.
- **Cancel** while the game is still loading.
- **Changes your skin for everyone:** type any player's name or pick a picture from your PC, look at it in 3D, and press Play. Your old skin stays in the list.
- **Changes your cape:** your own pictures and GIFs, OpenClient's moving capes, Minecraft's capes, or the cape of any player. Look at it in 3D and press *Wear this cape*. It goes on in all three versions, and your own pictures also show up under *My capes* in the game. Only you see these. *Real capes* shows the capes your Minecraft account really owns: pick one, press Play, and everyone sees it.
- **Hides while you play and comes back when you close Minecraft.** While it's hidden it uses nothing from your graphics card. Turn on *Keep launcher open while I play* in Settings if you don't want that.
- **Account switcher:** pick who you play as at the top right (MultiMC and Prism). It only uses names: signing in stays inside MultiMC or Prism, and this launcher never opens their account files.
- Shows your own Minecraft skin in 3D. Drag it to spin it. It wears the cape you picked in OpenClient, or your Minecraft cape.

## Your account
You type your password only on Microsoft's own page, in your browser. This program never sees it.

What it keeps is a pass from Microsoft, in `signin.dat`. It is locked to your Windows user (DPAPI), stays on your PC, never goes into a log, and is only sent to Microsoft, Xbox and Minecraft (`login.microsoftonline.com`, `user.auth.xboxlive.com`, `xsts.auth.xboxlive.com`, `api.minecraftservices.com`). The X next to an account deletes it. The client ID in `src/sign.hpp` only says which app is asking. It is not a secret. If you make your own launcher out of this one, please register your own app and use your own ID.

If you play with MultiMC, Prism or the Minecraft Launcher, you stay signed in there and their account files are never opened. Your skin or real cape is then left in the game's folder, and OpenClient sends it to Mojang with the login the game already has.

You need to own Minecraft: Java Edition.

## What it connects to
Only to download things: GitHub, Fabric (`maven.fabricmc.net`, `meta.fabricmc.net`), Forge (`maven.minecraftforge.net`), Mojang (`piston-meta.mojang.com`, `piston-data.mojang.com`, `resources.download.minecraft.net`, `libraries.minecraft.net`, and `api.mojang.com`, `sessionserver.mojang.com`, `textures.minecraft.net` for skins and capes) and Adoptium for Java. `api.modrinth.com` and `cdn.modrinth.com` are only used when you open *Find mods*. No tracking, nothing about you is collected.

## "Windows protected your PC"
The program isn't signed (that costs money every year), so Windows says "unknown publisher" the first time. Click **More info**, then **Run anyway**. You can also read the code here and build it yourself.

## Build it
Get [Zig](https://ziglang.org/download/) (it has everything needed inside), then run `build.bat` on Windows or `sh build.sh` anywhere. The program ends up in `dist`.

- `OpenClient-Launcher-1.4.0.exe --test` sets up all three versions in a temporary folder and checks them.
- `src/shaders.h` is `src/shaders.hlsl` compiled with `fxc /T vs_4_0 /E vs` and `fxc /T ps_4_0 /E ps`.

## The code
| File | What it does |
|---|---|
| `src/app.cpp` | the window, drawing and buttons |
| `src/game.hpp` | updates, mods, Java, MultiMC, Prism, the Minecraft Launcher, skins and capes |
| `src/sign.hpp` | signing in with Microsoft, your skin and real capes |
| `src/mc.hpp` | downloading and starting Minecraft, bringing your stuff over |
| `src/more.hpp` | play time, the crash helper, mods from Modrinth, and updating itself |
| `src/wipe.hpp` | uninstalling: finds, saves and deletes |
| `src/capes.hpp` | the Cape page: the lists, and putting a cape in the game |
| `src/model.hpp` | the 3D character and its cape |
| `src/net.hpp`, `json.hpp`, `zip.hpp`, `util.hpp` | downloads, files and other small helpers |

MIT license. The Poppins font is under the SIL Open Font License. The pictures were made for OpenClient in Blender. Not made by or connected to Mojang or Microsoft.
