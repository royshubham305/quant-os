package dev.quant.os;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import android.webkit.WebStorage;

import androidx.webkit.WebStorageCompat;
import androidx.webkit.WebViewFeature;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Remembers which hosts were loaded, so Burn can wipe what they stored. The OS
 * page lives in the same WebView storage, so "delete everything" would also
 * delete the user's notes, files and settings.
 */
final class SiteData {
    private static final String TAG = "QuantOS";
    private static final String KEY = "hosts";
    private static final Set<String> SEEN =
            Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private static SharedPreferences prefs;

    private SiteData() {
    }

    static synchronized void init(Context c) {
        if (prefs != null) return;
        prefs = c.getApplicationContext().getSharedPreferences("site-data", Context.MODE_PRIVATE);
        SEEN.addAll(prefs.getStringSet(KEY, Collections.<String>emptySet()));
    }

    /** Called for every request that is really sent, from any thread. */
    static void seen(String host) {
        if (wipeable(host) && SEEN.add(host)) save();
    }

    /** False for the OS page's own site: Burn must never touch that. */
    static boolean wipeable(String host) {
        return host != null && !host.isEmpty()
                && !host.equals(MainActivity.ORIGIN_SITE)
                && !host.endsWith("." + MainActivity.ORIGIN_SITE);
    }

    private static synchronized void save() {
        if (prefs != null) prefs.edit().putStringSet(KEY, new HashSet<>(SEEN)).apply();
    }

    /**
     * Wipes cookies, cache, localStorage, IndexedDB and workers of every
     * remembered site. UI thread. Returns false when this WebView is too old
     * to do that; the hosts are then kept, so a later Burn can finish the job.
     */
    static boolean burn() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA)) return SEEN.isEmpty();
        boolean all = true;
        for (final String host : new HashSet<>(SEEN)) {
            try {
                WebStorageCompat.deleteBrowsingDataForSite(WebStorage.getInstance(), host, new Runnable() {
                    @Override
                    public void run() {
                        /* Forgotten only once the wipe has finished. */
                        SEEN.remove(host);
                        save();
                    }
                });
            } catch (RuntimeException e) {
                all = false;
                Log.w(TAG, "a site could not be wiped", e);
            }
        }
        return all;
    }
}
