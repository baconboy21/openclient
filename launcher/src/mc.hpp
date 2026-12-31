// Getting Minecraft from Mojang and starting it. Every file is checked against Mojang's own list before it is used.
#pragma once
#include "sign.hpp"
#include "nofreeze.hpp"
#include <set>
struct Stopped {};   // Cancel was pressed
using Stop = std::function<bool()>;
inline fs::path mcRoot() { return HOME() / L"minecraft"; }
inline string sha1File(const fs::path& f) { std::ifstream in(f, std::ios::binary); if (!in) return ""; Hash h(true); vector<char> b(1 << 18); while (in.read(b.data(), (std::streamsize)b.size()), in.gcount()) h.add(b.data(), (size_t)in.gcount()); return h.hex(); }

struct Job { string url, sha1; uint64_t size; fs::path to; vector<wstring> kin; };   // kin: where another launcher may already have the same file
/** Downloads many files at once. A file that MultiMC, Prism or the Minecraft Launcher already has is copied, if it is exactly the same. */
inline void fetchAll(const vector<Job>& jobs, const vector<fs::path>& kinRoots, const char* what, const Say& say, const Stop& stop) {
    if (jobs.empty()) return; uint64_t all = 0; for (auto& j : jobs) all += j.size + 2000; std::atomic<uint64_t> done{0}; std::atomic<size_t> next{0}, copied{0}; std::atomic<bool> bad{false}; std::mutex m; string why; vector<std::thread> crew;
    auto work = [&] {
        for (size_t i; !bad && !stop() && (i = next++) < jobs.size();) { const Job& j = jobs[i]; uint64_t mine = 0; try {
            bool got = false; std::error_code e; for (auto& r : kinRoots) { for (auto& k : j.kin) { fs::path f = r / k; if (sizeOf(f) != j.size || sha1File(f) != low(j.sha1)) continue; fs::create_directories(j.to.parent_path(), e); if (CopyFileW(f.c_str(), j.to.c_str(), FALSE)) { got = true; copied++; break; } } if (got) break; }
            if (!got) { fs::remove(j.to, e); download(j.url, j.to, {"", j.sha1}, [&](uint64_t d, uint64_t) { if (d > mine) done += d - mine, mine = d; if (stop()) throw Stopped(); }); }
            done += j.size + 2000 > mine ? j.size + 2000 - mine : 0;
        } catch (const Stopped&) { return; } catch (const std::exception& x) { std::lock_guard<std::mutex> g(m); bad = true; why = x.what(); } } };
    for (int i = 0; i < (int)std::min<size_t>(12, jobs.size()); i++) crew.emplace_back(work); std::atomic<bool> over{false}; std::thread tell([&] { while (!over) { say(what, std::min(1.0, (double)done / all)); Sleep(80); } }); for (auto& t : crew) t.join(); over = true; tell.join();
    if (stop()) throw Stopped(); if (bad) throw Oops("Couldn't download Minecraft: " + why + ". Check your internet and press Play again."); logLine(string(what) + ": " + std::to_string(jobs.size()) + " files, " + std::to_string(copied) + " copied from another launcher");
}
/** Mojang marks what is only for Mac, Linux or special cases. */
inline bool allowed(const J& rules) {
    if (rules.a.empty()) return true; bool yes = false;
    for (auto& r : rules.a) { bool fits = true; const J& os = r.at("os"); if (!os.at("name").s.empty() && os.at("name").s != "windows") fits = false; if (!os.at("arch").s.empty() && os.at("arch").s != "x86_64" && os.at("arch").s != "amd64" && os.at("arch").s != "x64") fits = false; if (r.at("features")) fits = false; if (fits) yes = r.at("action").s == "allow"; } return yes;
}
inline vector<string> split(const string& s, char c) { vector<string> r; string t = s + c; for (size_t i = 0, e; (e = t.find(c, i)) != string::npos; i = e + 1) r.push_back(t.substr(i, e - i)); return r; }
inline wstring asArg(const string& a) {   // the way Windows programs read their arguments
    wstring w = W(a); if (!w.empty() && w.find_first_of(L" \t\"") == wstring::npos) return w; wstring r = L"\""; size_t back = 0; for (wchar_t c : w) { if (c == L'\\') { back++; continue; } r.append(c == L'"' ? back * 2 + 1 : back, L'\\'); back = 0; r += c; } r.append(back * 2, L'\\'); return r + L"\"";
}
struct Ready { J child, base; string id; fs::path natives; vector<fs::path> path; string log4j; };
inline J baseVersion(const string& mc) {
    fs::path f = mcRoot() / L"versions" / W(mc) / W(mc + ".json"); J j = J::tryParse(slurp(f)); if (j.at("downloads").at("client")) return j;
    J list = J::parse(fetch("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")); for (auto& v : list.at("versions").a) if (v.at("id").s == mc) { download(v.at("url").s, f, {"", v.at("sha1").s}); return J::parse(slurp(f)); } throw Oops("Mojang has no Minecraft " + mc + ".");
}
/** Everything a version needs, on disk. After the first time this only looks whether the files are still there. */
inline Ready getGame(int v, const string& mc, const vector<fs::path>& kin, const Say& say, const Stop& stop) {
    Ready r; fs::path root = mcRoot(); std::error_code e; say("Checking Minecraft", 0); r.base = baseVersion(mc); if (stop()) throw Stopped(); r.id = VERS[v].forge ? installForge(root, say) : installFabric(root, mc); if (stop()) throw Stopped(); r.child = J::parse(slurp(root / L"versions" / W(r.id) / W(r.id + ".json")));
    vector<Job> need; std::set<string> seen; vector<fs::path> dlls; auto want = [&](const string& url, const string& sha, uint64_t size, const fs::path& to, vector<wstring> k) { if (sizeOf(to) == size && size) return; need.push_back({url, sha, size, to, std::move(k)}); };
    auto size = [](const J& j) { return strtoull(j.at("size").s.c_str(), 0, 10); };
    for (const J* j : {&r.child, &r.base}) for (auto& l : j->at("libraries").a) {
        if (!allowed(l.at("rules"))) continue; string n = l.at("name").s; auto p = split(n, ':'); if (p.size() < 3) continue; string cls = p.size() > 3 ? p[3] : "", key = p[0] + ":" + p[1] + ":" + cls; if (cls == "natives-windows-x86" || cls == "natives-windows-arm64") continue; const J& d = l.at("downloads");
        if (l.at("natives").at("windows")) { if (j == &r.child) continue; string c = l.at("natives").at("windows").s; size_t a = c.find("${arch}"); if (a != string::npos) c.replace(a, 7, "64"); const J& f = d.at("classifiers").at(c); if (f) { fs::path to = root / L"libraries" / W(f.at("path").s); want(f.at("url").s, f.at("sha1").s, size(f), to, {W("libraries/" + f.at("path").s)}); dlls.push_back(to); } if (!d.at("artifact")) continue; }
        if (seen.count(key)) continue; const J& f = d.at("artifact"); string rel = f ? f.at("path").s : mavenPath(n); if (rel.empty()) continue; fs::path to = root / L"libraries" / W(rel);
        if (f) want(f.at("url").s, f.at("sha1").s, size(f), to, {W("libraries/" + rel)}); else if (!has(to)) { if (VERS[v].forge) continue; string b = l.at("url").s, sha = l.at("sha1").s; if (b.empty()) continue; if (b.back() != '/') b += '/'; if (sha.empty()) sha = fetch(b + rel + ".sha1").substr(0, 40); say("Downloading Fabric", 0); download(b + rel, to, {"", sha}); }
        seen.insert(key); r.path.push_back(to);
    }
    const J& c = r.base.at("downloads").at("client"); fs::path jar = root / L"versions" / W(mc) / W(mc + ".jar"); want(c.at("url").s, c.at("sha1").s, size(c), jar, {W("versions/" + mc + "/" + mc + ".jar"), W("libraries/com/mojang/minecraft/" + mc + "/minecraft-" + mc + "-client.jar")}); r.path.push_back(jar); fetchAll(need, kin, "Downloading Minecraft", say, stop);
    const J& ai = r.base.at("assetIndex"); fs::path idx = root / L"assets/indexes" / W(ai.at("id").s + ".json"), done = root / W(string("ready-") + VERS[v].id + ".txt"); string stamp = r.id + " " + ai.at("sha1").s;
    if (slurp(done, 300) != stamp || !has(idx)) {
        if (sha1File(idx) != low(ai.at("sha1").s)) { fs::remove(idx, e); download(ai.at("url").s, idx, {"", ai.at("sha1").s}); } vector<Job> a; std::set<string> once; J list = J::parse(slurp(idx)); if (list.at("objects").o.empty()) throw Oops("The list of sounds came out broken. Press Play again."); for (auto& o : list.at("objects").o) { string h = o.second.at("hash").s; if (h.size() != 40 || h.find_first_not_of("0123456789abcdef") != string::npos || !once.insert(h).second) continue; string rel = h.substr(0, 2) + "/" + h; fs::path to = root / L"assets/objects" / W(rel); if (sizeOf(to) == size(o.second) && has(to)) continue; a.push_back({"https://resources.download.minecraft.net/" + rel, h, size(o.second), to, {W("assets/objects/" + rel)}}); }
        std::sort(a.begin(), a.end(), [](const Job& x, const Job& y) { return x.size > y.size; }); fetchAll(a, kin, "Downloading sounds and more", say, stop); spit(done, stamp);
    }
    const J& lg = r.base.at("logging").at("client"); if (lg.at("file")) { fs::path f = root / L"assets/log_configs" / W(lg.at("file").at("id").s); if (sizeOf(f) != size(lg.at("file"))) { fs::remove(f, e); download(lg.at("file").at("url").s, f, {"", lg.at("file").at("sha1").s}); } r.log4j = lg.at("argument").s; size_t i = r.log4j.find("${path}"); if (i != string::npos) r.log4j.replace(i, 7, U(f.make_preferred().wstring())); }   // Mojang's own fix for the old chat hole in 1.8.9
    r.natives = root / L"natives" / W(mc); fs::create_directories(r.natives, e); for (auto& z : dlls) { Zip k(z); for (auto& f : k.all) if (ends(low(f.first), ".dll") && f.first.find('/') == string::npos && f.first.find("..") == string::npos) { fs::path to = r.natives / W(f.first); if (sizeOf(to) != f.second.full) spit(to, k.read(f.first)); } } return r;
}
/** Starts the game and gives back its process. The token goes to Minecraft the same way the Minecraft Launcher does it, and never into a log. */
inline HANDLE startGame(const Ready& r, int v, const string& mc, const fs::path& game, const Acc& who, DWORD& pid, const string& server = "") {
    std::map<string, string> f; auto P = [](fs::path p) { return U(p.make_preferred().wstring()); }; string cp; for (auto& p : r.path) cp += (cp.empty() ? "" : ";") + P(p); fs::path root = mcRoot(); string idx = r.base.at("assetIndex").at("id").s;
    f = {{"auth_player_name", who.name}, {"version_name", r.id}, {"game_directory", P(game)}, {"assets_root", P(root / L"assets")}, {"game_assets", P(root / L"assets")}, {"assets_index_name", idx}, {"auth_uuid", who.id}, {"auth_access_token", who.token}, {"auth_session", "token:" + who.token + ":" + who.id}, {"clientid", CLIENT}, {"auth_xuid", ""}, {"user_type", "msa"}, {"version_type", "release"}, {"user_properties", "{}"}, {"natives_directory", P(r.natives)}, {"launcher_name", "OpenClient"}, {"launcher_version", APP}, {"classpath", cp}, {"classpath_separator", ";"}, {"library_directory", P(root / L"libraries")}};
    auto full = [&](string s) { for (size_t i = 0; (i = s.find("${", i)) != string::npos;) { size_t e = s.find('}', i); if (e == string::npos) break; auto k = f.find(s.substr(i + 2, e - i - 2)); string x = k == f.end() ? "" : k->second; s.replace(i, e - i + 1, x); i += x.size(); } return s; };
    const int gb = memFor(v, game / L"mods"); fs::path java, calm; if (nfOn(v) && !(java = findJava(25)).empty()) calm = nfFile(); if (calm.empty()) java = findJava(VERS[v].java); else logLine("No-Freeze Mode is on");
    vector<string> a; if (!calm.empty()) a = nfArgs(P(calm), gb, pcMem()); else { const bool cn = calmNew(v, pcMem()); if (cn) logLine("No-Freeze Mode is on"); a = {"-Xms512m", "-Xmx" + std::to_string((cn ? std::max(4, gb) : gb) * 1024) + "m"}; for (auto& s : split(cn ? calmArgs() : javaArgs(v, gb), ' ')) if (!s.empty()) a.push_back(s); } if (!r.log4j.empty()) a.push_back(r.log4j);
    auto add = [&](const J& l) { for (auto& x : l.a) if (x.t == J::STR) a.push_back(full(x.s)); else if (allowed(x.at("rules"))) { const J& k = x.at("value"); if (k.t == J::STR) a.push_back(full(k.s)); else for (auto& y : k.a) a.push_back(full(y.s)); } };
    if (r.base.at("arguments").at("jvm")) add(r.base.at("arguments").at("jvm")), add(r.child.at("arguments").at("jvm")); else a.push_back("-Djava.library.path=" + P(r.natives)), a.push_back("-cp"), a.push_back(cp); a.push_back(r.child.at("mainClass").s);
    string old = !r.child.at("minecraftArguments").s.empty() ? r.child.at("minecraftArguments").s : r.base.at("minecraftArguments").s; if (!old.empty()) { for (auto& s : split(old, ' ')) if (!s.empty()) a.push_back(full(s)); } else add(r.base.at("arguments").at("game")), add(r.child.at("arguments").at("game"));
    if (!server.empty()) { size_t c = server.find(':'); if (v) a.push_back("--quickPlayMultiplayer"), a.push_back(server); else a.push_back("--server"), a.push_back(server.substr(0, c)), a.push_back("--port"), a.push_back(c == string::npos ? "25565" : server.substr(c + 1)); }
    if (java.empty()) throw Oops("Java is missing. Press Play again to get it."); wstring c = asArg(P(java)); for (auto& x : a) c += L" " + asArg(x); if (c.size() > 32000) throw Oops("The folder this launcher uses has too long a name."); std::error_code e; fs::create_directories(game, e);
    STARTUPINFOW s{sizeof s}; PROCESS_INFORMATION p{}; bool ok = CreateProcessW(java.c_str(), c.data(), 0, 0, FALSE, 0, 0, game.c_str(), &s, &p); SecureZeroMemory(c.data(), c.size() * 2); if (!ok) throw Oops("Windows couldn't start Java."); CloseHandle(p.hThread); pid = p.dwProcessId; AllowSetForegroundWindow(pid); return p.hProcess;
}
/** The games this launcher started itself. The handle is kept, so a process number can't be mixed up with another program. */
struct Own { DWORD pid; HANDLE h; }; inline std::mutex ownLock; inline vector<Own> ownGames;
inline vector<DWORD> ownRunning() { std::lock_guard<std::mutex> g(ownLock); vector<DWORD> r; for (auto& o : ownGames) if (WaitForSingleObject(o.h, 0) == WAIT_TIMEOUT) r.push_back(o.pid); return r; }
inline DWORD ownExit(DWORD pid) { std::lock_guard<std::mutex> g(ownLock); for (auto& o : ownGames) if (o.pid == pid) { DWORD c = 0; GetExitCodeProcess(o.h, &c); return c; } return 0; }

