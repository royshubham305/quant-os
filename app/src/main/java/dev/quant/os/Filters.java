package dev.quant.os;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Rules in the format of EasyList (Adblock Plus syntax), compiled once and then
 * only read, so any thread may ask. Rules this class cannot express exactly
 * (regular expressions, rewrites, scripts) are skipped, never approximated.
 */
final class Filters {

    static final int SCRIPT = 1, IMAGE = 2, STYLE = 4, XHR = 8, FRAME = 16, MEDIA = 32, FONT = 64,
            OBJECT = 128, SOCKET = 256, PING = 512, OTHER = 1024, DOCUMENT = 2048;
    /** When a request does not say what it is. Never a frame, picture or style. */
    static final int UNKNOWN = SCRIPT | XHR | MEDIA | FONT | PING | OTHER;
    private static final int SUBRESOURCE = DOCUMENT - 1;

    /** What an exception rule switches off for a whole page. */
    static final int PAGE = 1, HIDE = 2, GENERIC_HIDE = 4;

    private static final class Rule {
        String[] parts;
        boolean host, start, end;
        int types = SUBRESOURCE;
        int party;              /* 0 any, 1 third party only, -1 first party only */
        String[] on, off;       /* pages it applies to, and not */
        int page;
        boolean important, sure;
        Rule next;
    }

    /* "||host^" is most of a list. A sorted table of hashes keeps 100 000 of
       them in under a megabyte. */
    private long[] anyParty = new long[1024];
    private long[] thirdParty = new long[1024];
    private int anyCount, thirdCount;
    private final Map<Integer, Rule> block = new HashMap<>();
    private final Map<Integer, Rule> allow = new HashMap<>();
    private final Map<Integer, Rule> pages = new HashMap<>();

    private final List<String> generic = new ArrayList<>();
    private final Map<String, List<String>> specific = new HashMap<>();
    private final Map<String, Set<String>> shown = new HashMap<>();
    private volatile String genericCss;
    int size;

    static Filters of(Reader... sources) throws IOException {
        Filters f = new Filters();
        for (Reader r : sources) {
            BufferedReader in = new BufferedReader(r, 1 << 16);
            for (String line; (line = in.readLine()) != null; ) f.add(line.trim());
        }
        f.anyParty = sorted(f.anyParty, f.anyCount);
        f.thirdParty = sorted(f.thirdParty, f.thirdCount);
        return f;
    }

    private static long[] sorted(long[] a, int n) {
        long[] out = Arrays.copyOf(a, n);
        Arrays.sort(out);
        return out;
    }

    /* ---------------- reading ---------------- */

    void add(String line) {
        if (line.isEmpty() || line.charAt(0) == '!' || line.charAt(0) == '[') return;
        int hash = line.indexOf('#');
        while (hash >= 0 && hash + 1 < line.length()) {
            char c = line.charAt(hash + 1);
            if (c == '#') { hide(line.substring(0, hash), line.substring(hash + 2), false); return; }
            if (line.startsWith("#@#", hash)) { hide(line.substring(0, hash), line.substring(hash + 3), true); return; }
            if (c == '?' || c == '$' || c == '%' || c == '@') return;
            hash = line.indexOf('#', hash + 1);
        }
        network(line);
    }

