// Extras: play time, what broke when the game crashed, mods from Modrinth, and updating the launcher itself.
#pragma once
#include "game.hpp"
#include <regex>

// ------------------------------------------------------------------ play time (stays on this PC)
inline std::mutex timeLock;
inline double played(int v) { std::lock_guard<std::mutex> g(timeLock); J j = J::tryParse(slurp(HOME() / L"playtime.json")); return (double)j.at(VERS[v].id).num(0); }
inline void addPlayed(int v, double s) {
    static double rest[3] = {}; std::lock_guard<std::mutex> g(timeLock); s = std::min(s, 90.) + rest[v]; if (s < 1) { rest[v] = std::max(0., s); return; } rest[v] = s - (int)s;
    try { J j = J::tryParse(slurp(HOME() / L"playtime.json")); if (!j) j = J::obj(); j[VERS[v].id] = j.at(VERS[v].id).num(0) + (int)s; spit(HOME() / L"playtime.json", j.dump()); } catch (const std::exception&) {}
}
inline string howLong(double s) { int m = (int)(s / 60), h = m / 60; if (h >= 100) return std::to_string(h) + " hours"; if (h) return std::to_string(h) + " h" + (m % 60 ? " " + std::to_string(m % 60) + " min" : ""); return std::to_string(m) + " min"; }

