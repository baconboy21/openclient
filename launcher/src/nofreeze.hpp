// No-Freeze Mode: a Java that cleans its memory while the game keeps running, for Minecraft 1.8.9 and 26.4. Off until you turn it on in Settings.
// The small helper that makes 1.8.9 work on Java 25 is our own code (java25 folder of the 1.8.9 project). It is inside this program and checked before it is used.
#pragma once
#include "game.hpp"
static const char* NF_SUM = "4568e16e86693bd2fcbc28efa43feaf10d1ff249742db9217419c2cba1219989";
/** The helper on disk, or nothing when it can't be used. Then the game starts on Java 8 like always. */
inline fs::path nfFile() {
    fs::path f = HOME() / L"no-freeze/openclient-java25.jar"; f.make_preferred(); if (hashOf(f, false) == NF_SUM) return f;
    HRSRC r = FindResourceW(0, L"JAVA25", (LPCWSTR)RT_RCDATA); if (!r) return {}; spit(f, string((const char*)LockResource(LoadResource(0, r)), SizeofResource(0, r))); return hashOf(f, false) == NF_SUM ? f : fs::path();
}
inline bool nfOn(int v) { return v == 0 && set.noFreeze; }   // 1.8.9 needs Java 25 and the helper. Works together with Vulkan
/** The Java arguments for it. gb: the memory it would get normally, ram: what the PC has. The cleaner that never stops the game needs some room, so small PCs get the normal one. */
inline vector<string> nfArgs(const string& jar, int gb, int ram) {
    bool big = ram >= 12; vector<string> a{"-Xms512m", "-Xmx" + std::to_string((big ? std::max(4, gb) : gb) * 1024) + "m", "-javaagent:" + jar}; auto add = [&](std::initializer_list<const char*> l) { for (auto s : l) a.push_back(s); };
    if (big) add({"-XX:+UseZGC", "-XX:+DisableExplicitGC"}); else add({"-XX:+UseG1GC", "-XX:+UseCompactObjectHeaders"});
    add({"-XX:+UnlockDiagnosticVMOptions", "-XX:-BytecodeVerificationRemote", "-Dfile.encoding=COMPAT", "--enable-native-access=ALL-UNNAMED", "--sun-misc-unsafe-memory-access=allow"});
    for (auto p : {"java.net", "java.nio", "java.lang", "java.lang.reflect", "java.util", "sun.nio.ch", "jdk.internal.misc"}) a.push_back(string("--add-opens=java.base/") + p + "=ALL-UNNAMED"); return a;
}
/** 26.4 already runs on Java 25, so it only needs the settings for the cleaner that never stops the game. Small PCs keep the normal one. 1.21.11 is left out: we measured it, and it made no difference there. */
inline bool calmNew(int v, int ram) { return v == 2 && set.noFreeze && ram >= 12; }
inline string calmArgs() { return "-XX:+UseZGC -XX:+DisableExplicitGC -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote"; }
