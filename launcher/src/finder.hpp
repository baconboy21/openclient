// New in 1.6.0: Find the Bad Mod. Turns half of your mods off, sees if the game still crashes, and keeps halving until one is left. Mods are only turned on and off, never deleted.
#pragma once
#include "extra.hpp"

/** One search. The mods are in a row where a mod always comes after the mods it needs, so "the first k mods" can always run. */
struct Hunt {
    enum { NONE, SEARCH, EMPTY, ALONE, PAIR, FOUND, TOGETHER, NOT_MODS }; int step = NONE, v = 0, lo = 0, hi = 0, bad = -1, with = -1, tries = 0; bool played = false; string key, dir;
    struct One { string file, label; vector<int> needs; }; vector<One> all;
    explicit operator bool() const { return step != NONE; } bool done() const { return step >= FOUND; } int size() const { return (int)all.size(); }
    void add(vector<char>& on, int i) const { if (i < 0 || on[i]) return; on[i] = 1; for (int n : all[i].needs) add(on, n); }
    bool needsIt(int i, int what) const { vector<char> on(all.size()); add(on, i); return on[what]; }
    int half() const { return (lo + hi) / 2; }
    /** Which mods have to be on right now. */
    vector<char> now() const {
        vector<char> on(all.size()); if (step == SEARCH) for (int i = 0; i < half(); i++) on[i] = 1; else if (step == ALONE) add(on, bad); else if (step == PAIR) { add(on, bad); for (int i = 0; i < half(); i++) on[i] = 1; }
        else if (step == FOUND || step == TOGETHER) { for (int i = 0; i < size(); i++) on[i] = !needsIt(i, bad); } else if (step == NOT_MODS || step == NONE) on.assign(all.size(), 1); return on;
    }
    int onNow() const { auto o = now(); return (int)std::count(o.begin(), o.end(), 1); }
    /** About how many tries are left, counting this one. */
    int left() const { int n = 0; for (int k = hi - lo; k > 1; k = (k + 1) / 2) n++; return step == SEARCH ? n + 1 : step == PAIR ? std::max(1, n) : done() ? 0 : 1; }
    void begin() { lo = 0; hi = size(); bad = with = -1; tries = 0; played = false; step = hi > 1 ? SEARCH : EMPTY; }
    /** The first lo mods work, the first hi mods crash. So the mod at the end of the row is one that breaks it. */
    void narrow() { if (hi - lo > 1) return; bad = lo; if (!lo) { step = EMPTY; return; } vector<char> on(all.size()); add(on, bad); if (std::count(on.begin(), on.end(), 1) == lo + 1) step = FOUND; else step = ALONE; }
    void told(bool crashed) {
        tries++; played = false; if (step == SEARCH) { (crashed ? hi : lo) = half(); narrow(); } else if (step == EMPTY) { if (crashed) step = NOT_MODS; else bad = 0, step = FOUND; }
        else if (step == ALONE) { if (crashed) step = FOUND; else { step = PAIR; hi = lo; lo = 0; pairUp(); } } else if (step == PAIR) { (crashed ? hi : lo) = half(); pairUp(); }
    }
    void pairUp() { if (hi - lo > 1) return; with = lo; step = TOGETHER; }
    /** Turn the other one of the two off instead. */
    void swap() { if (step == TOGETHER) std::swap(bad, with); }
};
inline fs::path huntFile() { return HOME() / L"find-mod.json"; }
inline void saveHunt(const Hunt& h) {
    std::error_code e; if (!h) { fs::remove(huntFile(), e); return; } J j = J::obj(), l = J::arr(); for (auto& m : h.all) { J x = J::obj(), n = J::arr(); for (int k : m.needs) n.a.push_back(k); x["file"] = m.file; x["name"] = m.label; x["needs"] = n; l.a.push_back(x); }
    j["version"] = VERS[h.v].id; j["key"] = h.key; j["mods"] = h.dir; j["step"] = h.step; j["lo"] = h.lo; j["hi"] = h.hi; j["bad"] = h.bad; j["with"] = h.with; j["tries"] = h.tries; j["played"] = h.played; j["list"] = l; spit(huntFile(), j.dump());
}
inline bool plainName(const string& s) { return !s.empty() && s.size() < 240 && s.find_first_of("/\\:*?\"<>|") == string::npos && s.find("..") == string::npos; }
inline Hunt loadHunt() {
    Hunt h; J j = J::tryParse(slurp(huntFile())); if (!j) return h; for (auto& x : j.at("list").a) { Hunt::One o{x.at("file").s, x.at("name").s, {}}; for (auto& n : x.at("needs").a) if (n.num(-1) >= 0 && n.num() < (int)h.all.size()) o.needs.push_back(n.num()); if (!plainName(o.file) || !ends(low(o.file), ".jar")) return {}; h.all.push_back(o); }
    for (int i = 0; i < 3; i++) if (j.at("version").s == VERS[i].id) h.v = i; h.key = j.at("key").s; h.dir = j.at("mods").s; h.lo = j.at("lo").num(); h.hi = j.at("hi").num(); h.bad = j.at("bad").num(-1); h.with = j.at("with").num(-1); h.tries = j.at("tries").num(); h.played = j.at("played").b; h.step = j.at("step").num(); int n = h.size();
    bool fine = n && !h.dir.empty() && h.step > 0 && h.step <= Hunt::NOT_MODS && h.lo >= 0 && h.lo <= h.hi && h.hi <= n && h.bad >= -1 && h.bad < n && h.with >= -1 && h.with < n && !((h.step == Hunt::ALONE || h.step == Hunt::PAIR || h.step == Hunt::FOUND || h.step == Hunt::TOGETHER) && h.bad < 0) && !(h.step == Hunt::TOGETHER && h.with < 0); return fine ? h : Hunt{};
}
/** Is the mods folder how this step wants it? */
inline bool huntReady(const Hunt& h) { fs::path d = W(h.dir); auto on = h.now(); for (int i = 0; i < h.size(); i++) if (!has(d / W(h.all[i].file + (on[i] ? "" : ".disabled"))) || has(d / W(h.all[i].file + (on[i] ? ".disabled" : "")))) return false; return true; }
/** Turns mods on and off for this step. When one can't be changed, the others go back too. A mod that was taken away is skipped. */
inline void huntApply(const Hunt& h) {
    fs::path d = W(h.dir); mustBeClosed(d); auto on = h.now(); vector<std::pair<fs::path, fs::path>> did; for (int i = 0; i < h.size(); i++) { fs::path a = d / W(h.all[i].file), b = d / W(h.all[i].file + ".disabled"), from = on[i] ? b : a, to = on[i] ? a : b; if (has(to) || !has(from)) continue; if (!MoveFileExW(from.c_str(), to.c_str(), 0)) { for (auto& p : did) MoveFileExW(p.second.c_str(), p.first.c_str(), 0); throw Oops("Couldn't change " + h.all[i].label + ". Is the game still open?"); } did.push_back({from, to}); }
}
inline Hunt startHunt(int v, const fs::path& mods, const string& key) {
    Hunt h; h.v = v; h.key = key; h.dir = U(mods.wstring()); mustBeClosed(mods); struct Raw { Mod m; Card c; }; vector<Raw> l; for (auto& m : listMods(mods)) if (m.on && !m.locked) l.push_back({m, cardOf(mods / W(m.file))}); if (l.empty()) throw Oops("You have no mods of your own turned on, so it isn't a mod you added.");
    std::map<string, int> who; for (int i = 0; i < (int)l.size(); i++) { for (auto& p : l[i].c.has) who.emplace(low(p.first), i); } for (int i = 0; i < (int)l.size(); i++) if (!l[i].c.id.empty()) who[low(l[i].c.id)] = i;
    vector<int> at(l.size(), -1); vector<char> seen(l.size()); std::function<void(int)> put = [&](int i) { if (seen[i]) return; seen[i] = 1; vector<int> n; for (auto& d : l[i].c.needs) { auto w = who.find(low(d.first)); if (w == who.end() || w->second == i) continue; put(w->second); if (at[w->second] >= 0) n.push_back(at[w->second]); } at[i] = h.size(); h.all.push_back({l[i].m.file, l[i].m.label, n}); };
    for (int i = 0; i < (int)l.size(); i++) put(i); h.begin(); huntApply(h); saveHunt(h); logLine("looking for the bad mod, " + std::to_string(h.size()) + " mods"); return h;
}
/** Everything back on, how it was before the search. */
inline void stopHunt(Hunt& h) { if (!h) return; Hunt b = h; b.step = Hunt::NOT_MODS; if (isDir(W(h.dir))) huntApply(b); h = {}; saveHunt(h); logLine("stopped looking for the bad mod"); }
/** What happened this time. Gives back the next step, already set up. */
inline void huntTell(Hunt& h, bool crashed) { Hunt n = h; n.told(crashed); huntApply(n); h = n; saveHunt(h); logLine(string("bad mod search: ") + (crashed ? "it crashed" : "it worked") + ", try " + std::to_string(h.tries) + (h.done() ? h.step == Hunt::NOT_MODS ? ", not the mods" : ", found " + h.all[h.bad].label : ", " + std::to_string(h.hi - h.lo) + " left")); }
