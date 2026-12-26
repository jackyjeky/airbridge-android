<p align="center">
  <img src="docs/assets/logo.png" width="112" alt="AirBridge logo: an emerald glassy squircle with two concentric frosted wave arcs opening upward and a white center dot">
</p>

# AirBridge

**Fast, offline, original-quality file sharing for Android devices that don't have AirDrop in Quick Share yet** — zero app needed on iPhone, PC, Mac, or another Android device.

The Android phone becomes a tiny local web server and hotspot. The other side only needs a browser: no internet, no account, no re-compression.

**⬇️ [Download the latest APK](https://github.com/jackyjeky/airbridge-android/releases/latest)** · each release carries a `SHA256SUMS.txt` you can verify.

[![Build AirBridge APK](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml)
[![Latest release](https://img.shields.io/github/v/release/jackyjeky/airbridge-android?label=release)](https://github.com/jackyjeky/airbridge-android/releases)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)
![minSdk](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)

<p align="center">
  <img src="docs/assets/demo.gif" width="760" alt="Animated AirBridge v2.4.0 native Apple iOS AirDrop UI walkthrough: concentric #30D158 radar hero on pure OLED black, symmetric Send &amp; Receive Bento cards, iOS Modal Bottom Sheet file picker, Apple Wallet Pass QR with iOS Segmented Control, borderless Safari cards with Sticky Bottom Action Bar, LIVE preview, tabular progress telemetry, and iOS Bottom Sheet for AirBridgeLivePhoto">
</p>
<p align="center"><em>Animated UI walkthrough (actual layout and flows — real hardware recordings coming soon).</em></p>

## Why AirBridge?

AirDrop in Quick Share is rolling out to Android devices gradually, so many phones still cannot share directly with an iPhone. AirBridge fills that gap today: QR or NFC, a browser on the other side, and the original file arrives without a cable or a cloud round-trip.

If your phone already has AirDrop in Quick Share, the built-in feature is still the first choice. AirBridge stays useful for PC, Mac and any browser, and for its own offline hotspot when there is no router.

## Core principles

- **Fully offline.** The transfer runs on the local network: no cloud, no internet quota, no account.
- **Original bytes.** Files arrive byte-for-byte, with no compression or re-encoding.
- **Fast on local Wi-Fi.** The shortest path between two devices on the same network.
- **0 MB on the receiver.** A browser is enough on iPhone, another Android, Windows or Mac.

## How it works (3 steps)

1. **Pick a side.** In AirBridge tap *Send*, choose photos, videos or any file; or tap *Receive* and start a session.
2. **Connect.** Scan the QR (or tap the phone with NFC). On the same Wi-Fi there is one QR; without a router AirBridge starts its own offline hotspot and shows a Wi-Fi QR first.
3. **Transfer.** The browser opens the AirBridge page by itself. Download the originals, or choose files to send back to Android. The session is one-shot and closes when it is done.

## Features (v2.4.0)

- **Android Motion Photo → iOS Live Photo (100% original quality).** Detects Motion Photos (including XMP V2 Ultra HDR `GainMap` offsets, V1 `GCamera:MicroVideoOffset`, and ISO BMFF tail-scan fallback with anti-corruption guards) and streams still JPEG + embedded MP4 slices zero-copy under `/s/{token}/live/{fileId}/...` with HTTP `Range` support. On iPhone Safari, AirBridge keeps the same single file list and sticky bottom action bar: regular files download normally first, then a 1-tap Apple Shortcut ([`AirBridgeLivePhoto`](https://www.icloud.com/shortcuts/ef6c93d19e8247d5b), 1-time setup, 100% offline afterward) saves all Live Photos into Apple Photos—with optional inline `LIVE` video preview and automatic 100-item batch splitting.
- **Native Apple iOS Rebuild (AirDrop, Control Center iOS 18 & Apple Wallet).** Complete borderless visual overhaul across both Android Compose and Safari Web using pure OLED black (**`#000000`** / **`#1C1C1E`**) in Dark Mode and grouped iOS gray (**`#F2F2F7`** / **`#FFFFFF`**) in Light Mode, `26.dp` squircle corners, zero rigid card borders (`0` `BorderStroke` / `OutlinedButton`), vibrant **`#10B981`** / **`#30D158`** accents, and tabular telemetry. Android features a minimal `AirBridge` header with circular History/Settings buttons, a concentric pulsing AirDrop radar hero with device name & live status, a symmetric 2-column **`Send` / `Receive`** Bento Grid opening an iOS Modal Bottom Sheet picker, a single bottom history pill, and an Apple Wallet Pass QR card with a sliding iOS Segmented Control (`1 · Wi-Fi | 2 · Browser`). Safari Web matches the exact borderless iOS palette with grouped inset rows, `44px+` touch targets, smooth `LIVE` preview, a **Sticky Floating Bottom Action Bar**, iOS **Bottom Sheet modals**, strict zero-inline-style CSP, and zero external fonts or CDNs.
- **Same Network (Wi-Fi LAN) is the default.** Both devices on one router or Personal Hotspot: one QR, no setup.
- **Offline mode, automatic band.** `LocalOnlyHotspot` asks for `5 GHz` first (`setBand(BAND_5GHZ)` through a guarded `SoftApConfiguration` reflection), falls back once to the standard hotspot if the device or OS refuses, and keeps a small **2.4 GHz escape link** under QR 1 (highlighted after 15 s without a connected device) for 2.4 GHz-only receivers.
- **Optional NFC HCE.** Tap the top of the Android phone to open the same session link on an iPhone or another Android; the QR stays as backup. Type 4 Tag v1.0 and v2.0.
- **Two directions.** Android to any browser (share sheet or the app) and any browser to Android.
- **Files land in the right place.** Received media goes to `Pictures/AirBridge`, `Movies/AirBridge` or `Downloads/AirBridge` through MediaStore.
- **Every file arrives on its own.** Several files download one by one (no ZIP); a 0% STORED ZIP stays available for big iOS batches.
- **Resumable.** Downloads answer HTTP `Range`; large uploads go in 8 MB chunks kept until the file is complete.
- **English / Indonesian UI**, following the app and browser language.
- **Hidden Self Diagnostics.** Tap the radar or status line five times; the panel shows the hotspot band and mode, HCE state and the last upload summary.
- **Update check with SemVer**, pre-releases included (`2.0.8-exp.1` < `2.0.8`).
- **Quick Settings tile, launcher shortcuts, desktop drag-and-drop, local history.**
- **Session token and optional PIN.** `/s/<token>` in every URL, plus an optional 4-digit PIN.
- **No paired accounts, no cloud, no telemetry.**

Between two Android phones, Quick Share is still quicker. AirBridge is for the cross-OS case where the other side only has a browser.

![AirBridge v2.4.0 feature showcase: pure OLED black concentric AirDrop radar hero and symmetric Send/Receive Bento grid, borderless Safari iOS cards with Sticky Bottom Bar and iOS Bottom Sheet, Apple Wallet Pass QR with iOS Segmented Control, and tabular progress telemetry with strict CSP](docs/assets/feature-showcase.png)

<details>
<summary>Real device screenshots (Xiaomi 17T, HyperOS)</summary>

| Send | Receive | Shared Wi-Fi (1 QR) | Offline Hotspot (QR 1) | Browser Link (QR 2) |
| :---: | :---: | :---: | :---: | :---: |
| ![Send screen](docs/screenshots/home.jpg) | ![Receive screen](docs/screenshots/receive.jpg) | ![Shared Wi-Fi one QR](docs/screenshots/one-qr.jpg) | ![Offline hotspot Wi-Fi QR](docs/screenshots/hotspot-wifi.jpg) | ![Browser session QR](docs/screenshots/qr2-browser.jpg) |

</details>

## Download, install & compatibility

| Channel | What you get | Use it when |
|---|---|---|
| **Standard (`Latest`)** | The stable APK from [Releases → Latest](https://github.com/jackyjeky/airbridge-android/releases/latest) (`v2.4.0`) | Daily use |
| **Experimental (`Pre-release`)** | The newest Pre-release, clearly marked experimental | You want to try an experiment and will report back |

**Requirements:** the sending/hosting side runs Android 8.0+ (`minSdk = 26`). The receiving side needs any modern browser: Safari on iPhone/iPad/Mac, Chrome/Edge on Windows/Linux/ChromeOS, or another Android browser. iOS is supported as a receiver; an iOS sender is a roadmap exploration, not a shipped feature.

If the 5 GHz reflection is blocked by the OS, AirBridge does not crash: it falls back to the standard hotspot and, when needed, the 2.4 GHz link.

**Verify a download:**

```bash
sha256sum -c SHA256SUMS.txt
```

### Real-world benchmark

Real hardware, same local network, original files. Speeds vary with distance, interference, file mix and OS power management; these are measurements, not promises.

| Test | Device / version | Average | Peak |
|---|---|---|---|
| Send, Offline 5 GHz | Xiaomi 17T, `v2.0.7-exp.1` (startup ~111 ms) | 85.5 MB/s | 129.0 MB/s |
| Send, Offline 5 GHz | Xiaomi 17T, `v2.0.8-exp.1` | 82.3 MB/s | 123.4 MB/s |
| Receive, Offline 5 GHz (327.5 MB, Wi-Fi STA on) | Xiaomi 17T ← Poco F3, `v2.0.9` | 26.1 MB/s | 26.3 MB/s |
| Receive, Offline 5 GHz (Wi-Fi STA off, ~10.6–12.5 s) | Xiaomi 17T ← Poco F3, `v2.0.9` | 30.9 MB/s | 31.3 MB/s |
| Receive, Offline 5 GHz (Wi-Fi STA on) | Xiaomi 17T ← Poco F3, `v2.0.8` | 28.9 MB/s | 29.1 MB/s |

The earlier five-run send series (7.5, 13.3, 72.1, 65.7 and 85.5 MB/s) was recorded before each run had a mode label, so the lowest numbers are not attributed to a specific band here. Same-network and 2.4 GHz fallback runs will be added once they are measured separately.

## Design decisions & archived experiments

These branches stay archived as Pre-releases; they are not merged into `main`.

- **Dual-band bridged LOHS (`v2.0.8-exp.1`, `exp/lohs-dualband-probe`).** Wi-Fi Analyzer on the Xiaomi 17T showed `setBands([1, 2])` still transmitting only on 5 GHz (Channel 149) with no 2.4 GHz signal. Startup was also slower (~213 ms vs ~111 ms) and the reported band could hide the 2.4 GHz escape link. Closed.
- **Parallel chunked upload (`v2.1.0-exp.1`, `exp/parallel-upload`).** On a 327.5 MB file (4 workers × 8 MB), the `finalize` step (`cacheDir` → `MediaStore`) took 5.4–5.6 s and needed about 2× the file size in temporary space, so the total dropped to 17.2–18.7 MB/s (`net` 26.6–32.9 MB/s) — slower end-to-end than the single-stream `v2.0.9`. Closed.

## Known limitations & troubleshooting

- **Speeds differ by phone, OS and band.** 5 GHz is faster but needs OS support; 2.4 GHz is the compatible fallback. There is no absolute guarantee on any device.
- **Internet-sharing mode needs Wi-Fi on.** The offline hotspot needs the Wi-Fi radio; mobile data can stay off.
- **Motion Photos / Live Photos across Android ↔ iPhone.**
  - **Android → iOS:** Supported at 100% original resolution (including Ultra HDR `GainMap` offset handling) via the 1-tap [`AirBridgeLivePhoto`](https://www.icloud.com/shortcuts/ef6c93d19e8247d5b) Apple Shortcut (1-time setup, 100% offline afterward); without the Shortcut, Safari still downloads the untouched original `.jpg` as a still photo.
  - **Android → Android:** Preserves Motion Photos byte-for-byte directly with no Shortcut needed.
  - **iPhone Safari → Android:** Safari's web photo picker still exposes only the still image of an iOS Live Photo, not its paired `.MOV` clip (an iOS WebKit picker limit).
- **iOS Safari photo picker conversion.** When uploading from the iPhone Photo Library in Safari, iOS defaults to *Most Compatible* and may convert `HEIC` to `JPG` before the file reaches AirBridge; choose **Options → Format: Current** or upload from the **Files** app for untouched originals.
- **App & browser boundaries (not OS-level AirDrop / Quick Share).** As a standard user-space Android app paired with a browser, AirBridge cannot use Apple AWDL or system-level background wake-up, and non-Apple video containers (`MKV`, `WEBM`) arrive intact in iPhone Files but need a third-party player such as VLC to play on iOS.
- **mDNS/SSDP `SocketException` messages** can appear when Wi-Fi STA is off; they do not affect the QR or NFC flow.
- **Android below 8.0** is not supported.

<details>
<summary>How do Motion Photos / Live Photos work across Android ↔ iPhone?</summary>

- **Android → iOS:** Android Motion Photos embed the short `.mp4` clip at the tail of a single `.jpg` file, while Apple Photos requires a paired still + video imported through `PhotoKit` (which Safari itself cannot call). Starting in `v2.1.0`, AirBridge parses the Motion Photo bounds zero-copy and streams `/live/{fileId}/still.jpg` and `/live/{fileId}/motion.mp4` to the 1-tap [`AirBridgeLivePhoto`](https://www.icloud.com/shortcuts/ef6c93d19e8247d5b) Apple Shortcut (1-time setup, 100% offline afterward) to save real Live Photos into Apple Photos at full quality. If you skip the Shortcut, you still get the untouched original `.jpg` (still frame on iPhone, full motion on Android).
- **iPhone Safari → Android:** iOS Safari's file picker strips the `.MOV` sidecar from Live Photos and exposes only the still image to web pages, so AirBridge cannot receive the motion clip directly from Safari.
</details>

<details>
<summary>The iPhone downloaded a ZIP but Files cannot open it?</summary>

The ZIP is written with the STORED method (0% compression) on purpose, so Files can extract it without error. Tap the `.zip` in Files to unpack; the files inside are byte-identical originals.
</details>

<details>
<summary>A large video stops on HyperOS?</summary>

Set Battery saver for AirBridge to **No restrictions** (the in-app stability tip opens that screen). The transfer keeps the CPU and Wi-Fi awake, but HyperOS can still kill a backgrounded app.
</details>

<details>
<summary>Why HTTP and not HTTPS?</summary>

The server is a phone on a local network with no certificate it could honestly present. The random session token keeps other pages out, but it is not encryption: use it on networks you trust. See [SECURITY.md](SECURITY.md).
</details>

## Build from source

```bash
# JDK 17 + Android SDK (compileSdk 34)
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The APK is in `app/build/outputs/apk/debug/`. No Android SDK? Push a branch: GitHub Actions runs the same commands.

## Architecture

![AirBridge v2.4.0 architecture diagram: pure OLED black borderless Android Compose Ktor CIO server with AirDrop radar home, symmetric Send/Receive Bento grid, MotionPhotoParser and zero-copy Live Photo slices, matched Safari iOS Web UI with Sticky Floating Bottom Action Bar and iOS Bottom Sheet AirBridgeLivePhoto bridge, token-scoped session URL, HostGuard, PIN, strict CSP nonce, upload gate, parallel Range download ledger and 0% STORED ZIP](docs/assets/architecture.svg)

The Android phone is the server: a Ktor CIO instance under `/s/{token}`, reached over the current Wi-Fi or its own LocalOnlyHotspot. The browser only needs the page it serves; NFC can hand the same URL over with a tap.

## Tech

Kotlin 2.0 · Jetpack Compose (Material 3) · Ktor 2.3 CIO server · ZXing QR · coroutines · minSdk 26, compile/target SDK 34.

## Security & privacy

Every session URL carries a random 16-character token; other paths get a 403 page, and the `Host` header must be the server's own address (no DNS rebinding). An optional PIN locks the session after five wrong tries. Responses carry strict security headers and a per-page CSP nonce, and the page has no inline event handlers or inline `style` attributes. Backups are off (`allowBackup="false"`). Please report vulnerabilities privately, as described in [SECURITY.md](SECURITY.md).

## Contributing

Bug reports, ideas and PRs are welcome: [CONTRIBUTING.md](CONTRIBUTING.md) · [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) · [CHANGELOG.md](CHANGELOG.md).

## Support

AirBridge is free and open source: fully offline, no ads, and no locked features. If it helped you and you want to say thanks, a donation is optional:

- Indonesia (QRIS / e-wallet): [Saweria](https://saweria.co/jackyjeky)

## License

[MIT](LICENSE) © 2026 jackyjeky
