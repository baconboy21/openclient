// New in 1.5.0: packs from Modrinth, updating your own mods, mod sets, copying your setup, older OpenClient versions, servers, screenshots and the taskbar list.
#pragma once
#include "wipe.hpp"
#include "check.hpp"
#include <propidl.h>
#include <propsys.h>

/** Where backups and the like of one game go. MultiMC and Prism have their own games, so they get their own folder. */
inline string gameKey(const Target* t, int v) { return string(VERS[v].id) + (t && t->direct() && !t->own() ? " " + t->label : ""); }
inline void toBin(const fs::path& f) { wstring p = fs::path(f).make_preferred().wstring(); p += L'\0'; p += L'\0'; SHFILEOPSTRUCTW o{}; o.wFunc = FO_DELETE; o.pFrom = p.c_str(); o.fFlags = FOF_ALLOWUNDO | FOF_NOCONFIRMATION | FOF_NOERRORUI | FOF_WANTNUKEWARNING; if (SHFileOperationW(&o) || o.fAnyOperationsAborted || has(f)) throw Oops("Couldn't delete " + name(f) + "."); }
/** Keeps the newest few folders in a place, and nothing else that isn't ours. */
inline vector<fs::path> stamped(const fs::path& d) { vector<fs::path> r; for (auto& p : ls(d)) if (isDir(p) && isStamp(name(p))) r.push_back(p); std::sort(r.rbegin(), r.rend()); return r; }
inline void keepFew(const fs::path& d, size_t n) { auto l = stamped(d); for (size_t i = n; i < l.size(); i++) wipeDir(l[i]); }
inline fs::path newStash(const fs::path& d) { fs::path p = freeName(d / W(stamp())); std::error_code e; fs::create_directories(p, e); if (!isDir(p)) throw Oops("Couldn't make a folder for the old files."); return p; }

// ------------------------------------------------------------------ texture packs and shaders
/** The zip file of a version from Modrinth's answer. */
inline bool fileOf(const J& ver, Got& g, const char* end) {
    const J* f = nullptr; for (auto& x : ver.at("files").a) if (!f || x.at("primary").b) f = &x; if (!f) return false; g = {}; g.url = f->at("url").s; g.file = f->at("filename").s; g.sha1 = f->at("hashes").at("sha1").s; for (auto& d : ver.at("dependencies").a) if (d.at("dependency_type").s == "required") g.needs.push_back(d.at("project_id").s);
    return starts(g.url, "https://cdn.modrinth.com/") && g.sha1.size() == 40 && ends(low(g.file), end) && g.file.find_first_of("/\\:*?\"<>|") == string::npos && g.file.find("..") == string::npos;
}
inline const char* shaderLoader(int v) { return VERS[v].forge ? "optifine" : "iris"; }
inline string gamesOf_(int v) { return v == 2 ? "[\"26.4.1\",\"26.4\"]" : string("[\"") + VERS[v].mc + "\"]"; }
/** Packs that fit this version. Without a name it gives the most downloaded ones. */
inline vector<Hit2> findPacks(int v, const string& q, bool shader) {
    string f = "[" + gameList(v) + ",[\"project_type:" + (shader ? "shader" : "resourcepack") + "\"]" + (shader ? string(",[\"categories:") + shaderLoader(v) + "\"]" : "") + "]"; J j = J::parse(fetch(string(RINTH) + "search?limit=30&index=" + (q.empty() ? "downloads" : "relevance") + "&query=" + esc(q) + "&facets=" + esc(f)));
    vector<Hit2> r; for (auto& x : j.at("hits").a) { Hit2 h{x.at("project_id").s, x.at("title").s, x.at("description").s, x.at("author").s, x.at("downloads").num()}; for (char& c : h.about) if ((unsigned char)c < 32) c = ' '; if (!h.id.empty() && !h.title.empty()) r.push_back(h); } return r;
}
inline fs::path packDir(const fs::path& game, bool shader) { return game / (shader ? L"shaderpacks" : L"resourcepacks"); }
/** What was added from here, so the list can say "Added": project = file name. */
inline fs::path packNote(const string& key) { return HOME() / L"packs" / W(key + ".json"); }
inline std::map<string, int> packsThere(const string& key, const fs::path& game) { std::map<string, int> r; J j = J::tryParse(slurp(packNote(key))); for (auto& p : j.o) if (has(packDir(game, p.second.at("shader").b) / W(p.second.at("file").s))) r[p.first] = 2; return r; }
/** Gets the newest one that fits, checks it and puts it in the game's folder. */
inline void getPack(int v, const Hit2& h, bool shader, const fs::path& game, const string& key) {
    if (!rinthId(h.id)) throw Oops("That pack has a strange name."); J j = J::parse(fetch(string(RINTH) + "project/" + h.id + "/version?loaders=" + esc(string("[\"") + (shader ? shaderLoader(v) : "minecraft") + "\"]") + "&game_versions=" + esc(gamesOf_(v)))); const J* best = nullptr; for (auto& x : j.a) if (!best || (best->at("version_type").s != "release" && x.at("version_type").s == "release")) best = &x;
    Got g; if (!best || !fileOf(*best, g, ".zip")) throw Oops(h.title + " isn't out for " + VERS[v].id + "."); fs::path d = packDir(game, shader), c = HOME() / L"cache" / W(g.file); std::error_code e; download(g.url, c, {"", g.sha1}); fs::create_directories(d, e); if (!CopyFileW(c.c_str(), (d / W(g.file)).c_str(), FALSE)) throw Oops("Couldn't add " + h.title + ". Is the game using it right now?"); fs::remove(c, e);
    static std::mutex m; std::lock_guard<std::mutex> l(m); J n = J::tryParse(slurp(packNote(key))); if (!n) n = J::obj(); J x = J::obj(); x["file"] = g.file; x["shader"] = shader; n[h.id] = x; spit(packNote(key), n.dump());
}
/** What shaders still need here: "" = nothing, "off" = it's there but turned off. */
inline string shaderNeeds(int v, const vector<Mod>& mods) { const char* want = VERS[v].forge ? "optifine" : "iris"; bool off = false; for (auto& m : mods) { string l = low(m.label); if (l == want || starts(l, string(want) + " ")) { if (m.on) return ""; off = true; } } return off ? "off" : VERS[v].forge ? "OptiFine" : "Iris"; }

