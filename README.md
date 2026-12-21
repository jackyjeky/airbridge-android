# AirBridge

**Offline, two-way file transfer between Android and iPhone.** No internet, no iOS app, and no re-compression: the files arrive exactly as they left.

**⬇️ [Download the latest APK](https://github.com/jackyjeky/airbridge-android/releases/latest)**

[![Build AirBridge APK](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/jackyjeky/airbridge-android/actions/workflows/build-apk.yml)
[![Latest release](https://img.shields.io/github/v/release/jackyjeky/airbridge-android?label=release)](https://github.com/jackyjeky/airbridge-android/releases/latest)
[![Download Latest APK](https://img.shields.io/badge/Download-Latest%20APK-3DDC84?logo=android&logoColor=white)](https://github.com/jackyjeky/airbridge-android/releases/latest)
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

- **Two directions.** Android → iPhone (share sheet or the app) and iPhone → Android (upload from Safari).
- **AirDrop-inspired UI** built with Jetpack Compose: a bottom sheet share screen, progress, and accept/decline cards.
- **Incoming transfers need your approval.** The Android side shows an accept/decline prompt before a byte is written.
- **Files land in the right place.** Received media goes to `Pictures/AirBridge`, `Movies/AirBridge`, or `Downloads/AirBridge` through MediaStore.
- **Works in the background.** A foreground service keeps the server and hotspot alive during a multi-gigabyte transfer.
- **Two network modes.** Local-only hotspot, or an existing Wi-Fi network (auto/hybrid).
- **No paired accounts, no cloud, no telemetry.**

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

    subgraph iPhone["iPhone - Safari only"]
        SAFARI["Web app served by AirBridge"]
    end

    HOTSPOT -. "Wi-Fi SSID + password<br/>(QR code)" .-> iPhone
    SAFARI <-->|"HTTP on the local network<br/>no internet needed"| SERVER
```

## How it works

**iPhone → Android (receive)**

1. Android starts a `LocalOnlyHotspot` and the Ktor server.
2. The app shows a QR code with the Wi-Fi credentials and `http://<phone-ip>:8080`.
3. The iPhone joins the hotspot, scans the QR, and opens the page in Safari.
4. Choosing files sends an upload request; Android shows accept/decline.
5. Accepted files are streamed to the phone and saved with MediaStore.

**Android → iPhone (send)**

1. From the gallery's share sheet (or the app), pick the files to send.
2. The server exposes them at `/api/download`; the iPhone opens the page and downloads them.
3. One file is streamed as-is; several are packed into a stored (uncompressed) ZIP.

The HTTP API behind the page: `GET /` (web app), `GET /api/info`, `/api/status`, `/api/thumb/{id}`, `/api/download`, `POST /api/upload/request`, `GET /api/upload/approval/{id}`, `PUT /api/upload/file`, `POST /api/upload/complete`, `POST /api/decline`.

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
3. Download the **AirBridge-APK** artifact from the run and install `AirBridge-debug.apk`.

### Android Studio

1. Open this folder in Android Studio (Ladybug or newer).
2. Let Gradle sync (JDK 17).
3. Run on a device (▶) or build the APK with `./gradlew assembleDebug` once a Gradle wrapper is added.

## Device tips (Xiaomi / HyperOS)

- Set **Battery saver → No restrictions** for AirBridge, or HyperOS may kill the server mid-transfer.
- Allow **Nearby Wi-Fi devices** and **Notifications** when asked.
- For maximum speed with very large videos, prefer a 5 GHz hotspot: turn on the phone's personal hotspot with the band set to 5 GHz, join the iPhone to it, and use the **Auto/Hybrid** mode in AirBridge.

## Screenshots

| Home | Sending | Incoming request |
| :--: | :--: | :--: |
| _add `docs/screenshots/home.png`_ | _add `docs/screenshots/sending.png`_ | _add `docs/screenshots/incoming.png`_ |

## License

[MIT](LICENSE)
