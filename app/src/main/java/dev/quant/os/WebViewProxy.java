package dev.quant.os;

import android.util.Log;

import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;

import java.util.concurrent.Executor;

/**
 * Points every WebView in this process at a proxy. The rule has no DIRECT
 * fallback, so a dead tor fails pages instead of quietly using the real
 * connection.
 */
final class WebViewProxy {
    private static final String TAG = "QuantTor";
    private static final Executor DIRECT = new Executor() {
        @Override
        public void execute(Runnable r) {
            r.run();
        }
    };
    private static final Runnable DONE = new Runnable() {
        @Override
        public void run() {
        }
    };
    /* Nothing can answer here: apps cannot bind ports below 1024. */
    private static final String DEAD_END = "socks5://127.0.0.1:1";

    private WebViewProxy() {
    }

    /**
     * Send everything to a dead end. Used whenever Tor is not up. The override
     * is never cleared: clearing it means "connect directly", and WebSockets
     * never pass through shouldInterceptRequest, so an open page could then
     * reach its site from the phone's real address.
     */
    static boolean hold() {
        return apply(DEAD_END, DONE);
    }

    /**
     * Pass a rule such as "socks5://127.0.0.1:9050". The override is in force
     * only once `applied` runs, so nothing may load before that. Returns false
     * when it was not accepted: the caller must keep browsing closed.
     */
    static boolean apply(String rule, Runnable applied) {
        try {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                Log.e(TAG, "this WebView does not support proxy overrides");
                return false;
            }
            ProxyConfig config = new ProxyConfig.Builder().addProxyRule(rule).build();
            ProxyController.getInstance().setProxyOverride(config, DIRECT, applied);
            Log.i(TAG, "webview proxy " + rule);
            return true;
        } catch (Throwable e) {
            Log.e(TAG, "webview proxy could not be set: " + e);
            return false;
        }
    }
}