// ------------------------------------------------------------------ what broke
struct Crash { int v = 0; string what, tip, file; bool memory = false; explicit operator bool() const { return !what.empty(); } };
inline string tail(const fs::path& f, size_t max) {
    HANDLE h = CreateFileW(f.c_str(), GENERIC_READ, FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, 0, OPEN_EXISTING, 0, 0); if (h == INVALID_HANDLE_VALUE) return ""; LARGE_INTEGER n, at{}; GetFileSizeEx(h, &n); if ((uint64_t)n.QuadPart > max) at.QuadPart = n.QuadPart - max; SetFilePointerEx(h, at, 0, FILE_BEGIN);
    string s((size_t)(n.QuadPart - at.QuadPart), 0); size_t p = 0; DWORD k; while (p < s.size() && ReadFile(h, s.data() + p, (DWORD)(s.size() - p), &k, 0) && k) p += k; CloseHandle(h); s.resize(p); if (at.QuadPart) { size_t i = s.find('\n'); if (i != string::npos) s.erase(0, i + 1); } return s;
}
/** Takes out everything nobody else should see: sign-ins and your Windows name. */
inline string safeText(string s) {
    static const std::regex eq("(access_?token|--accesstoken|session id is|token:|bearer|--session|authorization|refresh_?token|x-api-key|api[-_ ]?key)([\"' :=,]*)([^\\s\"')]{6,})", std::regex::icase | std::regex::optimize); string out; out.reserve(s.size()); size_t i = 0;
    while (i < s.size()) {   // line by line, so one very long line can't use up all the memory
        size_t e = s.find('\n', i); if (e == string::npos) e = s.size(); string l = s.substr(i, e - i); i = e + 1; string q = low(l);
        if (q.find("java_command") != string::npos || q.find("--accesstoken") != string::npos || q.find("command line:") != string::npos) { out += "(start line taken out)\n"; continue; }
        for (size_t k = 0; (k = l.find("ey", k)) != string::npos;) { size_t z = k; int dots = 0; while (z < l.size() && (isalnum((unsigned char)l[z]) || l[z] == '-' || l[z] == '_' || l[z] == '.' || l[z] == '=')) dots += l[z++] == '.'; if (z - k > 60 && dots) l.replace(k, z - k, "(taken out)"), k += 11; else k += 2; }
        q = low(l); for (auto w : {"token", "session id", "bearer", "authorization", "api-key", "api key", "apikey", "api_key"}) if (q.find(w) != string::npos) { if (l.size() < 4000) l = std::regex_replace(l, eq, "$1$2(taken out)"); else l = "(long line taken out)"; break; }
        for (auto w : {"\\users\\", "/users/"}) for (size_t k = 0; (k = low(l).find(w, k)) != string::npos;) { k += 7; size_t z = k; while (z < l.size() && l[z] != '\\' && l[z] != '/' && l[z] != '"' && l[z] != ';') z++; l.replace(k, z - k, "you"); }
        out += l + "\n";
    } return out;
}
/** The newest crash file the game wrote since it started. since: a Windows file time. */
inline fs::path crashFile(const fs::path& game, int64_t since) {
    fs::path best; int64_t at = since; auto look = [&](const fs::path& f) { int64_t t = timeOf(f); if (t >= at) at = t, best = f; }; for (auto& f : ls(game / L"crash-reports")) if (ends(low(name(f)), ".txt")) look(f); if (best.empty()) for (auto& f : ls(game)) if (starts(name(f), "hs_err_pid")) look(f); return best;
}
inline int64_t fileNow() { return (int64_t)fs::file_time_type::clock::now().time_since_epoch().count(); }
inline string between(const string& s, const std::regex& r, int g = 1) { std::smatch m; return std::regex_search(s, m, r) ? m[g].str() : ""; }
/** Says in simple words what broke. report: the crash file, log: the end of the game's log. */
inline Crash explain(int v, const string& report, const string& log, const vector<Mod>& mods) {
    Crash c; c.v = v; string all = report + "\n" + log, q = low(all); auto in = [&](const char* w) { return q.find(w) != string::npos; }; auto say = [&](const string& a, const string& b) { c.what = a; c.tip = b; return c; };
    auto label = [&](const string& id) { string k = low(id); for (auto& m : mods) { string l = low(m.label), f = low(m.file); string p; for (char x : l) if (isalnum((unsigned char)x)) p += x; string w; for (char x : k) if (isalnum((unsigned char)x)) w += x; if (p == w || starts(f, k)) return m.label; } return string(); };
    vector<string> added; for (auto& m : mods) if (!m.locked && m.on) added.push_back(m.label);
    if (in("outofmemoryerror") || in("insufficient memory for the java") || in("could not reserve enough space")) { c.memory = !in("could not reserve") && !in("insufficient memory"); return c.memory ? say("Minecraft ran out of memory.", "Give it more: Settings, then slide Memory up by 1 GB.") : say("Your PC ran out of memory.", "Close some programs, or slide Memory down in Settings."); }
    if (in("incompatible mods found") || in("mod resolution encountered") || in("mod resolution failed")) {
        static const std::regex need("Mod '([^'\\n]{1,60})' \\([^)\\n]*\\) \\S+ requires [^\\n]{0,80}? of (?:mod )?'?([^',\\n(]{1,60})"), dup("Install ([^,\\n]{1,60}),"); std::smatch m; if (std::regex_search(all, m, need)) { string a = m[1], b = m[2]; while (!b.empty() && b.back() == ' ') b.pop_back(); if (low(b) == "minecraft") return say(a + " isn't made for Minecraft " + VERS[v].mc + ".", "Turn it off in Mods, or get the version for " + string(VERS[v].id) + "."); if (low(b).find("java") == 0) return say(a + " needs a newer Java than Minecraft " + VERS[v].id + " uses.", "Turn it off in Mods, or get an older version of it."); if (low(b).find("fabric loader") != string::npos) return say(a + " is too new for this launcher.", "Turn it off in Mods for now."); return say(a + " needs another mod: " + b + ".", "Add " + b + " in Mods, or turn " + a + " off."); }
        return say("Two of your mods don't fit together.", "Turn off the mod you added last in Mods, then try again."); }
    if (in("duplicatemodsfound") || in("duplicate mod")) return say("The same mod is in there twice.", "Remove one of them in Mods.");
    if (in("missingmodsexception") || in("missing mods:")) return say("One of your mods needs another mod.", "Copy the log to see which one, or turn off the mod you added last.");
    if (in("unsupportedclassversionerror") || in("has been compiled by a more recent version")) return say(string("One of your mods is made for a newer Minecraft than ") + VERS[v].id + ".", "Turn off the mod you added last in Mods.");
    if (in("pixel format not accelerated") || in("glfw error 65542") || in("glfw error 65543") || in("does not support opengl") || in("no opengl context") || in("couldn't find vulkan") || in("vk_error_incompatible_driver") || in("vk_error_device_lost") || in("vk_error_initialization_failed")) return say("Your graphics driver couldn't start Minecraft.", "Update your graphics driver, restart your PC and try again.");
    if (in("exception_access_violation") || in("a fatal error has been detected by the java runtime")) { static const std::regex dll("# (?:Problematic frame:\\s*# )?C\\s+\\[([\\w.-]+)"); string d = low(between(all, dll)); for (auto g : {"nvoglv", "nvwgf", "atio", "atig", "amdvlk", "ig", "vulkan-1", "opengl32", "nvngx"}) if (starts(d, g)) return say("Your graphics driver crashed.", "Update your graphics driver, restart your PC and try again."); if (!d.empty()) return say("A part of Windows or another program crashed the game (" + d + ").", "Restart your PC. If it keeps happening, copy the log and send it to us."); }
    if (in("being used by another process") && in("session.lock")) return say("That world is already open in another Minecraft.", "Close the other one first.");
    if (in("there is not enough space on the disk") || in("no space left on device")) return say("Your disk is full.", "Free up some space and try again.");
    static const std::regex from("from mod ([a-z][a-z0-9_-]{1,40})"), inj("mixins?\\.([a-z][a-z0-9_-]{1,40})\\.json|([a-z][a-z0-9_-]{1,40})\\.mixins?\\.json"); if (in("mixinapplyerror") || in("mixintransformererror") || in("mixin apply") || in("invalidinjectionexception") || in("injectionerror")) { std::smatch m; string id = between(low(report), from); if (id.empty()) id = between(q, from); if (id.empty() && std::regex_search(q, m, inj)) id = m[1].matched ? m[1].str() : m[2].str(); string l = id.empty() ? "" : label(id); if (id == "openclient") return say("OpenClient broke while starting.", added.empty() ? "Copy the log and send it to us on Discord, please." : "Try it once with your own mods turned off. Then copy the log and send it to us."); if (!l.empty()) return say(l + " doesn't work here.", "Turn it off in Mods, or get a newer version of it."); }
    size_t s = report.find("\tat "); if (s != string::npos) { string top = report.substr(s, 900); if (top.find("com.openclient.") != string::npos) return say("This looks like a bug in OpenClient.", "Copy the log and send it to us on Discord, so we can fix it."); }
    if (!added.empty()) return say("Minecraft crashed. It could be one of your mods.", added.size() == 1 ? "Turn off " + added[0] + " in Mods and try again." : "Turn off the mod you added last in Mods and try again.");
    return say("Minecraft closed by itself.", "Copy the log and send it to us on Discord, so we can look at it.");
}
/** Everything somebody needs to help you, without your secrets. */
inline string helpText(int v, const fs::path& game, const fs::path& crash) {
    string r = string("OpenClient Launcher ") + APP + ", Minecraft " + VERS[v].mc + ", " + std::to_string(memFor(v, game / L"mods")) + " GB\nMods: "; int n = 0; for (auto& m : listMods(game / L"mods")) if (m.on) r += string(n++ ? ", " : "") + m.label + (m.version.empty() ? "" : " " + m.version); r += "\n\n";
    if (!crash.empty()) r += "--- " + name(crash) + " ---\n" + slurp(crash, 120000) + "\n\n"; r += "--- latest.log ---\n" + tail(game / L"logs/latest.log", crash.empty() ? 200000 : 60000); return safeText(r);
}