// ------------------------------------------------------------------ updating the mods you added
struct ModUp { Mod mod; string project, to; Got got; };
struct ModCheck { vector<ModUp> ups; int looked = 0, unknown = 0; vector<string> projects; };
/** OpenClient, Forge, Fabric API and OptiFine are never touched here. */
inline bool mayUpdate(const Mod& m) { string l = low(m.label), f = low(m.file); return !m.locked && !isOurs(m.file) && !isApi(m.file) && l != "optifine" && f.find("optifine") == string::npos && l != "fabric api" && l != "openclient" && l != "minecraft forge" && l != "forge" && !starts(f, "forge-"); }
inline J askRinth(const string& path, const J& body) { Reply r = thrice([&] { Reply x = call(L"POST", string(RINTH) + path, "Content-Type: application/json\r\n", body.dump()); if (x.status != 200) throw NetFail(x.status, std::to_string(x.status) + " from modrinth.com"); return x; }); return J::parse(r.body); }
inline ModCheck checkMods(int v, const fs::path& mods) {
    ModCheck c; std::map<string, Mod> by; for (auto& m : listMods(mods)) if (mayUpdate(m)) { string h = hashOf(mods / W(m.file), true); if (!h.empty()) by[h] = m; } c.looked = (int)by.size(); if (by.empty()) return c;
    J hs = J::arr(), ask = J::obj(); for (auto& p : by) hs.a.push_back(p.first); ask["hashes"] = hs; ask["algorithm"] = "sha1"; J now = askRinth("version_files", ask); J l = J::arr(); l.a.push_back(VERS[v].forge ? "forge" : "fabric"); ask["loaders"] = l; ask["game_versions"] = J::parse(gamesOf_(v)); J next = askRinth("version_files/update", ask);
    for (auto& [h, m] : by) {
        const J &a = now.at(h); if (!a) { c.unknown++; continue; } string id = a.at("project_id").s; c.projects.push_back(id); if (id == "P7dR8mSH" || !rinthId(id)) continue; J b = next.at(h); auto newer = [&](const J& x) { return x && x.at("id").s != a.at("id").s && x.at("date_published").s > a.at("date_published").s; };
        if (newer(b) && b.at("version_type").s != "release" && a.at("version_type").s == "release") { J all = J::parse(fetch(string(RINTH) + "project/" + id + "/version?loaders=" + esc(VERS[v].forge ? "[\"forge\"]" : "[\"fabric\"]") + "&game_versions=" + esc(gamesOf_(v)))); b = J(); for (auto& x : all.a) if (x.at("version_type").s == "release") { b = x; break; } }   // a finished mod isn't swapped for a test version
        if (!newer(b)) continue; ModUp u; u.mod = m; u.project = id; u.to = b.at("version_number").s; if (!fileOf(b, u.got, ".jar") || low(u.got.sha1) == h || isOurs(u.got.file) || isApi(u.got.file)) continue; c.ups.push_back(u);
    }
    std::sort(c.ups.begin(), c.ups.end(), [](const ModUp& a, const ModUp& b) { return low(a.mod.label) < low(b.mod.label); }); return c;
}
/** "mc1.21.11-0.8.15-fabric" as "0.8.15" */
inline string shortVer(const string& v) { string r, t; auto flush = [&] { string l = low(t); bool junk = l.empty() || l == "fabric" || l == "forge" || l == "release" || (starts(l, "mc") && l.size() > 2 && isdigit((unsigned char)l[2])); for (auto& g : VERS) junk |= l == g.mc || l == g.id; if (!junk) r += (r.empty() ? "" : " ") + t; t = ""; }; for (char c : v) if (c == '+' || c == '-' || c == ' ' || c == '_') flush(); else t += c; flush(); return r.empty() ? v : r; }
inline fs::path oldMods(const string& key) { return HOME() / L"old-mods" / W(key); }
/** All or nothing: everything is downloaded and checked first, then the files change places. The old ones are kept. */
inline int updateMods(int v, const ModCheck& c, const fs::path& mods, const string& key, const Say& say) {
    mustBeClosed(mods); struct Put { fs::path from, to; string old; }; vector<Put> put; vector<string> there = c.projects, todo; double n = 0, all = (double)c.ups.size(); auto get = [&](const Got& g, const string& t) { fs::path f = HOME() / L"cache" / W(g.file); download(g.url, f, {"", g.sha1}, [&](uint64_t d, uint64_t a) { say("Getting " + t, a ? std::min(1., (n + (double)d / a) / all) : 0); }); return f; };
    for (auto& u : c.ups) { fs::path f = get(u.got, u.mod.label); put.push_back({f, mods / W(u.got.file + (u.mod.on ? "" : ".disabled")), u.mod.file}); n++; for (auto& d : u.got.needs) if (!d.empty()) todo.push_back(d); }
    for (size_t i = 0; i < todo.size() && i < 12; i++) { if (todo[i] == "P7dR8mSH" || todo[i] == "fabric-api" || std::find(there.begin(), there.end(), todo[i]) != there.end()) continue; there.push_back(todo[i]); Got g; if (!newestFile(v, todo[i], g) || isOurs(g.file) || isApi(g.file) || has(mods / W(g.file))) continue; put.push_back({get(g, g.file), mods / W(g.file), ""}); for (auto& d : g.needs) if (!d.empty()) todo.push_back(d); }   // a new version can need one more mod
    fs::path st = newStash(oldMods(key)); J note = J::arr(); for (auto& p : put) { J j = J::obj(); j["old"] = p.old; j["new"] = name(p.to); note.a.push_back(j); } spit(st / L"undo.json", note.dump()); vector<std::pair<fs::path, fs::path>> moved; vector<fs::path> made; std::error_code e;
    try {
        for (auto& p : put) if (!p.old.empty()) { if (!MoveFileExW((mods / W(p.old)).c_str(), (st / W(p.old)).c_str(), MOVEFILE_COPY_ALLOWED)) throw Oops("Couldn't change " + p.old + ". Is the game still open?"); moved.push_back({mods / W(p.old), st / W(p.old)}); }
        for (auto& p : put) { if (has(p.to) || !CopyFileW(p.from.c_str(), p.to.c_str(), TRUE)) throw Oops("Couldn't add " + name(p.to) + ". Nothing was changed."); made.push_back(p.to); }
    } catch (...) { for (auto& m : made) fs::remove(m, e); for (auto& m : moved) MoveFileExW(m.second.c_str(), m.first.c_str(), MOVEFILE_COPY_ALLOWED); wipeDir(st); throw; }
    for (auto& p : put) fs::remove(p.from, e); keepFew(oldMods(key), 3); logLine("updated " + std::to_string(c.ups.size()) + " mods"); return (int)c.ups.size();
}
inline bool canUndoMods(const string& key) { auto l = stamped(oldMods(key)); return !l.empty() && has(l[0] / L"undo.json"); }
/** Puts the mods back that the last update changed. */
inline int undoMods(const fs::path& mods, const string& key) {
    auto l = stamped(oldMods(key)); if (l.empty()) throw Oops("There's nothing to undo."); mustBeClosed(mods); J note = J::parse(slurp(l[0] / L"undo.json")); int n = 0; auto plain = [](const string& s) { return name(W(s)) == s && s.find("..") == string::npos; };
    for (auto& j : note.a) { string o = j.at("old").s, w = j.at("new").s; if (!plain(w) || !plain(o)) continue; if (!o.empty() && !has(l[0] / W(o))) continue; string now = w; if (!has(mods / W(now))) now = ends(w, ".disabled") ? w.substr(0, w.size() - 9) : w + ".disabled";   // turned on or off since then
        if (has(mods / W(now)) && !DeleteFileW((mods / W(now)).c_str())) throw Oops("Couldn't change " + now + ". Is the game still open?"); if (!o.empty()) { if (!MoveFileExW((l[0] / W(o)).c_str(), (mods / W(o)).c_str(), MOVEFILE_COPY_ALLOWED | MOVEFILE_REPLACE_EXISTING)) throw Oops("Couldn't put " + o + " back."); n++; } }
    wipeDir(l[0]); logLine("put " + std::to_string(n) + " mods back"); return n;
}

