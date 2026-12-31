// Everything the launcher does besides drawing: OpenClient updates, mods, Java, MultiMC / Prism and the Minecraft Launcher.
#pragma once
#include "json.hpp"
#include "zip.hpp"
#include "net.hpp"
#include <shellapi.h>
#include <appmodel.h>
using Say = std::function<void(const string&, double)>;

struct Ver { const char *id, *mc, *look, *what; bool forge; int java; };
static const Ver VERS[3] = {{"1.8.9", "1.8.9", "sakura", "Bedwars and PvP", true, 8}, {"1.21.11", "1.21.11", "neon", "Newer servers", false, 21}, {"26.4", "26.4.1", "sky", "Hypixel Skyblock", false, 25}};
static const char *FORGE = "11.15.1.2318", *LOADER = "0.20.1", *REPO = "baconboy21/openclient", *APP = "1.7.1";

struct Set { int version = 0, memory = 3; bool close = true; string with, exe, name, account, mine; vector<string> names, gone; string okay[3], skip[3], seen, app; vector<string> servers; bool backup = true, autoMem = true, vulkan = false, vkKeep = false, noFreeze = false; string fine[3]; } set;   // vulkan: what you picked last for 1.8.9. vkKeep: don't ask again. autoMem: the launcher picks the memory. fine: mod problems you said "Play anyway" to.   // skip: you went back to an older OpenClient, so this one isn't offered again. seen: the release whose news you saw. mine: the signed-in account you picked. account: who to play as (empty = whoever MultiMC or Prism uses). gone: taken off the list, as "name:when"
/** Who to play as. Signed-in accounts and the ones inside MultiMC or Prism are kept apart. */
inline bool ownNow = true; inline string& acct() { return ownNow ? set.mine : set.account; }
inline bool hasName(const vector<string>& l, const string& n) { for (auto& x : l) if (low(x) == low(n)) return true; return false; }
inline void dropName(vector<string>& l, const string& n) { l.erase(std::remove_if(l.begin(), l.end(), [&](const string& x) { return low(x) == low(n); }), l.end()); }
inline bool goodName(const string& n) { return !n.empty() && n.size() <= 16 && n.find_first_not_of("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_") == string::npos; }
inline int maxMem() { MEMORYSTATUSEX m{sizeof m}; GlobalMemoryStatusEx(&m); return std::max(2, std::min(16, (int)((m.ullTotalPhys + (1ull << 29)) >> 30) - 2)); }
/** A good amount of memory for this PC (ram), this Minecraft and this many mods. Never more than half of the PC's memory, because Windows and everything else need some too, and too much makes Java stutter. */
inline int goodMem(int v, int mods, int ram) { int g = (v == 2 ? 4 : 3) + (mods >= 60 ? 3 : mods >= 30 ? 2 : mods >= 12 ? 1 : 0); return std::max(2, std::min(g, std::min(8, ram / 2))); }
inline int pcMem() { MEMORYSTATUSEX m{sizeof m}; GlobalMemoryStatusEx(&m); return std::max(1, (int)((m.ullTotalPhys + (1ull << 29)) >> 30)); }
inline int modsOn(const fs::path& mods) { int n = 0; for (auto& f : ls(mods)) n += ends(low(name(f)), ".jar"); return n; }
/** How many GB Minecraft gets. */
inline int memFor(int v, const fs::path& mods) { return set.autoMem ? goodMem(v, modsOn(mods), pcMem()) : set.memory; }
inline void loadSet() {
    J j = J::tryParse(slurp(HOME() / L"settings.json")); for (int i = 0; i < 3; i++) if (j.at("version").s == VERS[i].id) set.version = i;
    set.memory = std::max(2, std::min(maxMem(), j.at("memory").num(3))); set.autoMem = j.at("autoMemory").t == J::BOOL ? j.at("autoMemory").b : !j.at("memory") || j.at("memory").num(3) == 3; for (int i = 0; i < 3; i++) set.fine[i] = j.at("modWarningsSeen").at(VERS[i].id).s; set.vulkan = j.at("vulkan").t == J::BOOL && j.at("vulkan").b; set.vkKeep = j.at("keepVulkanPick").t == J::BOOL && j.at("keepVulkanPick").b; set.noFreeze = j.at("noFreeze").t == J::BOOL && j.at("noFreeze").b; if (j.at("closeOnPlay").t == J::BOOL) set.close = j.at("closeOnPlay").b; set.with = j.at("playWith").s; set.exe = j.at("exe").s; set.name = j.at("name").s; set.account = j.at("account").s; if (!goodName(set.account)) set.account.clear(); for (int i = 0; i < 3; i++) set.okay[i] = j.at("updateTo").at(VERS[i].id).s; set.mine = j.at("signedInAs").s; if (!goodName(set.mine)) set.mine.clear(); for (auto& x : j.at("accounts").a) if (goodName(x.s)) set.names.push_back(x.s); for (auto& x : j.at("notAccounts").a) if (goodName(x.s.substr(0, x.s.find(':')))) set.gone.push_back(x.s);
    for (int i = 0; i < 3; i++) set.skip[i] = j.at("notThisOne").at(VERS[i].id).s; for (auto& x : j.at("servers").a) if (!x.s.empty() && x.s.size() < 110 && x.s.find_first_of(" \"\\\t\r\n") == string::npos) set.servers.push_back(x.s); if (j.at("backupBeforeUpdates").t == J::BOOL) set.backup = j.at("backupBeforeUpdates").b; set.seen = j.at("newsSeen").s; set.app = j.at("launcher").s;
}
inline void saveSet() { J j = J::obj(); j["version"] = VERS[set.version].id; j["memory"] = set.memory; j["autoMemory"] = set.autoMem; { J u = J::obj(); for (int i = 0; i < 3; i++) if (!set.fine[i].empty()) u[VERS[i].id] = set.fine[i]; j["modWarningsSeen"] = u; } j["vulkan"] = set.vulkan; j["keepVulkanPick"] = set.vkKeep; j["noFreeze"] = set.noFreeze; j["closeOnPlay"] = set.close; j["playWith"] = set.with; j["exe"] = set.exe; j["name"] = set.name; j["account"] = set.account; j["signedInAs"] = set.mine; { J u = J::obj(); for (int i = 0; i < 3; i++) if (!set.okay[i].empty()) u[VERS[i].id] = set.okay[i]; j["updateTo"] = u; } J a = J::arr(), b = J::arr(); for (auto& x : set.names) a.a.push_back(x); for (auto& x : set.gone) b.a.push_back(x); j["accounts"] = a; j["notAccounts"] = b; { J u = J::obj(), l = J::arr(); for (int i = 0; i < 3; i++) if (!set.skip[i].empty()) u[VERS[i].id] = set.skip[i]; for (auto& x : set.servers) l.a.push_back(x); j["notThisOne"] = u; j["servers"] = l; } j["backupBeforeUpdates"] = set.backup; j["newsSeen"] = set.seen; j["launcher"] = set.app; try { spit(HOME() / L"settings.json", j.dump()); } catch (...) {} }