// ------------------------------------------------------------------ mods by name, from modrinth.com
struct Hit2 { string id, title, about, by; int downloads = 0; };
inline string esc(const string& s) { string r; char b[4]; for (unsigned char c : s) if (isalnum(c) || c == '-' || c == '_' || c == '.') r += (char)c; else snprintf(b, 4, "%%%02X", c), r += b; return r; }
static const char* RINTH = "https://api.modrinth.com/v2/";
inline string gameList(int v) { return v == 2 ? "[\"versions:26.4.1\",\"versions:26.4\"]" : string("[\"versions:") + VERS[v].mc + "\"]"; }
/** Mods for this version. Without a name it gives the most downloaded ones. */
inline vector<Hit2> findMods(int v, const string& q) {
    string f = "[" + gameList(v) + ",[\"categories:" + (VERS[v].forge ? "forge" : "fabric") + "\"],[\"project_type:mod\"],[\"client_side:required\",\"client_side:optional\"]]"; J j = J::parse(fetch(string(RINTH) + "search?limit=30&index=" + (q.empty() ? "downloads" : "relevance") + "&query=" + esc(q) + "&facets=" + esc(f)));
    vector<Hit2> r; for (auto& x : j.at("hits").a) { Hit2 h{x.at("project_id").s, x.at("title").s, x.at("description").s, x.at("author").s, x.at("downloads").num()}; for (char& c : h.about) if ((unsigned char)c < 32) c = ' '; string s = x.at("slug").s; if (h.id.empty() || h.title.empty() || s == "fabric-api") continue; r.push_back(h); } return r;
}
struct Got { string url, file, sha1; vector<string> needs; };
inline bool rinthId(const string& s) { return !s.empty() && s.size() < 70 && s.find_first_not_of("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-") == string::npos; }
/** The newest file of a mod that fits this version. */
inline bool newestFile(int v, const string& id, Got& g) {
    if (!rinthId(id)) return false; string games = v == 2 ? "[\"26.4.1\",\"26.4\"]" : string("[\"") + VERS[v].mc + "\"]"; J j = J::parse(fetch(string(RINTH) + "project/" + id + "/version?loaders=" + esc(VERS[v].forge ? "[\"forge\"]" : "[\"fabric\"]") + "&game_versions=" + esc(games))); const J* best = nullptr; for (auto& x : j.a) if (!best || (best->at("version_type").s != "release" && x.at("version_type").s == "release")) best = &x; if (!best) return false;   // newest first; a finished one goes before a beta
    const J* f = nullptr; for (auto& x : best->at("files").a) if (!f || x.at("primary").b) f = &x; if (!f) return false; g.url = f->at("url").s; g.file = f->at("filename").s; g.sha1 = f->at("hashes").at("sha1").s; for (auto& d : best->at("dependencies").a) if (d.at("dependency_type").s == "required") g.needs.push_back(d.at("project_id").s);
    return starts(g.url, "https://cdn.modrinth.com/") && g.sha1.size() == 40 && ends(low(g.file), ".jar") && g.file.find_first_of("/\\:*?\"<>|") == string::npos && g.file.find("..") == string::npos;
}
/** Downloads a mod and the mods it needs. Gives back how many extra ones came with it. */
inline int getMod(int v, const string& id, const string& title, const fs::path& mods, const std::function<void(double)>& on) {
    vector<string> todo{id}, done{"P7dR8mSH", "fabric-api"}; int extra = -1; vector<std::pair<fs::path, fs::path>> put;   // P7dR8mSH: Fabric API, already included
    for (size_t i = 0; i < todo.size() && i < 12; i++) { if (std::find(done.begin(), done.end(), todo[i]) != done.end()) continue; done.push_back(todo[i]); Got g; if (!newestFile(v, todo[i], g)) throw Oops(i ? title + " needs another mod that isn't out for " + VERS[v].id + "." : title + " isn't out for " + VERS[v].id + "."); if (isOurs(g.file) || isApi(g.file)) continue; fs::path c = HOME() / L"cache" / W(g.file); download(g.url, c, {"", g.sha1}, [&](uint64_t d, uint64_t all) { if (all && on) on((double)d / all); }); put.push_back({c, mods / W(g.file)}); extra++; for (auto& n : g.needs) if (!n.empty()) todo.push_back(n); }
    std::error_code e; fs::create_directories(mods, e); for (auto& p : put) { fs::path off = p.second; off += L".disabled"; if (!CopyFileW(p.first.c_str(), p.second.c_str(), FALSE)) throw Oops("Couldn't add " + title + ". Is the game still open?"); fs::remove(off, e); fs::remove(p.first, e); } return std::max(0, extra);   // only after everything arrived
}
inline string many(int n) { char b[32]; if (n >= 1000000) snprintf(b, 32, "%.1fM", n / 1e6); else if (n >= 1000) snprintf(b, 32, "%dk", n / 1000); else snprintf(b, 32, "%d", n); return b; }