// ------------------------------------------------------------------ mod sets
/** Which of your mods are on, under a name. Goes by the mod's name, so a set still works after an update. */
struct ModSet { string name; vector<string> on, off; };
inline fs::path setFile(const string& key) { return HOME() / L"mod-sets" / W(key + ".json"); }
inline vector<ModSet> loadSets(const string& key) { vector<ModSet> r; for (auto& x : J::tryParse(slurp(setFile(key))).a) { ModSet s; s.name = x.at("name").s; for (auto& m : x.at("on").a) s.on.push_back(m.s); for (auto& m : x.at("off").a) s.off.push_back(m.s); if (!s.name.empty()) r.push_back(s); } return r; }
inline void saveSets(const string& key, const vector<ModSet>& l) { J a = J::arr(); for (auto& s : l) { J j = J::obj(), on = J::arr(), off = J::arr(); for (auto& m : s.on) on.a.push_back(m); for (auto& m : s.off) off.a.push_back(m); j["name"] = s.name; j["on"] = on; j["off"] = off; a.a.push_back(j); } spit(setFile(key), a.dump()); }
inline ModSet makeSet(const string& n, const vector<Mod>& mods) { ModSet s; s.name = n; for (auto& m : mods) if (!m.locked) (m.on ? s.on : s.off).push_back(m.label); return s; }
/** The mods that have to change for a set. Mods you added after making the set stay how they are. */
inline vector<Mod> setChanges(const ModSet& s, const vector<Mod>& mods, int* missing = nullptr) {
    vector<Mod> r; for (auto& m : mods) if (!m.locked) { bool on = hasName(s.on, m.label), off = hasName(s.off, m.label); if (on != off && on != m.on) r.push_back(m); } if (missing) { *missing = 0; for (auto& n : s.on) *missing += std::none_of(mods.begin(), mods.end(), [&](const Mod& m) { return low(m.label) == low(n); }); } return r;
}
inline int useSet(const ModSet& s, const fs::path& mods) {
    mustBeClosed(mods); int miss = 0; auto l = setChanges(s, listMods(mods), &miss); vector<Mod> done; try { for (auto& m : l) toggleMod(mods, m), done.push_back(m); } catch (...) { for (auto& m : done) { Mod b = m; b.on = !m.on; b.file = m.on ? m.file + ".disabled" : m.file.substr(0, m.file.size() - 9); try { toggleMod(mods, b); } catch (...) {} } throw; } return miss;
}

