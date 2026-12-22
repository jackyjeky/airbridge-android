# AirBridge

**Offline, two-way file transfer between Android and any other device's browser.** iPhone, iPad, Mac, Windows, Linux or ChromeOS: no internet, no app on the other side, and no re-compression — the files arrive exactly as they left.

**⬇️ [Download the latest APK](https://github.com/jackyjeky/airbridge-android/releases/latest)**

[![Build AirBridge APK](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml)
[![Latest release](https://img.shields.io/github/v/release/jackyjeky/airbridge-android?label=release)](https://github.com/jackyjeky/airbridge-android/releases/latest)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Ktor](https://img.shields.io/badge/Ktor-2.3-087CFA?logo=ktor&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/license-MIT-blue)

## The problem

Sending a video from an Android phone to an iPhone (or back) usually means one of: a cloud drive (uploads it twice, costs data), a chat app (compresses it), or a cable (drivers, iTunes). On a trip, a plane, or a dead Wi-Fi network, none of them work.

AirBridge turns the Android phone into a tiny local web server and hotspot. The iPhone only needs Safari:

- **0 MB of mobile data** - everything goes over a local Wi-Fi hotspot.
- **0% compression** - a single file is streamed bit for bit; several files are packed into a `.zip` with `Deflater.NO_COMPRESSION`.
- **0 apps on iOS** - the iPhone side is a web page served by the Android app.

## Features

- **One smart flow.** There is no mode switch: AirBridge uses a Personal Hotspot that is already on, else the Wi-Fi the phone is on, else it turns on its own offline hotspot. Before the other device connects you can still switch between the shared Wi-Fi and the offline hotspot.
- **One shot per transfer, like AirDrop.** One session moves one thing one way. When the transfer finishes or is refused, the network closes itself and the final card stays until you press Selesai; the next transfer starts a new session with a new token.
- **Two directions.** Android → any browser (share sheet or the app) and any browser → Android (upload from the page).
- **Knows who connected.** The Android UI names the other device from its browser: iPhone, iPad, Android, Mac, Windows PC, Linux or ChromeOS.
- **AirDrop-inspired UI** built with Jetpack Compose: a bottom sheet share screen, progress, and accept/decline cards.
- **Incoming transfers need your approval.** The Android side shows an accept/decline prompt before a byte is written.
- **Files land in the right place.** Received media goes to `Pictures/AirBridge`, `Movies/AirBridge`, or `Downloads/AirBridge` through MediaStore.
- **Works in the background.** A foreground service keeps the server and hotspot alive during a multi-gigabyte transfer.
- **Live progress.** The ring, the speed and a smoothed time estimate (`~2 mnt 10 dtk lagi`); a tap on the URL QR shows it, a long press copies the session link.
- **Launcher shortcuts.** A long press on the app icon offers Kirim File and Terima File.
- **iPhone connected state.** The QR steps advance on their own once the iPhone joins the hotspot, and the app says when Safari has opened the page.
- **Update check from GitHub Releases.** The app checks at most once a day (only with real internet); the download opens in the browser, so the app needs no install permission.
- **Optional NFC tap.** On a phone with NFC, holding it to the other device opens the session URL while the session waits; the QR stays as the backup.
- **Every file arrives on its own.** Sending several files downloads each original separately (no ZIP), and the progress ring spans the whole set. A ZIP with the Store method (0%) stays as an option for large batches on iOS Safari.
- **Byte proof.** Each download carries `X-AirBridge-Bytes`, and `/api/verify/{id}` returns the exact byte count and SHA-256 of the original.
- **Session token and optional PIN.** Every session has a random token in its URL (`/s/<token>`); a 4-digit PIN can be required on top (off by default, shown next to the QR).
- **Quick Settings tile.** One tap from Android's panel opens AirBridge ready to receive.
- **Desktop drag and drop.** Drop files anywhere on the page while Android is receiving (Windows, Mac, Linux, ChromeOS) and they go to Android.
- **Local history.** The last 50 transfers are kept on the phone, with open, copy and resend.
- **Resumable transfers.** Downloads answer HTTP `Range`, so a dropped download continues where it stopped; uploads of 16 MB and more go in 8 MB chunks kept on the phone until the file is complete.
- **No paired accounts, no cloud, no telemetry.**

Between two Android phones, Android's own Quick Share is still the quicker way; AirBridge is for the cross-OS cases where the other side only has a browser.

## UI

The Android app follows Apple's AirDrop look: the iOS palette in Light and Dark, frosted cards, spring motion, a sliding segmented control, radar waves while it searches, an animated QR reveal, a drawn Apple Pay checkmark on completion, tabular numbers for live figures, and a light haptic on the moments that matter. The web page uses the same palette, glass card, radar, SVG ring and a drawn checkmark, with a floating toast, staggered file rows, drag-and-drop lift, and `prefers-reduced-motion` support.

## Architecture

```mermaid
flowchart LR
    subgraph Android["Android phone - AirBridge app"]
        UI["Compose UI<br/>(MainActivity, ShareActivity)"]
        HOTSPOT["HotspotManager<br/>LocalOnlyHotspot"]
        SERVER["Ktor CIO server<br/>0.0.0.0:8080-8090"]
        SAVE["MediaSaver<br/>MediaStore"]
        UI --> HOTSPOT
        UI --> SERVER
        SERVER --> SAVE
    end

    subgraph other["Other device - any browser"]
        SAFARI["Web app served by AirBridge"]
    end

    HOTSPOT -. "Wi-Fi SSID + password<br/>(QR code)" .-> other
    SAFARI <-->|"HTTP on the local network<br/>no internet needed"| SERVER
```

## How it works

**iPhone → Android (receive)**

1. Android prepares the network, in this order: a Personal Hotspot that is already on, else the Wi-Fi the phone is on, else its own `LocalOnlyHotspot`.
2. With `LocalOnlyHotspot` the app shows **two QR codes in order**: QR 1 joins the iPhone to the hotspot's Wi-Fi, QR 2 opens `http://<phone-ip>:8080/s/<token>` in Safari. On a shared Wi-Fi network or an already-running Personal Hotspot there is **one QR only**, the Safari address.
3. The other device scans the QR and opens the page in its browser.
4. Choosing files sends an upload request; Android shows accept/decline.
5. Accepted files are streamed to the phone and saved with MediaStore.

**Android → iPhone (send)**

1. From the gallery's share sheet (or the app), pick the files to send.
2. The server exposes them at `/api/download`; the iPhone opens the page and downloads them.
3. Every file is streamed as-is, one by one; a stored (0%) ZIP at `/api/zip` is the option for big batches.

Everything lives under the session token, `/s/<token>`: `GET /s/<token>` (web app), `GET /api/info`, `/api/status`, `/api/thumb/{id}`, `/api/download/{id}` and `/api/file/{index}` (one original file; `HEAD` gives the headers only; `?batch=1` keeps the session open across the set), `POST /api/download/complete`, `POST /finish` (the receiver is done), `GET /api/zip` (STORED, 0%), `GET /api/verify/{id}` (bytes and SHA-256), `POST /api/upload/request`, `GET /api/upload/approval/{id}`, `PUT /api/upload/file`, `POST /api/upload/complete`, `POST /api/decline`. A request with another token gets a 403 page.

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin 2.0 |
| UI | Jetpack Compose, Material 3 |
| Local server | Ktor 2.3 (CIO engine, CORS) |
| QR code | ZXing core |
| Async | Kotlin coroutines |
| Build | Gradle 8.7, Android Gradle Plugin 8.5, JDK 17 |
| Android | minSdk 26, compile/target SDK 34 |

## Build

### GitHub Actions (no Android Studio needed)

1. Push to `main`.
2. Open **Actions → Build AirBridge APK**.
3. Download the **AirBridge-APK** artifact from the run and install the APK.

A version tag (`v1.1.0`, ...) publishes a GitHub Release with the bare APK attached, which is what the in-app update check reads.

### Signed release builds

Tag builds are signed with a permanent key kept in GitHub Secrets, so a later version can install over an earlier one. Add them in **Settings → Secrets and variables → Actions**:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | the `.jks` keystore, Base64-encoded |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | key alias (for example `airbridge`) |
| `KEY_PASSWORD` | key password |

The keystore is decoded outside the repository and deleted after the build. A tag build fails on purpose when a secret is missing; a `main` build without them falls back to a debug APK.

> **Upgrading from v1.0.0:** that APK was signed with the CI's debug key, so uninstall it once and install v1.1.0. From v1.1.0 on, new versions install over the old one.

### Android Studio

1. Open this folder in Android Studio (Ladybug or newer).
2. Let Gradle sync (JDK 17).
3. Run on a device (▶) or build the APK with `./gradlew assembleDebug`.

## Device tips (Xiaomi / HyperOS)

- Set **Battery saver → No restrictions** for AirBridge, or HyperOS may kill the server mid-transfer.
- Allow **Nearby Wi-Fi devices** and **Notifications** when asked.
- For maximum speed with very large videos, prefer a 5 GHz hotspot: turn on the phone's personal hotspot with the band set to 5 GHz and join the iPhone to it. AirBridge picks that hotspot up automatically (no mode to choose). Its own `LocalOnlyHotspot` uses whatever band the system picks: this build (`compileSdk 34`) has no API to ask for 5 GHz, so the preference falls back to the system default.

## Screenshots

| Home | Receive | 1 QR (shared Wi-Fi) |
| :--: | :--: | :--: |
| ![Home](docs/screenshots/home.jpg) | ![Receive](docs/screenshots/receive.jpg) | ![One QR](docs/screenshots/one-qr.jpg) |

| Hotspot QR 1 (Wi-Fi) | Hotspot QR 2 (browser) |
| :--: | :--: |
| ![QR 1](docs/screenshots/hotspot-wifi.jpg) | ![QR 2](docs/screenshots/qr2-browser.jpg) |

## Known limitations & security

- **Plain HTTP on the local network.** Transfers have no TLS: anyone on the same Wi-Fi or hotspot could read the traffic. The session token keeps other pages out, but it is not encryption. Use it on networks you trust.
- **The PIN is optional.** Off by default. When on, the browser sends it with every request and five wrong tries end the session; a 4-digit PIN is still short, so it is a speed bump, not a lock.
- **Long transfers.** Downloads resume with HTTP `Range` and uploads of 16 MB+ resume in 8 MB chunks, but the OS can still end a very long transfer if it kills the app (the foreground service and HyperOS's battery setting exist to prevent that).
- **Platform limits.** iOS installs no app outside the App Store, which is why the iPhone side is a Safari page. Background limits on both systems can still end a very long transfer unless the foreground service (and HyperOS's battery setting) keeps it alive.

## Security

- Every session URL carries a random 16-character token (`/s/<token>`); other paths get a 403 page, and the `Host` header must be the server's own address (no DNS rebinding).
- An optional 4-digit PIN can be required; five wrong tries close the session.
- On a shared Wi-Fi the sender must approve the browser before any file name is shown.
- Responses carry strict security headers and a per-page CSP nonce, and the page has no inline event handlers.
- Backups and device transfer are off (`allowBackup="false"` plus extraction rules), and incoming names are cleaned before they reach a header or the disk.

## License

[MIT](LICENSE)
