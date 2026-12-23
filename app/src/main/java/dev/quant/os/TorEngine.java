package dev.quant.os;

import android.annotation.TargetApi;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;

import org.json.JSONObject;
import org.torproject.jni.TorService;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Runs the bundled tor in this process and points the WebView at its SOCKS
 * port. No VPN: the shell is one WebView, so a per-app proxy carries all of its
 * traffic while Tor is on, and a failed proxy fails closed (no DIRECT fallback
 * is added). While Tor is not routed (off, starting, failed) every http(s)
 * request in the app is replaced with a held-off page, and the proxy points at
 * a dead end, so sockets the shell cannot intercept fail too.
 *
 * 1.8.3 could not start tor because its local relay passed empty
 * Socks5ProxyUsername/Password, which tor rejects as invalid config. This
 * engine has no relay step, so that whole failure was removed rather than
 * patched.
 */
public final class TorEngine {
    private static final String TAG = "QuantTor";
    private static final String VERSION = "0.4.9.17";
    private static final int BOOT_TIMEOUT_MS = 120_000;
    private static final Pattern PROGRESS = Pattern.compile("PROGRESS=(\\d+)");
    private static final Pattern PHASE_TAG = Pattern.compile("TAG=(\\S+)");

    private static final Object LOCK = new Object();

    private static volatile String state = "off";
    private static volatile String phase = "";
    private static volatile int progress = 0;
    private static volatile String error = "";
    private static volatile String probeError = "";
    private static volatile String exitIp = "";
    private static volatile Boolean verified = null;
    private static volatile long probeAt = 0;
    private static volatile boolean socksOpen = false;
    private static volatile int socksPort = 0;
    private static volatile int controlPort = 0;
    private static volatile boolean stopRequested = false;

    private static File dir;
    private static File logFile;
    private static File cookieFile;
    private static Thread torThread;
    private static TorService jni;

    /** Told on the UI thread whenever pages gain or lose the network. */
    interface GateListener {
        void onTorGate(boolean open);
    }

    private static final TorGate GATE = new TorGate();
    private static final List<GateListener> LISTENERS = new CopyOnWriteArrayList<>();
    private static boolean guarded;

    private TorEngine() {
    }

    /**
     * Call before any WebView loads a page. Puts the dead-end proxy in place
     * and gates service workers, whose requests never reach a WebViewClient.
     */
    static void guard() {
        synchronized (LOCK) {
            if (guarded) return;
            guarded = true;
            if (!GATE.isOpen()) WebViewProxy.hold();
        }
        if (Build.VERSION.SDK_INT >= 24) guardServiceWorkers();
    }

