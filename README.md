<div align="center">

# Quant OS

[![License: MIT](https://img.shields.io/badge/License-MIT-1a1a1a?style=for-the-badge)](LICENSE)
[![GitHub stars](https://img.shields.io/github/stars/royshubham305/quant-os?style=for-the-badge&logo=github&logoColor=white)](https://github.com/royshubham305/quant-os)
[![Android](https://img.shields.io/badge/Android-app-1a1a1a?style=for-the-badge&logo=android&logoColor=white)](#build)

**An anonymous operating system that runs as an Android app.**

Tor is the only way out. Tor off means internet off.

### No Tor, no page

While Tor is off, Quant OS says Offline and every page stays closed. No site can see the real address of your phone.

![Quant OS desktop with Tor off](docs/screenshots/desktop-tor-off.png)

</div>

---

Quant OS is a small operating system inside one Android app. It has its own desktop, its own browser, and its own apps. Tor is built in, and it is the only path to the internet.

Turn Tor on and pages load through Tor. Turn Tor off and the internet is off too. Pages do not fall back to your normal connection. That is the whole point.

It also blocks ads and trackers, gives the whole system one identity, and runs old J2ME mobile Java games.

## What it can do

- **Tor inside the app.** Bundled libtor 0.4.9.17 starts inside Quant OS. Every WebView request and every network tool in the system goes to its SOCKS port. While Tor is not connected, requests are refused. There is no VPN service, so other apps on the phone are not routed.
- **Ads and trackers blocked early.** A blocklist of 139 hosts is checked on both browser surfaces before a request is made. The Web app also has a Shields panel with a count for each site and an unhide list.
- **One identity for the whole system.** Browser personas with user agent and client hints, editable hostname, MAC and private IP, cookie rules for each site, and a virtual egress address that changes when you rotate or burn the identity.
- **Two browsers.** A page surface inside the system window, and a full screen browser inside the app. Both can render as Desktop or Mobile, and both support HTML5 video in full screen.
- **Apps built in.** J2ME games, Files, Editor, Terminal, Notes, Music, Weather, Camera, Photos, Clock, Calendar, Calculator, and Settings.
- **Internet switch in the notification shade.** One button turns Tor, and so the internet, on or off. You do not need to open the app first.

The J2ME games are Snake, Brick, Tetris, Invaders, Pong, and Device Info.

You can also add your own: open J2ME Apps, press **Add .jar** and pick a Java phone game (MIDP 2.0, CLDC 1.1). It runs in a small Java machine inside Quant OS, with its own screen size, sound and saved games. A game has no network access, so it cannot leak your IP address. 3D (M3G) and online games do not work, AMR sounds stay silent, and Android System WebView must be version 67 or newer.

## Screenshots

From the 1.9.7 APK on a real phone, with Tor off, so you can see what the system does with no internet.

These were taken before the iOS look, so the home screen, dock and title bars are different now. The Tor behaviour they show is the same.

## Look

The shell follows iOS. On a phone there are paged home screens, a four-app dock, a home bar and grouped lists. Tap the home bar, swipe up on it, or tap Home to leave an app running and go home. The X in the title bar closes it, and so does Android Back. Pick Light, Dark or Terminal under Settings, Appearance.

| | |
| --- | --- |
| ![Boot](docs/screenshots/boot.png)<br>Boot. A dark screen with a progress bar, then the desktop | ![Desktop, Tor off](docs/screenshots/desktop-tor-off.png)<br>Desktop with Tor off. OFFLINE, Tor is off, internet off |
| ![Web app while Tor is off](docs/screenshots/web-app-tor-off.png)<br>Web app while Tor is off. The address shown is a placeholder from the identity | ![Page closed](docs/screenshots/tor-gate.png)<br>A site typed while Tor is off. The page stays closed |

## Quick Start

1. Install the APK on your phone. Build it yourself, see [Build](#build). There is no download link in this repo.
2. Open Quant OS. It boots to its own desktop.
3. Turn Tor on from inside the system, or from the Quant OS internet notification in the shade.
4. Wait for Tor to connect. Then open the Web app and browse.
5. Turn Tor off when you want the internet off. Pages will stay closed until Tor is back on.

## How the Tor gate works

This is the part that matters most, so here it is plainly.

- While Tor is off or still starting, every http and https page and subresource is blocked, in the shell and in both browsers. You see a Tor is not running page instead of the site. Pages open only after Tor has finished starting and Android confirms the proxy is in place.
- Network tools refuse too. Test, DNS lookup, Ping, Speed test, curl and wget, Weather, Maps, the reader, and the agent network tools all answer with one message, internet is off while Tor is off.
- While Tor is not up, the WebView proxy points at a dead end. It is never cleared, so WebSockets and service workers cannot fall back to your direct connection. If Tor stops or dies, open pages are closed, and they reopen when Tor is back.
- Web links never open in the phone's own browser, because that would skip Tor.
- Only the Quant OS notification can switch Tor from outside. Other apps cannot turn it off.
- Downloads are always paused, because Android DownloadManager cannot use the proxy.
- There are no GeoIP files in the app, so the identity card shows no exit country.
- The Network and Identity apps show a virtual egress address for your identity. It is made from the identity seed, it changes when you rotate or burn the identity, and it is labelled as a placeholder.

Tor was checked end to end on 22 Nov 2026. Start, bootstrap, then check.torproject.org reported IsTor as true, through the probe and through the WebView itself.

## Identity and privacy

Quant OS tries to make every site see the same made up identity, and nothing about the real phone.

- Cookie rules apply to the shell and to the in app browser. Session only, persistent, or blocked, set for each site.
- `assets/harden.js` runs at document start in every page and frame. It neutralises WebRTC, the device list from `navigator.mediaDevices.enumerateDevices`, `performance.memory`, the real time zone, canvas pixels, and rendered audio. Sites get UTC time through `Intl` and `Date`. Canvas reads get small noise. Audio buffer reads get very small noise.
- WebRTC and the device list are also stripped from child windows a page can reach through `iframe.contentWindow`. A sandboxed frame with no script keeps its own copy of the constructor, and leak test sites borrow it from there.
- The Quant OS page itself skips that script. Its clock, alarms, and calendar keep your real time zone.
- Camera and microphone need your say so. A site gets the camera only after an Android dialog. Remembered choices are for each site, and only the top level site can ask.
- `Accept-Language` is `en-US,en;q=0.9`. Client hints follow the persona you picked, instead of saying Android WebView.

### Limits, stated plainly

- Video calls inside Quant OS will not work. WebRTC is neutralised on purpose.
- Sites show UTC times, not your local time.
- Saved canvas images and audio differ by amounts no one can see or hear.
- A page that adds a frame and reads `windows[i]` in the same instant can still beat the sweep. Chromium has no coarser switch for this.
- `X-Requested-With` still carries the package name, `dev.quartz.os` in the release build. WebView 158 on the test phone has no API to turn it off.
- A Firefox or Safari persona cannot fully hide `sec-ch-ua`. The engine always stamps a Chrome brand list, so those personas send Chrome hints next to a Firefox or Safari user agent.
- Camera and microphone capture still work, behind the Android consent dialog.

## Browsers

| Surface | What it is |
| --- | --- |
| Web app page surface | A page inside the Quant OS window. Desktop and Mobile switch in its chrome, APK only. |
| Full screen in app browser | A browser that fills the screen. It always renders in Mobile mode, so sites fit a phone screen. |

Desktop mode uses the desktop user agent from your persona, with a wide viewport. Mobile mode uses the mobile user agent, with a device width viewport, and reloads the page. Your choice is remembered across launches.

Video full screen works in both browsers in 1.9.7. The video fills the whole screen, the system chrome and status bars step aside, and Back, or the exit button in the page, brings you back.

## Notification switch

While the app is running, an ongoing notification called Quant OS internet shows whether Tor is on. It has one button, Turn internet on or Turn internet off.

The button opens the app and switches Tor through the system page itself, so the title bar, Network app, and Identity card all refresh. The text follows the real state every two seconds, including Tor is starting with a percent.

On Android 13 and above, the app asks once for notification permission. If you say no, the shortcut is absent and nothing else changes. The notification goes away when the app closes, because Tor dies with it.

## Build

The Java machine and the phone library for J2ME games are in `j2me/`. After changing them, run `j2me/build.sh`; it puts them into `quant-os.html`. The app build itself does not need this step.

You need JDK 17 or above, and Android SDK platform 34 with build tools 34.0.0. Point to the SDK with `ANDROID_HOME`, or with a `local.properties` file that contains `sdk.dir=/path/to/sdk`. That file is not shipped in the repo.

```bash
./gradlew assembleRelease
```

The output is `app/build/outputs/apk/release/app-release.apk`. It is signed v1, v2, and v3 when release signing material is present. Without it, you get `app-release-unsigned.apk`.

For a debug build with no signing setup:

```bash
./gradlew assembleDebug
```

To include x86_64 for emulators, add `-PwithX86`. The normal APK bundles libtor for arm64-v8a.

## Signing, read this before you ship

The release keystore and `signing.properties` are kept out of version control on purpose, see `.gitignore`. Whoever holds both can sign an update that Android accepts as this app. Without them, a release build is simply unsigned.

The shipped app is signed with a key made for this project. The original 1.x key was lost, so this is a new package identity. Android will refuse to install it over an older Quant build signed with the old key. Uninstall that copy first.

Keep your keystore safe. Lose it, and no future update can install over the app. If you contribute, you can use your own key. A debug signed APK, or one signed with a different key, needs the old copy uninstalled before it will install.

## Version and layout

Code package is `dev.quant.os`. The install ID, the applicationId, is `dev.quartz.os`, so a phone that already has the app updates in place instead of getting a second copy.

Version 1.9.7, versionCode 197, minSdk 23, target and compile SDK 34.

```text
app/src/main/AndroidManifest.xml                    Package, permissions, both activities
app/src/main/java/dev/quant/os/MainActivity.java    Shell, asset origin, identity store
app/src/main/java/dev/quant/os/NativeSurface.java   Native WebView surface for the browser app
app/src/main/java/dev/quant/os/BrowserActivity.java Full in app browser, quant-browse links
app/src/main/java/dev/quant/os/AdBlock.java         Static host blocklist
app/src/main/java/dev/quant/os/Handoff.java         quant-open and quant-browse URL parsing
app/src/main/java/dev/quant/os/TorEngine.java       Runs libtor, control port, exit probe
app/src/main/java/dev/quant/os/TorGate.java         Decides when pages may use the network
app/src/main/java/dev/quant/os/WebViewProxy.java    Points every WebView at Tor, or at a dead end
app/src/main/java/dev/quant/os/TorNotification.java Shade notification that switches Tor
app/src/main/java/org/torproject/jni/TorService.java JNI holder for libtor, fixed package name
app/src/main/jniLibs/                               libtor.so, arm64-v8a and x86_64
app/src/main/assets/quant-os.html                   The system bundle
app/src/main/assets/harden.js                       Page hardening at document start
app/src/main/res/                                   Launcher icons, theme, boot colour, app name
app/src/test/java/dev/quant/os/AdBlockTest.java     Unit test for the blocklist
app/src/test/java/dev/quant/os/TorGateTest.java     Unit test for the Tor gate
docs/BUILD-VERIFICATION.md                          What was actually built and checked
docs/screenshots/                                   README screenshots
```

## How it works, in detail

- The page is served from `https://appassets.androidplatform.net` by a client that reads `assets/` directly. So localStorage, secure context APIs, and service workers behave as they do on the web, with no network connection.
- `assets/quant-os.html` has md5 `ba41c7ad82adc022bb1344a1e0d18fff`. Since 1.9.1 this file is the APK build, not a byte copy of the web edition. The APK replaces the `__QZ_TOKEN__` marker with a random token on every launch. Put the same file on a web server and the bridge stays dormant.
- Native bridge. The page calls `window.QuantNative`, which forwards to the Java object `__QzNative` with the launch token as the first argument. Every Java method checks the token. A third party iframe can reach the object but not the token, so its calls are ignored.
- Files. The Save and Download buttons write to the public Downloads folder through MediaStore on Android 10 and above. Below Android 10 they write to the app own external Downloads folder, which needs no storage permission.
- `BrowserActivity` and `AdBlock` were rebuilt from the 1.3.1 APK bytecode, because those two source files were not in the surviving source snapshot. Their behaviour matches the shipped app, toolbar, ad block interception, downloads, file and camera hand offs, and immersive mode. Decompiler artifacts were corrected, and the blocklist was checked host by host against the original 139 entries.

## Verification

Full detail is in `docs/BUILD-VERIFICATION.md`. The short version is here.

- The blocklist unit test passed, 5 out of 5.
- The 1.9.7 APK built at 4,503,318 bytes, arm64 only, signed v1, v2, and v3, zip aligned, versionCode 197 and versionName 1.9.7. It is copied to `dist/Quant-OS-1.9.7.apk`, md5 `dd0bbf9be6fff4b5880102d0d92bff3b`.
- On a real phone, YouTube ran in the full screen browser in mobile layout with everything on screen, and full screen covered the whole screen with Back returning to the page. The same worked in the Web app page surface.
- The same build was installed as a side by side test copy. The desktop boots, sites render inside the system window, the camera dialog works for Allow and for Deny, the Editor download wrote a file to the phone Downloads folder, and browserleaks.com/webrtc reported RTCPeerConnection as false, no local or public IP, and No Leak. The file picker was not exercised.
- Earlier builds checked the notification switch, the Offline state with Tor off, the Tor gate in both browsers, and check.torproject.org loading through Tor with the same exit the probe reported.

## License

MIT. See `LICENSE`.

Bundled parts keep their own licenses.

- libtor 0.4.9.17, in `jniLibs/libtor.so`. BSD-3-Clause, The Tor Project.
- `org.torproject.jni.TorService`, the JNI holder. Follows libtor BSD-3-Clause.
- androidx.webkit 1.13.0. Apache-2.0, The Android Open Source Project.
- JUnit 4.13.2, unit tests only. Eclipse Public License 1.0.