// ------------------------------------------------------------------ copying your OpenClient settings to another version
inline fs::path propsOf(const fs::path& game) { return game / L"config/openclient.properties"; }
inline string propKey(const string& l) { if (l.empty() || l[0] == '#' || l[0] == '!') return ""; for (size_t i = 0; i < l.size(); i++) { if (l[i] == '\\') { i++; continue; } if (l[i] == '=') return l.substr(0, i); } return ""; }
/** Everything from the first one, plus what only the second one has (like the Skyblock mods in 26.4). */
inline string mergeProps(const string& from, const string& to) {
    auto lines = [](const string& s) { vector<string> r; for (auto& l : split(s, '\n')) { r.push_back(l); if (!r.back().empty() && r.back().back() == '\r') r.back().pop_back(); } while (!r.empty() && r.back().empty()) r.pop_back(); return r; }; string nl = (to.empty() ? from : to).find("\r\n") != string::npos ? "\r\n" : "\n", out; std::map<string, string> have; vector<string> order;
    for (auto& l : lines(from)) { string k = propKey(l); if (k.empty()) continue; if (!have.count(k)) order.push_back(k); have[k] = l; } if (to.empty()) for (auto& l : lines(from)) if (propKey(l).empty()) out += l + nl;
    for (auto& l : lines(to)) { string k = propKey(l); auto i = have.find(k); if (!k.empty() && i != have.end()) { out += i->second + nl; have.erase(i); } else out += l + nl; } for (auto& k : order) { auto i = have.find(k); if (i != have.end()) out += i->second + nl; } return out;
}
inline fs::path oldSetups(const string& key) { return HOME() / L"old-setups" / W(key); }
inline void copySetup(const fs::path& from, const fs::path& to, const string& key) {
    string a = slurp(propsOf(from)), b = slurp(propsOf(to)); if (a.empty()) throw Oops("There are no OpenClient settings to copy yet. Play that version once first."); mustBeClosed(to / L"mods"); mustBeClosed(from / L"mods"); fs::path st = newStash(oldSetups(key)), pf = from / L"openclient/presets", pt = to / L"openclient/presets"; std::error_code e; J note = J::obj(), added = J::arr();
    if (!b.empty()) spit(st / L"openclient.properties", b); struct One { fs::path a, b; }; vector<One> l; if (isDir(pf) && !isLink(pf)) walkAll(pf, [&](const fs::path& p, bool dir) { if (!dir) l.push_back({p, p.lexically_relative(pf)}); });
    for (auto& o : l) { fs::path t = pt / o.b; if (has(t)) { fs::path s = st / L"presets" / o.b; fs::create_directories(s.parent_path(), e); if (!CopyFileW(t.c_str(), s.c_str(), FALSE)) { wipeDir(st); throw Oops("Couldn't save your old settings, so nothing was changed."); } } else added.a.push_back(U(o.b.generic_wstring())); } note["added"] = added; note["had"] = !b.empty(); spit(st / L"undo.json", note.dump());
    for (auto& o : l) { fs::path t = pt / o.b; fs::create_directories(t.parent_path(), e); if (!CopyFileW(o.a.c_str(), t.c_str(), FALSE)) throw Oops("Couldn't copy " + name(o.a) + ". Press Undo to go back."); } spit(propsOf(to), mergeProps(a, b)); keepFew(oldSetups(key), 5); logLine("copied OpenClient settings to " + key);
}
inline bool canUndoSetup(const string& key) { auto l = stamped(oldSetups(key)); return !l.empty() && has(l[0] / L"undo.json"); }
inline void undoSetup(const fs::path& to, const string& key) {
    auto l = stamped(oldSetups(key)); if (l.empty()) throw Oops("There's nothing to undo."); mustBeClosed(to / L"mods"); fs::path st = l[0], pt = to / L"openclient/presets"; J note = J::parse(slurp(st / L"undo.json")); std::error_code e; for (auto& x : note.at("added").a) if (safeInside(x.s)) fs::remove(pt / W(x.s), e);
    if (isDir(st / L"presets")) walkAll(st / L"presets", [&](const fs::path& p, bool dir) { if (!dir) spit(pt / p.lexically_relative(st / L"presets"), slurp(p)); }); if (note.at("had").b) spit(propsOf(to), slurp(st / L"openclient.properties")); else fs::remove(propsOf(to), e); wipeDir(st); logLine("undid a settings copy");
}

