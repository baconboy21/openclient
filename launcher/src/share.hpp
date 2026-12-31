// New in 1.6.0: Share My Setup. One small text file with your settings, presets, and which mods and packs you use. The mods and packs themselves come from Modrinth on your friend's PC.
#pragma once
#include "finder.hpp"

/** Things that are only yours. They never go into a file, and are thrown out of a file somebody gives you too. */
inline bool privateKey(string k) {
    k = low(k); for (auto p : {"license", "fav.", "nick.", "emotewheel.", "chatmacros", "outfits.", "skin.", "serverbtn.", "questreminder.", "ui.lastcrash", "ui.skipupdate", "ui.setup", "ui.quickplay", "ui.autoprofile", "__"}) if (starts(k, p)) return true;
    for (auto p : {"apikey", "secret", "clientid", "appid", "logofile", "skinchanger", "password", "token", "webhook", "account", "username"}) if (k.find(p) != string::npos) return true; return ends(k, ".file") || ends(k, ".words") || ends(k, ".ip") || ends(k, "url");
}
inline bool privateValue(const string& v, const vector<string>& names) { string l = low(v); if (l.find("\\\\") != string::npos || l.find("/users/") != string::npos || l.find("discord.com/api") != string::npos || l.find('@') != string::npos) return true; for (auto& n : names) if (n.size() > 2 && l.find(low(n)) != string::npos) return true; return false; }
/** A settings file without the private lines. */
inline string cleanProps(const string& s, const vector<string>& names) {
    string out; for (auto l : split(s, '\n')) { while (!l.empty() && (l.back() == '\r')) l.pop_back(); string k = propKey(l), plain; if (k.empty() || l.size() > 20000 || l.back() == '\\') continue; for (size_t i = 0; i < k.size(); i++) if (k[i] != '\\') plain += k[i]; else if (i + 1 < k.size() && k[i + 1] == 'u') { plain = "license"; break; } if (!privateKey(plain) && !privateValue(l.substr(k.size()), names)) out += l + "\n"; } return out;
}
struct Item { enum { MOD, PACK, SHADER } kind = MOD; string label, sha1; bool there = false; Got got; uint64_t size = 0; bool known = false; };   // known: Modrinth has it. there: you already have this file
struct Setup { int v = -1; string props; vector<std::pair<string, string>> presets; vector<Item> items; int count(int k) const { int n = 0; for (auto& i : items) n += i.kind == k; return n; } int missing() const { int n = 0; for (auto& i : items) n += !i.known && !i.there; return n; } int todo() const { int n = 0; for (auto& i : items) n += i.known && !i.there; return n; } uint64_t bytes() const { uint64_t n = 0; for (auto& i : items) if (i.known && !i.there) n += i.size; return n; } };
struct Pack { fs::path f; bool shader; };
inline vector<Pack> packsIn(const fs::path& game) { vector<Pack> r; for (bool s : {false, true}) for (auto& f : ls(packDir(game, s))) if (ends(low(name(f)), ".zip") && !isDir(f) && r.size() < 60) r.push_back({f, s}); return r; }
inline vector<fs::path> presetsIn(const fs::path& game) { vector<fs::path> r; fs::path d = game / L"openclient/presets"; if (!isLink(d)) for (auto& f : ls(d)) if (ends(low(name(f)), ".properties") && sizeOf(f) <= 200000 && r.size() < 40) r.push_back(f); return r; }
inline bool isHash(const string& s) { return s.size() == 40 && s.find_first_not_of("0123456789abcdef") == string::npos; }