// ------------------------------------------------------------------ what we can play with
struct Target { enum { MULTIMC, PRISM, OFFICIAL, OWN } kind; string label, key; fs::path exe, inst; bool direct() const { return kind != OFFICIAL; } bool own() const { return kind == OWN; } };
static const wchar_t *STORE = L"Microsoft.4297127D64EC6_8wekyb3d8bbwe";
inline std::map<string, string> ini(const fs::path& f) { std::map<string, string> r; string t = slurp(f) + "\n"; for (size_t i = 0, e; (e = t.find('\n', i)) != string::npos; i = e + 1) { string l = t.substr(i, e - i); if (!l.empty() && l.back() == '\r') l.pop_back(); size_t c = l.find('='); if (c != string::npos) r[l.substr(0, c)] = l.substr(c + 1); } return r; }
inline Target asTarget(const fs::path& exe) {
    bool prism = low(name(exe)).find("prism") != string::npos; fs::path dir = exe.parent_path(), data = prism && !has(dir / L"portable.txt") ? env(L"APPDATA") / L"PrismLauncher" : dir; auto c = ini(data / (prism ? L"prismlauncher.cfg" : L"multimc.cfg"));
    fs::path in = W(c.count("InstanceDir") ? c["InstanceDir"] : "instances"); if (in.is_relative()) in = data / in; return {prism ? Target::PRISM : Target::MULTIMC, prism ? "Prism Launcher" : "MultiMC", U(exe.wstring()), exe, in};
}
inline Target ownTarget() { return {Target::OWN, "OpenClient", "own", {}, {}}; }
inline vector<Target> findTargets(bool deep) {
    vector<fs::path> hit; if (!set.exe.empty()) hit.push_back(W(set.exe)); if (!set.with.empty()) hit.push_back(W(set.with));
    for (auto& p : running({"multimc.exe", "prismlauncher.exe"})) hit.push_back(p);
    hit.push_back(env(L"LOCALAPPDATA") / L"Programs/PrismLauncher/prismlauncher.exe"); hit.push_back(env(L"ProgramFiles") / L"PrismLauncher/prismlauncher.exe");
    if (deep) {
        std::function<void(const fs::path&, int)> walk = [&](const fs::path& d, int n) { std::error_code e; for (fs::directory_iterator i(d, fs::directory_options::skip_permission_denied, e), z; !e && i != z; i.increment(e)) { std::error_code x; string m = low(name(i->path())); if (i->is_directory(x)) { if (n && m[0] != '.' && m != "node_modules" && m != "windows" && m != "appdata") walk(i->path(), n - 1); } else if (m == "multimc.exe" || m == "prismlauncher.exe") hit.push_back(i->path()); } };
        for (auto d : {L"Desktop", L"Downloads", L"Documents"}) walk(env(L"USERPROFILE") / d, 2); walk(env(L"ProgramFiles"), 1); walk(env(L"ProgramFiles(x86)"), 1); walk(L"C:\\", 1);
    }
    vector<Target> r{ownTarget()}; for (auto& p : hit) { string m = low(name(p)); if ((m != "multimc.exe" && m != "prismlauncher.exe") || !has(p)) continue; fs::path q = p; q.make_preferred(); Target t = asTarget(q); if (std::none_of(r.begin(), r.end(), [&](const Target& o) { return low(o.key) == low(t.key); })) r.push_back(t); }
    for (auto e : {L"ProgramFiles(x86)", L"ProgramFiles"}) { fs::path p = env(e) / L"Minecraft Launcher/MinecraftLauncher.exe"; if (has(p)) { r.push_back({Target::OFFICIAL, "Minecraft Launcher", "official", p, {}}); return r; } }
    UINT32 n = 0, len = 0; if (GetPackagesByPackageFamily(STORE, &n, 0, &len, 0) == ERROR_INSUFFICIENT_BUFFER && n) r.push_back({Target::OFFICIAL, "Minecraft Launcher", "official", {}, {}});
    return r;
}
inline wstring folder(int v) { return W(string("OpenClient ") + VERS[v].id); }
inline fs::path gameDir(const Target* t, int v) { if (!t || !t->direct() || t->own()) return HOME() / L"games" / W(VERS[v].id); fs::path d = t->inst / folder(v); return isDir(d / L"minecraft") ? d / L"minecraft" : d / L".minecraft"; }

/** Running games that were started by this launcher (MultiMC, Prism or the Minecraft Launcher). */
inline vector<DWORD> ownRunning();
inline vector<DWORD> gamesOf(const Target& t) {
    if (t.own()) return ownRunning();
    std::map<DWORD, string> all; vector<std::pair<DWORD, DWORD>> java; HANDLE h = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0); PROCESSENTRY32W e{sizeof e}; if (Process32FirstW(h, &e)) do { string n = low(U(e.szExeFile)); all[e.th32ProcessID] = n; if (n == "javaw.exe" || n == "java.exe") java.push_back({e.th32ProcessID, e.th32ParentProcessID}); } while (Process32NextW(h, &e)); CloseHandle(h);
    vector<DWORD> r; for (auto& j : java) { string p = all.count(j.second) ? all[j.second] : ""; if (t.direct() ? p == low(name(t.exe)) : p == "minecraftlauncher.exe" || p == "minecraft.exe") r.push_back(j.first); } return r;
}

