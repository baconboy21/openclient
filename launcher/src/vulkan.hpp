// OpenClient Vulkan: a separate file for Minecraft 1.8.9 that draws the game with Vulkan. Off until you turn it on in Settings.
// It is based on Cesium (MIT license, the license is inside the file). It sits next to our release and is checked like every other download.
#pragma once
#include "extra.hpp"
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