/** The text of the file. names: your accounts, so none of them slips in. */
inline string makeShare(int v, const fs::path& game, bool withMods, bool withSet, bool withPacks, const vector<string>& names, const Say& say = [](const string&, double) {}) {
    J j = J::obj(); j["what"] = "OpenClient setup"; j["made for"] = VERS[v].id; if (withSet) { string p = cleanProps(slurp(propsOf(game)), names); if (!p.empty()) j["settings"] = p; J a = J::arr(); for (auto& f : presetsIn(game)) { string n = name(f); if (privateValue(n, names)) continue; J x = J::obj(); x["name"] = n; x["text"] = cleanProps(slurp(f), names); a.a.push_back(x); } if (!a.a.empty()) j["presets"] = a; }
    auto list = [&](const char* key, const vector<std::pair<string, fs::path>>& l) { J a = J::arr(); for (size_t i = 0; i < l.size(); i++) { say("Reading your files", (double)i / l.size()); J x = J::obj(); string t = l[i].first; if (privateValue(t, names)) t = "A file of their own"; x["name"] = t; x["sha1"] = hashOf(l[i].second, true); a.a.push_back(x); } if (!a.a.empty()) j[key] = a; }; vector<std::pair<string, fs::path>> m, p, s;
    if (withMods) for (auto& x : listMods(game / L"mods")) if (x.on && !x.locked && m.size() < 300) m.push_back({x.label, game / L"mods" / W(x.file)}); if (withPacks) for (auto& x : packsIn(game)) (x.shader ? s : p).push_back({stem(name(x.f)), x.f}); list("mods", m); list("texture packs", p); list("shaders", s); return j.dump();
}
/** Reads a file from a friend. Nothing in it is trusted: it's only settings as text, names, and hashes. */
inline Setup readShare(const string& text) {
    if (text.empty() || text.size() > (2u << 20)) throw Oops(text.empty() ? "That file is empty." : "That file is too big for a setup."); J j = J::tryParse(text); Setup s; if (j.at("what").s != "OpenClient setup") throw Oops("That isn't an OpenClient setup file."); for (int i = 0; i < 3; i++) if (j.at("made for").s == VERS[i].id) s.v = i; if (s.v < 0) throw Oops("That setup is for a Minecraft version this launcher doesn't know. Update the launcher first.");
    s.props = cleanProps(j.at("settings").s, {}); for (auto& x : j.at("presets").a) { string n = x.at("name").s; if (s.presets.size() < 40 && plainName(n) && ends(low(n), ".properties") && x.at("text").s.size() <= 200000) s.presets.push_back({n, cleanProps(x.at("text").s, {})}); }
    auto list = [&](const char* key, int kind) { size_t k = 0; for (auto& x : j.at(key).a) { if (++k > 300) break; Item i; i.kind = (decltype(i.kind))kind; i.sha1 = low(x.at("sha1").s); for (char c : x.at("name").s) if ((unsigned char)c >= 32) i.label += c; if (i.label.size() > 90) i.label.resize(90); if (isHash(i.sha1) && !i.label.empty()) s.items.push_back(i); } }; list("mods", Item::MOD); list("texture packs", Item::PACK); list("shaders", Item::SHADER);
    if (s.props.empty() && s.presets.empty() && s.items.empty()) throw Oops("There's nothing in that setup."); return s;
}
/** Asks Modrinth where the files come from. The address comes from Modrinth itself, never from the shared file. */
inline void lookShare(Setup& s, const fs::path& game) {
    std::map<string, int> mine; for (auto& m : listMods(game / L"mods")) if (!m.locked) mine[hashOf(game / L"mods" / W(m.file), true)] = 1; for (auto& p : packsIn(game)) mine[hashOf(p.f, true)] = 1; J hs = J::arr(), ask = J::obj(); for (auto& i : s.items) { i.there = mine.count(i.sha1); if (!i.there) hs.a.push_back(i.sha1); } if (hs.a.empty()) return; ask["hashes"] = hs; ask["algorithm"] = "sha1"; J r = askRinth("version_files", ask);
    for (auto& i : s.items) { if (i.there) continue; const J& a = r.at(i.sha1); if (!a) continue; bool fits_ = false; for (auto& l : a.at("loaders").a) fits_ |= i.kind == Item::MOD ? l.s == (VERS[s.v].forge ? "forge" : "fabric") : i.kind == Item::PACK ? l.s == "minecraft" : l.s == "iris" || l.s == "optifine"; if (!fits_) continue;
        for (auto& f : a.at("files").a) if (low(f.at("hashes").at("sha1").s) == i.sha1) { i.got = {f.at("url").s, f.at("filename").s, i.sha1, {}}; i.size = strtoull(f.at("size").s.c_str(), 0, 10); i.known = starts(i.got.url, "https://cdn.modrinth.com/") && plainName(i.got.file) && ends(low(i.got.file), i.kind == Item::MOD ? ".jar" : ".zip") && !isOurs(i.got.file) && !isApi(i.got.file); } }
}
inline fs::path oldShared(const string& key) { return HOME() / L"old-shared" / W(key); }
inline bool canUndoShare(const string& key) { auto l = stamped(oldShared(key)); return !l.empty() && has(l[0] / L"undo.json"); }
inline void undoShare(const fs::path& game, const string& key) {
    auto l = stamped(oldShared(key)); if (l.empty()) throw Oops("There's nothing to undo."); fs::path md = game / L"mods", st = l[0]; mustBeClosed(md); J u = J::parse(slurp(st / L"undo.json")); std::error_code e;
    for (auto& x : u.at("added").a) if (plainName(x.s)) { fs::remove(md / W(x.s), e); fs::remove(md / W(x.s + ".disabled"), e); } for (auto& x : u.at("packs").a) if (safeInside(x.s) && (starts(x.s, "resourcepacks/") || starts(x.s, "shaderpacks/"))) fs::remove(game / W(x.s), e);
    auto flip = [&](const char* k, bool on) { for (auto& x : u.at(k).a) if (plainName(x.s)) { fs::path a = md / W(x.s), b = md / W(x.s + ".disabled"); MoveFileExW((on ? b : a).c_str(), (on ? a : b).c_str(), 0); } }; flip("on", false); flip("off", true);
    string s = u.at("settings").s; if (!s.empty()) { auto o = stamped(oldSetups(key)); if (!o.empty() && name(o[0]) == s) undoSetup(game, key); } wipeDir(st); logLine("undid a shared setup");
}
/** Everything is downloaded and checked first. Then the mods change places. Your own mods that aren't in the setup are turned off, not deleted. */
inline string useShare(const Setup& s, const fs::path& game, const string& key, const Say& say) {
    fs::path md = game / L"mods"; mustBeClosed(md); struct Put { fs::path from; string to; bool mod; }; vector<Put> put; std::error_code e; double all = std::max<double>(1, (double)s.bytes()), n = 0; for (auto& i : s.items) if (i.known && !i.there) {
        fs::path c = HOME() / L"cache" / W(i.got.file); string where = i.kind == Item::MOD ? i.got.file : (i.kind == Item::SHADER ? "shaderpacks/" : "resourcepacks/") + i.got.file; fs::path at = i.kind == Item::MOD ? md : game; string plain = where; for (int k = 2; has(at / W(where)) || has(at / W(where + ".disabled")); k++) where = plain.substr(0, plain.size() - 4) + " (" + std::to_string(k) + ")" + plain.substr(plain.size() - 4);
        download(i.got.url, c, {"", i.sha1}, [&](uint64_t d, uint64_t) { say("Getting " + i.label, std::min(1., (n + d) / all)); }); n += i.size; put.push_back({c, where, i.kind == Item::MOD}); }
    say("Setting it up", 1); J u = J::obj(), on = J::arr(), off = J::arr(), added = J::arr(), packs = J::arr(); bool mods = s.count(Item::MOD) > 0; std::map<string, int> want; for (auto& i : s.items) if (i.kind == Item::MOD) want[i.sha1] = 1; vector<Mod> on_, off_; if (mods) for (auto& m : listMods(md)) if (!m.locked) { bool w = want.count(hashOf(md / W(m.file), true)); if (w && want[hashOf(md / W(m.file), true)]++ > 1) w = false; string plain = m.on ? m.file : m.file.substr(0, m.file.size() - 9); if (w && !m.on) on_.push_back(m), on.a.push_back(plain); else if (!w && m.on) off_.push_back(m), off.a.push_back(plain); }
    for (auto& p : put) (p.mod ? added : packs).a.push_back(p.to); u["on"] = on; u["off"] = off; u["added"] = added; u["packs"] = packs; fs::path st = newStash(oldShared(key)); auto note = [&] { spit(st / L"undo.json", u.dump()); }; note();
    try {
        fs::create_directories(md, e); for (auto& m : off_) toggleMod(md, m); for (auto& m : on_) toggleMod(md, m); for (auto& p : put) { fs::path to = p.mod ? md / W(p.to) : game / W(p.to); fs::create_directories(to.parent_path(), e); if (!CopyFileW(p.from.c_str(), to.c_str(), TRUE)) throw Oops("Couldn't add " + name(to) + "."); }
        if (!s.props.empty() || !s.presets.empty()) { fs::path t = st / L"theirs"; spit(propsOf(t), s.props.empty() ? "#\n" : s.props); for (auto& p : s.presets) spit(t / L"openclient/presets" / W(p.first), p.second); copySetup(t, game, key); auto o = stamped(oldSetups(key)); if (!o.empty()) u["settings"] = name(o[0]); note(); }
    } catch (const std::exception& x) { string m = x.what(); try { undoShare(game, key); } catch (const std::exception&) {} throw Oops(m + " Nothing was changed."); }
    for (auto& p : put) fs::remove(p.from, e); keepFew(oldShared(key), 5); logLine("used a shared setup: " + std::to_string(put.size()) + " files added"); return "You're using their setup now! Undo is in Settings, Share my setup";
}