    /** Service worker requests skip the page's own client, so they get their own gate. */
    @TargetApi(24)
    private static void guardServiceWorkers() {
        try {
            ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebResourceRequest req) {
                    String host = req.getUrl() == null ? null : req.getUrl().getHost();
                    if (routed() && !AdBlock.blocked(host)) return null;
                    /* An error, not the held-off page: a worker may cache a 200. */
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Cache-Control", "no-store");
                    return new WebResourceResponse("text/plain", "utf-8", 503, "Held off",
                            headers, new ByteArrayInputStream(new byte[0]));
                }
            });
        } catch (Throwable e) {
            Log.e(TAG, "service worker gate could not be set: " + e);
        }
    }

    static void addGateListener(GateListener l) {
        LISTENERS.add(l);
    }

    static void removeGateListener(GateListener l) {
        LISTENERS.remove(l);
    }

    private static void tellListeners(final boolean open) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (GATE.isOpen() != open) return;
                for (GateListener l : LISTENERS) l.onTorGate(open);
            }
        });
    }

    /** Pages lose the network first, then the proxy moves to the dead end. */
    private static void closeGate() {
        boolean was = GATE.close();
        WebViewProxy.hold();
        if (was) tellListeners(false);
    }

    /** Bootstrap is done: route pages, and only then call it on. */
    private static void openGate() {
        boolean accepted;
        /* Locked so a stop cannot slip its dead end in before this rule. */
        synchronized (LOCK) {
            if (!"starting".equals(state)) return;
            final int ticket = GATE.arm();
            accepted = WebViewProxy.apply("socks5://127.0.0.1:" + socksPort, new Runnable() {
                @Override
                public void run() {
                    synchronized (LOCK) {
                        if (!"starting".equals(state) || !GATE.open(ticket)) return;
                        state = "on";
                    }
                    tellListeners(true);
                    probe();
                }
            });
        }
        if (!accepted) fail("this WebView cannot force the Tor proxy, so pages stay closed");
    }

    static String start(Context ctx) {
        synchronized (LOCK) {
            if (torThread != null && torThread.isAlive()) return state;
            try {
                dir = new File(ctx.getFilesDir(), "tor");
                if (!dir.isDirectory() && !dir.mkdirs()) {
                    return failNow("cannot create " + dir);
                }
                logFile = new File(dir, "notices.log");
                cookieFile = new File(dir, "control_auth_cookie");
                socksPort = freePort();
                controlPort = freePort();
                if (socksPort <= 0 || controlPort <= 0 || socksPort == controlPort) {
                    return failNow("no free local port for tor");
                }
            } catch (Exception e) {
                return failNow(String.valueOf(e));
            }
            state = "starting";
            phase = "";
            progress = 0;
            error = "";
            probeError = "";
            exitIp = "";
            verified = null;
            probeAt = 0;
            socksOpen = false;
            stopRequested = false;
            /* Traffic fails closed while tor comes up; openGate() switches to
               the SOCKS port once bootstrap is done. */
            GATE.close();
            if (!WebViewProxy.hold()) {
                return failNow("this WebView cannot force the Tor proxy, so Tor cannot start");
            }
            torThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    runTor();
                }
            }, "qz-tor");
            torThread.start();
            Thread watch = new Thread(new Runnable() {
                @Override
                public void run() {
                    watch();
                }
            }, "qz-tor-watch");
            watch.start();
            return "ok";
        }
    }

    static String stop() {
        synchronized (LOCK) {
            if (torThread == null || !torThread.isAlive()) {
                state = "off";
                closeGate();
                return "off";
            }
            stopRequested = true;
            state = "stopping";
            closeGate();
        }
        ctl("SIGNAL SHUTDOWN");
        try {
            torThread.join(6000);
        } catch (InterruptedException ignored) {
        }
        if (torThread != null && torThread.isAlive()) ctl("SIGNAL HALT");
        try {
            if (torThread != null) torThread.join(3000);
        } catch (InterruptedException ignored) {
        }
        state = "off";
        phase = "";
        progress = 0;
        exitIp = "";
        verified = null;
        probeAt = 0;
        socksOpen = false;
        socksPort = 0;
        return "off";
    }

    static String newIdentity() {
        if (!"on".equals(state)) return "off".equals(state) ? "no-tor" : "not-ready";
        String reply = ctl("SIGNAL NEWNYM");
        if (reply.contains("515")) return "no-control";
        if (!reply.contains("250")) return "error: no reply from the control port";
        exitIp = "";
        verified = null;
        probeAt = 0;
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ignored) {
                }
                runProbe();
            }
        }, "qz-tor-newnym-probe");
        t.start();
        return "ok";
    }

    static String probe() {
        if (!"on".equals(state)) return "not-ready";
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                runProbe();
            }
        }, "qz-tor-probe");
        t.start();
        return "ok";
    }

    /** True only while Tor is up and the SOCKS override is really in force. */
    static boolean routed() {
        return GATE.isOpen();
    }

    private static final String HELD_OFF_HTML =
            "<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'>"
                    + "<body style='background:#0b0e12;color:#e8edf2;font-family:system-ui,sans-serif;"
                    + "display:flex;align-items:center;justify-content:center;height:100vh;margin:0'>"
                    + "<div style='max-width:420px;text-align:center;padding:24px'>"
                    + "<div style='font-size:34px'>&#128274;</div>"
                    + "<h2 style='font-weight:600'>Tor is not running</h2>"
                    + "<p style='color:#9aa3ad;font-size:14px;line-height:1.6'>"
                    + "Pages stay closed while Tor is off, so no site can see this device&#8217;s real "
                    + "address. Turn Tor on in the Network or Identity app, then reload.</p>"
                    + "</div></body>";

    /** The page used in place of any site while Tor is not routed. */
    static WebResourceResponse heldOff() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Cache-Control", "no-store");
        return new WebResourceResponse("text/html", "utf-8", 200, "Held off", headers,
                new ByteArrayInputStream(HELD_OFF_HTML.getBytes(StandardCharsets.UTF_8)));
    }

    /** Navigate a WebView to the held-off page (for a click or a typed address). */
    static void showHeldOff(WebView view) {
        view.loadDataWithBaseURL(null, HELD_OFF_HTML, "text/html", "utf-8", null);
    }

    static String state() {
        return state;
    }

    /** Changes whenever the OS page has something new to show. */
    static String stateKey() {
        return state + "|" + exitIp + "|" + verified;
    }

    static String statusJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("available", true);
            o.put("state", state);
            o.put("builtin", true);
            o.put("builtinVersion", VERSION);
            o.put("builtinPhase", phase);
            o.put("builtinProgress", progress);
            o.put("builtinError", error);
            o.put("builtinLog", "error".equals(state) ? logTail() : "");
            o.put("error", error);
            o.put("orbot", false);
            if (socksPort > 0) {
                o.put("socksHost", "127.0.0.1");
                o.put("socksPort", socksPort);
                o.put("socksOpen", socksOpen);
            }
            if (!exitIp.isEmpty()) {
                o.put("IP", exitIp);
                o.put("exitIp", exitIp);
            }
            if (verified != null) o.put("torVerified", verified.booleanValue());
            if (probeAt > 0) o.put("probeAgeMs", System.currentTimeMillis() - probeAt);
            if (!probeError.isEmpty()) o.put("probeError", probeError);
        } catch (Exception ignored) {
        }
        return o.toString();
    }

    /* ---------------- tor thread ---------------- */

    private static void runTor() {
        TorService t = null;
        boolean created = false;
        int rc = -1;
        try {
            t = new TorService();
            created = t.createTorConfiguration();
            if (!created) {
                throw new IllegalStateException("libtor could not allocate a configuration");
            }
            if (!t.mainConfigurationSetCommandLine(arguments())) {
                throw new IllegalStateException("libtor rejected the command line");
            }
            rc = t.runMain();
        } catch (Throwable e) {
            Log.e(TAG, "tor failed", e);
            if (!stopRequested) fail(String.valueOf(e));
        } finally {
            if (created) {
                try {
                    t.mainConfigurationFree();
                } catch (Throwable ignored) {
                }
            }
            if (stopRequested) {
                state = "off";
            } else if (!"error".equals(state)) {
                if (rc != 0) {
                    fail("tor exited with code " + rc + " — " + lastLogLine());
                } else {
                    fail(("on".equals(state) ? "tor stopped by itself — "
                            : "tor stopped before it finished bootstrapping — ") + lastLogLine());
                }
            }
        }
    }

    private static String[] arguments() {
        return new String[]{
                "tor",
                "--RunAsDaemon", "0",
                "--ignore-missing-torrc",
                "--DataDirectory", dir.getAbsolutePath(),
                "--ControlPort", "127.0.0.1:" + controlPort,
                "--CookieAuthentication", "1",
                "--CookieAuthFile", cookieFile.getAbsolutePath(),
                "--SocksPort", "127.0.0.1:" + socksPort,
                "--ClientOnly", "1",
                "--AvoidDiskWrites", "1",
                "--SafeLogging", "1",
                "--TruncateLogFile", "1",
                "--Log", "notice file " + logFile.getAbsolutePath()
        };
    }

    /* ---------------- bootstrap monitor ---------------- */

    private static void watch() {
        long deadline = System.currentTimeMillis() + BOOT_TIMEOUT_MS;
        boolean opening = false;
        while (torThread != null && torThread.isAlive()) {
            try {
                if ("starting".equals(state)) {
                    String reply = ctl("GETINFO status/bootstrap-phase");
                    Matcher m = PROGRESS.matcher(reply);
                    if (m.find()) {
                        int p = Integer.parseInt(m.group(1));
                        if (p > progress) progress = p;
                        Matcher t = PHASE_TAG.matcher(reply);
                        if (t.find()) phase = t.group(1);
                        if (progress >= 100 && !opening) {
                            opening = true;
                            openGate();
                        }
                    }
                    if (System.currentTimeMillis() > deadline) {
                        fail("tor did not finish bootstrapping within two minutes — " + lastLogLine());
                        /* Let the thread end, or the next start is refused. */
                        ctl("SIGNAL HALT");
                        break;
                    }
                }
                socksOpen = canConnect(socksPort);
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                break;
            }
        }
    }

    /* ---------------- control port ---------------- */

    private static String ctl(String command) {
        if (controlPort <= 0) return "!control port not set";
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", controlPort), 2000);
            s.setSoTimeout(500);
            String cookie = cookieHex();
            OutputStream out = s.getOutputStream();
            out.write(("AUTHENTICATE " + cookie + "\r\n" + command + "\r\n")
                    .getBytes(StandardCharsets.ISO_8859_1));
            out.flush();
            BufferedReader in = new BufferedReader(new InputStreamReader(
                    s.getInputStream(), StandardCharsets.ISO_8859_1));
            StringBuilder sb = new StringBuilder();
            while (sb.length() < 4096) {
                String line;
                try {
                    line = in.readLine();
                } catch (IOException timeout) {
                    break;
                }
                if (line == null) break;
                sb.append(line).append('\n');
                if (line.startsWith("5")) break;
            }
            return sb.toString();
        } catch (Exception e) {
            return "!" + e;
        } finally {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static String cookieHex() {
        try (InputStream in = new FileInputStream(cookieFile)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[64];
            int n;
            while ((n = in.read(b)) > 0) buf.write(b, 0, n);
            byte[] raw = buf.toByteArray();
            StringBuilder sb = new StringBuilder(raw.length * 2);
            for (byte x : raw) sb.append(String.format("%02x", x & 0xff));
            return sb.toString();
        } catch (IOException e) {
            return "";
        }
    }

    /* ---------------- exit check ---------------- */

    private static void runProbe() {
        Socket s = new Socket();
        verified = null;
        probeError = "";
        try {
            s.connect(new InetSocketAddress("127.0.0.1", socksPort), 5000);
            s.setSoTimeout(30000);
            InputStream in = s.getInputStream();
            OutputStream out = s.getOutputStream();

            out.write(new byte[]{5, 1, 0});
            out.flush();
            byte[] greet = new byte[2];
            readFully(in, greet, 2);
            if (greet[0] != 5 || greet[1] != 0) throw new IOException("SOCKS greeting refused");

            byte[] host = "check.torproject.org".getBytes(StandardCharsets.US_ASCII);
            byte[] req = new byte[5 + host.length + 2];
            req[0] = 5;
            req[1] = 1;
            req[2] = 0;
            req[3] = 3;
            req[4] = (byte) host.length;
            System.arraycopy(host, 0, req, 5, host.length);
            req[5 + host.length] = 0x01;
            req[6 + host.length] = (byte) 0xbb;
            out.write(req);
            out.flush();

            byte[] head = new byte[4];
            readFully(in, head, 4);
            if (head[0] != 5 || head[1] != 0) throw new IOException("SOCKS connect refused (code " + head[1] + ")");
            int skip = head[3] == 1 ? 4 : head[3] == 4 ? 16 : in.read() & 0xff;
            readFully(in, new byte[skip + 2], skip + 2);

            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket tls = (SSLSocket) factory.createSocket(s, "check.torproject.org", 443, true);
            tls.startHandshake();
            tls.getOutputStream().write(("GET /api/ip HTTP/1.1\r\n"
                    + "Host: check.torproject.org\r\n"
                    + "User-Agent: Quant-OS\r\n"
                    + "Connection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));

            ByteArrayOutputStream body = new ByteArrayOutputStream();
            byte[] b = new byte[2048];
            int n;
            while ((n = tls.getInputStream().read(b)) > 0) {
                body.write(b, 0, n);
                if (body.size() > 64 * 1024) break;
            }
            String text = body.toString("UTF-8");
            int open = text.indexOf('{');
            int close = text.lastIndexOf('}');
            if (open < 0 || close <= open) throw new IOException("no JSON from check.torproject.org");
            JSONObject o = new JSONObject(text.substring(open, close + 1));
            String ip = o.optString("IP", o.optString("real_ip", ""));
            boolean isTor = o.optBoolean("IsTor", false) || o.optBoolean("tor", false);
            exitIp = ip;
            verified = isTor;
            probeAt = System.currentTimeMillis();
            if (!isTor) probeError = "check.torproject.org answered from " + ip + " with IsTor=false";
        } catch (Exception e) {
            Log.w(TAG, "probe failed: " + e);
            verified = null;
            probeError = String.valueOf(e);
        } finally {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    /* ---------------- helpers ---------------- */

    private static void readFully(InputStream in, byte[] b, int len) throws IOException {
        int off = 0;
        while (off < len) {
            int n = in.read(b, off, len - off);
            if (n < 0) throw new IOException("SOCKS stream closed");
            off += n;
        }
    }

    private static boolean canConnect(int port) {
        if (port <= 0) return false;
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress("127.0.0.1", port), 400);
            return true;
        } catch (IOException e) {
            return false;
        } finally {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static int freePort() {
        try (ServerSocket s = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            return s.getLocalPort();
        } catch (IOException e) {
            return -1;
        }
    }

    private static void fail(String why) {
        if (!"error".equals(state)) Log.e(TAG, why);
        synchronized (LOCK) {
            if (stopRequested) return;
            error = why;
            state = "error";
            socksOpen = false;
            closeGate();
        }
    }

    private static String failNow(String why) {
        error = why;
        state = "error";
        return "error: " + why;
    }

    private static String lastLogLine() {
        String tail = logTail();
        int at = tail.lastIndexOf('\n', tail.length() - 2);
        return at < 0 ? tail : tail.substring(at + 1).trim();
    }

    private static String logTail() {
        try (InputStream in = new FileInputStream(logFile)) {
            byte[] all = new byte[(int) Math.min(logFile.length(), 64 * 1024)];
            int off = 0;
            while (off < all.length) {
                int n = in.read(all, off, all.length - off);
                if (n < 0) break;
                off += n;
            }
            String text = new String(all, 0, off, StandardCharsets.UTF_8).trim();
            if (text.length() > 1500) text = text.substring(text.length() - 1500);
            return text;
        } catch (IOException e) {
            return "";
        }
    }
}
