/* Runs only in the OS page's top frame. Gives it window.TrialNative and
   reports what the page can do there. */
if (window === window.top) {
  const port = browser.runtime.connectNative("shell");
  const native = new window.Object();
  exportFunction(text => port.postMessage({ type: "echo", text: String(text) }), native, { defineAs: "echo" });
  window.wrappedJSObject.TrialNative = native;
  port.onMessage.addListener(m => {
    if (m.type === "echo") window.wrappedJSObject.__trialEcho = m.text;
  });

  const page = window.wrappedJSObject;
  const report = {};
  const test = (name, fn) => {
    try { report[name] = String(fn()); } catch (e) { report[name] = "FAILED " + e; }
  };
  test("bridgeVisibleAtStart", () => page.eval("typeof TrialNative.echo"));
  test("origin", () => page.eval("location.origin + ' ' + location.href"));
  test("secureContext", () => window.isSecureContext);
  test("localStorage", () => page.eval(
    "(function(){var n=+(localStorage.getItem('trial.runs')||0)+1;localStorage.setItem('trial.runs',n);return 'run '+n})()"));
  test("camera", () => page.eval("typeof (navigator.mediaDevices&&navigator.mediaDevices.getUserMedia)"));
  test("timezoneOffsetMin", () => page.eval("new Date().getTimezoneOffset()"));
  test("timezone", () => page.eval("Intl.DateTimeFormat().resolvedOptions().timeZone"));
  test("userAgent", () => navigator.userAgent);
  test("cores", () => navigator.hardwareConcurrency);
  test("backdropFilter", () => page.eval("CSS.supports('backdrop-filter','blur(3px)')"));
  test("webrtc", () => page.eval("typeof RTCPeerConnection"));

  window.addEventListener("load", () => setTimeout(() => {
    page.eval("TrialNative.echo('hello')");
    setTimeout(() => {
      test("bridgeRoundTrip", () => page.eval("window.__trialEcho"));
      test("osBooted", () => page.eval("!!(window.Q&&Q.wm)&&Object.keys(Q.apps).length+' apps'"));
      test("indexedDB", () => page.eval("typeof indexedDB"));
      port.postMessage({ type: "report", report });
    }, 1500);
  }, 1500));
}