// ------------------------------------------------------------------ OpenClient and Fabric API
struct Asset { string name, url, version, mc; Sum sum; uint64_t size = 0; };
inline bool digits(const string& s) { return !s.empty() && isdigit((unsigned char)s[0]) && s.find_first_not_of("0123456789.") == string::npos; }
/** Goes by the file name, because release tags can be any word: openclient-3.0.jar, openclient-3.0-1.21.11.jar, openclient-3.0-26.4.1.jar */
inline bool parseName(const string& file, int v, string& version, string& mc) {
    string n = low(file); if (!starts(n, "openclient-") || !ends(n, ".jar")) return false; n = n.substr(11, n.size() - 15); size_t d = n.find('-'); version = n.substr(0, d); mc = d == string::npos ? "1.8.9" : n.substr(d + 1); if (!digits(version) || !digits(mc)) return false;
    return v == 0 ? d == string::npos : v == 1 ? mc == "1.21.11" : mc == "26.4" || starts(mc, "26.4.");
}
inline bool isOurs(const string& f) { string a, b; for (int v = 0; v < 3; v++) if (parseName(f, v, a, b)) return true; return false; }
inline bool isApi(const string& f) { return starts(low(f), "fabric-api-") && ends(low(f), ".jar"); }
inline bool pick(const J& rel, int v, Asset& a) {
    for (auto& x : rel.at("assets").a) if (parseName(x.at("name").s, v, a.version, a.mc)) { a.name = x.at("name").s; a.url = x.at("browser_download_url").s; a.size = strtoull(x.at("size").s.c_str(), 0, 10); string d = x.at("digest").s; if (starts(d, "sha256:")) a.sum.sha256 = d.substr(7); return true; } return false;
}
/** What each version needs. Kept on disk, so Play can start right away while the newest list is being checked. */
struct Need { Asset mod, api; };
inline fs::path cacheOf(const Asset& a) { return HOME() / L"cache" / W(a.name); }
inline J toJ(const Asset& a) { J j = J::obj(); j["name"] = a.name; j["url"] = a.url; j["version"] = a.version; j["mc"] = a.mc; j["sha256"] = a.sum.sha256; j["sha1"] = a.sum.sha1; return j; }
inline Asset fromJ(const J& j) { Asset a; a.name = j.at("name").s; a.url = j.at("url").s; a.version = j.at("version").s; a.mc = j.at("mc").s; a.sum = {j.at("sha256").s, j.at("sha1").s}; return a; }
inline bool known(int v, Need& n) { J j = J::tryParse(slurp(HOME() / L"needs.json")).at(VERS[v].id); if (!j) return false; n.mod = fromJ(j.at("mod")); n.api = fromJ(j.at("api")); return !n.mod.name.empty() && (VERS[v].forge || !n.api.name.empty()); }
inline Asset fabricApi(const string& mc) {
    static const string M = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/"; string x = fetch(M + "maven-metadata.xml"), best; vector<int> top; auto nums = [](string s) { vector<int> r; s = s.substr(0, s.find('+')) + "."; for (size_t i = 0, e; (e = s.find('.', i)) != string::npos; i = e + 1) r.push_back(atoi(s.substr(i, e - i).c_str())); return r; };
    for (size_t i = 0; (i = x.find("<version>", i)) != string::npos;) { i += 9; string v = x.substr(i, x.find('<', i) - i); if (ends(v, "+" + mc)) { auto n = nums(v); if (best.empty() || n > top) best = v, top = n; } }
    if (best.empty()) throw Oops("Couldn't find Fabric API for " + mc + "."); Asset a; a.name = "fabric-api-" + best + ".jar"; a.url = M + best + "/" + a.name; a.version = best; a.mc = mc; a.sum.sha1 = fetch(a.url + ".sha1").substr(0, 40); return a;
}
inline J release() {
#ifdef OC_DEV
    if (string f = slurp(HOME() / L"fakerel.json"); !f.empty()) return J::parse(f);
#endif
    return J::parse(fetch(string("https://api.github.com/repos/") + REPO + "/releases/latest"));
}
inline Need newest(const J& rel, int v) {
    Need n, old; if (!pick(rel, v, n.mod)) throw Oops(string("The newest OpenClient release has no file for ") + VERS[v].id + "."); if (!VERS[v].forge) n.api = fabricApi(n.mod.mc);
    static std::mutex m; std::lock_guard<std::mutex> g(m); J j = J::tryParse(slurp(HOME() / L"needs.json")), e = J::obj(); e["mod"] = toJ(n.mod); e["api"] = toJ(n.api); j[VERS[v].id] = e; spit(HOME() / L"needs.json", j.dump()); return n;
}
inline bool inPlace(const Need& n, const fs::path& mods, bool forge) { return good(mods / W(n.mod.name), n.mod.sum) && (forge || good(mods / W(n.api.name), n.api.sum)); }
/** Downloads into our own cache. The mods folder is only touched when Play is pressed, never while a game is running. */
inline void stock(const Need& n, const fs::path& mods, bool forge, const Say& say) {
    auto one = [&](const Asset& a, const char* t) { if (good(mods / W(a.name), a.sum) || good(cacheOf(a), a.sum)) return; double last = -1; download(a.url, cacheOf(a), a.sum, [&](uint64_t d, uint64_t all) { double p = all ? (double)d / all : 0; if (p - last > .004) say(t, last = p); }); };
    one(n.mod, "Downloading OpenClient"); if (!forge) one(n.api, "Downloading Fabric API");
}
inline void place(const Need& n, const fs::path& mods, bool forge) {
    std::error_code e; fs::create_directories(mods, e); auto one = [&](const Asset& a) { fs::path to = mods / W(a.name); if (good(to, a.sum)) return; if (!CopyFileW(cacheOf(a).c_str(), to.c_str(), FALSE)) throw Oops("Couldn't put " + a.name + " in the mods folder. Is the game still open?"); hashOf(to, a.sum.sha256.empty()); fs::remove(cacheOf(a), e); };
    one(n.mod); if (!forge) one(n.api);
    for (auto& f : ls(mods)) { string m = name(f); if ((isOurs(m) && m != n.mod.name) || (!forge && isApi(m) && m != n.api.name)) fs::remove(f, e); }
}
/** OpenClient was put in by hand: Fabric API still has to be there, or the game doesn't start. */
inline void needApi(const Need& n, const fs::path& mods, const Say& say) {
    if (n.api.name.empty()) return; for (auto& f : ls(mods)) if (isApi(name(f))) return; double last = -1; std::error_code e; fs::create_directories(mods, e);
    try { download(n.api.url, mods / W(n.api.name), n.api.sum, [&](uint64_t d, uint64_t all) { double p = all ? (double)d / all : 0; if (p - last > .004) say("Downloading Fabric API", last = p); }); } catch (const NetFail& x) { throw Oops(string("Couldn't download Fabric API: ") + x.what() + "."); }
}

