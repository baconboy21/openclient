# OpenClient for Minecraft 1.21.11

The Fabric 1.21.11 version of OpenClient: a free, open source PvP client. No account, no tracking and no server of its own. Nothing about you is collected.

## New in 3.9

- **Smooth Score:** the FPS Benchmark is now a smoothness test. It shows your average FPS, 1% and 0.1% lows, longest freeze and slow frames, gives one score from 0 to 100, and saves a picture you can share (no name, no server).
- **Auto-Tune:** one button (in FPS or Smooth Score) tries the video settings this Minecraft has (there is no OptiFine here), measures each one twice and keeps only the ones that make it smoother. With Sodium it skips the settings Sodium does its own way. Your old settings are saved first and Undo Auto-Tune puts them back exactly. It never changes your render distance or how fights look unless you say so.
- **Fresh Aim:** shows your mouse moves on the screen sooner, by reading the mouse right before each frame and not letting frames wait in line. It never moves your aim. Off until you turn it on.

## New in 3.8

- **Name Menu:** right-click somebody's name in chat to see their Bed Wars stats, message them, invite them to your party, add them as a friend or copy their name.

## New in 3.7

- **Quick Play:** press N on Hypixel, click a game and you are in. Number keys 1 to 5 pick a Bed Wars mode, Enter plays your last game again.
- **Auto Profile:** a different profile for every game. It switches by itself, and your normal setup is always kept.
- **Balenci emote:** the spinning hop dance from TikTok. Press B to pick it.
- **Screenshot Editor:** open a screenshot in the gallery and press Edit: crop, draw, arrows, text and blur. Your original stays.
- **Party List:** shows who is in your Hypixel party, who leads it and who is offline.
- **Name Alert:** a ding when somebody says your name in chat, and your name lights up.
- **FPS Saver:** turns effects down, then hides your cosmetics, when your FPS drops. They come back by themselves.
- **Pack Switcher:** swap texture packs with one key.
- **Undo in HUD Layout:** Ctrl + Z takes back what you moved, resized or removed. Ctrl + Y does it again.
- **Drop Protection:** now protects every sword, not only enchanted ones.

## New in 3.6

- **7 new Kill Effects:** Dust Snap, Ghost Train, Shadow Clones, Giant Hand, Arcade K.O., Time Stop and Dragon Bite. That makes 23.
- **9 more effects:** Hit (Comic, Slash, Hearts, Pixels), Win (Spotlight, Meteor Shower) and Spawn (Elevator, Summoning Circle, Paper Plane).
- **3 new auras and 4 new trails:** Galaxy, Water Dragon and Money auras. Money, Water, Pixel and Footprints trails.
- **New Bow and Pearl Trails:** Shadow, Money and Dragon. New Block Trails: Ripple, Neon and Petals.
- **Better name previews:** Name Tags and Name and Rank show you with your own skin and your real name over your head, just like in the game.
- **Removed:** all Bed Break Effects and the old Glitch kill effect.

## New in 3.5

- **12 new small wings:** made like real ones, with bones and stretched skin: White Bat (3D), Crystal Bat, Cyber Bat, Sakura Bat, Galaxy, Lightning, Emerald, Gold King, Phoenix, Shadow, Ocean and Aurora. The old ones are still there.

## New in 3.4

- **7 small wings:** one on each side and close to your back, so they don't cover your screen in F5.
- **Fixed:** a crash if you left a game with the emote wheel still open.

## New in 3.3

- **Realms button:** in the top right corner of the Multiplayer screen.
- **Rejoin button:** if you get kicked or lose the connection, click it to go back in. Works for servers and Realms. It never joins by itself.
- **Death Spot:** after you die, it shows how far away your stuff is, with an arrow that points the way. Works on Realms, in your own worlds and in LAN worlds.
- **Copy My Coords:** press **J** to copy where you are, then paste it to a friend.

Death Spot and Copy My Coords start turned off. Turn them on in the menu (**Right Shift**).

## What's inside

It has everything from the 1.8.9 version, plus extras made for 1.21.11:

- **Real Skin Changer:** wear any player's skin or one from your PC. It changes your real Minecraft skin, so everyone sees it and it stays.
- **Cosmetics (only you see them):** a Dressing Room with 8 matching sets, 30 wings (11 big, 19 small), 17 hats, 7 masks, 15 pets, 10 auras, 10 trails, 6 custom swords with skins, capes (moving ones too), 16 emotes and custom 3D models.
- **Effects:** 23 kill effects, 9 spawn effects, 12 hit and 8 win effects, kill streaks, and trails for your blocks, arrows and pearls.
- **Looks:** Light, Dark or Polyglass menu, Glass Everywhere, painted skies, four pause menus, loading screens, HUD Themes and the TikTok Recorder.

- **Quick stuff:** Quick Play (one key to any Hypixel game), Auto Profile (a setup for every game), Party List, Name Menu (right-click a name in chat for stats and more), Name Alert, FPS Saver, Pack Switcher and Drop Protection.
- **DonutSMP tab:** its own Donut SMP scoreboard, Money Tracker, AFK Timer, Combat Timer, Auction House Helper, TPA Alert, Item Pickup Feed, Drop Protection and Last Stack Warning. The Donut SMP ones only turn on while you are on donutsmp.net.
- **Quality of life (any server):** Shulker Preview, Inventory Search, Chat Search (Ctrl+F in chat), Streamer Mode, Totem Counter, Durability Warning, Chat Filter and the Block Counter.
- **Name tags:** Bedwars stars and ping, your own tag in F5, Ranks and Change Hypixel Stars.
- **Custom 3D Model, Emotes (B), Game Sky** with your own picture, and moving title screen backgrounds.
- **Performance:** FPS Boost, FPS settings, FPS Saver, Smooth Score (an FPS benchmark with a score and a picture to share), Auto-Tune (finds your smoothest video settings) and Fresh Aim (less mouse lag).

## Keys that are different from 1.8.9
- **V** inspects your Custom Sword (F swaps hands in 1.21.11).
- **K** starts the TikTok Recorder (P opens a Minecraft menu).
- Swords can't block in 1.21.11, so Custom Sword only shows its guard while you hold right-click. It blocks no damage.

## Install
1. Install Fabric Loader for Minecraft 1.21.11 (fabricmc.net).
2. Put **Fabric API** and **openclient-3.9-1.21.11.jar** in your `mods` folder.
3. Start the game and press **Right Shift** (or type `/oc`).

Profiles from the 1.8.9 version work here too: same files, same codes.

## Privacy
Same as the 1.8.9 version: no server of its own, no accounts and no tracking. Skins and capes come from Mojang (changing your real skin uses the login Minecraft is already running with, sent only to Mojang), Stats Overlay uses your own Hypixel key, and Discord Status only talks to the Discord app on your PC. The Donut SMP mods only read what the server already shows you. Name Menu looks somebody up only when you press See stats: with your own Hypixel key, and at Mojang (`api.mojang.com`) when they aren't in your lobby.

## Build it yourself
Double-click `build.bat`. It downloads Java 25 and Gradle the first time, then makes `openclient-3.9-1.21.11.jar`.

## Discord
https://discord.gg/uQzRFDnJmD
