// Mod Checker: looks at the mods right before the game starts, so a mod that can't work is found before the crash. It only reads files, nothing is changed by itself.
#pragma once
#include "game.hpp"

/** What one mod file says about itself. */
struct Card { string id, label, version; bool fabric = false, forge = false, newer = false, opti = false, bad = false; vector<string> mc; vector<std::pair<string, vector<string>>> needs, hates; std::map<string, string> has; };
/** One problem. off: the mods that can be turned off to fix it. want: a mod to look for. on: a mod you have that only has to be turned on. */
struct Trouble { enum { WRONG, TWICE, MISSING, CLASH, BROKEN } kind; string what, tip; vector<Mod> off; string want; vector<Mod> on = {}; };

/** "1.2.3-beta.4+x" compared part by part, like Fabric does. -1, 0 or 1. ok turns false when it isn't a normal version number. */
inline int cmpVer(string a, string b, bool& ok) {
    auto cut = [&](string& s, string& pre) { s = s.substr(0, s.find('+')); size_t d = s.find('-'); pre = d == string::npos ? "\x01" : s.substr(d + 1); s = s.substr(0, d); if (!digits(s)) ok = false; }; string pa, pb; cut(a, pa); cut(b, pb); if (!ok) return 0;
    auto x = split(a, '.'), y = split(b, '.'); for (size_t i = 0; i < std::max(x.size(), y.size()); i++) { long p = i < x.size() ? atol(x[i].c_str()) : 0, q = i < y.size() ? atol(y[i].c_str()) : 0; if (p != q) return p < q ? -1 : 1; }
    if (pa == pb) return 0; if (pa == "\x01") return 1; if (pb == "\x01") return -1; if (pa.empty() || pb.empty()) return pa.empty() ? -1 : 1; auto u = split(pa, '.'), v = split(pb, '.');
    for (size_t i = 0; i < std::max(u.size(), v.size()); i++) { if (i >= u.size()) return -1; if (i >= v.size()) return 1; bool n = !u[i].empty() && u[i].find_first_not_of("0123456789") == string::npos, m = !v[i].empty() && v[i].find_first_not_of("0123456789") == string::npos; if (n && m) { long p = atol(u[i].c_str()), q = atol(v[i].c_str()); if (p != q) return p < q ? -1 : 1; } else if (n != m) return n ? -1 : 1; else if (u[i] != v[i]) return u[i] < v[i] ? -1 : 1; } return 0;
}
/** Does this version fit ">=1.2 <2", "~1.21.11", "1.21.x"...? 1 = yes, 0 = no, -1 = can't tell. */
inline int fits(const string& have, const string& rule) {
    int all = 1; for (string p : split(rule, ' ')) {
        if (p.empty() || p == "*") continue; string op; while (!p.empty() && strchr("<>=~^", p[0])) op += p[0], p.erase(0, 1); if (p.empty()) return -1; bool ok = true; string x = low(p); size_t star = x.find_first_of("x*"); 
        if (star != string::npos && star && x[star - 1] == '.' && star + 1 >= x.size()) { string base = x.substr(0, star - 1); while (base.size() > 2 && (ends(base, ".x") || ends(base, ".*"))) base.resize(base.size() - 2); if (!op.empty() && op != "=") return -1; auto h = split(have.substr(0, have.find_first_of("-+")), '.'), b = split(base, '.'); bool in = true; for (size_t i = 0; i < b.size(); i++) { if (b[i].empty() || b[i].find_first_not_of("0123456789") != string::npos) return -1; in &= (i < h.size() ? atol(h[i].c_str()) : 0) == atol(b[i].c_str()); } if (!in) all = 0; continue; }
        bool hv = false; if (star != string::npos && star == 0) continue; (void)hv; int c = cmpVer(have, p, ok); if (!ok) { if (have == p && (op.empty() || op == "=")) continue; return -1; }
        bool in; if (op.empty() || op == "=") in = c == 0; else if (op == ">=") in = c >= 0; else if (op == "<=") in = c <= 0; else if (op == ">") in = c > 0; else if (op == "<") in = c < 0; else if (op == "~" || op == "^") { auto h = split(have.substr(0, have.find_first_of("-+")), '.'), b = split(p.substr(0, p.find_first_of("-+")), '.'); auto n = [](const vector<string>& v, size_t i) { return i < v.size() ? atol(v[i].c_str()) : 0L; }; in = c >= 0 && n(h, 0) == n(b, 0) && (op == "^" || n(h, 1) == n(b, 1)); } else return -1;
        if (!in) all = 0;
    } return all;
}
/** One of the rules is enough. */
inline int fitsAny(const string& have, const vector<string>& rules) { int r = rules.empty() ? 1 : 0; for (auto& x : rules) { int k = fits(have, x); if (k == 1) return 1; if (k < 0) r = -1; } return r; }