// ------------------------------------------------------------------ the player's own mods
struct Mod { string file, label, version; bool on, locked; };
struct Peek { string label, version; bool fabric = false, forge = false, newer = false, opti = false; };
/** Some mods are one file for old and new Minecraft. Those say so in their manifest, or are still made for Java 8, which is what 1.8.9 uses. */
inline bool worksOnOldJava(const Zip& z, bool toml) {
    string m = z.read("META-INF/MANIFEST.MF"); if (m.find("FMLCorePlugin") != string::npos || m.find("TweakClass") != string::npos) return true; if (!toml) return false; int seen = 0;
    for (auto& e : z.all) if (ends(e.first, ".class") && !starts(e.first, "META-INF/") && ++seen <= 6) { string c = z.read(e.first); if (c.size() < 8 || ((uint8_t)c[6] << 8 | (uint8_t)c[7]) > 52) return false; } return seen > 0;
}
inline Peek peekIn(const Zip& z) {
    Peek p; p.fabric = z.hasFile("fabric.mod.json"); bool cls = false; for (auto& e : z.all) { string n = low(e.first); if (starts(n, "optifine/") || starts(n, "notch/optifine/")) p.opti = true; if (ends(n, ".class")) cls = true; }
    auto js = [&](const char* n) { string t = z.read(n); for (char& c : t) if (c == '\r' || c == '\n' || c == '\t') c = ' '; return J::tryParse(t); }; J a = p.fabric ? js("fabric.mod.json") : J(), b = z.hasFile("mcmod.info") ? js("mcmod.info") : J(), o = b.t == J::ARR && !b.a.empty() ? b.a[0] : !b.at("modList").a.empty() ? b.at("modList").a[0] : J();
    bool toml = z.hasFile("META-INF/mods.toml") || z.hasFile("META-INF/neoforge.mods.toml"), old = z.hasFile("mcmod.info") || worksOnOldJava(z, toml); p.newer = toml && !old; p.forge = !p.newer && (old || p.opti || (cls && !p.fabric)); p.label = p.opti ? "OptiFine" : a ? a.at("name").s : o.at("name").s; p.version = a ? a.at("version").s : o.at("version").s; return p;
}
inline Peek peek(const fs::path& f) { return peekIn(Zip(f)); }
inline string tidy(string f) { if (ends(low(f), ".disabled")) f.resize(f.size() - 9); if (ends(low(f), ".jar")) f.resize(f.size() - 4); return f; }
inline vector<Mod> listMods(const fs::path& mods) {
    vector<Mod> r; static std::map<string, Peek> seen; static std::mutex m; std::lock_guard<std::mutex> g(m);
    for (auto& f : ls(mods)) { string n = name(f), l = low(n); bool off = ends(l, ".jar.disabled"); if (!off && !ends(l, ".jar")) continue; string v, mc; bool o = isOurs(n), a = isApi(n), k_ = starts(l, "openclient-vulkan-1.8.9-"); Peek p; if (!o && !a && !k_) { string k = tidy(n) + std::to_string(sizeOf(f)); auto i = seen.find(k); if (i == seen.end()) { try { p = peek(f); } catch (...) {} seen[k] = p; } else p = i->second; }
        if (o) for (int i = 0; i < 3 && !parseName(n, i, v, mc); i++); r.push_back({n, o ? "OpenClient" : k_ ? "OpenClient Vulkan" : a ? "Fabric API" : p.label.empty() ? tidy(n) : p.label, o ? v : p.version.find("${") != string::npos ? "" : p.version, !off, o || a || k_}); }
    std::sort(r.begin(), r.end(), [](const Mod& a, const Mod& b) { return a.locked != b.locked ? a.locked : a.label == "OpenClient" || (b.label != "OpenClient" && low(a.label) < low(b.label)); }); return r;
}
inline string addMod(int v, const fs::path& mods, const fs::path& f) {
    string n = name(f); if (!ends(low(n), ".jar")) throw Oops("Mods are .jar files. " + n + " isn't one."); if (isOurs(n) || isApi(n)) throw Oops("That one is already included and updates by itself."); if (starts(low(n), "openclient-vulkan-")) throw Oops("Pick Vulkan when you press Play on 1.8.9. The launcher puts it in for you."); Peek p; try { p = peek(f); } catch (...) { throw Oops(n + " looks broken. Try downloading it again."); } string l = p.label.empty() ? n : p.label;
    if (!VERS[v].forge && !p.fabric) throw Oops(p.opti ? string("OptiFine doesn't work on ") + VERS[v].id + ". Use Sodium and Iris instead." : l + " isn't a Fabric mod, so it won't work on " + VERS[v].id + "."); if (VERS[v].forge && ((p.fabric && !p.forge) || p.newer)) throw Oops(l + " is made for newer Minecraft, not 1.8.9.");
    std::error_code e; fs::create_directories(mods, e); if (!CopyFileW(f.c_str(), (mods / f.filename()).c_str(), FALSE)) throw Oops("Couldn't add " + n + ". Is the game still open?"); fs::path d = mods / f.filename(); d += L".disabled"; fs::remove(d, e); return tidy(l);
}
inline void toggleMod(const fs::path& mods, const Mod& m) { fs::path a = mods / W(m.file), b = m.on ? mods / W(m.file + ".disabled") : mods / W(m.file.substr(0, m.file.size() - 9)); if (!MoveFileExW(a.c_str(), b.c_str(), MOVEFILE_REPLACE_EXISTING)) throw Oops("Couldn't change " + m.label + ". Is the game still open?"); }
inline void binMod(const fs::path& mods, const Mod& m) { wstring p = (mods / W(m.file)).make_preferred().wstring(); p += L'\0'; p += L'\0'; SHFILEOPSTRUCTW o{}; o.wFunc = FO_DELETE; o.pFrom = p.c_str(); o.fFlags = FOF_ALLOWUNDO | FOF_NOCONFIRMATION | FOF_NOERRORUI | FOF_SILENT; if (SHFileOperationW(&o)) throw Oops("Couldn't remove " + m.label + ". Is the game still open?"); }

