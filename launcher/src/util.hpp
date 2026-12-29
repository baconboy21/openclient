// Small helpers: text, files, processes, log.
#pragma once
#define UNICODE
#define _UNICODE
#define NOMINMAX
#define _WIN32_WINNT 0x0A00
#include <windows.h>
#include <shlobj.h>
#include <tlhelp32.h>
#include <string>
#include <vector>
#include <functional>
#include <filesystem>
#include <fstream>
#include <algorithm>
#include <mutex>
#include <thread>
#include <atomic>
#include <map>
#include <stdexcept>
#include <cstring>
#include <cstdint>
#include <cmath>
namespace fs = std::filesystem;
using std::string; using std::wstring; using std::vector;

inline wstring W(const string& s) { if (s.empty()) return L""; int n = MultiByteToWideChar(CP_UTF8, 0, s.data(), (int)s.size(), 0, 0); wstring w(n, 0); MultiByteToWideChar(CP_UTF8, 0, s.data(), (int)s.size(), w.data(), n); return w; }
inline string U(const wstring& w) { if (w.empty()) return ""; int n = WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), 0, 0, 0, 0); string s(n, 0); WideCharToMultiByte(CP_UTF8, 0, w.data(), (int)w.size(), s.data(), n, 0, 0); return s; }
inline string low(string s) { for (char& c : s) if (c >= 'A' && c <= 'Z') c += 32; return s; }
inline bool starts(const string& s, const string& p) { return s.compare(0, p.size(), p) == 0; }
inline bool ends(const string& s, const string& p) { return s.size() >= p.size() && s.compare(s.size() - p.size(), p.size(), p) == 0; }
struct Oops : std::runtime_error { using runtime_error::runtime_error; };   // its text is shown to the player

inline bool has(const fs::path& p) { std::error_code e; return fs::exists(p, e); }
inline bool isDir(const fs::path& p) { std::error_code e; return fs::is_directory(p, e); }
inline uint64_t sizeOf(const fs::path& p) { std::error_code e; auto n = fs::file_size(p, e); return e ? 0 : n; }
inline int64_t timeOf(const fs::path& p) { std::error_code e; auto t = fs::last_write_time(p, e); return e ? 0 : (int64_t)t.time_since_epoch().count(); }
inline string slurp(const fs::path& p, size_t max = SIZE_MAX) {
    HANDLE f = CreateFileW(p.c_str(), GENERIC_READ, FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, 0, OPEN_EXISTING, 0, 0); if (f == INVALID_HANDLE_VALUE) return "";
    LARGE_INTEGER n; GetFileSizeEx(f, &n); string s((size_t)std::min<uint64_t>(n.QuadPart, max), 0); size_t at = 0; DWORD k; while (at < s.size() && ReadFile(f, s.data() + at, (DWORD)std::min<size_t>(s.size() - at, 1 << 26), &k, 0) && k) at += k; s.resize(at); CloseHandle(f); return s;
}
inline std::atomic<bool> gone_{false};   // everything was removed: from now on nothing in our folder is written again
/** Written next to the real file first, so a crash or power cut can't leave half a file. */
inline fs::path HOME();
inline void spit(const fs::path& p, const string& s) {
    if (gone_ && p.wstring().rfind(HOME().wstring(), 0) == 0) return;
    std::error_code e; fs::create_directories(p.parent_path(), e); fs::path t = p; t += L".new";
    { std::ofstream o(t, std::ios::binary); o.write(s.data(), (std::streamsize)s.size()); if (!o) throw Oops("Couldn't write " + U(p.filename().wstring()) + ". Is the disk full?"); }
    if (!MoveFileExW(t.c_str(), p.c_str(), MOVEFILE_REPLACE_EXISTING)) throw Oops("Couldn't change " + U(p.filename().wstring()) + ". Is the game still open?");
}
inline vector<fs::path> ls(const fs::path& d) { vector<fs::path> r; std::error_code e; for (fs::directory_iterator i(d, e), z; !e && i != z; i.increment(e)) r.push_back(i->path()); return r; }
inline string name(const fs::path& p) { return U(p.filename().wstring()); }
inline fs::path env(const wchar_t* n) { wchar_t b[1024]; DWORD k = GetEnvironmentVariableW(n, b, 1024); return k && k < 1024 ? fs::path(wstring(b, k)) : fs::path(); }
inline fs::path HOME() { static fs::path p = env(L"APPDATA") / L"OpenClient Launcher"; return p; }
inline void logLine(const string& s) {
    if (gone_) return;
    static std::mutex m; std::lock_guard<std::mutex> g(m); std::error_code e; fs::create_directories(HOME(), e); fs::path f = HOME() / L"launcher.log"; if (sizeOf(f) > 500000) fs::remove(f, e);
    SYSTEMTIME t; GetLocalTime(&t); char b[40]; snprintf(b, 40, "[%04d-%02d-%02d %02d:%02d:%02d] ", t.wYear, t.wMonth, t.wDay, t.wHour, t.wMinute, t.wSecond); std::ofstream(f, std::ios::app | std::ios::binary) << b << s << "\n";
}
/** Starts a program. wait = until it is done (returns its exit code). */
inline int run(const fs::path& exe, const wstring& args, const fs::path& dir, bool wait, bool hidden) {
    wstring c = L"\"" + exe.wstring() + L"\" " + args; STARTUPINFOW s{sizeof s}; PROCESS_INFORMATION p{};
    if (!CreateProcessW(exe.c_str(), c.data(), 0, 0, FALSE, hidden ? CREATE_NO_WINDOW : 0, 0, dir.empty() ? 0 : dir.c_str(), &s, &p)) throw Oops("Couldn't start " + name(exe) + ".");
    DWORD code = 0; if (wait) { WaitForSingleObject(p.hProcess, INFINITE); GetExitCodeProcess(p.hProcess, &code); } CloseHandle(p.hThread); CloseHandle(p.hProcess); return (int)code;
}
/** Full paths of running programs with one of these names (lower case). */
inline vector<fs::path> running(const vector<string>& names) {
    vector<fs::path> r; HANDLE h = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0); PROCESSENTRY32W e{sizeof e};
    if (Process32FirstW(h, &e)) do { if (std::find(names.begin(), names.end(), low(U(e.szExeFile))) == names.end()) continue; fs::path p = e.szExeFile; if (HANDLE q = OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, 0, e.th32ProcessID)) { wchar_t b[2048]; DWORD n = 2048; if (QueryFullProcessImageNameW(q, 0, b, &n)) p = wstring(b, n); CloseHandle(q); } r.push_back(p); } while (Process32NextW(h, &e));
    CloseHandle(h); return r;
}
