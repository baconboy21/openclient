// OpenClient Vulkan: a separate file for Minecraft 1.8.9 that draws the game with Vulkan. Only used when you pick it: the launcher asks when you press Play on 1.8.9.
// It is based on Cesium (MIT license, the license is inside the file). It sits next to our release and is checked like every other download.
#pragma once
#include "extra.hpp"
/** Can this PC run it? 1 = yes, 0 = no. Runs in a second, hidden copy of the launcher, so a broken graphics driver can't take the launcher down. */
inline int vkCheck() {
    typedef int (WINAPI *Make)(const void*, const void*, void**); typedef int (WINAPI *Devs)(void*, uint32_t*, void**); typedef void (WINAPI *Props)(void*, void*); typedef void* (WINAPI *Get)(void*, const char*);
    HMODULE m = LoadLibraryExW(L"vulkan-1.dll", 0, LOAD_LIBRARY_SEARCH_SYSTEM32); Get get = m ? (Get)(void*)GetProcAddress(m, "vkGetInstanceProcAddr") : 0; Make make = get ? (Make)get(0, "vkCreateInstance") : 0; if (!make) return 0;
    struct App { int type = 0; const void* next = 0; const char* name = "OpenClient"; uint32_t v = 1; const char* engine = 0; uint32_t ev = 0, api = 1u << 22 | 3u << 12; } app; struct Info { int type = 1; const void* next = 0; uint32_t flags = 0; const App* app; uint32_t nl = 0; const char* const* l = 0; uint32_t ne = 0; const char* const* e = 0; } in; in.app = &app;
    void* i = 0; if (make(&in, 0, &i) || !i) return 0; Devs devs = (Devs)get(i, "vkEnumeratePhysicalDevices"); Props props = (Props)get(i, "vkGetPhysicalDeviceProperties"); if (!devs || !props) return 0; uint32_t n = 0; if (devs(i, &n, 0) || !n) return 0; vector<void*> d(n); if (devs(i, &n, d.data()) < 0) return 0;
    for (uint32_t k = 0; k < n; k++) { alignas(16) uint32_t p[1024] = {}; props(d[k], p); if (p[4] != 4 && p[0] >= app.api) return 1; } return 0;   // p[0]: the Vulkan it has, p[4]: what it is (4 = not a graphics card)
}
inline bool isVk(const string& f) { string n = low(f); return starts(n, "openclient-vulkan-1.8.9-") && ends(n, ".jar"); }
inline string vkVersion(const string& f) { return isVk(f) ? f.substr(24, f.size() - 28) : ""; }
inline bool pickVk(const J& rel, Asset& a) {
    for (auto& x : rel.at("assets").a) { string n = x.at("name").s, d = x.at("digest").s, u = x.at("browser_download_url").s; if (!isVk(n) || !digits(vkVersion(n)) || !starts(d, "sha256:")) continue;
#ifndef OC_DEV
        if (!starts(u, string("https://github.com/") + REPO + "/releases/download/")) continue;
#endif
        a.name = n; a.url = u; a.version = vkVersion(n); a.mc = "1.8.9"; a.sum = {d.substr(7), ""}; a.size = strtoull(x.at("size").s.c_str(), 0, 10); return true; } return false;
}
inline fs::path vkNote() { return HOME() / L"vulkan.json"; }
inline bool knownVk(Asset& a) { J j = J::tryParse(slurp(vkNote())); if (!j) return false; a = fromJ(j); return isVk(a.name) && !a.sum.sha256.empty(); }
inline bool vkIn(const fs::path& mods) { for (auto& f : ls(mods)) if (isVk(name(f))) return true; return false; }
/** Takes every Vulkan file out, except this one. */
inline void dropVk(const fs::path& mods, const string& but = "") { for (auto& f : ls(mods)) if (isVk(name(f)) && name(f) != but) { std::error_code e; fs::remove(f, e); if (e) throw Oops("Couldn't take Vulkan out of the mods folder. Is the game still open?"); } }
/** Right before the game starts: Vulkan is in the mods folder when it's on, and gone when it's off. Returns why it isn't used, or nothing. A problem here never stops the game. */
inline string setVk(bool on, const J& seen, const fs::path& mods, const Say& say) {
    try {
        if (!on) { dropVk(mods); return ""; } if (string o = ourVersion(mods, 0); !o.empty() && parts(o) < parts("3.9")) { dropVk(mods); return "Vulkan needs OpenClient 3.9 or newer, so the game starts the normal way."; }
        Asset a, b; bool have = knownVk(a); if (pickVk(seen, b)) a = b, have = true; if (!have) { if (!pickVk(release(), a)) { dropVk(mods); return "This OpenClient release has no Vulkan file yet, so the game starts the normal way."; } } spit(vkNote(), toJ(a).dump());
        fs::path to = mods / W(a.name); if (!good(to, a.sum)) { if (!good(cacheOf(a), a.sum)) { double last = -1; download(a.url, cacheOf(a), a.sum, [&](uint64_t d, uint64_t all) { double p = all ? (double)d / all : 0; if (p - last > .004) say("Downloading Vulkan", last = p); }); } std::error_code e; fs::create_directories(mods, e); if (!CopyFileW(cacheOf(a).c_str(), to.c_str(), FALSE)) throw Oops("Couldn't put Vulkan in the mods folder."); fs::remove(cacheOf(a), e); }
        dropVk(mods, a.name); return "";
    } catch (const std::exception& e) { logLine(string("vulkan: ") + e.what()); try { dropVk(mods); } catch (const std::exception&) {} return on ? "Vulkan couldn't be downloaded, so the game starts the normal way this time." : ""; }
}