// ------------------------------------------------------------------ older OpenClient versions
struct Past { string title; Asset mod; };
inline vector<Past> pastFrom(const J& rels, int v) { vector<Past> r; for (auto& x : rels.a) { if (x.at("draft").b) continue; Past p; p.title = x.at("name").s; if (!pick(x, v, p.mod) || !starts(p.mod.url, string("https://github.com/") + REPO + "/releases/download/")) continue; if (std::none_of(r.begin(), r.end(), [&](const Past& o) { return o.mod.version == p.mod.version; })) r.push_back(p); } std::stable_sort(r.begin(), r.end(), [](const Past& a, const Past& b) { return parts(a.mod.version) > parts(b.mod.version); }); return r; }
inline J allReleases() { return J::parse(fetch(string("https://api.github.com/repos/") + REPO + "/releases?per_page=50")); }
inline void usePast(int v, const Past& p, const fs::path& mods, const Say& say) {
    mustBeClosed(mods); Need n; n.mod = p.mod; bool forge = VERS[v].forge; if (!forge) n.api = fabricApi(n.mod.mc); stock(n, mods, forge, say); fs::path c = cacheOf(n.mod); if (n.mod.sum.sha256.empty() && has(c) && n.mod.size && sizeOf(c) != n.mod.size) { std::error_code e; fs::remove(c, e); throw Oops("The download came out broken. Try again."); } place(n, mods, forge); logLine(string("changed ") + VERS[v].id + " to OpenClient " + n.mod.version);
}
/** The Minecraft that the OpenClient in this folder is made for. */
inline string ourMc(const fs::path& mods, int v) { string best, x, mc, r; for (auto& f : ls(mods)) if (parseName(name(f), v, x, mc) && (best.empty() || parts(x) > parts(best))) best = x, r = mc; return r; }

