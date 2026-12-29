// The Cape page's lists, and putting a cape in the game. Only you see these: the game shows the picture on your own screen.
#pragma once
#include "game.hpp"

/** key: "my:<file>" your own picture, "oc:<name>" one of OpenClient's moving capes, "mc:<file>" a Minecraft cape. */
struct Cape { string key, name; fs::path file; };
inline fs::path capeDir() { return HOME() / L"capes"; }
inline bool capePicture(const string& f) { string l = low(f); return ends(l, ".png") || ends(l, ".jpg") || ends(l, ".jpeg") || ends(l, ".gif"); }
inline string stem(const string& f) { return f.substr(0, f.rfind('.')); }

/** Every game folder with OpenClient in it. */
inline vector<fs::path> clientDirs(const vector<Target>& ts) {
    vector<fs::path> g; for (int v = 0; v < 3; v++) g.push_back(HOME() / L"games" / W(VERS[v].id)); for (auto& t : ts) if (t.direct()) for (auto& i : ls(t.inst)) for (auto d : {L".minecraft", L"minecraft"}) if (isDir(i / d / L"openclient")) g.push_back(i / d); if (isDir(env(L"APPDATA") / L".minecraft/openclient")) g.push_back(env(L"APPDATA") / L".minecraft"); return g;
}

// ------------------------------------------------------------------ your own capes
/** Capes you took off the list. The pictures in your game folders are never touched. */
inline vector<string> goneCapes() { vector<string> r; for (auto& x : J::tryParse(slurp(capeDir() / L"gone.json")).a) r.push_back(x.s); return r; }
inline void saveGone(const vector<string>& l) { J a = J::arr(); for (auto& x : l) a.a.push_back(x); try { spit(capeDir() / L"gone.json", a.dump()); } catch (...) {} }
/** The ones added here, plus everything in "My capes" of every OpenClient on this PC. The same picture shows up once. */
inline vector<Cape> myCapes(const vector<fs::path>& games) {
    vector<fs::path> dirs{capeDir()}; for (auto& g : games) dirs.push_back(g / L"openclient/mycapes"); vector<Cape> r; vector<uint64_t> size; auto gone = goneCapes();
    for (auto& d : dirs) { auto l = ls(d); if (d == capeDir()) std::sort(l.begin(), l.end(), [](const fs::path& a, const fs::path& b) { return timeOf(a) > timeOf(b); }); for (auto& f : l) {
        string n = name(f); if (!capePicture(n) || isDir(f)) continue; uint64_t z = sizeOf(f); if (!z || z > (32u << 20)) continue; if (hasName(gone, n)) continue; bool twice = false, taken = false; for (size_t i = 0; i < r.size(); i++) { if (size[i] == z && slurp(r[i].file) == slurp(f)) twice = true; taken |= low(name(r[i].file)) == low(n); } if (twice) continue;
        r.push_back({"my:" + (taken ? U(d.parent_path().parent_path().parent_path().filename().wstring()) + "/" : "") + n, stem(n), f}); size.push_back(z); } }
    return r;
}
inline string cleanName(const string& s) { string n; for (char c : s) if (isalnum((unsigned char)c) || strchr(" ._()-", c)) n += c; while (!n.empty() && (n.back() == ' ' || n.back() == '.')) n.pop_back(); while (!n.empty() && (n[0] == ' ' || n[0] == '.')) n.erase(0, 1); return n.substr(0, 40); }
/** Keeps a picture in the launcher's cape list. Returns its file name. */
inline string keepCape(const string& bytes, const string& wanted, const string& end) {
    string base = cleanName(wanted); if (base.empty()) base = "My cape"; auto gone = goneCapes(); string n = base + end; for (int i = 2; has(capeDir() / W(n)) && slurp(capeDir() / W(n)) != bytes; i++) n = base + " " + std::to_string(i) + end; dropName(gone, n); saveGone(gone); spit(capeDir() / W(n), bytes); return n;
}

