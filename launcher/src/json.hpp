// A small JSON reader and writer that keeps the order of things, so other programs' files stay as they were.
#pragma once
#include "util.hpp"
struct J {
    enum T { NUL, BOOL, NUM, STR, ARR, OBJ } t = NUL; bool b = false; string s; vector<J> a; vector<std::pair<string, J>> o;
    J() {} J(const char* v) : t(STR), s(v) {} J(const string& v) : t(STR), s(v) {} J(bool v) : t(BOOL), b(v) {} J(int v) : t(NUM), s(std::to_string(v)) {}
    static J obj() { J j; j.t = OBJ; return j; } static J arr() { J j; j.t = ARR; return j; }
    const J& at(const string& k) const { static J none; for (auto& p : o) if (p.first == k) return p.second; return none; }
    J& operator[](const string& k) { if (t != OBJ) { *this = obj(); } for (auto& p : o) if (p.first == k) return p.second; o.push_back({k, J()}); return o.back().second; }
    explicit operator bool() const { return t != NUL; }
    int num(int d = 0) const { return t == NUM ? atoi(s.c_str()) : d; }

    static J parse(const string& x) { size_t i = x.compare(0, 3, "\xEF\xBB\xBF") == 0 ? 3 : 0; J j = val(x, i, 0); ws(x, i); if (i != x.size()) throw std::runtime_error("json"); return j; }
    static J tryParse(const string& x) { try { return parse(x); } catch (...) { return J(); } }
    string dump(int in = 0) const {
        string p((in + 1) * 2, ' '), e(in * 2, ' ');
        switch (t) {
            case NUL: return "null"; case BOOL: return b ? "true" : "false"; case NUM: return s; case STR: return quote(s);
            case ARR: { if (a.empty()) return "[]"; string r = "[\n"; for (size_t i = 0; i < a.size(); i++) r += p + a[i].dump(in + 1) + (i + 1 < a.size() ? ",\n" : "\n"); return r + e + "]"; }
            default: { if (o.empty()) return "{}"; string r = "{\n"; for (size_t i = 0; i < o.size(); i++) r += p + quote(o[i].first) + ": " + o[i].second.dump(in + 1) + (i + 1 < o.size() ? ",\n" : "\n"); return r + e + "}"; }
        }
    }
private:
    static void ws(const string& x, size_t& i) { while (i < x.size() && (x[i] == ' ' || x[i] == '\n' || x[i] == '\r' || x[i] == '\t')) i++; }
    static string quote(const string& s) { string r = "\""; for (unsigned char c : s) { if (c == '"' || c == '\\') r += '\\', r += (char)c; else if (c == '\n') r += "\\n"; else if (c == '\r') r += "\\r"; else if (c == '\t') r += "\\t"; else if (c < 32) { char b[8]; snprintf(b, 8, "\\u%04x", c); r += b; } else r += (char)c; } return r + "\""; }
    static string str(const string& x, size_t& i) {
        string r; auto bad = [] { throw std::runtime_error("json"); }; if (x[i++] != '"') bad();
        while (true) {
            if (i >= x.size()) bad(); char c = x[i++]; if (c == '"') return r; if (c != '\\') { r += c; continue; } if (i >= x.size()) bad(); c = x[i++];
            if (c == 'n') r += '\n'; else if (c == 'r') r += '\r'; else if (c == 't') r += '\t'; else if (c == 'b') r += '\b'; else if (c == 'f') r += '\f';
            else if (c == 'u') { wstring w; do { if (i + 4 > x.size()) bad(); w += (wchar_t)strtoul(x.substr(i, 4).c_str(), 0, 16); i += 4; if (w.back() < 0xD800 || w.back() > 0xDBFF || x.compare(i, 2, "\\u")) break; i += 2; } while (w.size() < 2); r += U(w); } else r += c;
        }
    }
    static J val(const string& x, size_t& i, int deep) {
        ws(x, i); if (i >= x.size() || deep > 100) throw std::runtime_error("json"); J j; char c = x[i];
        if (c == '{') { j.t = OBJ; i++; ws(x, i); if (x[i] == '}') { i++; return j; } while (true) { ws(x, i); string k = str(x, i); ws(x, i); if (i >= x.size() || x[i++] != ':') throw std::runtime_error("json"); J v = val(x, i, deep + 1); j.o.push_back({k, std::move(v)}); ws(x, i); if (i < x.size() && x[i] == ',') { i++; continue; } if (i < x.size() && x[i] == '}') { i++; return j; } throw std::runtime_error("json"); } }
        if (c == '[') { j.t = ARR; i++; ws(x, i); if (x[i] == ']') { i++; return j; } while (true) { j.a.push_back(val(x, i, deep + 1)); ws(x, i); if (i < x.size() && x[i] == ',') { i++; continue; } if (i < x.size() && x[i] == ']') { i++; return j; } throw std::runtime_error("json"); } }
        if (c == '"') { j.t = STR; j.s = str(x, i); return j; }
        if (!x.compare(i, 4, "true")) { i += 4; return J(true); } if (!x.compare(i, 5, "false")) { i += 5; return J(false); } if (!x.compare(i, 4, "null")) { i += 4; return j; }
        size_t s = i; while (i < x.size() && strchr("+-0123456789.eE", x[i])) i++; if (s == i) throw std::runtime_error("json"); j.t = NUM; j.s = x.substr(s, i - s); return j;
    }
};