// ------------------------------------------------------------------ Java (only needed with MultiMC and Prism)
inline fs::path findJava(int want) {
    vector<fs::path> dirs{HOME() / L"java"}; for (auto d : {L"Eclipse Adoptium", L"Java", L"Zulu", L"Microsoft", L"BellSoft", L"Amazon Corretto"}) dirs.push_back(env(L"ProgramFiles") / d);
    for (auto& d : dirs) { auto l = ls(d); std::sort(l.rbegin(), l.rend()); for (auto& h : l) { string r = slurp(h / L"release", 4096); size_t i = r.find("JAVA_VERSION=\""); if (i == string::npos || (r.find("OS_ARCH=\"amd64\"") == string::npos && r.find("OS_ARCH=\"x86_64\"") == string::npos)) continue; i += 14; int m = atoi(r.c_str() + i); if (m == 1) m = atoi(r.c_str() + i + 2); fs::path w = h / L"bin/javaw.exe"; if (m == want && has(w)) return w.make_preferred(); } }
    return {};
}
inline fs::path javaPath(int want) { fs::path p = findJava(want); return p.empty() ? (HOME() / L"java" / std::to_wstring(want) / L"bin/javaw.exe").make_preferred() : p; }
inline void getJava(int want, const Say& say) {
    if (!findJava(want).empty()) return; J a; for (auto t : {"jre", "jdk"}) { J l = J::parse(fetch("https://api.adoptium.net/v3/assets/latest/" + std::to_string(want) + "/hotspot?architecture=x64&image_type=" + t + "&os=windows&vendor=eclipse")); if (!l.a.empty()) { a = l.a[0]; break; } } if (!a) throw Oops("Couldn't find Java " + std::to_string(want) + " to download.");
    const J& p = a.at("binary").at("package"); fs::path own = HOME() / L"java", z = own / W(p.at("name").s), tmp = own / L"unpack", at = own / std::to_wstring(want); std::error_code e; fs::remove_all(tmp, e); fs::remove_all(at, e); fs::create_directories(tmp, e); string t = "Downloading Java " + std::to_string(want);
    download(p.at("link").s, z, {p.at("checksum").s, ""}, [&](uint64_t d, uint64_t n) { say(t, n ? (double)d / n : 0); }); say("Unpacking Java", 1); run(env(L"SystemRoot") / L"System32/tar.exe", L"-xf \"" + z.wstring() + L"\" -C \"" + tmp.wstring() + L"\"", own, true, true);
    auto l = ls(tmp); if (!l.empty()) fs::rename(l[0], at, e); fs::remove(z, e); fs::remove_all(tmp, e); if (findJava(want).empty()) throw Oops("Java didn't unpack right. Try again.");
}

// ------------------------------------------------------------------ MultiMC and Prism
// The sign-in stays inside them. This program never opens their account files.
inline void setLine(string& s, const string& k, const string& v) { size_t i = starts(s, k + "=") ? 0 : s.find("\n" + k + "="); if (i == string::npos) { if (!s.empty() && s.back() != '\n') s += '\n'; s += k + "=" + v + "\n"; return; } if (s[i] == '\n') i++; size_t e = s.find('\n', i); s.replace(i, (e == string::npos ? s.size() : e) - i, k + "=" + v); }
inline J pack(int v, const string& mc) {
    J c = J::arr(); auto add = [&](const char* uid, const string& ver, const char* flag) { J x = J::obj(); if (flag) x[flag] = true; x["uid"] = uid; x["version"] = ver; c.a.push_back(x); };
    if (VERS[v].forge) add("org.lwjgl", "2.9.4-nightly-20150209", "dependencyOnly"), add("net.minecraft", mc, "important"), add("net.minecraftforge", FORGE, 0); else add("net.minecraft", mc, "important"), add("net.fabricmc.intermediary", mc, "dependencyOnly"), add("net.fabricmc.fabric-loader", LOADER, 0);
    J j = J::obj(); j["components"] = c; j["formatVersion"] = 1; return j;
}
string javaArgs(int v, int gb);
struct Made { bool fresh = false, changed = false; };
/** A new instance is built next to the others and moved in complete: a running MultiMC looks at new folders right away and skips half-made ones. */
inline Made makeInstance(const Target& t, int v, const string& mc) {
    fs::path real = t.inst / folder(v), d = real; bool fresh = !has(real / L"instance.cfg"); std::error_code e;
    if (fresh) { d = t.inst.parent_path() / L"openclient-new"; fs::remove_all(d, e); fs::create_directories(d / L".minecraft/mods", e); }
    const int gb = memFor(v, gameDir(&t, v) / L"mods"); string now; J pk = J::tryParse(slurp(d / L"mmc-pack.json")); for (auto& c : pk.at("components").a) if (c.at("uid").s == "net.minecraft") now = c.at("version").s; if (now != mc) spit(d / L"mmc-pack.json", pack(v, mc).dump());
    string was = fresh ? "" : slurp(d / L"instance.cfg"), s = was, java = U(javaPath(VERS[v].java).wstring()); std::replace(java.begin(), java.end(), '\\', '/');
    if (fresh) s = string(t.kind == Target::PRISM ? "[General]\nConfigVersion=1.2\n" : "") + "name=" + U(folder(v)) + "\niconKey=default\nnotes=Made by OpenClient Launcher\n";
    setLine(s, "InstanceType", "OneSix"); setLine(s, "OverrideMemory", "true"); setLine(s, "MaxMemAlloc", std::to_string(gb * 1024)); setLine(s, "MinMemAlloc", "512"); setLine(s, "OverrideJavaLocation", "true"); setLine(s, "JavaPath", java); setLine(s, "OverrideJavaArgs", "true"); setLine(s, "JvmArgs", javaArgs(v, gb));
    if (s != was) spit(d / L"instance.cfg", s);
    if (fresh) { if (has(real)) fs::copy(real, d, fs::copy_options::recursive | fs::copy_options::skip_existing, e), fs::remove_all(real, e); fs::create_directories(t.inst, e); fs::rename(d, real, e); if (e) throw Oops("Couldn't make the OpenClient instance in " + t.label + "."); }
    return {fresh, !fresh && s != was};
}