// ------------------------------------------------------------------ servers
/** Tidies up what you typed. Empty when it can't be a server address. */
inline string serverName(string s) {
    s = low(s); while (!s.empty() && (unsigned char)s.back() <= 32) s.pop_back(); while (!s.empty() && (unsigned char)s[0] <= 32) s.erase(0, 1); string h = s, p; size_t c = s.find(':'); if (c != string::npos) { h = s.substr(0, c); p = s.substr(c + 1); if (p.empty() || p.size() > 5 || p.find_first_not_of("0123456789") != string::npos || atoi(p.c_str()) < 1 || atoi(p.c_str()) > 65535) return ""; }
    if (h.empty() || h.size() > 100 || h.find_first_not_of("abcdefghijklmnopqrstuvwxyz0123456789.-_") != string::npos || h[0] == '.' || h[0] == '-' || h.back() == '.' || h.back() == '-' || h.find("..") != string::npos || (h.find('.') == string::npos && h != "localhost")) return ""; return p.empty() || p == "25565" ? h : h + ":" + p;
}

// ------------------------------------------------------------------ screenshots
struct Shot { fs::path file; int v = 0; int64_t at = 0; };
inline vector<Shot> listShots(const vector<std::pair<int, fs::path>>& games) { vector<Shot> r; vector<wstring> seen; for (auto& [v, g] : games) { wstring k = fs::path(g).make_preferred().wstring(); if (std::find(seen.begin(), seen.end(), k) != seen.end()) continue; seen.push_back(k); for (auto& f : ls(g / L"screenshots")) { string e = low(name(f)); if ((ends(e, ".png") || ends(e, ".jpg") || ends(e, ".jpeg")) && !isDir(f)) r.push_back({f, v, timeOf(f)}); } } std::sort(r.begin(), r.end(), [](const Shot& a, const Shot& b) { return a.at > b.at; }); return r; }

