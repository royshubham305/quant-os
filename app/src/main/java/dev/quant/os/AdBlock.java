package dev.quant.os;

import android.content.Context;
import android.net.Uri;
import android.util.Log;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The ad blocker of the browser. Web pages go through the full lists
 * (assets/blocklist.txt: EasyList and EasyPrivacy) plus the user's own rules
 * and per-site switches from the Shields panel. The OS page itself only uses
 * the short host list below, which also covers the first moments before the
 * full lists are read. Nothing here ever uses the network.
 */
final class AdBlock {

    private static final Set<String> DOMAINS = new HashSet<>();

    static {
        String[] hosts = {
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "google-analytics.com", "googletagmanager.com", "googletagservices.com",
            "adservice.google.com", "pagead2.googlesyndication.com", "ads.google.com",
            "analytics.google.com", "adwords.google.com", "amazon-adsystem.com",
            "adsystem.amazon.com", "assoc-amazon.com", "adnxs.com", "adnxs-simple.com",
            "adsrvr.org", "rubiconproject.com", "pubmatic.com", "openx.net",
            "casalemedia.com", "criteo.com", "criteo.net", "taboola.com",
            "outbrain.com", "revcontent.com", "mgid.com", "zedo.com",
            "advertising.com", "adform.net", "smartadserver.com", "yieldmo.com",
            "sharethrough.com", "teads.tv", "spotxchange.com", "spotx.tv",
            "tremorhub.com", "bidswitch.net", "contextweb.com", "gumgum.com",
            "indexww.com", "innovid.com", "lijit.com", "sovrn.com", "triplelift.com",
            "33across.com", "1rx.io", "360yield.com", "adcolony.com", "applovin.com",
            "chartboost.com", "unityads.unity3d.com", "vungle.com", "ironsrc.com",
            "supersonicads.com", "tapjoy.com", "mopub.com", "inmobi.com",
            "startapp.com", "adcash.com", "propellerads.com", "popads.net",
            "popcash.net", "exoclick.com", "juicyads.com", "trafficjunky.com",
            "adsterra.com", "hilltopads.net", "clickadu.com", "onclickads.net",
            "adf.ly", "shorte.st", "scorecardresearch.com", "quantserve.com",
            "comscore.com", "nielsen.com", "omtrdc.net", "demdex.net",
            "everesttech.net", "bluekai.com", "krxd.net", "exelator.com", "agkn.com",
            "mathtag.com", "turn.com", "tapad.com", "hotjar.com", "fullstory.com",
            "mouseflow.com", "crazyegg.com", "luckyorange.com", "inspectlet.com",
            "clicktale.net", "segment.io", "segment.com", "mixpanel.com",
            "amplitude.com", "heap.io", "heapanalytics.com", "kissmetrics.com",
            "branch.io", "appsflyer.com", "adjust.com", "kochava.com", "newrelic.com",
            "nr-data.net", "bugsnag.com", "sentry-cdn.com", "facebook.net",
            "connect.facebook.net", "pixel.facebook.com", "ads-twitter.com",
            "static.ads-twitter.com", "analytics.twitter.com", "ads.linkedin.com",
            "px.ads.linkedin.com", "snap.licdn.com", "ads.pinterest.com",
            "trk.pinterest.com", "analytics.tiktok.com", "ads.tiktok.com",
            "business-api.tiktok.com", "an.yandex.ru", "mc.yandex.ru", "adroll.com",
            "clarity.ms", "moatads.com", "ads.yahoo.com", "adtech.yahoo.com",
            "flashtalking.com", "serving-sys.com", "sizmek.com", "adentifi.com",
            "adsafeprotected.com", "doubleverify.com", "iasds01.com",
            "adsymptotic.com", "rlcdn.com", "crwdcntrl.net"
        };
        for (String host : hosts) DOMAINS.add(host);
    }

    private static volatile Filters lists;
    private static volatile Filters mine;
    private static volatile boolean on = true, strict;
    private static volatile Set<String> offSites = Collections.emptySet();
    /** The page on screen. Service workers do not say which page they belong to. */
    private static volatile String page = "";