// ------------------------------------------------------------------ the normal Minecraft Launcher
inline string mavenPath(const string& n) { vector<string> p; string s = n + ":"; for (size_t i = 0, e; (e = s.find(':', i)) != string::npos; i = e + 1) p.push_back(s.substr(i, e - i)); if (p.size() < 3) return ""; string g = p[0]; std::replace(g.begin(), g.end(), '.', '/'); return g + "/" + p[1] + "/" + p[2] + "/" + p[1] + "-" + p[2] + (p.size() > 3 ? "-" + p[3] : "") + ".jar"; }
inline string installForge(const fs::path& root, const Say& say) {
    static const string M = "https://maven.minecraftforge.net/", L = "https://libraries.minecraft.net/"; string full = string("1.8.9-") + FORGE + "-1.8.9", id = "1.8.9-forge" + full; fs::path at = root / L"versions" / W(id) / W(id + ".json"), jar = root / L"libraries" / W("net/minecraftforge/forge/" + full + "/forge-" + full + ".jar"); if (has(at) && has(jar)) return id;
    string base = M + "net/minecraftforge/forge/" + full + "/forge-" + full + "-installer.jar"; fs::path tmp = HOME() / L"cache/forge-installer.jar"; download(base, tmp, {"", fetch(base + ".sha1").substr(0, 40)}, [&](uint64_t d, uint64_t n) { say("Downloading Forge", n ? (double)d / n : 0); });
    Zip z(tmp); J p = J::parse(z.read("install_profile.json")), info = p.at("versionInfo"); info["id"] = id; spit(jar, z.read(p.at("install").at("filePath").s)); auto& libs = info["libraries"].a; int k = 0;
    for (auto& l : libs) {
        say("Downloading Forge parts", (double)k++ / libs.size()); string n = l.at("name").s; if ((l.at("clientreq").t == J::BOOL && !l.at("clientreq").b) || starts(n, "net.minecraftforge:forge:") || l.at("natives")) continue; bool url = (bool)l.at("url"); if (url) l["url"] = M; string rel = mavenPath(n), why; fs::path f = root / L"libraries" / W(rel); if (has(f)) continue; bool ok = false;
        for (auto& host : url ? vector<string>{M, L} : vector<string>{L, M}) { try { string sha; try { sha = fetch(host + rel + ".sha1").substr(0, 40); if (sha.find_first_not_of("0123456789abcdef") != string::npos) sha = ""; } catch (...) {} download(host + rel, f, {"", sha}); ok = true; break; } catch (const std::exception& x) { why = x.what(); } } if (!ok) throw Oops("Couldn't download a piece of Forge (" + n + "): " + why);
    }
    spit(at, info.dump()); std::error_code e; fs::remove(tmp, e); return id;
}
inline string installFabric(const fs::path& root, const string& mc) { string id = string("fabric-loader-") + LOADER + "-" + mc; fs::path at = root / L"versions" / W(id) / W(id + ".json"); if (!has(at)) { string t = fetch("https://meta.fabricmc.net/v2/versions/loader/" + mc + "/" + LOADER + "/profile/json"); J::parse(t); spit(at, t); } return id; }
extern string iconUri;
inline string setupOfficial(int v, const string& mc, const fs::path& game, const Say& say, const fs::path& root, bool real) {
    vector<fs::path> files; for (auto n : {L"launcher_profiles.json", L"launcher_profiles_microsoft_store.json"}) if (has(root / n)) files.push_back(root / n); if (files.empty()) throw Oops("Open the Minecraft Launcher once and sign in, then come back and press Play."); if (real && !running({"minecraftlauncher.exe"}).empty()) throw Oops("Close the Minecraft Launcher first, then press Play again.");
    string ver = VERS[v].forge ? installForge(root, say) : installFabric(root, mc); SYSTEMTIME t; GetSystemTime(&t); char now[40]; snprintf(now, 40, "%04d-%02d-%02dT%02d:%02d:%02d.%03dZ", t.wYear, t.wMonth, t.wDay, t.wHour, t.wMinute, t.wSecond, t.wMilliseconds);
    for (auto& f : files) {
        J j = J::parse(slurp(f)); J& p = j["profiles"][string("openclient-") + VERS[v].id]; p["name"] = string("OpenClient ") + VERS[v].id; p["type"] = "custom"; if (!p.at("created")) p["created"] = now; p["lastUsed"] = now; p["lastVersionId"] = ver; p["gameDir"] = U(fs::path(game).make_preferred().wstring()); p["icon"] = iconUri; p["javaArgs"] = "-Xmx" + std::to_string(memFor(v, game / L"mods")) + "G " + javaArgs(v, memFor(v, game / L"mods"));
        fs::path b = f; b += L".before-openclient"; CopyFileW(f.c_str(), b.c_str(), FALSE); spit(f, j.dump());
    }
    return ver;
}
inline void openOfficial(const Target& t) { if (t.exe.empty()) ShellExecuteW(0, L"open", (wstring(L"shell:AppsFolder\\") + STORE + L"!Minecraft").c_str(), 0, 0, SW_SHOWNORMAL); else run(t.exe, L"", t.exe.parent_path(), false, false); }

