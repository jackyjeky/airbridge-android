<p align="center">
  <img src="docs/assets/logo.png" width="112" alt="AirBridge logo: an emerald glassy squircle with two concentric frosted wave arcs opening upward and a white center dot">
</p>

# AirBridge

**Offline, lossless file transfer between Android and any browser.**
iPhone, iPad, Mac, Windows, Linux or ChromeOS: no internet, no app on the other side, and no re-compression. The files arrive exactly as they left.

**⬇️ [Download the latest APK](https://github.com/jackyjeky/airbridge-android/releases)** · the release carries a `SHA256SUMS.txt` you can verify.

[![Build AirBridge APK](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml)
[![Latest release](https://img.shields.io/github/v/release/jackyjeky/airbridge-android?label=release)](https://github.com/jackyjeky/airbridge-android/releases)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

<p align="center">
  <img src="docs/assets/demo.gif" width="760" alt="Animated AirBridge UI walkthrough: send files from Android, scan the QR, download in the browser and finish the transfer">
</p>
<p align="center"><em>Animated UI walkthrough (actual layout and flows — real hardware recordings coming soon).</em></p>

## Download & compatibility

| Path | What you get | Use it when |
|---|---|---|
| **Standard (Latest)** | The latest stable APK from [Releases](https://github.com/jackyjeky/airbridge-android/releases/latest) | You want the tested build with the default hotspot behaviour |
| **Experimental (Pre-release)** | The newest Pre-release, clearly marked experimental | You want the newest band/transfer experiments and will report back |

The Android side needs Android 8.0 (API 26) or newer. The other side only needs a browser: Safari on iPhone, iPad or Mac, Chrome or Edge on Windows, Linux or ChromeOS, or any modern browser on the same Wi-Fi. There is no separate "safe" or "public API" variant: one app, two release channels.

### Real-world benchmark

Xiaomi 17T (HyperOS) sending to a Poco F3 over the offline hotspot, measured on real hardware:

| Run | Average speed |
|---|---|
| 1 | 7.5 MB/s |
| 2 | 13.3 MB/s |
| 3 | 72.1 MB/s |
| 4 | 65.7 MB/s |
| 5 | 85.5 MB/s |

Peak: **129.0 MB/s**. These are real device numbers, not a promise: distance, interference and the file mix change them. The app shows no invented speed figures.

## Why another transfer app?

Sending a video from Android to iPhone usually means a cloud drive (uploaded twice, costs data), a chat app (compresses it), or a cable (drivers, iTunes). On a plane, in a car, or on a dead network, none of them work.

AirBridge turns the Android phone into a tiny local web server and hotspot. The iPhone only needs Safari.

![AirBridge feature showcase: Send and multi-file, offline hotspot QR with NFC, receive append and approval, security and one-time link](docs/assets/feature-showcase.png)

| | AirBridge | Quick Share | Cloud drive | Chat app | Cable |
|---|---|---|---|---|---|
| No internet | ✅ | ✅ (Android only) | ❌ | ❌ | ✅ |
| No app on iPhone | ✅ | ❌ | ❌ (drive app) | ❌ | ❌ |
| 0% compression | ✅ | ✅ | ✅ | ❌ often | ✅ |
| Cross-OS | ✅ any browser | Android / some Windows | ✅ | ✅ | drivers |
| No account | ✅ | ✅ | ❌ | ❌ | ✅ |

## How to use it (3 steps)

1. **Pick a side.** In AirBridge tap *Send*, choose photos, videos or any file; or tap *Receive* and start a session.
2. **Connect.** Scan the QR (or tap the phone with NFC). On the same Wi-Fi there is one QR; without a router AirBridge starts its own offline hotspot and shows a Wi-Fi QR first.
3. **Transfer.** The browser opens the AirBridge page by itself. Download the originals, or choose files to send back to Android. The session is one-shot and closes when it is done.

## Features

- **One smart flow.** An already-running Personal Hotspot, else your current Wi-Fi, else AirBridge's own offline hotspot. No mode switch to understand.
- **One shot per transfer, like AirDrop.** A finished or refused session closes its network and keeps the final card; the next transfer gets a new random token.
- **Two directions.** Android to any browser (share sheet or the app) and any browser to Android.
- **Files land in the right place.** Received media goes to `Pictures/AirBridge`, `Movies/AirBridge` or `Downloads/AirBridge` through MediaStore.
- **Live progress.** Ring, speed, smoothed time estimate; the URL QR can be tapped (show) or long-pressed (copy).
- **Optional NFC tap.** Opens the session URL on the other device while the session waits; the QR stays as backup. Works with Type 4 Tag v1.0 and v2.0.
- **Every file arrives on its own.** Several files download one by one (no ZIP); a 0% STORED ZIP stays available for big iOS batches.
- **Resumable.** Downloads answer HTTP `Range`; large uploads go in 8 MB chunks kept until the file is complete.
- **Session token and optional PIN.** `/s/<token>` in every URL, plus an optional 4-digit PIN.
- **Quick Settings tile, launcher shortcuts, desktop drag-and-drop, local history.**
- **No paired accounts, no cloud, no telemetry.**

Between two Android phones, Quick Share is still quicker. AirBridge is for the cross-OS cases where the other side only has a browser.

## FAQ & troubleshooting

<details>
<summary>The offline hotspot keeps dropping back to Wi-Fi?</summary>

Keep Wi-Fi switched on while the offline hotspot runs: Android's LocalOnlyHotspot needs the radio. Your mobile data can stay off. If your router is nearby, AirBridge may prefer shared Wi-Fi first - that is intentional and usually faster.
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

<details>
<summary>How do I get 5 GHz speed for multi-GB files?</summary>

Turn on the phone's Personal Hotspot with the band set to 5 GHz and AirBridge picks it up automatically. Its own LocalOnlyHotspot uses the system band: `compileSdk 34` has no public API to request 5 GHz.
</details>

## Build from source

```bash
# JDK 17 + Android SDK (compileSdk 34)
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The APK is in `app/build/outputs/apk/debug/`. No Android SDK? Push a branch: GitHub Actions runs the same commands.

**Verify a release APK:**
```bash
sha256sum -c SHA256SUMS.txt
```

## Architecture

![AirBridge architecture diagram: Android Ktor server and hotspot, browser client, token-scoped session URL, CSP nonce, upload gate, parallel Range download ledger and 0% STORED ZIP](docs/assets/architecture.svg)

The Android phone is the server: a Ktor CIO instance under `/s/{token}`, reached over the current Wi-Fi or its own LocalOnlyHotspot. The browser only needs the page it serves; NFC can hand the same URL over with a tap.

## Tech

Kotlin 2.0 · Jetpack Compose (Material 3) · Ktor 2.3 CIO server · ZXing QR · coroutines · minSdk 26, compile/target SDK 34.

## Security & privacy

Every session URL carries a random 16-character token; other paths get a 403 page, and the `Host` header must be the server's own address (no DNS rebinding). An optional PIN locks the session after five wrong tries. Responses carry strict security headers and a per-page CSP nonce, and the page has no inline event handlers. Backups are off (`allowBackup="false"`). Full model: [SECURITY.md](SECURITY.md).

## Contributing

Bug reports, ideas and PRs are welcome: [CONTRIBUTING.md](CONTRIBUTING.md) · [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

## License

[MIT](LICENSE) © 2026 jackyjeky