inline vector<std::pair<string, vector<string>>> rulesOf(const J& j) { vector<std::pair<string, vector<string>>> r; for (auto& p : j.o) { vector<string> v; if (p.second.t == J::STR) v.push_back(p.second.s); for (auto& x : p.second.a) v.push_back(x.s); r.push_back({p.first, v}); } return r; }
inline void innerMods(const Zip& z, Card& c, int deep) {   // the smaller mods packed into a mod
    string t = z.read("fabric.mod.json"); for (char& k : t) if (k == '\r' || k == '\n' || k == '\t') k = ' '; J a = J::tryParse(t); if (!a) return; string id = a.at("id").s, ver = a.at("version").s; auto put = [&](const string& n) { if (n.empty()) return; auto i = c.has.find(n); bool ok = true; if (i == c.has.end() || cmpVer(i->second, ver, ok) < 0) c.has[n] = ver; }; put(id); for (auto& p : a.at("provides").a) put(p.s);
    if (!deep) { c.id = id; c.label = a.at("name").s.empty() ? id : a.at("name").s; c.version = ver; c.needs = rulesOf(a.at("depends")); c.hates = rulesOf(a.at("breaks")); } if (deep < 3) for (auto& n : a.at("jars").a) try { string b = z.read(n.at("file").s); if (!b.empty()) innerMods(Zip(std::move(b), true), c, deep + 1); } catch (const std::exception&) {}
}
inline Card cardOf(const fs::path& f) {
    Card c; try {
        Zip z(f); Peek p = peekIn(z); c.fabric = p.fabric; c.forge = p.forge; c.newer = p.newer; c.opti = p.opti; c.label = p.label; c.version = p.version; if (p.fabric) innerMods(z, c, 0);
        if (z.hasFile("mcmod.info")) { string t = z.read("mcmod.info"); for (char& k : t) if (k == '\r' || k == '\n' || k == '\t') k = ' '; J b = J::tryParse(t); const J& l = b.t == J::ARR ? b : b.at("modList"); if (!l.a.empty()) { if (c.id.empty()) c.id = l.a[0].at("modid").s; string m = l.a[0].at("mcversion").s; if (digits(m)) c.mc.push_back(m); } } if (c.opti && c.id.empty()) c.id = "optifine";
    } catch (const std::exception&) { c.bad = true; } return c;
}
/** Everything that would go wrong with the mods that are on. mc: the exact Minecraft version. Empty = all good. */
inline vector<Trouble> checkAll(int v, const string& mc, const fs::path& mods) {
    static std::map<string, Card> seen; static std::mutex lock; vector<std::pair<Mod, Card>> l; bool api = false; const bool forge = VERS[v].forge;
    for (auto& m : listMods(mods)) if (m.on) { if (isOurs(m.file)) continue; fs::path f = mods / W(m.file); string k = m.file + " " + std::to_string(sizeOf(f)) + " " + std::to_string(timeOf(f)); Card c; { std::lock_guard<std::mutex> g(lock); auto i = seen.find(k); if (i == seen.end()) i = seen.emplace(k, cardOf(f)).first; c = i->second; } api |= isApi(m.file); l.push_back({m, c}); }
    vector<Trouble> r; std::map<string, string> there{{"minecraft", mc}, {"java", std::to_string(VERS[v].java)}, {"fabricloader", LOADER}, {"fabric-loader", LOADER}, {"openclient", "999"}, {"mixinextras", "999"}}; std::map<string, vector<size_t>> by; vector<bool> dead(l.size());
    for (size_t i = 0; i < l.size(); i++) {
        auto& [m, c] = l[i]; if (m.locked) { for (auto& p : c.has) there[p.first] = p.second; continue; } string n = m.label, ver = VERS[v].id; auto wrong = [&](const string& what, const string& tip, int kind = Trouble::WRONG) { r.push_back({(decltype(Trouble::kind))kind, what, tip, {m}, ""}); dead[i] = true; };
        if (c.bad) wrong(n + " is a broken file", "Download it again, or turn it off.", Trouble::BROKEN);
        else if (!forge && !c.fabric) wrong(n + " won't work on " + ver, c.opti ? "OptiFine isn't made for this version. Use Sodium and Iris instead." : "It isn't a Fabric mod. Get the Fabric version of it.");
        else if (forge && ((c.fabric && !c.forge) || c.newer)) wrong(n + " won't work on 1.8.9", "It's made for newer Minecraft.");
        else if (forge && !c.mc.empty() && !starts(c.mc[0], "1.8")) wrong(n + " won't work on 1.8.9", "It's made for Minecraft " + c.mc[0] + ".");
        else if (!forge) for (auto& d : c.needs) if (d.first == "minecraft" && fitsAny(mc, d.second) == 0) { wrong(n + " won't work on " + mc, "It's made for another Minecraft version. Get the one for " + mc + "."); break; }
        if (!dead[i] && !c.id.empty()) by[low(c.id)].push_back(i); if (!dead[i]) for (auto& p : c.has) { bool ok = true; auto k = there.find(p.first); if (k == there.end() || cmpVer(k->second, p.second, ok) < 0) there[p.first] = p.second; }
    }
    for (auto& [id, w] : by) if (w.size() > 1) {   // the newest one stays
        size_t best = w[0]; for (size_t i : w) { bool ok = true; int c = cmpVer(l[best].second.version, l[i].second.version, ok); if (ok ? c < 0 : timeOf(mods / W(l[i].first.file)) > timeOf(mods / W(l[best].first.file))) best = i; } Trouble t{Trouble::TWICE, l[best].first.label + " is in there " + (w.size() == 2 ? "twice" : std::to_string(w.size()) + " times"), "Keep the newest one, " + tidy(l[best].first.file) + ".", {}, ""}; for (size_t i : w) if (i != best) t.off.push_back(l[i].first), dead[i] = true; r.push_back(t);
    }
    if (!forge) for (size_t i = 0; i < l.size(); i++) { if (dead[i] || l[i].first.locked) continue; const Mod& m = l[i].first; const Card& c = l[i].second;
        for (auto& d : c.needs) { if (d.first == "minecraft" || d.first == "java" || (!api && starts(d.first, "fabric"))) continue; auto h = there.find(d.first); string dn = d.first; for (auto& q : l) if (q.second.id == d.first) dn = q.first.label;
            if (h == there.end()) { string off; Mod have; for (auto& q : listMods(mods)) if (!q.on && (low(q.label) == low(d.first) || low(cardOf(mods / W(q.file)).id) == low(d.first))) off = q.label, have = q; Trouble t{Trouble::MISSING, m.label + " needs another mod: " + (off.empty() ? d.first : off), off.empty() ? "Find it and add it, or turn " + m.label + " off." : "You have it, but it's turned off.", {m}, off.empty() ? d.first : ""}; if (!off.empty()) t.on.push_back(have); r.push_back(t); }
            else if (h->second != "999" && fitsAny(h->second, d.second) == 0) r.push_back({Trouble::MISSING, m.label + " needs " + (d.first == "fabricloader" ? "a newer Fabric" : "another version of " + dn), "You have " + h->second + ". Update both, or turn " + m.label + " off.", {m}, ""}); }
        for (auto& d : c.hates) for (size_t k = 0; k < l.size(); k++) if (k != i && !dead[k] && l[k].second.id == d.first && !d.second.empty() && fitsAny(l[k].second.version, d.second) == 1) { Trouble t{Trouble::CLASH, m.label + " and " + l[k].first.label + " don't work together", "Turn " + m.label + " off here, or update both of them.", {m}, ""}; if (!l[k].first.locked) t.off.push_back(l[k].first); r.push_back(t); } }
    return r;
}
/** The same problems as last time give the same text, so "Play anyway" only has to be pressed once. */
inline string troubleId(const vector<Trouble>& l) { string s; for (auto& t : l) s += t.what + "|"; uint64_t h = 1469598103934665603ull; for (unsigned char c : s) h = (h ^ c) * 1099511628211ull; char b[20]; snprintf(b, 20, "%016llx", (unsigned long long)h); return l.empty() ? "" : b; }
