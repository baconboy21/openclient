# OpenClient Launcher

A free, open source launcher for [OpenClient](https://github.com/baconboy21/openclient). Pick 1.8.9, 1.21.11 or 26.4 and press Play.

![Home](pictures/1.8.9.png)
![Skin](pictures/skin.png)
![Cape](pictures/cape.png)
![Sign in](pictures/signin.png)
![Packs](pictures/packs.png)
![Worlds](pictures/worlds.png)
![Screenshots](pictures/screenshots.png)

One small program, nothing to install. It opens in about 0.06 seconds (measured on a gaming PC), because it is a real Windows program and not a web page in a box.

## New in 1.7.1
- **Vulkan or Normal?** Press Play on 1.8.9 and it asks how you want to play. Tick *Keep this option on* and it stops asking. You can change it later in Settings, next to *1.8.9 starts with*.
- If your PC can't run Vulkan, it says so there.

## New in 1.7.0
- **Vulkan (beta, 1.8.9):** a new way to draw the game that gives a lot more FPS. Pick it when you press Play on 1.8.9. If your PC can't use it, the game draws the normal way, and if the game crashes, one button starts it the normal way. It is based on [Cesium](https://github.com/BrandonHowe/cesium) by Brandon Howe (MIT license). It needs OpenClient 3.9 or newer and a graphics card with Vulkan 1.3.
- **No-Freeze (beta, 1.8.9 and 26.4):** cleans the game's memory while you keep playing, so there are fewer freezes. 1.8.9 starts on Java 25 for it. Turn it on in Settings. It is off until you do, and only works when this launcher starts the game itself. It works together with Vulkan. The helper that makes it work in 1.8.9 is our own code, see `java25` in the 1.8.9 project.
- **Shorter freezes for everyone:** opening a menu in 1.8.9 could stop the game for about half a second while it cleaned its memory. Now that is about 5 times shorter, also without No-Freeze.

## New in 1.6.0
- **Find the bad mod:** the game crashes and you don't know which mod did it? It turns half of them off, you press Play, and it keeps halving until one is left. 16 mods take about 5 tries.
- **Share my setup:** one small file with your mods, OpenClient settings and packs. Send it to a friend, they drop it on the launcher and press *Use this*.

## New in 1.5.0
- **Packs:** find texture packs and shaders on Modrinth and add them with one click. It only shows what fits your version, and tells you if shaders need another mod.
- **World backups:** all your worlds get saved before every OpenClient update. You can also press *Back up now*, and put a world back without losing the one you have.
- **Copy my setup:** use the same OpenClient settings in another version.
- **Update my mods:** updates all the mods you added at once. You can undo it.
- **Go back a version:** pick an older OpenClient if a new one acts up.
- **Mod sets:** save which mods are on, like "PvP" or "Skyblock", and switch with one click.
- **My servers:** one click opens the game and joins.
- **Screenshots:** see, open, copy and delete them, from all versions.
- **What's new:** shows what changed after an update.
- **Mod Checker:** when you press Play, it warns you about mods that can't work, before the game crashes.
- **Auto memory:** picks a good amount of memory for your PC. If you picked your own number before, it stays.
- **Fixed:** *Add mod* no longer says no to 1.8.9 mods that also work on newer versions, like Entity Culling.
- **Right-click the taskbar icon** to play 1.8.9, 1.21.11 or 26.4 right away.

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
- **Uninstall in Settings:** *Just the launcher* keeps your files. *REMOVE ALL* deletes the launcher, its shortcuts, sign-ins, settings, skins, capes, downloaded games and the OpenClient entries in MultiMC, Prism and the Minecraft Launcher, and it can save your worlds, screenshots and world backups to the desktop first. It always asks before world backups are deleted. Other mods, worlds and accounts are never touched. Forge and Fabric stay in the Minecraft Launcher, because other games may use them.
- **Texture packs and shaders:** search on modrinth.com and add them with one click. If shaders need Iris it can get it for you. OptiFine you get from its own page.
- **World backups:** one zip file per backup, with all worlds of that version. Every backup is checked after it's written, and the last 5 are kept. It looks for enough free space first. If your worlds can't be saved, OpenClient isn't updated. Putting a world back never deletes the one that's there: the old one goes next to it. You can turn off the automatic ones in *Worlds*.
- **Updates your own mods:** it compares them with Modrinth and updates all of them together, or none. The old files are kept, so *Undo* puts them back. OpenClient, Forge, Fabric API and OptiFine are never changed this way.
- **Checks your mods before the game starts:** broken files, mods for another Minecraft version, the same mod twice, a missing mod that another one needs, and mods that say they don't work together. It shows a button to turn a mod off, and *Play anyway* if you want to try it. It never deletes or changes a mod by itself. Mods can still clash without saying so, and then the crash helper tells you what happened. You can also check any time in *Settings*.
- **Finds the bad mod when the crash doesn't say which one it is.** A crash is noticed by itself. If the game closes normally it asks you if it worked. Mods that another mod needs stay on together with it. If two mods only crash together, it tells you both. At the end only the bad mod is off, and everything else is how it was. You can stop any time, and it still knows where it was after you close the launcher. It only turns mods on and off.
- **Shares your setup with a friend:** you pick what goes in. Your sign-in, Hypixel key, name, friends list, chat macros, folders and worlds are never in it. The file only has names, settings and fingerprints of the mods. The mods and packs come from Modrinth on your friend's PC and are checked. Something that isn't on Modrinth is only shown by name. The old setup is saved first and can be put back, and mods that aren't in the new setup are turned off, not deleted.
- **Auto memory:** goes by how much memory your PC has, the Minecraft version and how many mods are on. It never gives Minecraft more than half of your PC's memory, and at most 8 GB. Move the slider and it's your own number again.
- **Mod sets:** a set goes by the names of the mods, so it still works after an update. Mods you add later stay how they are.
- **Copies your OpenClient settings and presets** from one version to another. What only the other version has (like the Skyblock mods) stays. Your old settings are saved first and can be put back.
- **Older OpenClient versions:** pick one from GitHub Releases. It won't ask about the newer one again until you pick it yourself or an even newer one is out.
- **Your own server buttons** next to Play Hypixel.
- **Screenshots of all versions on one page.** Deleted ones go to the Recycle Bin.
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
Only to download things: GitHub, Fabric (`maven.fabricmc.net`, `meta.fabricmc.net`), Forge (`maven.minecraftforge.net`), Mojang (`piston-meta.mojang.com`, `piston-data.mojang.com`, `resources.download.minecraft.net`, `libraries.minecraft.net`, and `api.mojang.com`, `sessionserver.mojang.com`, `textures.minecraft.net` for skins and capes) and Adoptium for Java. `api.modrinth.com` and `cdn.modrinth.com` are only used when you open *Find mods* or *Packs*, press *Update mods*, or open a setup from a friend. *Update mods* asks Modrinth with the checksums of your mod files, not with the files themselves. *My servers* only gives the address to Minecraft, the launcher itself doesn't connect to it. No tracking, nothing about you is collected.

## Where it keeps things
Everything is in `%APPDATA%\OpenClient Launcher`: your games in `games`, world backups in `backups`, mod sets in `mod-sets`, and the old files for *Undo* in `old-mods`, `old-setups` and `old-shared`. `find-mod.json` is only there while it looks for a bad mod. *REMOVE ALL* deletes all of it.

## "Windows protected your PC"
The program isn't signed (that costs money every year), so Windows says "unknown publisher" the first time. Click **More info**, then **Run anyway**. You can also read the code here and build it yourself.

## Build it
Get [Zig](https://ziglang.org/download/) (it has everything needed inside), then run `build.bat` on Windows or `sh build.sh` anywhere. The program ends up in `dist`.

- `OpenClient-Launcher-1.7.1.exe --test` sets up all three versions in a temporary folder and checks them.
- `src/shaders.h` is `src/shaders.hlsl` compiled with `fxc /T vs_4_0 /E vs` and `fxc /T ps_4_0 /E ps`.

## The code
| File | What it does |
|---|---|
| `src/app.cpp` | the window, drawing and buttons |
| `src/game.hpp` | updates, mods, Java, MultiMC, Prism, the Minecraft Launcher, skins and capes |
| `src/sign.hpp` | signing in with Microsoft, your skin and real capes |
| `src/mc.hpp` | downloading and starting Minecraft, bringing your stuff over |
| `src/check.hpp` | the Mod Checker |
| `src/more.hpp` | play time, the crash helper, mods from Modrinth, and updating itself |
| `src/pages.hpp` | the pages and cards that are new in 1.5.0 |
| `src/finder.hpp` | find the bad mod |
| `src/share.hpp` | share my setup |
| `src/nofreeze.hpp` | No-Freeze: the Java settings and the small helper |
| `src/vulkan.hpp` | Vulkan: checks if your PC can run it, gets the file, puts it in and takes it out |
| `src/cards.hpp` | the cards of those two |
| `src/extra.hpp` | packs, mod updates, mod sets, copying your setup, older versions, servers, screenshots, the taskbar list |
| `src/backup.hpp` | world backups, and writing and reading their zip files |
| `src/wipe.hpp` | uninstalling: finds, saves and deletes |
| `src/capes.hpp` | the Cape page: the lists, and putting a cape in the game |
| `src/model.hpp` | the 3D character and its cape |
| `src/net.hpp`, `json.hpp`, `zip.hpp`, `util.hpp` | downloads, files and other small helpers |

MIT license. The Poppins font is under the SIL Open Font License. The pictures were made for OpenClient in Blender. Not made by or connected to Mojang or Microsoft.
