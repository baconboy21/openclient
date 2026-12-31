// World backups: one normal zip file per backup, checked after it was written. Any zip program can open them.
#pragma once
#include "json.hpp"
#include "zip.hpp"
#include <ctime>
using Say = std::function<void(const string&, double)>;

inline bool isLink(const fs::path& p) { DWORD a = GetFileAttributesW(p.c_str()); return a != INVALID_FILE_ATTRIBUTES && (a & FILE_ATTRIBUTE_REPARSE_POINT); }
/** Everything inside a folder. Links to other places are not followed. */
template <class F> void walkAll(const fs::path& d, F f) { for (auto& p : ls(d)) { if (isLink(p)) f(p, true); else if (isDir(p)) walkAll(p, f), f(p, true); else f(p, false); } }

/** "2026-12-29 21.52.10", used in file names. */
inline string stamp() { SYSTEMTIME t; GetLocalTime(&t); char b[32]; snprintf(b, 32, "%04d-%02d-%02d %02d.%02d.%02d", t.wYear, t.wMonth, t.wDay, t.wHour, t.wMinute, t.wSecond); return b; }
inline bool isStamp(const string& s) { if (s.size() < 19) return false; for (int i = 0; i < 19; i++) { char want = "0000-00-00 00.00.00"[i]; if (want == '0' ? !isdigit((unsigned char)s[i]) : s[i] != want) return false; } return true; }
/** "2026-12-29 21.52.10" as "Dec 29, 9:52 PM" */
inline string friendly(const string& s) {
    if (!isStamp(s)) return s; static const char* M[] = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"}; int m = atoi(s.c_str() + 5), d = atoi(s.c_str() + 8), h = atoi(s.c_str() + 11); if (m < 1 || m > 12) return s;
    char b[48]; snprintf(b, 48, "%s %d, %d:%s %s", M[m - 1], d, h % 12 ? h % 12 : 12, s.substr(14, 2).c_str(), h < 12 ? "AM" : "PM"); return b;
}
inline string sizeText(uint64_t n) { char b[32]; if (n >= (1ull << 30)) snprintf(b, 32, "%.1f GB", n / 1073741824.); else if (n >= (1u << 20)) snprintf(b, 32, "%d MB", (int)(n >> 20)); else snprintf(b, 32, "%d KB", (int)((n + 1023) >> 10)); return b; }
/** A name that isn't taken yet: "World", "World (2)", "World (3)"... */
inline fs::path freeName(const fs::path& p) { fs::path q = p; for (int k = 2; has(q); k++) q = p.parent_path() / (p.filename().wstring() + L" (" + std::to_wstring(k) + L")"); return q; }

static int64_t pretendFree = -1;   // only the tests set this
inline void needSpace(const fs::path& where, uint64_t bytes) {
    std::error_code e; fs::create_directories(where, e); auto s = fs::space(where, e); uint64_t left = pretendFree >= 0 ? (uint64_t)pretendFree : e ? UINT64_MAX : s.available, want = bytes + (300ull << 20);
    if (left < want) throw Oops("There isn't enough free space on your disk. This needs " + sizeText(want) + ", and you have " + sizeText(left) + ".");
}
/** A running game keeps its mod files open, so nobody else can have them for themselves. */
inline bool inUse(const fs::path& mods) {
    for (auto& f : ls(mods)) { if (!ends(low(name(f)), ".jar")) continue; bool shut = false; for (int i = 0; i < 4 && !shut; i++) { HANDLE h = CreateFileW(f.c_str(), GENERIC_READ, 0, 0, OPEN_EXISTING, 0, 0); if (h != INVALID_HANDLE_VALUE) CloseHandle(h), shut = true; else if (GetLastError() != ERROR_SHARING_VIOLATION) shut = true; else Sleep(120); } if (!shut) return true; } return false;
}
inline void mustBeClosed(const fs::path& mods) { if (inUse(mods)) throw Oops("Close Minecraft first, then try again."); }

