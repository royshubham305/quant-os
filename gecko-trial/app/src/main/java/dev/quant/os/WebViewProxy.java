package dev.quant.os;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.mozilla.geckoview.GeckoPreferenceController;
import org.mozilla.geckoview.GeckoPreferenceController.GeckoPreference;
import org.mozilla.geckoview.GeckoPreferenceController.SetGeckoPreference;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Trial stand-in for Quant's WebViewProxy: same two calls, but Gecko's own
 * preferences. The engine starts on the dead end (see TrialActivity.CONFIG).
 */
final class WebViewProxy {
    private static final String TAG = "QuantTrial";
    private static final int USER = GeckoPreferenceController.PREF_BRANCH_USER;
    private static final int DEAD_PORT = 1;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    /* The newest request wins; an older one must not report success. */
    private static final AtomicInteger LAST = new AtomicInteger();

    private WebViewProxy() {
    }

    static boolean hold() {
        return set(DEAD_PORT, null);
    }

    static boolean apply(String rule, Runnable applied) {
        try {
            return set(Integer.parseInt(rule.substring(rule.lastIndexOf(':') + 1)), applied);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean set(final int port, final Runnable applied) {
        final int turn = LAST.incrementAndGet();
        UI.post(new Runnable() {
            @Override
            public void run() {
                if (turn != LAST.get()) return;
                List<SetGeckoPreference<?>> wanted = Arrays.<SetGeckoPreference<?>>asList(
                        SetGeckoPreference.setIntPref("network.proxy.type", 1, USER),
                        SetGeckoPreference.setStringPref("network.proxy.socks", "127.0.0.1", USER),
                        SetGeckoPreference.setIntPref("network.proxy.socks_port", port, USER));
                GeckoPreferenceController.setGeckoPrefs(wanted).then(done ->
                        GeckoPreferenceController.getGeckoPrefs(Arrays.asList(
                                "network.proxy.type", "network.proxy.socks_port",
                                "network.proxy.failover_direct"))
                ).accept(found -> {
                    boolean ok = matches(found, "network.proxy.type", 1)
                            && matches(found, "network.proxy.socks_port", port)
                            && matches(found, "network.proxy.failover_direct", false);
                    Log.i(TAG, "proxy port " + port + " read back ok=" + ok);
                    if (ok && applied != null && turn == LAST.get()) applied.run();
                }, error -> Log.e(TAG, "proxy could not be set: " + error));
            }
        });
        return true;
    }

    interface Answer {
        void is(boolean ok);
    }

    /** Asks the running engine whether it really started on the dead end. */
    static void checkDeadEnd(Answer answer) {
        GeckoPreferenceController.getGeckoPrefs(Arrays.asList("network.proxy.type",
                "network.proxy.socks_port", "network.proxy.failover_direct",
                "network.proxy.allow_bypass", "media.peerconnection.enabled")).accept(
                found -> answer.is(matches(found, "network.proxy.type", 1)
                        && matches(found, "network.proxy.socks_port", DEAD_PORT)
                        && matches(found, "network.proxy.failover_direct", false)
                        && matches(found, "network.proxy.allow_bypass", false)
                        && matches(found, "media.peerconnection.enabled", false)),
                error -> answer.is(false));
    }

    private static boolean matches(List<GeckoPreference<?>> all, String name, Object want) {
        if (all == null) return false;
        for (GeckoPreference<?> p : all) {
            if (name.equals(p.pref)) return want.equals(p.getValue());
        }
        return false;
    }
}