// ------------------------------------------------------------------ bringing your stuff over
struct From { string label; fs::path game; int worlds = 0; bool same = true; int64_t last = 0; };
inline vector<From> findFrom(int v, const vector<Target>& ts) {
    vector<From> r; auto add = [&](const string& n, const fs::path& g, bool same) { From f{n, g, 0, same, timeOf(g / L"options.txt")}; for (auto& w : ls(g / L"saves")) f.worlds += has(w / L"level.dat"); if (f.worlds || f.last) r.push_back(f); };
    for (auto& t : ts) if (t.direct() && !t.own()) for (auto& i : ls(t.inst)) { string mc; J pk = J::tryParse(slurp(i / L"mmc-pack.json")); for (auto& c : pk.at("components").a) if (c.at("uid").s == "net.minecraft") mc = c.at("version").s; if (mc != VERS[v].mc) continue; for (auto d : {L".minecraft", L"minecraft"}) if (isDir(i / d)) { add(name(i), i / d, true); break; } }
    std::sort(r.begin(), r.end(), [](const From& a, const From& b) { return a.last > b.last; }); fs::path m = env(L"APPDATA") / L".minecraft"; if (isDir(m)) add("Minecraft Launcher", m, false); return r;
}
/** Only copies. Nothing in the other folder is changed, and worlds you already have here are never overwritten. */
inline string copyOver(int v, const From& f, const fs::path& to, const Say& say) {
    std::error_code e; struct One { fs::path a, b; uint64_t n; }; vector<One> l; uint64_t all = 0; int worlds = 0; auto put = [&](const fs::path& a, const fs::path& b) { uint64_t n = sizeOf(a); all += n; l.push_back({a, b, n}); };
    auto tree = [&](const fs::path& a, const fs::path& b, auto skip) { for (fs::recursive_directory_iterator i(a, fs::directory_options::skip_permission_denied, e), z; !e && i != z; i.increment(e)) { std::error_code x; if (i->is_symlink(x)) { if (i->is_directory(x)) i.disable_recursion_pending(); continue; } if (!i->is_regular_file(x)) continue; fs::path rel = i->path().lexically_relative(a); if (!skip(rel, b / rel)) put(i->path(), b / rel); } e.clear(); };
    for (auto& w : ls(f.game / L"saves")) if (has(w / L"level.dat")) { fs::path t = to / L"saves" / w.filename(); for (int k = 2; has(t); k++) t = to / L"saves" / (w.filename().wstring() + L" (" + std::to_wstring(k) + L")"); tree(w, t, [](const fs::path& r, const fs::path&) { return r == L"session.lock"; }); worlds++; }
    auto keep = [](const fs::path&, const fs::path& t) { return has(t); }; for (auto d : {L"resourcepacks", L"shaderpacks", L"screenshots"}) if (isDir(f.game / d)) tree(f.game / d, to / d, keep);
    fs::path was = to / L"before-copy"; auto swap = [&](const fs::path& a, const fs::path& b) { if (has(b)) { fs::path o = was / b.lexically_relative(to); fs::create_directories(o.parent_path(), e); if (!has(o)) CopyFileW(b.c_str(), o.c_str(), TRUE); } put(a, b); };
    for (auto n : {L"options.txt", L"optionsof.txt", L"optionsshaders.txt", L"servers.dat"}) if (has(f.game / n)) swap(f.game / n, to / n);
    if (f.same) { for (auto d : {L"config", L"openclient"}) if (isDir(f.game / d)) for (fs::recursive_directory_iterator i(f.game / d, fs::directory_options::skip_permission_denied, e), z; !e && i != z; i.increment(e)) { std::error_code x; if (!i->is_regular_file(x)) continue; string n = low(name(i->path())); if (n == "wear.json" || n == "wear.png" || n == "worn.json") continue; swap(i->path(), to / i->path().lexically_relative(f.game)); }
        e.clear(); for (auto& m : ls(f.game / L"mods")) { string n = name(m), k = low(n); if ((ends(k, ".jar") || ends(k, ".jar.disabled")) && !isOurs(n) && !isApi(n) && !starts(k, "openclient-vulkan-") && !has(to / L"mods" / m.filename())) put(m, to / L"mods" / m.filename()); } }
    fs::create_directories(to, e); auto sp = fs::space(to, e); if (!e && sp.available < all + (500ull << 20)) throw Oops("There isn't enough free space on your disk. This needs " + std::to_string((all >> 20) + 500) + " MB."); uint64_t done = 0; int bad = 0; double last = -1;
    for (auto& o : l) { fs::create_directories(o.b.parent_path(), e); if (!CopyFileW(o.a.c_str(), o.b.c_str(), FALSE)) bad++; done += o.n; double p = all ? (double)done / all : 1; if (p - last > .01) say("Copying", last = p); }
    string s = worlds ? "Copied " + std::to_string(worlds) + (worlds == 1 ? " world" : " worlds") + ", your settings and packs" : "Copied your settings and packs"; if (bad) s += ". " + std::to_string(bad) + " files were in use and got skipped"; return s;
}