inline uint32_t crc32(uint32_t c, const void* p, size_t n) {
    static const auto T = [] { std::vector<uint32_t> t(256); for (uint32_t i = 0; i < 256; i++) { uint32_t x = i; for (int k = 0; k < 8; k++) x = x & 1 ? 0xEDB88320u ^ (x >> 1) : x >> 1; t[i] = x; } return t; }(); c = ~c; for (auto b = (const uint8_t*)p; n--; b++) c = T[(c ^ *b) & 255] ^ (c >> 8); return ~c;
}
/** Makes data smaller, piece by piece. Pieces that don't get smaller (most of a world is packed already) are kept as they are. */
struct Deflate {
    string out; uint32_t hold = 0; int have = 0; vector<int> head = vector<int>(1 << 15);
    void bits(uint32_t v, int n) { hold |= v << have; have += n; while (have >= 8) out += (char)hold, hold >>= 8, have -= 8; }
    void code(uint32_t v, int n) { uint32_t r = 0; for (int i = 0; i < n; i++) r = r << 1 | (v >> i & 1); bits(r, n); }   // these go in the other way around
    void sym(int s) { if (s < 144) code(0x30 + s, 8); else if (s < 256) code(0x190 + s - 144, 9); else if (s < 280) code(s - 256, 7); else code(0xC0 + s - 280, 8); }
    void piece(const uint8_t* p, size_t n) {
        static const uint16_t LB[] = {3,4,5,6,7,8,9,10,11,13,15,17,19,23,27,31,35,43,51,59,67,83,99,115,131,163,195,227,258}, DB[] = {1,2,3,4,5,7,9,13,17,25,33,49,65,97,129,193,257,385,513,769,1025,1537,2049,3073,4097,6145,8193,12289,16385,24577}; static const uint8_t LE[] = {0,0,0,0,0,0,0,0,1,1,1,1,2,2,2,2,3,3,3,3,4,4,4,4,5,5,5,5,0}, DE[] = {0,0,0,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,13};
        size_t was = out.size(); uint32_t h0 = hold; int k0 = have; std::fill(head.begin(), head.end(), -1); bits(0, 1); bits(1, 2);
        for (size_t i = 0; i < n;) {
            size_t len = 0, dist = 0; if (i + 4 <= n) { uint32_t v; memcpy(&v, p + i, 4); uint32_t h = v * 2654435761u >> 17; int at = head[h]; head[h] = (int)i; if (at >= 0 && i - at <= 32768 && !memcmp(p + at, p + i, 4)) { size_t most = std::min<size_t>(258, n - i); len = 4; while (len < most && p[at + len] == p[i + len]) len++; dist = i - at; } }
            if (!len) { sym(p[i++]); continue; } int a = 28; while (LB[a] > len) a--; int b = 29; while (DB[b] > dist) b--; sym(257 + a); bits((uint32_t)(len - LB[a]), LE[a]); code(b, 5); bits((uint32_t)(dist - DB[b]), DE[b]); i += len;
        }
        sym(256); if (out.size() - was < n) return; out.resize(was); hold = h0; have = k0;
        for (size_t i = 0; i < n; i += 65535) { size_t k = std::min<size_t>(65535, n - i); bits(0, 3); if (have) bits(0, 8 - have); uint16_t l[2] = {(uint16_t)k, (uint16_t)~k}; out.append((char*)l, 4); out.append((const char*)p + i, k); }
    }
    void end() { bits(1, 1); bits(1, 2); sym(256); if (have) bits(0, 8 - have); }
};
struct ZipItem { string name; uint32_t crc = 0; uint64_t size = 0, full = 0, at = 0; int how = 0; };
struct ZipOut {
    HANDLE f; uint64_t at = 0; vector<ZipItem> all; uint32_t when;
    explicit ZipOut(const fs::path& p) : f(CreateFileW(p.c_str(), GENERIC_WRITE, 0, 0, CREATE_ALWAYS, 0, 0)) { if (f == INVALID_HANDLE_VALUE) throw Oops("Couldn't save the backup."); SYSTEMTIME t; GetLocalTime(&t); when = (uint32_t)((t.wYear - 1980) << 9 | t.wMonth << 5 | t.wDay) << 16 | (uint32_t)(t.wHour << 11 | t.wMinute << 5 | t.wSecond / 2); }
    ~ZipOut() { shut(); } void shut() { if (f != INVALID_HANDLE_VALUE) CloseHandle(f), f = INVALID_HANDLE_VALUE; }
    void put(const void* p, size_t n) { auto b = (const char*)p; while (n) { DWORD k = 0; if (!WriteFile(f, b, (DWORD)std::min<size_t>(n, 1 << 26), &k, 0) || !k) throw Oops("Couldn't save the backup. Is the disk full?"); b += k; n -= k; at += k; } }
    static void u2(string& s, uint32_t v) { s += (char)v; s += (char)(v >> 8); } static void u4(string& s, uint32_t v) { u2(s, v & 65535); u2(s, v >> 16); } static void u8(string& s, uint64_t v) { u4(s, (uint32_t)v); u4(s, (uint32_t)(v >> 32)); }
    string local(const ZipItem& z) { string s; u4(s, 0x04034b50); u2(s, 20); u2(s, 0x800); u2(s, z.how); u4(s, when); u4(s, z.crc); u4(s, (uint32_t)z.size); u4(s, (uint32_t)z.full); u2(s, (uint32_t)z.name.size()); u2(s, 0); return s + z.name; }
    /** on: how many bytes were read. */
    void add(const fs::path& from, const string& as, const std::function<void(uint64_t)>& on) {
        HANDLE h = CreateFileW(from.c_str(), GENERIC_READ, FILE_SHARE_READ | FILE_SHARE_WRITE, 0, OPEN_EXISTING, FILE_FLAG_SEQUENTIAL_SCAN, 0); if (h == INVALID_HANDLE_VALUE) throw Oops("Couldn't read " + ::name(from) + ". Is Minecraft still open?"); struct Sh { HANDLE h; ~Sh() { CloseHandle(h); } } sh{h};
        LARGE_INTEGER n; GetFileSizeEx(h, &n); if ((uint64_t)n.QuadPart > 0xF0000000u) throw Oops(::name(from) + " is too big to back up."); ZipItem z; z.name = as; z.at = at; z.how = n.QuadPart && n.QuadPart < (128 << 20) ? 8 : 0; put(local(z).data(), local(z).size()); uint64_t start = at; Deflate d; vector<char> b(1 << 20); DWORD k;
        while (true) { if (gone_) throw Oops("Stopped"); if (!ReadFile(h, b.data(), (DWORD)b.size(), &k, 0)) throw Oops("Couldn't read " + ::name(from) + ". Is Minecraft still open?"); if (!k) break; z.crc = crc32(z.crc, b.data(), k); z.full += k; if (z.how) { d.piece((uint8_t*)b.data(), k); put(d.out.data(), d.out.size()); d.out.clear(); } else put(b.data(), k); on(k); }
        if (z.how) d.end(), put(d.out.data(), d.out.size()); z.size = at - start; uint64_t back = at; LARGE_INTEGER p; p.QuadPart = (LONGLONG)z.at; string l = local(z); SetFilePointerEx(f, p, 0, FILE_BEGIN); put(l.data(), l.size()); p.QuadPart = (LONGLONG)back; SetFilePointerEx(f, p, 0, FILE_BEGIN); at = back; all.push_back(z);
    }
    void finish() {
        uint64_t dir = at; for (auto& z : all) { bool far_ = z.at >= 0xFFFFFFFFu; string s; u4(s, 0x02014b50); u2(s, far_ ? 45 : 20); u2(s, far_ ? 45 : 20); u2(s, 0x800); u2(s, z.how); u4(s, when); u4(s, z.crc); u4(s, (uint32_t)z.size); u4(s, (uint32_t)z.full); u2(s, (uint32_t)z.name.size()); u2(s, far_ ? 12 : 0); u2(s, 0); u2(s, 0); u2(s, 0); u4(s, 0); u4(s, far_ ? 0xFFFFFFFFu : (uint32_t)z.at); s += z.name; if (far_) u2(s, 1), u2(s, 8), u8(s, z.at); put(s.data(), s.size()); }
        uint64_t n = at - dir, big = at; string s; if (dir >= 0xFFFFFFFFu || all.size() >= 65535) { u4(s, 0x06064b50); u8(s, 44); u2(s, 45); u2(s, 45); u4(s, 0); u4(s, 0); u8(s, all.size()); u8(s, all.size()); u8(s, n); u8(s, dir); u4(s, 0x07064b50); u4(s, 0); u8(s, big); u4(s, 1); }
        uint32_t c = (uint32_t)std::min<size_t>(65535, all.size()); u4(s, 0x06054b50); u2(s, 0); u2(s, 0); u2(s, c); u2(s, c); u4(s, (uint32_t)n); u4(s, (uint32_t)std::min<uint64_t>(0xFFFFFFFFu, dir)); u2(s, 0); put(s.data(), s.size()); FlushFileBuffers(f); shut();
    }
};
/** Reads our backups. Only one file of the zip is in memory at a time. */
struct ZipIn {
    HANDLE f; uint64_t len = 0; vector<ZipItem> all;
    static void bad() { throw Oops("That backup is broken."); }
    string get(uint64_t at, size_t n) { if (at > len || n > len - at) bad(); string s(n, 0); LARGE_INTEGER p; p.QuadPart = (LONGLONG)at; SetFilePointerEx(f, p, 0, FILE_BEGIN); size_t d = 0; DWORD k; while (d < n && ReadFile(f, s.data() + d, (DWORD)std::min<size_t>(n - d, 1 << 26), &k, 0) && k) d += k; if (d < n) bad(); return s; }
    static uint64_t num(const string& s, size_t at, int n) { if (at + n > s.size()) bad(); uint64_t v = 0; for (int i = n; i--;) v = v << 8 | (uint8_t)s[at + i]; return v; }
    explicit ZipIn(const fs::path& p) : f(CreateFileW(p.c_str(), GENERIC_READ, FILE_SHARE_READ, 0, OPEN_EXISTING, 0, 0)) {
        if (f == INVALID_HANDLE_VALUE) throw Oops("Couldn't open that backup."); LARGE_INTEGER n; GetFileSizeEx(f, &n); len = (uint64_t)n.QuadPart; if (len < 22) { CloseHandle(f); bad(); }
        try { string e = get(len - 22, 22); if (num(e, 0, 4) != 0x06054b50) bad(); uint64_t c = num(e, 10, 2), sz = num(e, 12, 4), at = num(e, 16, 4); if (len >= 42) { string l = get(len - 42, 20); if (num(l, 0, 4) == 0x07064b50) { string b = get(num(l, 8, 8), 56); if (num(b, 0, 4) != 0x06064b50) bad(); c = num(b, 32, 8), sz = num(b, 40, 8), at = num(b, 48, 8); } } string d = get(at, (size_t)sz); size_t i = 0;
            for (uint64_t k = 0; k < c; k++) { if (num(d, i, 4) != 0x02014b50) bad(); ZipItem z; z.how = (int)num(d, i + 10, 2); z.crc = (uint32_t)num(d, i + 16, 4); z.size = num(d, i + 20, 4); z.full = num(d, i + 24, 4); size_t a = (size_t)num(d, i + 28, 2), x = (size_t)num(d, i + 30, 2), m = (size_t)num(d, i + 32, 2); z.at = num(d, i + 42, 4); if (i + 46 + a + x > d.size()) bad(); z.name = d.substr(i + 46, a); if (z.at == 0xFFFFFFFFu) z.at = num(d, i + 46 + a + 4, 8); i += 46 + a + x + m; all.push_back(z); }
        } catch (...) { CloseHandle(f); throw; }
    }
    ~ZipIn() { CloseHandle(f); } ZipIn(const ZipIn&) = delete;
    /** One file, checked against its sum. to = nullptr only checks it. */
    void take(const ZipItem& z, const fs::path* to) {
        string l = get(z.at, 30); if (num(l, 0, 4) != 0x04034b50) bad(); uint64_t at = z.at + 30 + num(l, 26, 2) + num(l, 28, 2); HANDLE o = INVALID_HANDLE_VALUE; struct Sh { HANDLE& h; ~Sh() { if (h != INVALID_HANDLE_VALUE) CloseHandle(h); } } sh{o};
        if (to) { std::error_code e; fs::create_directories(to->parent_path(), e); o = CreateFileW(to->c_str(), GENERIC_WRITE, 0, 0, CREATE_ALWAYS, 0, 0); if (o == INVALID_HANDLE_VALUE) throw Oops("Couldn't write " + ::name(*to) + "."); }
        uint32_t c = 0; uint64_t n = 0; auto give = [&](const string& s) { if (gone_) throw Oops("Stopped"); c = crc32(c, s.data(), s.size()); n += s.size(); if (o != INVALID_HANDLE_VALUE) for (size_t d = 0; d < s.size();) { DWORD k = 0; if (!WriteFile(o, s.data() + d, (DWORD)(s.size() - d), &k, 0) || !k) throw Oops("Couldn't write that world. Is the disk full?"); d += k; } };
        if (z.how == 0) for (uint64_t d = 0; d < z.size;) { size_t k = (size_t)std::min<uint64_t>(1 << 22, z.size - d); give(get(at + d, k)); d += k; } else if (z.how == 8 && z.full < (1u << 28)) { string p = get(at, (size_t)z.size); try { give(Zip::inflate((const uint8_t*)p.data(), p.size(), (size_t)z.full)); } catch (const Oops&) { throw; } catch (const std::exception&) { bad(); } } else bad(); if (c != z.crc || n != z.full) bad();
    }
};
/** Names in a zip may never point outside of the world. */
inline bool safeInside(const string& n) { if (n.empty() || n[0] == '/' || n.find_first_of("\\:*?\"<>|") != string::npos) return false; string t = "/" + n + "/"; return t.find("/../") == string::npos && t.find("/./") == string::npos && t.find("//") == string::npos; }

