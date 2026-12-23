/* Proves an ad host can be stopped inside the engine, and that Java hears it. */
const port = browser.runtime.connectNative("background");
browser.webRequest.onBeforeRequest.addListener(
  d => {
    const host = new URL(d.url).hostname;
    const hit = host === "doubleclick.net" || host.endsWith(".doubleclick.net");
    if (hit) port.postMessage({ type: "blocked", host });
    return { cancel: hit };
  },
  { urls: ["<all_urls>"] },
  ["blocking"]
);
port.postMessage({ type: "ready" });
