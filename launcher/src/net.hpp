// Downloads over https. Every file goes to a .part file first and is checked before it is used.
#pragma once
#include "util.hpp"
#include <winhttp.h>
#include <bcrypt.h>
struct NetFail : std::runtime_error { int status; NetFail(int s, const string& m) : runtime_error(m), status(s) {} };
struct Hash {
    BCRYPT_ALG_HANDLE a = 0; BCRYPT_HASH_HANDLE h = 0; DWORD n;
    explicit Hash(bool sha1) : n(sha1 ? 20 : 32) { BCryptOpenAlgorithmProvider(&a, sha1 ? BCRYPT_SHA1_ALGORITHM : BCRYPT_SHA256_ALGORITHM, 0, 0); BCryptCreateHash(a, &h, 0, 0, 0, 0, 0); }
    ~Hash() { BCryptDestroyHash(h); BCryptCloseAlgorithmProvider(a, 0); }
    void add(const void* p, size_t k) { BCryptHashData(h, (PUCHAR)p, (ULONG)k, 0); }
    string hex() { UCHAR o[32]; BCryptFinishHash(h, o, n, 0); string s; char b[3]; for (DWORD i = 0; i < n; i++) { snprintf(b, 3, "%02x", o[i]); s += b; } return s; }
};
/** SHA of a file. Remembered by size and time, so a 50 MB jar isn't read again on every start. */
inline string hashOf(const fs::path& f, bool sha1) {
    static std::mutex m; static std::map<string, string> known; static bool loaded = false; fs::path db = HOME() / L"checked.txt"; string key = U(f.wstring()) + "|" + std::to_string(sizeOf(f)) + "|" + std::to_string(timeOf(f)) + (sha1 ? "|1" : "|256");
    { std::lock_guard<std::mutex> g(m); if (!loaded) { loaded = true; string t = slurp(db); for (size_t i = 0, e; (e = t.find('\n', i)) != string::npos; i = e + 1) { string l = t.substr(i, e - i); size_t c = l.rfind('='); if (c != string::npos) known[l.substr(0, c)] = l.substr(c + 1); } } auto i = known.find(key); if (i != known.end()) return i->second; }
    std::ifstream in(f, std::ios::binary); if (!in) return ""; Hash h(sha1); vector<char> b(1 << 20); while (in.read(b.data(), (std::streamsize)b.size()), in.gcount()) h.add(b.data(), (size_t)in.gcount()); string x = h.hex();
    std::lock_guard<std::mutex> g(m); known[key] = x; if (known.size() > 60) known = {{key, x}}; string t; for (auto& p : known) t += p.first + "=" + p.second + "\n"; try { spit(db, t); } catch (...) {} return x;
}
using Bytes = std::function<void(uint64_t, uint64_t)>;
inline HINTERNET session() { static HINTERNET s = [] { HINTERNET h = WinHttpOpen(L"OpenClient-Launcher (github.com/baconboy21/openclient)", WINHTTP_ACCESS_TYPE_AUTOMATIC_PROXY, 0, 0, 0); WinHttpSetTimeouts(h, 8000, 8000, 15000, 20000); DWORD z = WINHTTP_DECOMPRESSION_FLAG_ALL; WinHttpSetOption(h, WINHTTP_OPTION_DECOMPRESSION, &z, sizeof z); DWORD h2 = WINHTTP_PROTOCOL_FLAG_HTTP2; WinHttpSetOption(h, WINHTTP_OPTION_ENABLE_HTTP_PROTOCOL, &h2, sizeof h2); return h; }(); return s; }
inline void request(const string& url, const std::function<void(const char*, size_t)>& sink, const Bytes& on) {
    wstring u = W(url); URL_COMPONENTS c{sizeof c}; wchar_t host[256], path[4096]; c.lpszHostName = host; c.dwHostNameLength = 256; c.lpszUrlPath = path; c.dwUrlPathLength = 4096;
    if (!WinHttpCrackUrl(u.c_str(), 0, 0, &c) || c.nScheme != INTERNET_SCHEME_HTTPS) throw NetFail(0, "Bad address");
    HINTERNET s = session();
    struct Hn { HINTERNET h; ~Hn() { if (h) WinHttpCloseHandle(h); } }; string who = U(host);
    Hn k{WinHttpConnect(s, host, c.nPort, 0)}; Hn r{WinHttpOpenRequest(k.h, L"GET", path, 0, WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES, WINHTTP_FLAG_SECURE)};   // redirects are followed, but never down to plain http
    if (!r.h || !WinHttpSendRequest(r.h, 0, 0, 0, 0, 0, 0) || !WinHttpReceiveResponse(r.h, 0)) throw NetFail(0, "Couldn't reach " + who);
    DWORD st = 0, n = sizeof st; WinHttpQueryHeaders(r.h, WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER, 0, &st, &n, 0); if (st != 200) throw NetFail((int)st, std::to_string(st) + " from " + who);
    wchar_t len[32]; n = sizeof len; uint64_t total = WinHttpQueryHeaders(r.h, WINHTTP_QUERY_CONTENT_LENGTH, 0, len, &n, 0) ? wcstoull(len, 0, 10) : 0, done = 0; vector<char> b(1 << 17); DWORD g;
    while (true) { if (!WinHttpReadData(r.h, b.data(), (DWORD)b.size(), &g)) throw NetFail(0, "Lost the connection to " + who); if (!g) break; sink(b.data(), g); done += g; if (on) on(done, total); }
    if (total && done < total && total > 4096) throw NetFail(0, "Lost the connection to " + who);
}
/** One question to a sign-in or skin service. The answer comes back whatever the status is. Nothing here is ever written to the log. */
struct Reply { int status = 0; string body; };
inline Reply call(const wchar_t* method, const string& url, const string& headers, const string& body) {
    wstring u = W(url); URL_COMPONENTS c{sizeof c}; wchar_t host[256], path[4096]; c.lpszHostName = host; c.dwHostNameLength = 256; c.lpszUrlPath = path; c.dwUrlPathLength = 4096; if (!WinHttpCrackUrl(u.c_str(), 0, 0, &c) || c.nScheme != INTERNET_SCHEME_HTTPS) throw NetFail(0, "Bad address");
    struct Hn { HINTERNET h; ~Hn() { if (h) WinHttpCloseHandle(h); } }; string who = U(host); Hn k{WinHttpConnect(session(), host, c.nPort, 0)}; Hn r{WinHttpOpenRequest(k.h, method, path, 0, WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES, WINHTTP_FLAG_SECURE)}; DWORD no = WINHTTP_DISABLE_REDIRECTS; if (r.h) WinHttpSetOption(r.h, WINHTTP_OPTION_DISABLE_FEATURE, &no, sizeof no);
    wstring h = W(headers); if (!r.h || !WinHttpSendRequest(r.h, h.empty() ? 0 : h.c_str(), (DWORD)h.size(), body.empty() ? 0 : (void*)body.data(), (DWORD)body.size(), (DWORD)body.size(), 0) || !WinHttpReceiveResponse(r.h, 0)) throw NetFail(0, "Couldn't reach " + who);
    DWORD st = 0, n = sizeof st; WinHttpQueryHeaders(r.h, WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER, 0, &st, &n, 0); Reply o; o.status = (int)st; char b[8192]; DWORD g; while (WinHttpReadData(r.h, b, sizeof b, &g) && g) { o.body.append(b, g); if (o.body.size() > (1u << 22)) break; } return o;
}
template <class F> auto thrice(F f) { for (int i = 0;; i++) try { return f(); } catch (const NetFail& e) { if (i == 2 || e.status >= 400 && e.status < 500) throw; Sleep(500 * (i + 1)); } }
inline string fetch(const string& url) { return thrice([&] { string s; request(url, [&](const char* p, size_t n) { s.append(p, n); }, {}); return s; }); }
struct Sum { string sha256, sha1; };
inline bool good(const fs::path& f, const Sum& w) { return has(f) && (!w.sha256.empty() ? hashOf(f, false) == low(w.sha256) : !w.sha1.empty() ? hashOf(f, true) == low(w.sha1) : sizeOf(f) > 0); }
inline void download(const string& url, const fs::path& f, const Sum& w, const Bytes& on = {}) {
    if (gone_) throw Oops("Stopped");
    if ((!w.sha256.empty() || !w.sha1.empty()) && good(f, w)) return; std::error_code e; fs::create_directories(f.parent_path(), e); fs::path part = f; part += L".part";
    thrice([&] {
        Hash h(w.sha256.empty()); { std::ofstream o(part, std::ios::binary); request(url, [&](const char* p, size_t n) { if (gone_) throw Oops("Stopped"); o.write(p, (std::streamsize)n); h.add(p, n); }, on); if (!o) throw Oops("Couldn't save the download. Is the disk full?"); }
        string x = h.hex(), want = low(w.sha256.empty() ? w.sha1 : w.sha256); if (!want.empty() && x != want) { fs::remove(part, e); throw NetFail(0, "The download came out broken: " + name(f)); } return 0;
    });
    if (!MoveFileExW(part.c_str(), f.c_str(), MOVEFILE_REPLACE_EXISTING)) throw Oops("Couldn't save " + name(f) + ". Is the game still open?");
}
