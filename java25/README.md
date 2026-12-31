# No-Freeze Mode (Java 25 for Minecraft 1.8.9)

A small helper that lets Minecraft 1.8.9 with Forge 11.15.1.2318 run on Java 25. It is our own code, under the same license as OpenClient.

Java loads it before the game (`-javaagent`). It changes a few spots in Forge, LaunchWrapper and old mods **in memory** while they load. No file of Minecraft, Forge or a mod is changed.

What it fixes:
- LaunchWrapper and Mixin think Java's own loader is a list of files. New Java works differently.
- Forge's patch file is packed with Pack200, which Java 14 removed. `Unpack.java` reads it.
- Forge sets a security manager. New Java has none.
- Forge changes "final" fields and makes enums longer with hidden Java parts that moved.
- The helper library in 1.8.9 only knows Java versions up to 1.8.
- `javax.annotation.Resource` is gone from Java.

Build it with a Java 25 JDK: run `build.bat`. You get `openclient-java25.jar`.