// ------------------------------------------------------------------ the backups
inline fs::path backupRoot() { return HOME() / L"backups"; }
static const int KEEP = 5;
struct Backup { fs::path file; string when, why; vector<string> worlds; uint64_t size = 0; };
inline vector<fs::path> backupFiles(const fs::path& dir) { vector<fs::path> r; for (auto& f : ls(dir)) if (isStamp(name(f)) && ends(low(name(f)), ".zip")) r.push_back(f); std::sort(r.rbegin(), r.rend()); return r; }   // newest first
inline vector<Backup> listBackups(const string& key) {
    vector<Backup> r; for (auto& f : backupFiles(backupRoot() / W(key))) { Backup b; b.file = f; string n = name(f); b.when = n.substr(0, 19); size_t a = n.find('('), e = n.rfind(')'); if (a != string::npos && e != string::npos && e > a) b.why = n.substr(a + 1, e - a - 1); b.size = sizeOf(f); try { ZipIn z(f); for (auto& i : z.all) { string w = i.name.substr(0, i.name.find('/')); if (std::find(b.worlds.begin(), b.worlds.end(), w) == b.worlds.end()) b.worlds.push_back(w); } } catch (const std::exception&) { b.why = "broken"; } r.push_back(b); } return r;
}
inline vector<fs::path> worldsIn(const fs::path& game) { vector<fs::path> r; for (auto& w : ls(game / L"saves")) if (!isLink(w) && has(w / L"level.dat") && w.filename() != L"openclient-putting-back") r.push_back(w); return r; }
/** Saves all worlds of a game. The new backup is checked before the oldest one goes. Gives back nothing if there are no worlds. */
inline fs::path backUp(const fs::path& game, const string& key, const string& why, const Say& say) {
    auto worlds = worldsIn(game); if (worlds.empty()) return {}; mustBeClosed(game / L"mods"); struct One { fs::path f; string as; }; vector<One> l; uint64_t all = 0;
    for (auto& w : worlds) walkAll(w, [&](const fs::path& p, bool dir) { if (dir || p.filename() == L"session.lock") return; string rel = U(p.lexically_relative(w.parent_path()).generic_wstring()); l.push_back({p, rel}); all += sizeOf(p); });
    fs::path dir = backupRoot() / W(key); std::error_code e; for (auto& f : ls(dir)) if (ends(name(f), ".zip.part")) fs::remove(f, e); needSpace(dir, all); fs::path to = dir / W(stamp() + " (" + why + ").zip"); for (int k = 2; has(to); k++) to = dir / W(stamp() + " (" + why + " " + std::to_string(k) + ").zip"); fs::path part = to; part += L".part";
    try {
        uint64_t done = 0; double last = -1; { ZipOut z(part); for (auto& o : l) z.add(o.f, o.as, [&](uint64_t n) { done += n; double p = all ? std::min(1., (double)done / all) * .8 : .8; if (p - last > .01) say("Backing up your worlds", last = p); }); z.finish(); }
        ZipIn z(part); if (z.all.size() != l.size()) throw Oops("The backup didn't come out right."); done = 0; for (auto& i : z.all) { z.take(i, nullptr); done += i.full; double p = .8 + (all ? std::min(1., (double)done / all) * .2 : .2); if (p - last > .01) say("Checking the backup", last = p); }
    } catch (...) { fs::remove(part, e); throw; }
    if (!MoveFileExW(part.c_str(), to.c_str(), 0)) { fs::remove(part, e); throw Oops("Couldn't save the backup."); } auto old = backupFiles(dir); for (size_t i = KEEP; i < old.size(); i++) fs::remove(old[i], e); logLine("backed up " + std::to_string(worlds.size()) + " worlds"); return to;
}
/** Puts one world back. The world that's there now stays: the old one goes next to it under its own name. */
inline string putBack(const Backup& b, const string& world, const fs::path& game, const Say& say) {
    if (!safeInside(world) || world.find('/') != string::npos) throw Oops("That backup is broken."); mustBeClosed(game / L"mods"); ZipIn z(b.file); uint64_t all = 0, done = 0; for (auto& i : z.all) if (starts(i.name, world + "/")) { if (!safeInside(i.name)) throw Oops("That backup is broken."); all += i.full; } if (!all) throw Oops("That world isn't in this backup.");
    fs::path saves = game / L"saves", tmp = saves / L"openclient-putting-back", to = saves / W(world); needSpace(saves, all); std::error_code e; fs::remove_all(tmp, e); double last = -1;
    try { for (auto& i : z.all) if (starts(i.name, world + "/")) { fs::path t = tmp / W(i.name.substr(world.size() + 1)); z.take(i, &t); done += i.full; double p = (double)done / all; if (p - last > .01) say("Putting it back", last = p); } } catch (...) { fs::remove_all(tmp, e); throw; }
    if (has(to)) to = freeName(saves / W(world + " (from " + b.when.substr(0, 16) + ")")); if (!MoveFileExW(tmp.c_str(), to.c_str(), 0)) { fs::remove_all(tmp, e); throw Oops("Couldn't put that world back. Is Minecraft still open?"); } logLine("put a world back from a backup"); return name(to);
}