// ------------------------------------------------------------------ the capes inside OpenClient
static const char* MOVING[][2] = {{"galaxy", "Galaxy"}, {"fire", "Fire"}, {"sakura", "Sakura"}, {"lightning", "Lightning"}, {"frost", "Frost"}, {"void", "Void"}, {"emerald", "Emerald"}, {"holy", "Holy"}, {"bloodmoon", "Blood Moon"}, {"blackhole", "Black Hole"}, {"aurora", "Aurora"}, {"ocean", "Ocean"}};
static const char* CLASSIC[][2] = {{"The_Pan_Cape", "The Pan"}, {"Migrator_Cape", "Migrator"}, {"Vanilla_Cape", "Vanilla"}, {"Common_Cape_BE", "Common"}, {"Zombie_Horse_Cape", "Zombie Horse"}, {"Builder_Cape", "Builder"}, {"Crafter_Cape", "Crafter"}, {"Moonlight_Trail_Cape", "Moonlight Trail"}, {"Classic_Mojang_Cape", "Classic Mojang"}, {"Mojang_Cape", "Mojang"}, {"Mojang_Studios_Cape", "Mojang Studios"}, {"MINECON_2011_Cape", "MINECON 2011"}, {"MINECON_2012_Cape", "MINECON 2012"}, {"MINECON_2013_Cape", "MINECON 2013"}, {"MINECON_2015_Cape", "MINECON 2015"}, {"MINECON_2016_Cape", "MINECON 2016"}, {"Minecraft_Experience_Cape_JE", "MC Experience"}, {"Founder's_Cape", "Founder's"}, {"Cherry_Blossom_Cape_JE", "Cherry Blossom"}, {"Follower's_Cape_JE", "Follower's"}, {"Purple_Heart_Cape_JE", "Purple Heart"}, {"15th_Anniversary_Cape_JE", "15th Anniversary"}, {"MCC_15th_Year_Cape_JE", "MCC 15th Year"}, {"Mojang_Office_Cape_JE", "Mojang Office"}, {"Home_Cape_JE", "Home"}, {"Menace_Cape_JE", "Menace"}, {"Yearn_Cape_BE", "Yearn"}, {"Copper_Cape_JE", "Copper"}, {"Millionth_Customer_Cape", "Millionth Customer"}, {"DannyBstyle's_Cape", "dB"}, {"JulianClark's_Cape", "Snowman"}, {"Cheapsh0t's_Cape", "Cheapsh0t's"}, {"MrMessiah's_Cape", "Spade"}, {"Prismarine_Cape", "Prismarine"}, {"Turtle_Cape", "Turtle"}, {"Birthday_Cape", "Birthday"}, {"Valentine_Cape", "Valentine"}, {"OxeyeCape", "Oxeye"}, {"Scrolls_Champion_Cape", "Scrolls Champion"}, {"Cobalt_Cape", "Cobalt"}, {"Translator_Cape", "Translator"}, {"Moderator_Cape", "Moderator"}, {"Realms_MapMaker_Cape", "Realms MapMaker"}, {"Christmas_2010_Cape", "Christmas 2010"}, {"New_Years_2011_Cape", "New Year 2011"}};
struct BuiltIn { vector<Cape> moving, classic; std::map<string, string> bytes; };
/** They're read out of the OpenClient file that's already on this PC, so they don't have to be in this program too. */
inline BuiltIn builtIn(const vector<fs::path>& mods) {
    vector<fs::path> dirs = mods; dirs.push_back(HOME() / L"cache"); BuiltIn b; string v, mc;
    for (auto& d : dirs) for (auto& f : ls(d)) if (isOurs(name(f))) try {
        Zip z(f); BuiltIn n; for (auto& m : MOVING) { string s = z.read(string("assets/openclient/capes/oc_") + m[0] + ".jpg"); if (!s.empty()) n.moving.push_back({string("oc:") + m[0], m[1], {}}), n.bytes[n.moving.back().key] = s; }
        for (auto& c : CLASSIC) { string s = z.read(string("assets/openclient/capes/") + c[0] + ".png"); if (s.empty()) s = z.read(string("oc_capes/") + c[0] + ".png"); if (!s.empty()) n.classic.push_back({string("mc:") + c[0], c[1], {}}), n.bytes[n.classic.back().key] = s; }
        if (n.bytes.size() > b.bytes.size()) b = std::move(n); if (b.moving.size() == std::size(MOVING) && b.classic.size() == std::size(CLASSIC)) return b;
    } catch (const std::exception&) {}
    return b;
}

// ------------------------------------------------------------------ the capes your account really owns
/**
 * This launcher has no login, so it can't ask Mojang. OpenClient (3.2 or newer) writes the list down when the game starts, and it
 * changes your cape with the login the game already has. Everyone sees these.
 */