    private AdBlock() {
    }

    static boolean blocked(String host) {
        if (host == null || host.isEmpty()) return false;
        String h = host.toLowerCase(Locale.ROOT);
        if (DOMAINS.contains(h)) return true;
        int dot = h.indexOf('.');
        while (dot >= 0 && dot + 1 < h.length()) {
            if (DOMAINS.contains(h.substring(dot + 1))) return true;
            dot = h.indexOf('.', dot + 1);
        }
        return false;
    }

    /* ---------------- set up ---------------- */

    static void load(final Context context) {
        if (lists != null) return;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try (InputStreamReader in = new InputStreamReader(
                        context.getAssets().open("blocklist.txt"), "UTF-8")) {
                    long at = System.currentTimeMillis();
                    StringBuilder own = new StringBuilder();
                    for (String host : DOMAINS) own.append("||").append(host).append("^$third-party\n");
                    Filters read = Filters.of(in, new StringReader(own.toString()));
                    Filters.css("", 0, read);      /* builds the big style sheet here, not while a page waits */
                    lists = read;
                    Log.i("QuantOS", "ad lists: " + lists.size + " rules, "
                            + (System.currentTimeMillis() - at) + " ms");
                } catch (Throwable e) {
                    Log.e("QuantOS", "ad lists could not be read; using the short list", e);
                }
            }
        }, "ad lists");
        t.setPriority(Thread.MIN_PRIORITY + 1);
        t.start();
    }

    /** What the Shields panel says: {level, off:[sites], rules:"..."}. */
    static boolean configure(String json) {
        try {
            JSONObject o = new JSONObject(json);
            String level = o.optString("level", "standard");
            Set<String> off = new HashSet<>();
            JSONArray sites = o.optJSONArray("off");
            for (int i = 0; sites != null && i < sites.length(); i++) off.add(sites.getString(i));
            Filters own = Filters.of(new StringReader(o.optString("rules", "")));
            use(lists, own.size == 0 ? null : own, off, level);
            return true;
        } catch (Exception e) {
            Log.e("QuantOS", "ad blocker settings", e);
            return false;
        }
    }

    static void use(Filters full, Filters own, Set<String> off, String level) {
        if (full != null) lists = full;
        offSites = off;
        mine = own;
        strict = "aggressive".equals(level);
        on = !"off".equals(level);
    }

    /** Rules in use, or 0 while the lists are still being read. */
    static int size() {
        Filters l = lists, m = mine;
        return l == null ? 0 : l.size + (m == null ? 0 : m.size);
    }

    static void onPage(String url) {
        String h = url == null ? null : Uri.parse(url).getHost();
        page = h == null ? "" : h.toLowerCase(Locale.ROOT);
    }

    static boolean offFor(String host) {
        if (!on) return true;
        for (String site : offSites) if (Filters.within(host, site)) return true;
        return false;
    }

    /* ---------------- requests ---------------- */

    /** Must this part of the current page be stopped? */
    static boolean blocks(WebResourceRequest req) {
        String url = req.getUrl().toString();
        if (!url.regionMatches(true, 0, "http", 0, 4) && !url.regionMatches(true, 0, "ws", 0, 2)) return false;
        return blocks(url, type(url, req.getRequestHeaders()), page);
    }

    static boolean blocks(String url, int type, String page) {
        if (offFor(page)) return false;
        Filters l = lists, m = mine;
        Filters.Request q = new Filters.Request(url, type, page);
        if (l == null) return q.third && blocked(q.host);
        if (exempt(page, Filters.PAGE, l, m)) return false;
        if (m != null) {
            if (m.allows(q)) return false;
            if (m.blocks(q)) return true;
        }
        if (l.insists(q)) return true;
        if (l.blocks(q)) return !l.allows(q);
        return strict && q.third && type == Filters.FRAME;
    }

    /** Must this jump to another page be stopped? Asked for links and redirects. */
    static boolean blocksJump(String url, boolean byUser) {
        String from = page;
        if (offFor(from)) return false;
        Filters.Request q = new Filters.Request(url, Filters.DOCUMENT, from);
        if (!q.third) return false;
        Filters l = lists, m = mine;
        if (offFor(q.host) || m != null && m.allows(q)) return false;
        if (blocked(q.host) || m != null && (m.listed(q) || m.blocksPage(q))) return true;
        if (l == null) return false;
        /* A page that jumps to an ad host by itself is a pop-under. A person who
           taps a link to that company's site is not. */
        return (l.blocksPage(q) || !byUser && l.listed(q)) && !l.allows(q);
    }

    private static boolean exempt(String host, int what, Filters... from) {
        return (exemptions(host, from) & what) != 0;
    }

    private static int exemptions(String host, Filters... from) {
        Filters.Request q = new Filters.Request("https://" + host + "/", Filters.DOCUMENT, host);
        int out = 0;
        for (Filters f : from) if (f != null) out |= f.exempt(q);
        return out;
    }

    /** The style sheet that hides the ad boxes of this page; "" for none. */
    static String css(String host) {
        Filters l = lists, m = mine;
        if (l == null || host == null) return "";
        host = host.toLowerCase(Locale.ROOT);
        if (offFor(host)) return "";
        return Filters.css(host, exemptions(host, l, m), l, m);
    }

    static WebResourceResponse answer() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Cache-Control", "no-store");
        headers.put("Access-Control-Allow-Origin", "*");
        return new WebResourceResponse("text/plain", "utf-8", 204,
                "Blocked by Quant", headers, new ByteArrayInputStream(new byte[0]));
    }

    /** WebView does not say what a request is for, so read it off the request. */
    static int type(String url, Map<String, String> headers) {
        String accept = "", dest = "";
        if (headers != null) {
            for (Map.Entry<String, String> h : headers.entrySet()) {
                if (h.getKey() == null || h.getValue() == null) continue;
                if (h.getKey().equalsIgnoreCase("Accept")) accept = h.getValue().toLowerCase(Locale.ROOT);
                if (h.getKey().equalsIgnoreCase("Sec-Fetch-Dest")) dest = h.getValue().toLowerCase(Locale.ROOT);
            }
        }
        switch (dest) {
            case "script": case "worker": case "sharedworker": return Filters.SCRIPT;
            case "image": return Filters.IMAGE;
            case "style": return Filters.STYLE;
            case "iframe": case "frame": return Filters.FRAME;
            case "font": return Filters.FONT;
            case "audio": case "video": case "track": return Filters.MEDIA;
            case "object": case "embed": return Filters.OBJECT;
            default: break;
        }
        if (accept.startsWith("text/html")) return Filters.FRAME;
        if (accept.startsWith("text/css")) return Filters.STYLE;
        if (accept.startsWith("image/")) return Filters.IMAGE;
        if (accept.startsWith("application/json")) return Filters.XHR;
        if (url.startsWith("ws")) return Filters.SOCKET;
        int end = url.length();
        for (int i = 0; i < end; i++) if (url.charAt(i) == '?' || url.charAt(i) == '#') end = i;
        String path = url.substring(0, end).toLowerCase(Locale.ROOT);
        String ext = path.substring(Math.max(path.lastIndexOf('.'), path.lastIndexOf('/')) + 1);
        switch (ext) {
            case "js": case "mjs": return Filters.SCRIPT;
            case "css": return Filters.STYLE;
            case "png": case "jpg": case "jpeg": case "gif": case "webp": case "svg": case "ico": case "avif": return Filters.IMAGE;
            case "woff": case "woff2": case "ttf": case "otf": return Filters.FONT;
            case "mp4": case "webm": case "mp3": case "m4a": case "ogg": case "m3u8": case "ts": return Filters.MEDIA;
            case "json": return Filters.XHR;
            default: return Filters.UNKNOWN;
        }
    }
}