// ------------------------------------------------------------------ the launcher updates itself
struct NewApp { string version, url, sha256; explicit operator bool() const { return !version.empty(); } };
/** A newer launcher in the release on GitHub, if there is one. */
inline NewApp newApp(const J& rel) { NewApp r; for (auto& f : rel.at("assets").a) { string n = f.at("name").s, u = f.at("browser_download_url").s, d = f.at("digest").s; if (!starts(n, "OpenClient-Launcher-") || !ends(n, ".exe")) continue; string w = n.substr(20, n.size() - 24); if (digits(w) && parts(w) > parts(APP) && (!r || parts(w) > parts(r.version)) && starts(u, string("https://github.com/") + REPO + "/releases/download/")) r = {w, u, starts(d, "sha256:") ? d.substr(7) : ""}; } return r; }
/** Puts the new file where the old one is, so your shortcuts keep working. Windows lets a running program be renamed, not replaced. */
inline void swapApp(const fs::path& at, const fs::path& fresh) {
    fs::path old = at; old += L".old"; DeleteFileW(old.c_str()); if (!MoveFileExW(at.c_str(), old.c_str(), MOVEFILE_REPLACE_EXISTING)) throw Oops("Windows doesn't let the launcher change its own file. Get the new one from GitHub.");
    if (!CopyFileW(fresh.c_str(), at.c_str(), TRUE)) { MoveFileExW(old.c_str(), at.c_str(), MOVEFILE_REPLACE_EXISTING); throw Oops("Couldn't save the new launcher. Is the disk full?"); }
}
inline void swapBack(const fs::path& at) { fs::path old = at; old += L".old"; MoveFileExW(old.c_str(), at.c_str(), MOVEFILE_REPLACE_EXISTING); }
inline fs::path selfPath() { wchar_t b[4096]; DWORD n = GetModuleFileNameW(0, b, 4096); return wstring(b, n); }