struct Owned { bool known = false; string active; vector<Cape> list; };   // keys: "real:<id>"
inline bool capeId(const string& s) { return s.size() >= 8 && s.size() <= 64 && s.find_first_not_of("0123456789abcdefABCDEF-") == string::npos; }
inline Owned ownedBy(const string& who, const vector<fs::path>& games) {
    Owned o; if (!goodName(who)) return o; int64_t best = 0; fs::path at; for (auto& g : games) { fs::path f = g / L"openclient/realcapes" / W(low(who) + ".json"); if (int64_t t = timeOf(f); t > best) best = t, at = f; } if (!best) return o; J j = J::tryParse(slurp(at)); if (low(j.at("name").s) != low(who)) return o; o.known = true; o.active = j.at("active").s;
    for (auto& c : j.at("capes").a) { string id = c.at("id").s; fs::path f = at.parent_path() / W(id + ".png"); if (capeId(id) && has(f)) o.list.push_back({"real:" + id, c.at("name").s, f}); } return o;
}
/** The real cape you want. cape empty = none. Every account has its own, so it never lands on the wrong one. */
struct RealWant { string id, cape, name, account; explicit operator bool() const { return !id.empty(); } };
inline fs::path realFileOf(const string& who) { return accFile(who, L".cape.json"); }
inline RealWant loadReal(const string& who) { if (!goodName(who)) return {}; J j = J::tryParse(slurp(realFileOf(who))); return {j.at("id").s, j.at("cape").s, j.at("name").s, who}; }
inline void saveReal(const string& who, const RealWant& w) { if (!goodName(who)) return; std::error_code e; if (!w) { fs::remove(realFileOf(who), e); return; } J j = J::obj(); j["id"] = w.id; j["cape"] = w.cape; j["name"] = w.name; spit(realFileOf(who), j.dump()); }
inline void leaveReal(const RealWant& w, const fs::path& game) { fs::path d = game / L"openclient/realcapes"; std::error_code e; if (!w) { fs::remove(d / L"wear.json", e); return; } fs::remove(d / L"worn.json", e); J j = J::obj(); j["id"] = w.id; j["cape"] = w.cape; j["account"] = w.account; spit(d / L"wear.json", j.dump()); }
/** What the game said: "" = nothing yet, "ok" = done, anything else = why not. */
inline string askReal(const RealWant& w, const vector<fs::path>& games) { string r; for (auto& g : games) { J j = J::tryParse(slurp(g / L"openclient/realcapes/worn.json")); if (w && j.at("id").s == w.id) { if (j.at("result").s == "ok") return "ok"; r = j.at("result").s; } } return r; }

// ------------------------------------------------------------------ wearing one
/** What goes in the game's folder. own: one of OpenClient's moving capes. Otherwise file (cape.png, cape_anim.png or cape_anim.gif) with bytes in it. */
struct Outfit { string key, own, file, bytes, keepAs, original; };   // key empty = no cape. keepAs: also goes in the game's "My capes"
inline fs::path pickFileC() { return capeDir() / L"wearing.json"; }
inline string sumOf(const string& b) { Hash h(false); h.add(b.data(), b.size()); return h.hex(); }
inline bool capeOff(const fs::path& game) { return ("\n" + slurp(game / L"config/openclient.properties")).find("\ncape.on=false") != string::npos; }
/** Turns OpenClient's Cape switch on. false: there are no settings yet (a brand new game), so it has to be done again later. */
inline bool capeOn(const fs::path& game) { fs::path f = game / L"config/openclient.properties"; string s = slurp(f); if (s.empty()) return false; size_t i = ("\n" + s).find("\ncape.on=false"); if (i != string::npos) s.replace(i, 13, "cape.on=true"), spit(f, s); return true; }
inline bool dressGame(const Outfit& o, const fs::path& game) {
    fs::path d = game / L"openclient"; std::error_code e; if (!o.keepAs.empty() && !has(d / L"mycapes" / W(o.keepAs))) spit(d / L"mycapes" / W(o.keepAs), o.original);
    for (auto f : {L"cape_own.txt", L"cape_anim.gif", L"cape_anim.png", L"cape.png"}) if (o.file.empty() || W(o.file) != f) fs::remove(d / f, e); if (!o.own.empty()) spit(d / L"cape_own.txt", "oc_" + o.own + ".moving"); else if (!o.file.empty()) spit(d / W(o.file), o.bytes);
    return o.key.empty() || capeOn(game);
}
/** Remembers what you picked here and which games have it already. */
struct Wearing { bool set = false; string key, sum; vector<string> done; };
inline Wearing loadWearing() { J j = J::tryParse(slurp(pickFileC())); Wearing w; if (!j) return w; w.set = true; w.key = j.at("key").s; w.sum = j.at("sum").s; for (auto& x : j.at("done").a) w.done.push_back(x.s); return w; }
inline void saveWearing(const Wearing& w) { J j = J::obj(); j["key"] = w.key; j["sum"] = w.sum; J a = J::arr(); for (auto& x : w.done) a.a.push_back(x); j["done"] = a; spit(pickFileC(), j.dump()); }
/** Which cape this game wears right now, also when you changed it in the game. "?" = one this launcher doesn't know. */
inline string wornIn(const fs::path& game) {
    fs::path o = game / L"openclient"; string own = slurp(o / L"cape_own.txt", 200); if (starts(own, "oc_")) return "oc:" + own.substr(3, own.find('.') - 3); Wearing w = loadWearing();
    for (auto f : {L"cape_anim.png", L"cape_anim.gif", L"cape.png"}) if (has(o / f)) return w.set && !w.key.empty() && sumOf(slurp(o / f)) == w.sum ? w.key : "?"; return "";
}