    private void network(String line) {
        boolean exception = line.startsWith("@@");
        if (exception) line = line.substring(2);
        Rule r = new Rule();
        int dollar = line.lastIndexOf('$');
        if (dollar >= 0 && dollar + 1 < line.length() && line.charAt(dollar + 1) != '/') {
            if (!options(r, line.substring(dollar + 1), exception)) return;
            line = line.substring(0, dollar);
        }
        line = line.toLowerCase(Locale.ROOT);
        if (line.length() > 1 && line.startsWith("/") && line.endsWith("/")) return;   /* a regular expression */
        if (line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ")) {            /* a hosts file */
            line = "||" + line.substring(line.indexOf(' ') + 1).trim() + "^";
        }
        if (line.indexOf(' ') >= 0) return;
        if (line.startsWith("||")) { r.host = true; line = line.substring(2); }
        else if (line.startsWith("|")) { r.start = true; line = line.substring(1); }
        if (line.endsWith("|")) { r.end = true; line = line.substring(0, line.length() - 1); }

        if (r.host && !exception && r.types == SUBRESOURCE && r.party >= 0 && r.on == null && r.off == null
                && !r.important && !r.end && plainHost(line)) {
            long h = hash(line, 0, line.length() - 1);
            size++;
            if (r.party == 0) {
                if (anyCount == anyParty.length) anyParty = Arrays.copyOf(anyParty, anyCount * 2);
                anyParty[anyCount++] = h;
            } else {
                if (thirdCount == thirdParty.length) thirdParty = Arrays.copyOf(thirdParty, thirdCount * 2);
                thirdParty[thirdCount++] = h;
            }
            return;
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i <= line.length(); ) {
            int star = line.indexOf('*', i);
            if (star < 0) star = line.length();
            parts.add(line.substring(i, star));
            i = star + 1;
        }
        r.parts = parts.toArray(new String[0]);
        boolean blank = true;
        for (String p : r.parts) blank &= p.isEmpty();
        /* "$ping,third-party" is every ping, but not what might be one. */
        if (blank && r.on == null) {
            if (r.types == SUBRESOURCE) return;
            r.sure = true;
        }
        size++;
        int key = token(r);
        if (exception && r.page != 0) put(pages, key, r);
        if (exception && r.types == 0) return;
        put(exception ? allow : block, key, r);
    }

    private static void put(Map<Integer, Rule> map, int key, Rule r) {
        Rule copy = r;
        if (r.page != 0) {      /* it can be in two tables, and "next" is per table */
            copy = new Rule();
            copy.parts = r.parts; copy.host = r.host; copy.start = r.start; copy.end = r.end;
            copy.types = r.types; copy.party = r.party; copy.on = r.on; copy.off = r.off;
            copy.page = r.page; copy.important = r.important; copy.sure = r.sure;
        }
        copy.next = map.get(key);
        map.put(key, copy);
    }

