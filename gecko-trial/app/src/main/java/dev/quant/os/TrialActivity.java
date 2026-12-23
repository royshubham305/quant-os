package dev.quant.os;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;
import org.mozilla.geckoview.GeckoPreferenceController;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.WebExtension;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/** One screen: the OS page below, a website surface on top, and a report. */
public final class TrialActivity extends Activity {
    private static final String TAG = "QuantTrial";
    static final String CONFIG = "prefs:\n"
            + "  network.proxy.type: 1\n"
            + "  network.proxy.socks: \"127.0.0.1\"\n"
            + "  network.proxy.socks_port: 1\n"
            + "  network.proxy.socks_version: 5\n"
            + "  network.proxy.socks5_remote_dns: true\n"
            + "  network.proxy.socks_remote_dns: true\n"
            + "  network.proxy.no_proxies_on: \"\"\n"
            + "  network.proxy.failover_direct: false\n"
            + "  network.proxy.allow_bypass: false\n"
            + "  network.proxy.allow_hijacking_localhost: true\n"
            + "  network.trr.mode: 5\n"
            + "  network.http.http3.enable: false\n"
            + "  network.dns.disablePrefetch: true\n"
            + "  network.prefetch-next: false\n"
            + "  network.predictor.enabled: false\n"
            + "  network.captive-portal-service.enabled: false\n"
            + "  network.connectivity-service.enabled: false\n"
            + "  media.peerconnection.enabled: false\n"
            + "  media.hls.enabled: false\n"
            + "  media.gmp-manager.updateEnabled: false\n"
            + "  privacy.resistFingerprinting: true\n"
            + "  toolkit.telemetry.enabled: false\n"
            + "  datareporting.healthreport.uploadEnabled: false\n";

    private static GeckoRuntime runtime;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final StringBuilder report = new StringBuilder();
    private final long begun = SystemClock.elapsedRealtime();
    private GeckoSession shell;
    private GeckoSession site;
    private GeckoView shellView;
    private GeckoView siteView;
    private TextView out;
    private EditText address;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        GeckoView shellView = new GeckoView(this);
        this.shellView = shellView;
        root.addView(shellView, new FrameLayout.LayoutParams(-1, -1));