// ------------------------------------------------------------------ what's new
struct NewsLine { int kind; string text; };   // kind: 0 text, 1 heading, 2 point, 3 gap
/** The text of a GitHub release, without its star signs. */
inline vector<NewsLine> newsLines(const string& body) {
    vector<NewsLine> r; for (auto l : split(body, '\n')) { while (!l.empty() && (l.back() == '\r' || l.back() == ' ')) l.pop_back(); while (!l.empty() && l[0] == ' ') l.erase(0, 1); if (l.empty()) { if (!r.empty() && r.back().kind != 3) r.push_back({3, ""}); continue; } int k = 0; if (l[0] == '#') { k = 1; while (!l.empty() && (l[0] == '#' || l[0] == ' ')) l.erase(0, 1); } else if (l.size() > 4 && starts(l, "**") && ends(l, "**") && l.find("**", 2) == l.size() - 2) k = 1; else if (starts(l, "- ") || starts(l, "* ")) k = 2, l = l.substr(2);
        string o; for (size_t i = 0; i < l.size(); i++) { if (l[i] == '`' || (l[i] == '*' && (i + 1 < l.size() && l[i + 1] == '*'))) { if (l[i] == '*') i++; continue; } if (l[i] == '[') { size_t e = l.find("](", i), z = e == string::npos ? e : l.find(')', e); if (z != string::npos) { o += l.substr(i + 1, e - i - 1); i = z; continue; } } o += l[i]; } if (!o.empty()) r.push_back({k, o}); } while (!r.empty() && r.back().kind == 3) r.pop_back(); return r;
}

// ------------------------------------------------------------------ right-click on the taskbar icon
static const CLSID JUMP_LIST = {0x77f10cf0, 0x3db5, 0x4966, {0xb5, 0x20, 0xb7, 0xc5, 0x4f, 0xd3, 0x5e, 0xd6}}, JUMP_ITEMS = {0x2d3468c1, 0x36a7, 0x43b6, {0xac, 0x24, 0xd3, 0xf0, 0x2f, 0xd9, 0x60, 0x7a}};
static const PROPERTYKEY JUMP_TITLE = {{0xf29f85e0, 0x4ff9, 0x1068, {0xab, 0x91, 0x08, 0x00, 0x2b, 0x27, 0xb3, 0xd9}}, 2};
inline bool jumpList(const fs::path& exe) {
    ICustomDestinationList* l = 0; IObjectArray* gone = 0; IObjectCollection* c = 0; UINT n = 0; bool ok = SUCCEEDED(CoCreateInstance(JUMP_LIST, 0, CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&l))) && SUCCEEDED(l->BeginList(&n, IID_PPV_ARGS(&gone))) && SUCCEEDED(CoCreateInstance(JUMP_ITEMS, 0, CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&c)));
    for (int v = 0; ok && v < 3; v++) { IShellLinkW* s = 0; IPropertyStore* p = 0; wstring a = L"--play " + W(VERS[v].id), t = L"Play " + W(VERS[v].id), d = W(VERS[v].what); ok = SUCCEEDED(CoCreateInstance(CLSID_ShellLink, 0, CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&s))) && SUCCEEDED(s->SetPath(exe.c_str())) && SUCCEEDED(s->SetArguments(a.c_str())) && SUCCEEDED(s->SetIconLocation(exe.c_str(), 0)) && SUCCEEDED(s->SetDescription(d.c_str())) && SUCCEEDED(s->QueryInterface(IID_PPV_ARGS(&p))); if (ok) { PROPVARIANT x; ZeroMemory(&x, sizeof x); x.vt = VT_LPWSTR; x.pwszVal = t.data(); ok = SUCCEEDED(p->SetValue(JUMP_TITLE, x)) && SUCCEEDED(p->Commit()) && SUCCEEDED(c->AddObject(s)); } if (p) p->Release(); if (s) s->Release(); }
    if (ok) { IObjectArray* a = 0; ok = SUCCEEDED(c->QueryInterface(IID_PPV_ARGS(&a))) && SUCCEEDED(l->AddUserTasks(a)) && SUCCEEDED(l->CommitList()); if (a) a->Release(); } if (c) c->Release(); if (gone) gone->Release(); if (l) l->Release(); return ok;
}
inline void dropJumpList() { ICustomDestinationList* l = 0; if (SUCCEEDED(CoCreateInstance(JUMP_LIST, 0, CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&l)))) l->DeleteList(0), l->Release(); }
/** "--play 1.21.11" as a number, or -1. */
inline int playArg(const wstring& a) { if (a.rfind(L"--play ", 0)) return -1; string s = U(a.substr(7)); for (int i = 0; i < 3; i++) if (s == VERS[i].id) return i; return -1; }