// ------------------------------------------------------------------ the player's skin and cape (public info, no sign-in)
/** The name from the newest game log ("Setting user: ..."). */
/** The names you played as, from the game's own logs, newest first. Our own instances come first. */
inline vector<string> namesFromLogs(const vector<Target>& ts, const vector<string>& gone = {}) {   // a name you took off the list comes back when you play as it again
    auto left = [&](const string& n, int64_t at) { for (auto& g : gone) { size_t c = g.find(':'); if (c != string::npos && low(g.substr(0, c)) == low(n) && at <= strtoll(g.c_str() + c + 1, 0, 10)) return true; } return false; };
    vector<std::pair<bool, fs::path>> l{{false, env(L"APPDATA") / L".minecraft/logs/latest.log"}}; for (int v = 0; v < 3; v++) l.push_back({true, HOME() / L"games" / W(VERS[v].id) / L"logs/latest.log"}); for (auto& t : ts) for (auto& i : ls(t.inst)) for (auto d : {L".minecraft/logs/latest.log", L"minecraft/logs/latest.log"}) { bool ours = false; for (int v = 0; v < 3; v++) ours |= name(i) == U(folder(v)); l.push_back({ours, i / d}); }
    vector<std::tuple<bool, int64_t, string>> all; for (auto& [ours, f] : l) { int64_t m = timeOf(f); if (!m) continue; string s = slurp(f, 1 << 17); size_t i = s.find("Setting user: "); if (i == string::npos) continue; i += 14; size_t e = s.find_first_of("\r\n ", i); string n = s.substr(i, e - i); if (!goodName(n) || left(n, m)) continue; all.push_back({ours, m, n}); }
    std::sort(all.rbegin(), all.rend()); vector<string> r; for (auto& a : all) if (!hasName(r, std::get<2>(a))) r.push_back(std::get<2>(a)); return r;
}
inline string nameFromLogs(const vector<Target>& ts, const vector<string>& gone) { auto l = namesFromLogs(ts, gone); return l.empty() ? "" : l[0]; }
inline string unb64(const string& s) { DWORD n = 0; CryptStringToBinaryA(s.c_str(), (DWORD)s.size(), CRYPT_STRING_BASE64, 0, &n, 0, 0); string r(n, 0); CryptStringToBinaryA(s.c_str(), (DWORD)s.size(), CRYPT_STRING_BASE64, (BYTE*)r.data(), &n, 0, 0); r.resize(n); return r; }
struct Look { string name; bool slim = false; };
inline Look savedLook() { J j = J::tryParse(slurp(HOME() / L"skin/look.json")); return {j.at("name").s, j.at("slim").b}; }
struct Found { Look look; string skin, cape; };
/** A player's skin and cape from Mojang. Throws if the name doesn't exist. */
inline Found findSkin(const string& n) {
    string who; try { who = fetch("https://api.mojang.com/users/profiles/minecraft/" + n); } catch (const NetFail& e) { if (e.status == 404 || e.status == 400) throw Oops("There's no Minecraft player called " + n + "."); throw; } J id = J::parse(who); J p = J::parse(fetch("https://sessionserver.mojang.com/session/minecraft/profile/" + id.at("id").s)); Found l{{id.at("name").s, false}}; string skin, cape;
    for (auto& x : p.at("properties").a) if (x.at("name").s == "textures") { J t = J::parse(unb64(x.at("value").s)).at("textures"); skin = t.at("SKIN").at("url").s; cape = t.at("CAPE").at("url").s; l.look.slim = t.at("SKIN").at("metadata").at("model").s == "slim"; }
    auto https = [](string u) { return starts(u, "http://textures.minecraft.net/") ? "https" + u.substr(4) : starts(u, "https://textures.minecraft.net/") ? u : string(); }; skin = https(skin); cape = https(cape); if (!skin.empty()) l.skin = fetch(skin); if (!cape.empty()) l.cape = fetch(cape); return l;
}
/** Your own skin and cape, kept in our folder so the next start shows them right away. */
inline fs::path accFile(const string& n, const wchar_t* end) { return HOME() / L"accounts" / (W(low(n)) + end); }
/** An account's picture for the list. */
inline void keepFace(const Found& f) { std::error_code e; if (f.skin.empty()) return; spit(accFile(f.look.name, L".png"), f.skin); if (f.look.slim) spit(accFile(f.look.name, L".slim"), "1"); else fs::remove(accFile(f.look.name, L".slim"), e); }
inline void keepLook(const Found& f) { fs::path d = HOME() / L"skin"; std::error_code e; if (f.skin.empty()) fs::remove(d / L"skin.png", e); else spit(d / L"skin.png", f.skin); if (f.cape.empty()) fs::remove(d / L"cape.png", e); else spit(d / L"cape.png", f.cape); J j = J::obj(); j["name"] = f.look.name; j["slim"] = f.look.slim; spit(d / L"look.json", j.dump()); keepFace(f); }

// ------------------------------------------------------------------ the skin list, and changing your real skin
struct Skin { string file, name; bool slim = false; };
inline fs::path skinDir() { return HOME() / L"skins"; }
inline vector<Skin> loadSkins() { vector<Skin> r; for (auto& x : J::tryParse(slurp(skinDir() / L"list.json")).a) { Skin s{x.at("file").s, x.at("name").s, x.at("slim").b}; if (name(W(s.file)) == s.file && has(skinDir() / W(s.file))) r.push_back(s); } return r; }
inline void saveSkins(const vector<Skin>& l) { J a = J::arr(); for (auto& s : l) { J j = J::obj(); j["file"] = s.file; j["name"] = s.name; j["slim"] = s.slim; a.a.push_back(j); } try { spit(skinDir() / L"list.json", a.dump()); } catch (...) {} }
/** Adds a skin at the top. The same picture is only kept once. */
inline Skin addSkin(vector<Skin>& l, const string& png, const string& n, bool slim, bool keepName = false) {
    for (size_t i = 0; i < l.size(); i++) if (sizeOf(skinDir() / W(l[i].file)) == png.size() && slurp(skinDir() / W(l[i].file)) == png) { Skin s = l[i]; s.slim = slim; if (!n.empty() && !keepName) s.name = n; l.erase(l.begin() + i); l.insert(l.begin(), s); saveSkins(l); return s; }
    Hash h(false); h.add(png.data(), png.size()); Skin s{h.hex().substr(0, 20) + ".png", n.empty() ? "My skin" : n, slim}; spit(skinDir() / W(s.file), png); l.insert(l.begin(), s); saveSkins(l); return s;
}
/**
 * The skin you want to wear for everyone. This launcher has no login, so it can't change it by itself:
 * when you press Play it leaves the skin in the game's folder, and OpenClient (3.1 or newer) changes it with the login the game already has.
 */
