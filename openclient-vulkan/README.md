# OpenClient Vulkan (Minecraft 1.8.9)

This makes OpenClient 1.8.9 draw the game with Vulkan instead of OpenGL, so you get a lot more FPS.
It is a beta and it is off until you pick it: press Play on 1.8.9 in the OpenClient Launcher and pick Vulkan.

**What you need:** Windows, a graphics card with Vulkan 1.3 and a new graphics driver, OpenClient 3.9 or newer.
If Vulkan can't start, the game draws the normal way.

**Works with:** no OptiFine, or OptiFine M5. With shader packs, or another OptiFine, the game draws the normal way.

## Who made this

OpenClient Vulkan is based on **Cesium** by Brandon Howe (https://github.com/BrandonHowe/cesium, version 0.1.0, MIT license).
Nearly all of the Vulkan code is Cesium's. The license is in `LICENSE`, and it is also inside the .jar.

What we changed, all of it in this folder:

- `TerrainTransformer.java`: OpenClient's own menus, HUD and cosmetics are drawn with Vulkan too
- `Vulkan.java`: big models (like wings) fit, shapes can have more than one color, and four-corner shapes and closed lines are drawn right

The rest of the fixes are in OpenClient itself (`Vk.java`, `Gl.java`).

## Building it

`python build.py <cesium-1.8.9-0.1.0-vulkan.jar> <version>` puts our changes into the original Cesium file.
It connects to nothing, and the finished file connects to nothing either.
