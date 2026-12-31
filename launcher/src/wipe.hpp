// Uninstalling: either only the launcher, or everything OpenClient ever put on this PC. Nothing is deleted before you confirmed it.
#pragma once
#include "mc.hpp"
#include "more.hpp"
#include "capes.hpp"
#include "backup.hpp"
#include <shobjidl.h>

struct Wipe {
    vector<fs::path> dirs, files, profiles, links, worlds, shots, backups; int accounts = 0, mods = 0, instances = 0; uint64_t bytes = 0; bool multi = false, official = false; fs::path exe;
};
/** Deletes a folder for good. A link in it is only taken away itself, never what it points to. Gives back how many things couldn't be deleted. */
inline int wipeDir(const fs::path& d) {
    int bad = 0; auto one = [&](const fs::path& p, bool dir) { SetFileAttributesW(p.c_str(), FILE_ATTRIBUTE_NORMAL); if (!(dir ? RemoveDirectoryW(p.c_str()) : DeleteFileW(p.c_str())) && (!isDir(p) || !DeleteFileW(p.c_str()))) bad += has(p); };
    if (isLink(d)) { one(d, true); return bad; } walkAll(d, one); one(d, true); return bad;
}
/** Where a shortcut goes. */
inline fs::path linkTarget(const fs::path& l) {
    fs::path r; IShellLinkW* s = 0; if (SUCCEEDED(CoCreateInstance(CLSID_ShellLink, 0, CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&s)))) { IPersistFile* f = 0; if (SUCCEEDED(s->QueryInterface(IID_PPV_ARGS(&f)))) { wchar_t b[2048] = {}; if (SUCCEEDED(f->Load(l.c_str(), STGM_READ)) && SUCCEEDED(s->GetPath(b, 2048, 0, SLGP_RAWPATH))) r = b; f->Release(); } s->Release(); } return r;
}
inline fs::path known_(REFKNOWNFOLDERID id) { wchar_t* p = 0; fs::path r; if (SUCCEEDED(SHGetKnownFolderPath(id, 0, 0, &p))) r = p; CoTaskMemFree(p); return r; }
#ifdef OC_DEV
/** Test builds can only ever see a pretend PC inside a folder called "atest". */
inline bool pretend(const fs::path& p) { return low(U(p.wstring())).find("\\atest\\") != string::npos; }
inline fs::path desktop_() { return HOME().parent_path() / L"Desktop"; }
inline vector<fs::path> linkFolders() { return {desktop_()}; }
#else
inline fs::path desktop_() { return known_(FOLDERID_Desktop); }
inline vector<fs::path> linkFolders() { return {known_(FOLDERID_Desktop), known_(FOLDERID_Programs), known_(FOLDERID_Startup), env(L"APPDATA") / L"Microsoft/Internet Explorer/Quick Launch/User Pinned/TaskBar", env(L"APPDATA") / L"Microsoft/Internet Explorer/Quick Launch/User Pinned/StartMenu"}; }
#endif
/** Shortcuts to this program, and to older ones of it. */
inline bool ourTarget(const fs::path& t, const fs::path& exe) { string n = low(name(t)); return !t.empty() && (low(U(t.wstring())) == low(U(exe.wstring())) || (starts(n, "openclient-launcher-") && ends(n, ".exe"))); }
/** Finds everything. Only looks, changes nothing. */
inline Wipe findAll(const vector<Target>& ts, const fs::path& exe, const vector<fs::path>& linkDirs) {
#ifdef OC_DEV
    if (!pretend(HOME()) || !pretend(exe)) throw Oops("Test builds only delete pretend files.");
#endif
    Wipe w; w.exe = exe; auto game = [&](const fs::path& g) { for (auto& s : ls(g / L"saves")) if (has(s / L"level.dat")) w.worlds.push_back(s); for (auto& s : ls(g / L"screenshots")) if (!isDir(s)) w.shots.push_back(s); for (auto& m : listMods(g / L"mods")) if (!m.locked) w.mods++; };
    if (isDir(HOME())) { w.dirs.push_back(HOME()); for (int v = 0; v < 3; v++) game(HOME() / L"games" / W(VERS[v].id)); for (auto& k : ls(backupRoot())) if (isDir(k) && !isLink(k)) for (auto& b : backupFiles(k)) w.backups.push_back(b); } vector<fs::path> others{env(L"APPDATA") / L".minecraft"};
    for (auto& t : ts) if (t.kind == Target::MULTIMC || t.kind == Target::PRISM) for (auto& i : ls(t.inst)) {
#ifdef OC_DEV
        if (!pretend(i)) continue;
#endif
        if (!isDir(i) || isLink(i)) continue; bool ours = false; for (int v = 0; v < 3; v++) ours |= i.filename() == fs::path(folder(v)) && has(i / L"instance.cfg"); fs::path g = isDir(i / L"minecraft") ? i / L"minecraft" : i / L".minecraft"; if (ours) w.dirs.push_back(i), w.instances++, w.multi = true, game(g); else others.push_back(g);
    }
    for (auto& g : others) {   // somebody else's game: only our own files go, the rest stays
        if (isDir(g / L"openclient") && !isLink(g / L"openclient")) w.dirs.push_back(g / L"openclient"); for (auto& m : ls(g / L"mods")) { string n = name(m); if (ends(low(n), ".disabled")) n.resize(n.size() - 9); if (isOurs(n) || starts(low(n), "openclient-vulkan-")) w.files.push_back(m); } for (auto& c : ls(g / L"config")) if (starts(low(name(c)), "openclient") && !isDir(c)) w.files.push_back(c); }
    for (auto n : {L"launcher_profiles.json", L"launcher_profiles_microsoft_store.json"}) { fs::path f = env(L"APPDATA") / L".minecraft" / n, b = f; b += L".before-openclient"; J j = J::tryParse(slurp(f)); for (auto& p : j.at("profiles").o) if (starts(p.first, "openclient-")) { w.profiles.push_back(f); w.official = true; break; } if (has(b)) w.files.push_back(b); }
    fs::path old = exe; old += L".old"; if (has(old)) w.files.push_back(old); fs::path tt = fs::temp_directory_path() / L"openclient-test"; if (isDir(tt)) w.dirs.push_back(tt);
    for (auto& d : linkDirs) for (auto& l : ls(d)) if (ends(low(name(l)), ".lnk") && ourTarget(linkTarget(l), exe)) w.links.push_back(l);
    for (auto& d : w.dirs) if (!isLink(d)) walkAll(d, [&](const fs::path& p, bool dir) { if (!dir) w.bytes += sizeOf(p); }); for (auto& f : w.files) w.bytes += sizeOf(f); return w;
}
inline string count_(int n, const char* one, const char* more) { return std::to_string(n) + " " + (n == 1 ? one : more); }
inline string wipeText(const Wipe& w, int accounts) {
    vector<string> p; if (!w.worlds.empty()) p.push_back(count_((int)w.worlds.size(), "world", "worlds")); if (!w.backups.empty()) p.push_back(count_((int)w.backups.size(), "world backup", "world backups")); if (w.mods) p.push_back(count_(w.mods, "mod", "mods")); if (accounts) p.push_back(count_(accounts, "sign-in", "sign-ins")); char b[32]; double g = w.bytes / 1073741824.; if (g >= 1) snprintf(b, 32, "%.1f GB", g); else snprintf(b, 32, "%d MB", (int)(w.bytes >> 20)); p.push_back(b); string s; for (auto& x : p) s += (s.empty() ? "" : ", ") + x; return s;
}
/** Copies all worlds, screenshots and world backups in the list, then checks that every file really arrived. */
inline fs::path saveWorlds(const Wipe& w, const fs::path& desktop, const std::function<void(double)>& on) {
    if (w.worlds.empty() && w.shots.empty() && w.backups.empty()) return {}; fs::path to = desktop / L"OpenClient worlds"; for (int k = 2; has(to); k++) to = desktop / (L"OpenClient worlds (" + std::to_wstring(k) + L")"); struct One { fs::path a, b; uint64_t n; }; vector<One> l; uint64_t all = 0, done = 0; vector<fs::path> used; std::error_code e;
    auto fresh = [&](fs::path p) { fs::path q = p; for (int k = 2; std::find(used.begin(), used.end(), q) != used.end(); k++) q = p.parent_path() / (p.stem().wstring() + L" (" + std::to_wstring(k) + L")" + p.extension().wstring()); used.push_back(q); return q; };
    for (auto& s : w.worlds) { fs::path t = fresh(to / s.filename()); walkAll(s, [&](const fs::path& p, bool dir) { if (dir || p.filename() == L"session.lock") return; uint64_t n = sizeOf(p); all += n; l.push_back({p, t / p.lexically_relative(s), n}); }); } for (auto& s : w.shots) { uint64_t n = sizeOf(s); all += n; l.push_back({s, fresh(to / L"Screenshots" / s.filename()), n}); } for (auto& s : w.backups) { uint64_t n = sizeOf(s); all += n; l.push_back({s, fresh(to / L"World backups" / (s.parent_path().filename().wstring() + L" " + s.filename().wstring())), n}); }
    fs::create_directories(to, e); auto sp = fs::space(to, e); if (e || sp.available < all + (100ull << 20)) { fs::remove(to, e); throw Oops("There isn't enough space on your disk to save your worlds. Nothing was deleted."); }
    for (auto& o : l) { fs::create_directories(o.b.parent_path(), e); if (!CopyFileW(o.a.c_str(), o.b.c_str(), FALSE) || sizeOf(o.b) != o.n) throw Oops("Couldn't save " + name(o.a) + ". Nothing was deleted. Is Minecraft still open?"); done += o.n; on(all ? (double)done / all : 1); } return to;
}
/** A folder we're about to delete has to be one of ours. */
inline bool mayWipe(const fs::path& d) {
#ifdef OC_DEV
    if (!pretend(d)) return false;
#endif
    string n = low(name(d)); if (d == HOME()) return n == "openclient launcher"; string up = low(name(d.parent_path())); std::error_code e; if (n == "openclient-test") return fs::equivalent(d.parent_path(), fs::temp_directory_path(), e); if (n == "openclient") return up == ".minecraft" || up == "minecraft"; for (int v = 0; v < 3; v++) if (d.filename() == fs::path(folder(v))) return has(d / L"instance.cfg"); return false; }