    private static boolean plainHost(String s) {
        int n = s.length() - 1;
        if (n < 3 || s.charAt(n) != '^') return false;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (!word(c) && c != '.' && c != '-' && c != '_') return false;
        }
        return s.indexOf('.') > 0;
    }

    /** False: the rule uses something that is not supported. */
    private static boolean options(Rule r, String text, boolean exception) {
        int with = 0, without = 0;
        boolean popup = false;
        for (String o : text.split(",")) {
            boolean not = o.startsWith("~");
            String name = not ? o.substring(1) : o, value = null;
            int eq = name.indexOf('=');
            if (eq > 0) { value = name.substring(eq + 1); name = name.substring(0, eq); }
            int type = 0;
            switch (name.toLowerCase(Locale.ROOT)) {
                case "script": type = SCRIPT; break;
                case "image": type = IMAGE; break;
                case "stylesheet": case "css": type = STYLE; break;
                case "xmlhttprequest": case "xhr": type = XHR; break;
                case "subdocument": case "frame": type = FRAME; break;
                case "media": type = MEDIA; break;
                case "font": type = FONT; break;
                case "object": type = OBJECT; break;
                case "websocket": type = SOCKET; break;
                case "ping": case "beacon": type = PING; break;
                case "other": type = OTHER; break;
                case "document": case "doc":
                    if (exception) r.page |= PAGE | HIDE;
                    type = DOCUMENT;
                    break;
                case "all": type = SUBRESOURCE | DOCUMENT; break;
                case "third-party": case "3p": r.party = not ? -1 : 1; break;
                case "first-party": case "1p": r.party = not ? 1 : -1; break;
                case "elemhide": case "ehide": r.page |= HIDE; break;
                case "generichide": case "ghide": r.page |= GENERIC_HIDE; break;
                case "genericblock": return false;
                case "popup": popup = true; break;
                case "important": r.important = true; break;
                case "match-case": break;
                case "domain": case "from":
                    if (value == null) return false;
                    List<String> on = new ArrayList<>(), off = new ArrayList<>();
                    for (String d : value.toLowerCase(Locale.ROOT).split("\\|")) {
                        if (d.startsWith("~")) off.add(d.substring(1)); else if (!d.isEmpty()) on.add(d);
                    }
                    if (!on.isEmpty()) r.on = on.toArray(new String[0]);
                    if (!off.isEmpty()) r.off = off.toArray(new String[0]);
                    break;
                default: return false;
            }
            if (not) without |= type; else with |= type;
        }
        if (with != 0) r.types = with;
        else if (popup || r.page != 0) r.types = 0;     /* only about popups, or only about hiding */
        else r.types &= ~without;
        return r.types != 0 || r.page != 0;
    }

    private void hide(String where, String css, boolean exception) {
        css = css.trim();
        if (css.isEmpty() || css.startsWith("+js") || css.startsWith("^") || css.indexOf('{') >= 0 || css.indexOf('}') >= 0
                || css.contains("/*") || css.contains(":-abp-") || css.contains(":has-text") || css.contains(":upward")
                || css.contains(":xpath") || css.contains(":matches-") || css.contains(":style(") || css.contains(":remove")
                || css.contains(":min-text") || css.contains(":others") || css.contains(":watch")) return;
        size++;
        where = where.toLowerCase(Locale.ROOT);
        if (where.isEmpty()) {
            if (!exception) generic.add(css);
            else shownOn("*", css);
            return;
        }
        boolean only = false;
        for (String d : where.split(",")) {
            if (d.startsWith("~")) shownOn(d.substring(1), css);
            else if (exception) shownOn(d, css);
            else {
                only = true;
                List<String> l = specific.get(d);
                if (l == null) specific.put(d, l = new ArrayList<>(2));
                l.add(css);
            }
        }
        if (!exception && !only) generic.add(css);
    }

    private void shownOn(String domain, String css) {
        Set<String> s = shown.get(domain);
        if (s == null) shown.put(domain, s = new HashSet<>(2));
        s.add(css);
    }

    /* ---------------- index ----------------
       Every rule waits under one word that any address it matches must have. */

    private static boolean word(char c) {
        return c >= 'a' && c <= 'z' || c >= '0' && c <= '9';
    }

    private static int token(Rule r) {
        int best = 0, bestLen = 2;
        for (int k = 0; k < r.parts.length; k++) {
            String p = r.parts[k];
            for (int i = 0; i < p.length(); ) {
                if (!word(p.charAt(i))) { i++; continue; }
                int j = i;
                while (j < p.length() && word(p.charAt(j))) j++;
                /* Next to a "*" or an open end the word could go on. */
                boolean left = i > 0 || k == 0 && (r.host || r.start);
                boolean right = j < p.length() || k == r.parts.length - 1 && r.end;
                boolean common = j - i <= 5 && (p.startsWith("https", i) || p.startsWith("http", i) || p.startsWith("www", i) || p.startsWith("com", i));
                if (left && right && !common && j - i > bestLen) { bestLen = j - i; best = small(p, i, j); }
                i = j;
            }
        }
        return best;
    }

    private static int small(String s, int from, int to) {
        int h = 17;
        for (int i = from; i < to; i++) h = h * 31 + s.charAt(i);
        return h == 0 ? 1 : h;
    }

    private static long hash(String s, int from, int to) {
        long h = 0xcbf29ce484222325L;
        for (int i = from; i < to; i++) h = (h ^ s.charAt(i)) * 0x100000001b3L;
        return h;
    }

    /* ---------------- matching ---------------- */

    /** One request, prepared so that several lists can look at it. */
    static final class Request {
        final String url, host, page;
        final int types;
        final boolean third;
        final int hostAt, hostEnd;
        final int[] tokens;

        Request(String address, int types, String pageHost) {
            url = address.toLowerCase(Locale.ROOT);
            this.types = types;
            page = pageHost == null ? "" : pageHost.toLowerCase(Locale.ROOT);
            int a = url.indexOf("://");
            a = a < 0 ? 0 : a + 3;
            int e = a;
            while (e < url.length() && "/?#".indexOf(url.charAt(e)) < 0) e++;
            int at = url.lastIndexOf('@', e);
            if (at >= a) a = at + 1;
            hostAt = a;
            int colon = url.indexOf(':', a);
            int z = colon >= 0 && colon < e ? colon : e;
            /* "ads.com." is the same host as "ads.com". */
            hostEnd = z > a && url.charAt(z - 1) == '.' ? z - 1 : z;
            host = url.substring(hostAt, hostEnd);
            third = page.isEmpty() || !root(host).equals(root(page));
            int[] t = new int[16];
            int n = 1;              /* 0: the rules without a word */
            for (int i = 0; i < url.length(); ) {
                if (!word(url.charAt(i))) { i++; continue; }
                int j = i;
                while (j < url.length() && word(url.charAt(j))) j++;
                if (j - i > 2) {
                    if (n == t.length) t = Arrays.copyOf(t, n * 2);
                    t[n++] = small(url, i, j);
                }
                i = j;
            }
            tokens = Arrays.copyOf(t, n);
        }
    }

    boolean blocks(Request q) {
        return listed(q) || find(block, q, false) != null;
    }

    /** The host itself is on the list. */
    boolean listed(Request q) {
        for (int i = q.hostAt; i < q.hostEnd; ) {
            long h = hash(q.url, i, q.hostEnd);
            if (Arrays.binarySearch(anyParty, h) >= 0 || q.third && Arrays.binarySearch(thirdParty, h) >= 0) return true;
            int dot = q.url.indexOf('.', i);
            if (dot < 0 || dot >= q.hostEnd) break;
            i = dot + 1;
        }
        return false;
    }

    /** A rule made for whole pages, not for the things on them. */
    boolean blocksPage(Request q) { return find(block, q, false) != null; }

    boolean allows(Request q) { return find(allow, q, false) != null; }

    boolean insists(Request q) { return find(block, q, true) != null; }

    /** Which of PAGE, HIDE and GENERIC_HIDE are off for this page. */
    int exempt(Request page) {
        int out = 0;
        for (int key : page.tokens) {
            for (Rule r = pages.get(key); r != null; r = r.next) if (matches(r, page)) out |= r.page;
        }
        return out;
    }

    private static Rule find(Map<Integer, Rule> in, Request q, boolean important) {
        for (int key : q.tokens) {
            for (Rule r = in.get(key); r != null; r = r.next) {
                if ((r.types & q.types) != 0 && (!r.sure || (q.types & ~r.types) == 0) && (!important || r.important) && matches(r, q)) return r;
            }
        }
        return null;
    }

    private static boolean matches(Rule r, Request q) {
        if (r.party != 0 && (r.party > 0) != q.third) return false;
        if (r.off != null && onPage(r.off, q.page)) return false;
        if (r.on != null && !onPage(r.on, q.page)) return false;
        String u = q.url;
        if (r.start) return from(r, u, 0, true);
        if (!r.host) return from(r, u, 0, false);
        for (int i = q.hostAt; i <= q.hostEnd; ) {
            if (from(r, u, i, true)) return true;
            int dot = u.indexOf('.', i);
            if (dot < 0 || dot >= q.hostEnd) return false;
            i = dot + 1;
        }
        return false;
    }

    private static boolean from(Rule r, String u, int at, boolean fixed) {
        int n = r.parts.length;
        for (int k = 0; k < n; k++) {
            String p = r.parts[k];
            if (k == n - 1 && r.end) {
                /* The last piece must end where the address ends. */
                int i = u.length() - p.length();
                if (i >= at && (!fixed || i == at) && piece(p, u, i) == u.length()) return true;
                return p.endsWith("^") && ++i >= at && (!fixed || i == at) && piece(p, u, i) == u.length();
            }
            int to = -1;
            if (fixed) to = piece(p, u, at);
            else for (int i = at; i <= u.length() && to < 0; i++) to = piece(p, u, i);
            if (to < 0) return false;
            at = to;
            fixed = false;
        }
        return true;
    }

    /** Where p ends in u when it starts at i, or -1. */
    private static int piece(String p, String u, int i) {
        for (int k = 0; k < p.length(); k++, i++) {
            char c = p.charAt(k);
            if (c == '^') {
                if (i == u.length()) return k == p.length() - 1 ? i : -1;
                char x = u.charAt(i);
                if (word(x) || x == '_' || x == '-' || x == '.' || x == '%') return -1;
            } else if (i >= u.length() || u.charAt(i) != c) return -1;
        }
        return i;
    }

    static boolean within(String host, String domain) {
        return host.equals(domain) || host.length() > domain.length() && host.endsWith(domain)
                && host.charAt(host.length() - domain.length() - 1) == '.';
    }

    private static boolean onPage(String[] list, String host) {
        for (String d : list) {
            if (d.endsWith(".*")) {
                String name = d.substring(0, d.length() - 1);       /* "google." */
                String root = root(host);
                if (host.startsWith(name) && root.startsWith(name) || root.startsWith(name.substring(name.lastIndexOf('.', name.length() - 2) + 1))
                        && host.contains("." + name)) return true;
            } else if (within(host, d)) return true;
        }
        return false;
    }

    private static final Set<String> SECOND = new HashSet<>(Arrays.asList(
            "co", "com", "org", "net", "gov", "edu", "ac", "gob", "gouv", "go", "or", "ne", "gr", "ltd", "plc", "me", "nic", "mil", "sch", "gen", "web"));

    /** The part of a host its owner registered: "a.b.co.uk" gives "b.co.uk". */
    static String root(String host) {
        int last = host.lastIndexOf('.');
        if (last <= 0) return host;
        char c = host.charAt(host.length() - 1);
        if (c >= '0' && c <= '9' || c == ']') return host;           /* an IP address */
        int second = host.lastIndexOf('.', last - 1);
        if (second < 0) return host;
        if (host.length() - last == 3 && SECOND.contains(host.substring(second + 1, last))) {
            second = host.lastIndexOf('.', second - 1);
            if (second < 0) return host;
        }
        return host.substring(second + 1);
    }

    /* ---------------- hiding what is left ---------------- */

    /** The style sheet for a page: hides ad boxes that are part of the page itself. */
    static String css(String host, int exempt, Filters... lists) {
        if ((exempt & HIDE) != 0) return "";
        Set<String> show = new HashSet<>();
        List<String> own = new ArrayList<>();
        for (Filters f : lists) {
            if (f == null) continue;
            f.collect(host, f.shown, show);
            f.collect(host, f.specific, own);
        }
        if (show.contains("*")) return "";
        StringBuilder out = new StringBuilder();
        own.removeAll(show);
        rules(own, out);
        if ((exempt & GENERIC_HIDE) != 0) return out.toString();
        for (Filters f : lists) {
            if (f == null || f.generic.isEmpty()) continue;
            boolean all = Collections.disjoint(show, f.generic);
            if (all && f.genericCss != null) { out.append(f.genericCss); continue; }
            List<String> l = f.generic;
            if (!all) { l = new ArrayList<>(l); l.removeAll(show); }
            StringBuilder b = new StringBuilder();
            rules(l, b);
            if (all) f.genericCss = b.toString();
            out.append(b);
        }
        return out.toString();
    }

    private <C extends java.util.Collection<String>> void collect(String host, Map<String, C> from, java.util.Collection<String> to) {
        C c = from.get("*");
        if (c != null) to.addAll(c);
        for (String h = host; ; ) {
            if ((c = from.get(h)) != null) to.addAll(c);
            int dot = h.indexOf('.');
            if (dot < 0) break;
            /* "google.*" */
            if ((c = from.get(h.substring(0, h.lastIndexOf('.')) + ".*")) != null) to.addAll(c);
            h = h.substring(dot + 1);
        }
    }

    /* One selector a browser does not know spoils its whole rule, so rules stay
       short, and the newer selectors get a rule of their own. */
    private static void rules(List<String> selectors, StringBuilder out) {
        final String end = "{display:none!important}\n";
        int open = 0;
        for (String s : selectors) {
            if (s.indexOf(':') >= 0) {
                if (open > 0) { out.append(end); open = 0; }
                out.append(s).append(end);
                continue;
            }
            if (open > 0) out.append(',');
            out.append(s);
            if (++open == 25) { out.append(end); open = 0; }
        }
        if (open > 0) out.append(end);
    }
}