        /* The question here: does a second engine view draw above the first? */
        siteView = new GeckoView(this);
        siteView.setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, dp(260), Gravity.TOP);
        lp.setMargins(dp(12), dp(110), dp(12), 0);
        siteView.setVisibility(View.GONE);
        root.addView(siteView, lp);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xE6202024);
        panel.setPadding(dp(8), dp(4), dp(8), dp(4));
        address = new EditText(this);
        address.setText("https://check.torproject.org/");
        address.setTextColor(Color.WHITE);
        address.setTextSize(13);
        address.setSingleLine(true);
        panel.addView(address);
        LinearLayout row = new LinearLayout(this);
        button(row, "Tor on", v -> new Thread(() ->
                note("tor start: " + TorEngine.start(getApplicationContext()))).start());
        button(row, "Tor off", v -> new Thread(() -> note("tor stop: " + TorEngine.stop())).start());
        button(row, "Open", v -> open(address.getText().toString()));
        button(row, "Hide", v -> siteView.setVisibility(View.GONE));
        button(row, "Copy", v -> {
            measure();
            ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("trial", report));
        });
        panel.addView(row);
        out = new TextView(this);
        out.setTextColor(0xFF9BE7B0);
        out.setTextSize(9);
        out.setTextIsSelectable(true);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(out);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, dp(150)));
        root.addView(panel, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);

        new Thread(() -> {
            try {
                long from = SystemClock.elapsedRealtime();
                boolean fresh = EngineFiles.prepare(getApplicationContext(),
                        percent -> note("unpacking " + percent + "%"));
                note((fresh ? "engine unpacked in ms: " : "engine already there, ms: ")
                        + (SystemClock.elapsedRealtime() - from));
                ui.post(this::openShell);
            } catch (Exception e) {
                Log.e(TAG, "engine files", e);
                note("ENGINE FILES FAILED " + e.getMessage());
            }
        }, "engine-files").start();
    }

    private void openShell() {
        if (isDestroyed()) return;
        try {
            startEngine();
        } catch (Exception | LinkageError e) {
            Log.e(TAG, "engine", e);
            note("ENGINE FAILED " + e);
            return;
        }
        shell = new GeckoSession();
        shell.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override
            public void onFirstContentfulPaint(GeckoSession s) {
                note("first paint after ms: " + (SystemClock.elapsedRealtime() - begun));
            }

            @Override
            public void onCrash(GeckoSession s) {
                note("SHELL CRASHED");
            }
        });
        shell.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onPageStop(GeckoSession s, boolean ok) {
                note("OS page loaded ok=" + ok + " after ms: "
                        + (SystemClock.elapsedRealtime() - begun));
            }
        });
        shell.open(runtime);
        shellView.setSession(shell);

        runtime.getWebExtensionController()
                .ensureBuiltIn("resource://android/assets/ext/", "bridge@quant.os")
                .accept(ext -> WebViewProxy.checkDeadEnd(ok -> {
                    /* If the config file was not read, nothing may load. */
                    note("engine started on the dead end: " + ok);
                    if (ok) connect(ext);
                }), e -> note("EXTENSION FAILED " + e));

        ui.postDelayed(new Runnable() {
            private String last = "";

            @Override
            public void run() {
                String now = TorEngine.stateKey();
                if (!now.equals(last)) note("tor: " + now + " routed=" + TorEngine.routed());
                last = now;
                ui.postDelayed(this, 1000);
            }
        }, 1000);
        ui.postDelayed(this::measure, 20000);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!BuildConfig.HOOKS) return;
        String url = intent.getStringExtra("url");
        int socks = intent.getIntExtra("socks", 0);
        if (intent.getBooleanExtra("direct", false)) {
            GeckoPreferenceController.setGeckoPref("network.proxy.type", 0,
                    GeckoPreferenceController.PREF_BRANCH_USER)
                    .accept(v -> open(url), e -> note("direct failed " + e));
        } else if (socks > 0) {
            WebViewProxy.apply("socks5://127.0.0.1:" + socks, () -> open(url));
        } else {
            WebViewProxy.hold();
            if (url != null) ui.postDelayed(() -> open(url), 1500);
        }
    }

    private void startEngine() throws Exception {
        if (runtime != null) return;
        File config = new File(getFilesDir(), "gecko.yaml");
        try (FileOutputStream f = new FileOutputStream(config)) {
            f.write(CONFIG.getBytes(StandardCharsets.UTF_8));
        }
        runtime = GeckoRuntime.create(getApplicationContext(), new GeckoRuntimeSettings.Builder()
                .configFilePath(config.getAbsolutePath())
                .consoleOutput(true)
                .build());
    }

    private void connect(WebExtension ext) {
        WebExtension.MessageDelegate delegate = new WebExtension.MessageDelegate() {
            @Override
            public void onConnect(WebExtension.Port port) {
                port.setDelegate(new WebExtension.PortDelegate() {
                    @Override
                    public void onPortMessage(Object message, WebExtension.Port from) {
                        heard((JSONObject) message, from);
                    }
                });
            }
        };
        ext.setMessageDelegate(delegate, "background");
        shell.getWebExtensionController().setMessageDelegate(ext, delegate, "shell");
        shell.loadUri("resource://android/assets/quant-os.html");
    }

    private void heard(JSONObject m, WebExtension.Port from) {
        String type = m.optString("type");
        if ("echo".equals(type)) {
            from.postMessage(m);
        } else if ("report".equals(type)) {
            JSONObject r = m.optJSONObject("report");
            if (r == null) return;
            for (Iterator<String> it = r.keys(); it.hasNext(); ) {
                String k = it.next();
                note(k + ": " + r.optString(k));
            }
        } else {
            note("extension " + m);
        }
    }

    /** Same rule as Quant: no website while Tor is not routed, unless forced to test it. */
    private void open(String url) {
        if (site == null) {
            site = new GeckoSession(new GeckoSessionSettings.Builder().contextId("trial").build());
            site.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
                @Override
                public org.mozilla.geckoview.GeckoResult<String> onLoadError(GeckoSession s,
                        String uri, org.mozilla.geckoview.WebRequestError e) {
                    note("site error code=" + e.code + " category=" + e.category);
                    return null;
                }
            });
            site.setContentDelegate(new GeckoSession.ContentDelegate() {
                @Override
                public void onTitleChange(GeckoSession s, String title) {
                    note("site title: " + title);
                }
            });
            site.open(runtime);
            siteView.setSession(site);
        }
        siteView.setVisibility(View.VISIBLE);
        /* On purpose not held back: with Tor off this must fail, which shows
           the engine itself refuses to connect directly. */
        note("open with routed=" + TorEngine.routed() + " " + url);
        site.loadUri(url);
    }

    private void measure() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        int total = 0;
        int count = 0;
        for (ActivityManager.RunningAppProcessInfo p : am.getRunningAppProcesses()) {
            if (p.uid != Process.myUid()) continue;
            Debug.MemoryInfo[] info = am.getProcessMemoryInfo(new int[]{p.pid});
            total += info[0].getTotalPss();
            count++;
        }
        note("memory MB: " + total / 1024 + " in " + count + " processes");
    }

    private void button(LinearLayout row, String label, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(10);
        b.setOnClickListener(click);
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private void note(String line) {
        Log.i(TAG, line);
        ui.post(() -> {
            report.append(line).append('\n');
            out.setText(report);
        });
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