struct Want { string id, file, name; bool slim = false; explicit operator bool() const { return !id.empty(); } };
/** Every account has its own waiting skin, so it never lands on the wrong one. */
inline fs::path wantFile() { return acct().empty() ? HOME() / L"skin/want.json" : accFile(acct(), L".want.json"); }
inline Want loadWant() { J j = J::tryParse(slurp(wantFile())); Want w{j.at("id").s, j.at("file").s, j.at("name").s, j.at("slim").b}; if (!has(skinDir() / W(w.file)) || w.file.empty()) w = {}; return w; }
inline void saveWant(const Want& w) { std::error_code e; if (!w) { fs::remove(wantFile(), e); return; } J j = J::obj(); j["id"] = w.id; j["file"] = w.file; j["name"] = w.name; j["slim"] = w.slim; spit(wantFile(), j.dump()); }
inline void leaveForGame(const Want& w, const fs::path& game) { fs::path d = game / L"openclient/skins"; std::error_code e; if (!w) { fs::remove(d / L"wear.json", e); return; } fs::remove(d / L"worn.json", e); spit(d / L"wear.png", slurp(skinDir() / W(w.file))); J j = J::obj(); j["id"] = w.id; j["name"] = w.name; j["slim"] = w.slim; spit(d / L"wear.json", j.dump()); }
/** What the game said about it: "" = nothing yet, "ok" = done, anything else = why not. */
inline string askGame(const Want& w, const vector<fs::path>& games) { string r; for (auto& g : games) { J j = J::tryParse(slurp(g / L"openclient/skins/worn.json")); if (w && j.at("id").s == w.id) { if (j.at("result").s == "ok") return "ok"; r = j.at("result").s; } } return r; }
inline double number(const string& v) { return atof(v.c_str()); }
/** A newer OpenClient that somebody put in by hand is left alone. */
inline vector<int> parts(const string& v) { vector<int> r; for (size_t i = 0; i < v.size();) { r.push_back(atoi(v.c_str() + i)); i = v.find('.', i); if (i == string::npos) break; i++; } return r; }
/** 3.1.1 is newer than 3.1, and 3.10 is newer than 3.9. */
inline bool newerInside(const fs::path& mods, const string& than) { string v, mc; for (auto& f : ls(mods)) for (int i = 0; i < 3; i++) if (parseName(name(f), i, v, mc) && parts(v) > parts(than)) return true; return false; }
/** The OpenClient that's in a mods folder now, or nothing. */
inline string ourVersion(const fs::path& mods, int v) { string best, x, mc; for (auto& f : ls(mods)) if (parseName(name(f), v, x, mc) && (best.empty() || parts(x) > parts(best))) best = x; return best; }
/** You decide about updates: a newer one only goes in after Auto update was pressed for it. The very first one goes in by itself. */
inline bool askFirst(const string& in, const string& newest, const string& okay) { return !in.empty() && parts(in) < parts(newest) && (okay.empty() || parts(okay) < parts(newest)); }
struct CapeFile { string bytes; enum { NONE, NORMAL, STRIP, SHEET } kind = NONE; };
/** "No cape" was picked in the launcher, and this game has none. */
inline bool noCape(const fs::path& game) { J j = J::tryParse(slurp(HOME() / L"capes/wearing.json")); if (!j || !j.at("key").s.empty()) return false; for (auto f : {L"cape_own.txt", L"cape_anim.gif", L"cape_anim.png", L"cape.png"}) if (has(game / L"openclient" / f)) return false; return true; }
/** The cape picked in OpenClient: first the version you're looking at, then the one played last. Otherwise the normal Minecraft cape. */
inline CapeFile findCape(const vector<Target>& ts, const fs::path& game) {
    vector<fs::path> g; for (auto& t : ts) for (auto& i : ls(t.inst)) for (auto d : {L".minecraft", L"minecraft"}) if (isDir(i / d / L"openclient")) g.push_back(i / d); if (isDir(env(L"APPDATA") / L".minecraft/openclient")) g.push_back(env(L"APPDATA") / L".minecraft"); for (int v = 0; v < 3; v++) g.push_back(HOME() / L"games" / W(VERS[v].id));
    std::sort(g.begin(), g.end(), [](const fs::path& a, const fs::path& b) { return timeOf(a / L"logs/latest.log") > timeOf(b / L"logs/latest.log"); }); g.insert(g.begin(), game);
    if (noCape(game)) g.clear();   // you took it off here: only your normal Minecraft cape is left
    for (auto& d : g) {
        fs::path o = d / L"openclient"; if (slurp(d / L"config/openclient.properties").find("cape.on=false") != string::npos) continue; string own = slurp(o / L"cape_own.txt", 200); while (!own.empty() && (unsigned char)own.back() <= 32) own.pop_back();
        if (!own.empty()) { string n = "assets/openclient/capes/" + own.substr(0, own.find('.')) + ".jpg"; for (auto& f : ls(d / L"mods")) if (isOurs(name(f))) try { string b = Zip(f).read(n); if (!b.empty()) return {b, CapeFile::SHEET}; } catch (...) {} }
        if (has(o / L"cape_anim.png")) return {slurp(o / L"cape_anim.png"), CapeFile::STRIP}; if (has(o / L"cape_anim.gif")) return {slurp(o / L"cape_anim.gif"), CapeFile::NORMAL}; if (has(o / L"cape.png")) return {slurp(o / L"cape.png"), CapeFile::NORMAL};
    }
    string m = slurp(HOME() / L"skin/cape.png"); return {m, m.empty() ? CapeFile::NONE : CapeFile::NORMAL};
}