/** Deletes everything in the list. First every folder gets another name: that only works when no program uses it, so it's all or nothing. */
inline int wipeAll(const Wipe& w, const std::function<void(double)>& on) {
    for (auto& d : w.dirs) if (!mayWipe(d)) throw Oops("This doesn't look right, so nothing was deleted: " + U(d.wstring())); if (w.multi && !running({"multimc.exe", "prismlauncher.exe"}).empty()) throw Oops("Close MultiMC or Prism first. Nothing was deleted yet."); if (w.official && !running({"minecraftlauncher.exe"}).empty()) throw Oops("Close the Minecraft Launcher first. Nothing was deleted yet.");
    vector<std::pair<fs::path, fs::path>> moved; for (auto& d : w.dirs) { fs::path t = d; t += L".removing"; for (int k = 2; has(t); k++) { t = d; t += L".removing" + std::to_wstring(k); } bool ok = false; for (int i = 0; i < (moved.empty() ? 40 : 12) && !(ok = MoveFileExW(d.c_str(), t.c_str(), 0)); i++) Sleep(150); if (ok) { moved.push_back({d, t}); continue; } /* our own downloads need a moment to stop */ for (auto& m : moved) MoveFileExW(m.second.c_str(), m.first.c_str(), 0); throw Oops("Something still uses OpenClient's files. Close Minecraft first. Nothing was deleted yet."); }
    int bad = 0; double n = 0, all = (double)moved.size() + 1; for (auto& m : moved) bad += wipeDir(m.second), on(++n / all); for (auto& f : w.files) { SetFileAttributesW(f.c_str(), FILE_ATTRIBUTE_NORMAL); if (!DeleteFileW(f.c_str())) bad += has(f); } for (auto& l : w.links) DeleteFileW(l.c_str());
    for (auto& f : w.profiles) { J j = J::tryParse(slurp(f)); if (!j) { bad++; continue; } auto& o = j["profiles"].o; o.erase(std::remove_if(o.begin(), o.end(), [](const std::pair<string, J>& p) { return starts(p.first, "openclient-"); }), o.end()); spit(f, j.dump()); } on(1); return bad;
}
/** The program can't delete itself while it runs, so Windows does it a moment after it closed. home: also anything that was written at the last second. */
inline void byeSelf(const fs::path& exe, bool home) {
    wstring x = exe.wstring(), h = HOME().wstring(); if (x.find(L'%') != wstring::npos || x.find(L'"') != wstring::npos) return; wchar_t sys[MAX_PATH]; GetSystemDirectoryW(sys, MAX_PATH); fs::path cmd = fs::path(sys) / L"cmd.exe";
    wstring c = L"\"" + cmd.wstring() + L"\" /d /v:off /c \"for /l %i in (1,1,30) do if exist \"" + x + L"\" (del /f /q \"" + x + L"\" & ping -n 2 127.0.0.1 >nul)"; if (home && h.find(L'%') == wstring::npos) c += L" & if exist \"" + h + L"\" rd /s /q \"" + h + L"\""; c += L"\"";
    STARTUPINFOW s{sizeof s}; PROCESS_INFORMATION p{}; if (CreateProcessW(cmd.c_str(), c.data(), 0, 0, FALSE, CREATE_NO_WINDOW, 0, sys, &s, &p)) CloseHandle(p.hThread), CloseHandle(p.hProcess);
}
