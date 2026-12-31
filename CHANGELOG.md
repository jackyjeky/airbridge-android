# Changelog

All notable changes to AirBridge. Format: [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versioning: [SemVer](https://semver.org/).

## [2.5.1] - 2026-12-31

### Changed
- **BitChord-aligned theme tokens:** dark surface ladder now follows
  BitChord's Theme.kt (`#0D0D0F` surface, `#1C1C1E` variant, `#2C2C2E`
  outline), type draws one weight lighter with body tracking opened up
  (BitChord's measured correction), and Material shapes are pinned to the
  12/16/20/24/28dp rhythm. Directly-referenced v1.3 palette tokens
  (grouped backgrounds, hairlines, accents) are unchanged.

## [2.5.0] - 2026-12-27

### Added
- **AirBridge Design v1.3 Overhaul (Android Compose & Safari Web Receiver):**
  - Inter OFL v4.1 static font family (4 weights with `tnum` tabular numerals), `graphics-shapes` continuous `SquircleShape`, Haze `1.2.1` L2/L3 liquid glass surfaces with solid fallback for Android `< 12` and Reduce Transparency, and Reduce Motion toggles in Settings.
  - AirDrop-style Home hero (`AirDropDeviceBeacon` with dual pulsing halos, optically centered `DeadCenterDeviceNameRow` retaining 5× tap Self Diagnostics, tonal History/Settings buttons, and thumb-zone `Send`/`Receive` capsule CTAs).
  - **Optical NameDrop NFC Eruption & Haptics (`NfcTapGlowOverlay.kt`, `AirBridgeMotion.kt`):** non-blocking 3-phase HCE feedback bus (`TapStarted` / `PayloadServed`), bezel-hugging `Api33StandbyAuroraShader` rendered above the Connect scrim, full-screen API 33+ AGSL `RenderEffect` convex lens warp + subtle RGB chromatic aberration + `1150ms` liquid droplet & wave sweep, synchronized `~170ms` crescendo haptic choreography (`PRIMITIVE_LOW_TICK` → `PRIMITIVE_THUD`/`CLICK`), and `Test NFC Animation` in Self Diagnostics (auto-closes Diagnostics sheet first).
  - **AirDrop 1:1 Dynamic Island Capsules (`AirDropCapsules.kt`):** top-edge `AirDropApprovalCapsule` (thumbnail/icon preview, `Decline`/`Accept` pills) replacing centered approval dialogs, and top-edge `MiniTransferCapsule` triggered via the new top-left minimize button during active transfers with live tabular speed/`%` and `32.dp` circular progress ring + stop action.
  - **AirDrop PIN Code Typography:** replaced the green `PIN:` pill inside `Connect` with a crisp centered `PIN CODE` / `KODE PIN` label and wide-spaced bold tabular 4-digit code above the QR.
  - **Pure-Kotlin Geometry Guard:** added `PairingSheetGeometry` + unit tests (`PairingSheetGeometryTest`) clamping `expandProgress`, padding, corner radii, and scrim alpha against spring overshoot and non-finite inputs.
  - **Safari Web Receiver v1.3 (`index.html`):** optical-centered `100dvh` Waiting for Approval screen with zero ghost boxes, breathing AirDrop avatar ring, compact header (`AirBridge` + `● Local Wi-Fi` / `● Wi-Fi Lokal`) + bottom privacy note, 3-column edge-to-edge photo grid, sticky frosted header, separate dock capsules, Shared-Element Hero Lightbox with spring swipe-down, and preserved `Motion Photo` + `AirBridgeLivePhoto` iCloud Shortcut bridge.

### Changed
- **iOS `UIMenu`-Style Network Selector (`MainScreen.kt`):** centered `288.dp` opaque dropdown menu offset `8.dp` below the mode pill with flexible-height option rows, `16.dp`/`12.dp` padding, `4.dp` title/subtitle spacing, hairline rim & divider, and soft elevation so underlying content never bleeds through.
- **Approval Backdrop Polish:** holds/hides the `Connect` inset sheet smoothly while the top-edge `AirDropApprovalCapsule` is visible so no awkward empty `Connect` + `×` card appears underneath.
- **Transfer Screen Headers & Warnings:** hid redundant shared Wi-Fi PIN warning banner when PIN is active or Hotspot is used; updated completed transfer header to `Transfer Complete` / `Transfer Selesai`; cleared duplicate `Session cancelled` top-bar title.

### Fixed
- **Crash on `Network details` expansion:** replaced underdamped `spring(0.86f, 380f)` on `PairingInsetSheet` `expandProgress` with critically damped `Spring.DampingRatioNoBouncy` and clamped `outerInset`, radii, and `StepSegmentedTab` dimensions to `>= 0.dp` alongside `SquircleShape.createOutline` safety guards.
- **Stale NFC checkmark flash:** tracked and reset `ActiveNfcSession.nfcConfirmed: StateFlow<Boolean>` across `setUrl()`, `clear()`, `notifyTapStarted()`, `triggerTestAnimation()`, and session changes; keyed local NFC state in `ActiveSessionPanel` to `state.sessionToken`.

## [2.4.0] - 2026-12-26

### Changed
- **Complete Visual Rebuild (Native Apple iOS — AirDrop, Control Center iOS 18 & Apple Wallet):**
  - Removed all `BorderStroke` / rigid `1.dp` box borders and `OutlinedButton` usages across Android Compose (`Theme.kt`, `AirBridgeMotion.kt`, `NfcTapGlowOverlay.kt`, `MainScreen.kt`, `AirDropComponents.kt`, `TileOptionsActivity.kt`, `ShareActivity.kt`, `FeatureTour.kt`) in favor of pure tonal elevation: **`#1C1C1E` on `#000000`** (OLED Dark) and **`#FFFFFF` on `#F2F2F7`** (Grouped Light), generous `26.dp` squircle corners, and vibrant **`#10B981`** / **`#30D158`** accents.
  - **Android `HomeScreen` (`MainScreen.kt`):** rebuilt into a balanced 3-section layout — minimal `AirBridge` header with `38.dp` circular History & Settings buttons; concentric pulsing `#30D158` **AirDrop Radar Hero** with centered device medallion, editable device name, and single live status line (`Wi-Fi LAN • NFC Ready`); symmetric 2-column **`Send` / `Receive` Bento Grid** (`140.dp` height, zero truncation) where `Send` opens a native iOS-style Modal Bottom Sheet (`Photos & Videos` / `Browse Files`); and a single bottom inset history pill (`title` + tabular `MB/s` + chevron).
  - **QR & Active Transfer (`AirDropComponents.kt`):** Apple Wallet Pass borderless QR card, crisp white `22.dp` QR pad, native borderless **iOS Segmented Control** (`1 · Wi-Fi | 2 · Browser`), `6.dp` `#30D158` transfer progress bar, bold `44.sp` tabular `%`, and borderless `38.dp` thumbnails.
  - **Safari Web Receiver (`index.html`):** aligned CSS palette strictly to `#000000`/`#1C1C1E` (Dark) and `#F2F2F7`/`#FFFFFF` (Light), removed rigid card/pill/button borders, updated squircle radii (`26px`/`22px`), and retained the Sticky Floating Bottom Action Bar, `LIVE` preview, iOS Bottom Sheet modals (`AirBridgeLivePhoto`), strict CSP nonces, zero inline `style="..."`, and zero inline `on*=` handlers.
  - Added 15 paired EN/ID strings (`bento_*`, `send_sheet_*`, `status_*_ready`).
- Rebuilt `docs/assets/architecture.svg`, `docs/assets/feature-showcase.png`, `docs/assets/demo.gif`, and `scripts/render_docs_assets.py` for the borderless OLED black Apple iOS design system.

### Tested
- Updated `WebAssetSecurityTest.kt` to assert native Apple iOS palette tokens; zero `BorderStroke` / `OutlinedButton` / inline `style=` / inline `on*=` across the codebase.

## [2.3.0] - 2026-12-26

### Changed
- **Major UI/UX Redesign (Apple HIG & Linear Precision):**
  - Replaced ambient neon/rainbow gradients, pulsing radial background orbs, and heavy shadows with neutral **Obsidian Zinc (`#09090B`)** / **Crisp Alabaster (`#FAFAFA`)** canvases, `1px` semi-transparent hairline borders, restrained functional **Emerald (`#10B981` / `#059669`)** accents, and mandatory `tabular-nums` (`fontFeatureSettings = "tnum"`) telemetry across speeds, percentages, sizes, ETA, countdowns, and PINs.
  - **Android (`Jetpack Compose`):** rebuilt `Theme.kt`, `AirBridgeMotion.kt` (`linearCard` / `linearSubtlePill`), `NfcTapGlowOverlay.kt`, `TileOptionsActivity.kt`, `MainScreen.kt` (minimal Command Header with pulsing emerald status dot and thumb-zone dual Hero Action Cards for **Send** and **Receive**), and `AirDropComponents.kt` (Apple Boarding-Pass / Wallet QR card with sliding **`1 · Wi-Fi | 2 · Browser`** segmented tab switcher, `NFC Ready` pill, razor-thin `5.dp` Linear progress bar, large tabular telemetry, and `LIVE` micro-badges).
  - **Web Receiver (`index.html`):** rebuilt layout and styling with a Minimalist Glass Header Card (`.session-header-card`), macOS/iOS-style file rows (`44×44px` thumbnails, `44×44px` `LIVE` toggle & `Save Live` / `Download` actions, smooth opacity-fade `.playing-video` preview), **Sticky Floating Bottom Action Bar** (`#stickyOfferBar` with safe-area padding), top floating toast, Linear `4px` progress bar, and **iOS-style Bottom Sheet modals** (`#shortcutModal`, `#liveBatchModal`) with drag handles and `@keyframes sheetSlideUp` slide-up motion.
  - Added 6 paired EN/ID strings (`step_tab_wifi`, `step_tab_browser`, `nfc_ready_badge`, `send_hero_sub`, `receive_hero_sub`, `more_files_compact`).
- Refreshed `docs/assets/architecture.svg`, `docs/assets/feature-showcase.png`, `docs/assets/demo.gif`, and `scripts/render_docs_assets.py` for the v2.3.0 Obsidian Zinc & Emerald design system.

### Tested
- Added `apple_linear_redesign_structure_and_tokens_are_present()` in `WebAssetSecurityTest.kt`; all 275 unit tests pass with zero lint errors, zero inline `style="..."` attributes, and zero inline `on*=` handlers.

## [2.2.0] - 2026-12-26

### Added
- Reproducible offline asset generator (`scripts/render_docs_assets.py`) using headless Playwright + FFmpeg with embedded `logo.png` and zero external URLs or fonts.
- `LIVE` emerald micro-badge overlay on Motion Photo thumbnails inside Android `FileStack`.
- Dual radial + linear transfer progress bar (`#progressBarFill`) in the browser receiver UI and emerald-glass icon headers inside the `AirBridgeLivePhoto` setup and batch modals.

### Changed
- **Web receiver Liquid Glass polish (`index.html`):** upgraded Light/Dark CSS tokens, specular hairlines, higher-contrast secondary text, `:focus-visible` outlines, smooth active-press states, and ensured `44px × 44px` minimum hit targets across primary controls, `Save Live` / `Download` buttons, and `LIVE` preview badges (wrapped with compact `.live-row-pill` styling) while keeping the unified single-list, single-top-button layout.
- **Android Compose Material 3 polish:** explicit transparent `SystemBarStyle.auto(...)` edge-to-edge system bars (`MainActivity`), `AirBridgeEmerald` / `AirBridgeEmeraldDark` brand tokens and optical `AirBridgeTypography` scale (`Theme`), `AirBridgeMotion.gentle()` spring preset and vertical specular hairline border on `appleGlassSurface`, emerald brand glow halo and `44.dp` rename button (`MainScreen`), `AnimatedContent` transitions between Idle/Active session, Send/Receive tabs, and QR/Radar headers, subtle emerald ambient orb tints, specular rings in `HaloHeroIcon`, and `44.dp` minimum height on QR helper buttons.
- Refreshed `docs/assets/demo.gif`, `docs/assets/feature-showcase.png`, and `docs/assets/architecture.svg` to reflect the Liquid Glass / Material 3 UI and **Android Motion Photo → iOS Live Photo** workflow with an honest HTTP LAN indicator.

### Security
- Removed all 16 legacy inline `style="..."` attributes from `index.html`, replacing them with semantic CSS classes inside the nonce-protected `<style nonce="...">` block, and added `there_are_no_inline_style_attributes()` in `WebAssetSecurityTest`.

## [2.1.0] - 2026-12-26

### Added
- **Android Motion Photo → iOS Live Photo** transfer support at 100% original resolution without installing a third-party transfer app on iPhone (uses the 1-tap `AirBridgeLivePhoto` Apple Shortcut at `https://www.icloud.com/shortcuts/ef6c93d19e8247d5b` after a 1-time setup; runs 100% offline afterward).
- Zero-copy `MotionPhotoParser` supporting XMP V2 (`Container:Directory` `Item:Semantic="MotionPhoto"` + `Item:Length`, including trailing Ultra HDR `GainMap` offset handling), XMP V1 (`GCamera:MicroVideoOffset`), and a bounded 15 MB streaming ISO BMFF (`ftyp` + next box) tail-scan fallback with Samsung `MotionPhoto_Data` marker stripping and anti-corruption guards (`imageByteLength > 1024`, `videoByteLength > 0`).
- Token-scoped zero-copy Ktor CIO slice endpoints (`GET`/`HEAD` `/s/{token}/live/{fileId}/still.jpg` and `/s/{token}/live/{fileId}/motion.mp4`) with exact `Content-Length`, `Accept-Ranges: bytes`, HTTP `Range` (`206 Partial Content`) support for Safari preview playback, and `isMotionPhoto` exposed in `/api/info`.
- iOS Safari Live Photo UX while preserving the exact single-list, single-primary-button layout: subtle `LIVE` badge & inline `<video muted playsinline loop>` preview toggle, per-item **`Save Live`** action, automatic **mixed-batch** separation on the top primary button (regular files download normally first, then after `300 ms` opens `AirBridgeLivePhoto` with JSON batches chunked per 100 items and a continuation modal if > 100), smart `localStorage` (`ab_sc_ready`) 1-time setup modal, and a `1500 ms` fallback redirect timer.
- JVM unit tests (`MotionPhotoParserTest`, `LivePhotoRouteTest`, and expanded `WebAssetSecurityTest`).

### Security
- Extended `SessionPaths.requiresPin(...)` so `/s/{token}/live/*` enforces the same session token, `Host` header, sender approval, and optional 4-digit PIN rules as `/api/*`, with zero inline event handlers and per-request CSP nonces preserved.

## [2.0.13] - 2026-12-24

### Fixed
- Fixed intermittent 2.4 GHz hotspot switch timeouts on HyperOS/Android 16 (where `ap0` kept the same IPv4 binding across restarts): `HotspotManager` now waits for radio settle and prior SoftAP teardown before snapshotting `before`, retries `BAND_2GHZ` once after settle, reads back the actual reported band, and passes `reusableAp` to `SoftApPoller.poll()` (which prefers any brand-new AP interface first and falls back to the app's own reused AP binding only after the grace window).
- Serialized session boot/restart/stop transitions via `bootJob` (`cancelAndJoin()`) in `TransferController`, cancelled `probeJob` / idle / auto-close timers before switching networks or restarting on 2.4 GHz, and rethrew `CancellationException` so deliberate cancels never flash an error state.
- Replaced the hard-clipped top `drawOval` in `NfcTapGlowOverlay` with a soft full-fade breathing radial gradient circle, and upgraded `CompactLiveHeader` to a `46.dp` mini-radar with two expanding concentric pulse rings while QR is displayed.

## [2.0.12] - 2026-12-24

### Fixed
- Prevented Offline Hotspot mode from prematurely jumping from QR 1 to QR 2 while connected to Wi-Fi by filtering `ipv4Bindings()` to up/non-virtual site-local interfaces, rejecting non-AP interface renewals on the same `/24`, adding a `namedGraceMs` poll grace window, delaying the baseline snapshot on hotspot restarts, and binding `HotspotPeerWatcher` mDNS/SSDP/TCP probes strictly to the SoftAP interface with a `t=0` baseline sweep.
- Hardened iOS Safari downloads and uploads in both directions: synchronous `triggerDownload()` before `acquireWakeLock()`, race-free selected-IDs ZIP polling via `lastSubsetTag` (`?t=`), tap-next sequential downloads, double-tap confirmation when finishing a multi-file offer with 0 downloads, retry button on empty/aborted subset ZIPs, skipping `postCancel()` on iOS download `pagehide`, pausing the session watcher when hidden and stopping it on `startUpload()`, live `xhr.upload.onprogress` with ETA on chunked uploads, resilient approval polling, and non-re-uploading resume (`files.slice(currentFileIndex)`).
- Added `.heic`/`.heif`/`.mov`/`.dng` MIME inference (`resolveMimeType()`), `Downloads/AirBridge` MediaStore fallback on strict OEM ROMs, per-file active download stream tracking (`ActiveDownloadTracker`), Range-restart progress clamping, and keeping sessions open after subset ZIP downloads.

### Changed
- Upgraded upload buffering and chunk finalization to direct 512 KB `BufferedInputStream`/`BufferedOutputStream` I/O (`MediaSaver.saveIncomingFile()` and `PartialUploads`).
- Polished the Android UI with frosted glass session cards, an emerald status header, a live network readiness row, a dedicated `SettingsSheet` (PIN, version/update check, battery tips, tour, Android 13+ Quick Tile), real asynchronous thumbnails in `FileStack`, a compact QR header with transport/band badges, and a tappable Wi-Fi credentials pill on QR 1.
- Polished the browser page with inline SF-Symbols-style SVG icons, a multi-photo collage grid (`#offerMediaGrid`) for 2+ thumbnails, local upload queue thumbnail previews (`revokeQueueThumbs()`), and a transfer completion stats summary (`#doneStats`: duration and average speed).

## [2.0.11] - 2026-12-24

### Changed
- Preview image thumbnails now respect EXIF orientation (original downloaded files remain untouched, with zero new dependencies).
- History load and clear run off the main thread (`Dispatchers.IO`), and history saves write atomically via a temporary file.
- Offline hotspot TCP peer sweep now exits immediately when the first peer responds instead of waiting for the full subnet scan.
- Resolved all Kotlin/Compose deprecation warnings (`AutoMirrored` icons and `lifecycle-runtime-compose` `LocalLifecycleOwner`).
- Linked the real-device screenshots table in `README.md`, clarified guarded `@SystemApi` rules in contribution docs, and generalized the NFC diagnostic scripts.

## [2.0.10] - 2026-12-24

### Fixed
- Chunked uploads (>= 16 MB) no longer trigger duplicate completion records/notifications or double-count bytes during MediaStore finalization; `POST /api/upload/complete` and `PUT /api/upload/file` now enforce the same `UploadGate` approval check.
- ETA now displays during Receive uploads and ZIP downloads by using the active transfer total outside multi-file batch mode.
- Losing Wi-Fi STA or mobile data while waiting in Offline Hotspot mode no longer raises a false "network lost" error.
- Removed redundant unbounded `WakeLock` and `WifiLock` from `TransferController` (owned solely by `TransferForegroundService` with a 2-hour timeout).
- `MediaSaver` checks free storage against the declared `X-File-Size` header (returning HTTP `507` when low) and deletes partial files on aborted Android 8/9 legacy uploads.

## [2.0.9] - 2026-12-23

### Changed
- Receive uploads send raw bytes (`application/octet-stream`) with `X-File-Name` / `X-File-Size` headers, while the old query metadata stays as a fallback. MediaStore writes use a 512 KB buffer and a buffered stream.
- One Diagnostics line per upload records `contentType`, `bufferBytes`, `bytes`, `elapsedMs`, `diskWriteMs` and `networkReadMs`.

### Fixed
- Check Update orders pre-releases correctly (`2.0.8-exp.1` < `2.0.8`, `exp.2` < `exp.10`) and shows a clear error on a GitHub `403` instead of "up to date".

## [2.0.8] - 2026-12-23

### Fixed
- The web Receive page no longer waits forever when the Android host closes the session: a 1.2 s watcher runs in Send and Receive (before a file is picked, while idle and after upload), reacts to `CANCELLED` / `404` / `410`, and treats three network misses in a row as a closed host. The progress view and the done card take over the polling.
- The Android host marks the session `CANCELLED` and keeps it for 600 ms before stopping the server and hotspot.
- The copied Diagnostics report uses the same Hotspot band, mode and 5 GHz rows as the screen.

### Kept
- NFC HCE, QR 1, the download ledger, the upload gate, the 0% ZIP, the feature tour and the web/server security guards are unchanged.

## [2.0.7] - 2026-12-23

### Added
- Automatic 5 GHz LocalOnlyHotspot on devices that support it: one guarded reflection attempt, then one smooth fallback to the standard hotspot. The band selector and the saved band preference are gone; Offline mode stays one tap.
- A small 2.4 GHz escape link on QR 1 while the hotspot is really on 5 GHz. It is highlighted after 15 seconds without a connected device, and tapping it restarts the hotspot explicitly on 2.4 GHz.
- Diagnostics keeps the last hotspot band and mode (`LOHS 5 GHz` / `LOHS 2.4 GHz` / `LOHS Standard`) after autoClose.
- README: the two download channels and the real-hardware benchmark table.

### Removed
- The Wi-Fi Direct (WifiP2p) hotspot code and the band selector strings.

## [2.0.7-exp.1] - 2026-12-23

### Added (experimental build, not merged to main)
- A reflection-only probe for a 5 GHz LocalOnlyHotspot, reachable only from the explicit 5 GHz band option in this experimental build. It logs the runtime overloads and the SoftApConfiguration surface, reads the actual band and channel back after start, and always falls back once to the standard hotspot.
- Diagnostics shows the selected band preference separately from the reported band.

### Kept
- Auto and 2.4 GHz stay on the public LocalOnlyHotspot path: no Wi-Fi Direct and no reflection is touched there.

## [2.0.6] - 2026-12-23

### Fixed
- Offline hotspot regression: Auto and 2.4 GHz no longer touch Wi-Fi Direct and use the proven LocalOnlyHotspot path. A failed 5 GHz attempt removes its group, waits 500 ms for the radio, then falls back once. The error card now says the hotspot failed instead of staying on "Starting...".
- The `pagehide` cancel beacon only fires on a real unload, not on a backgrounded tab, the file picker or a cached page.

### Changed
- The band setting is a compact expandable selector with an explanation per option; Auto is the compatible default and 5 GHz is marked experimental.
- Wi-Fi Direct and LocalOnlyHotspot error codes are named in Diagnostics (`BUSY` / `ERROR` / `P2P_UNSUPPORTED`, `ERROR_NO_CHANNEL` / `ERROR_GENERIC` / ...), with the cleanup delay recorded.

## [2.0.5] - 2026-12-23

### Added
- Offline hotspot band preference (Auto, 5 GHz, 2.4 GHz), saved between sessions. On Android 10+ with 5 GHz support AirBridge tries a Wi-Fi Direct group owner on 5 GHz and falls back once to the stable LocalOnlyHotspot; the 2.4 GHz choice goes straight there.
- Diagnostics keeps the last hotspot band and engine after autoClose and shows whether 5 GHz is supported.

### Fixed
- Cancelling a session reaches the other side in both directions: Android marks the session `CANCELLED` for a short grace window, the browser aborts its active download or upload and shows a clear cancelled card with the files finished so far, and the browser can cancel through `/api/cancel` or a page-close beacon.
- The device name is editable from the header and no longer shows the raw hardware model.

### Kept
- NFC HCE, QR 1, the download ledger, the upload gate, the 0% ZIP, the emerald icon and the web/server security guards are unchanged.

## [2.0.4] - 2026-12-23

### Fixed
- Multi-file browser downloads: when every file has finished (from the server's finished list or the local rows) the page moves to a clear Done card, "All N files downloaded", and the Download All button is hidden and disabled. A closed session, a dropped connection or a `410` no longer leaves the page frozen with active buttons; a partial run says how many files arrived.
- Receive page spacing: one 16 px rhythm between the device name, the drop zone, the picker button, the queue and the Send button.

### Added
- The Android device name is editable from the header (pencil button): it is stored in preferences and resolved as custom name, then system name, then hardware model, capped at 32 characters. An empty value returns to the system name. The five-tap Diagnostics gesture stays on the name text, and the name is HTML/JSON safe.

## [2.0.3] - 2026-12-22

### Fixed
- The sender-approval card no longer reopens after Decline: a closed session ignores late browser polls, and a repeated upload answer is refused.
- Receive page: the file picker appends to the queue instead of replacing it, skips duplicates by name + size + date, clears the input, and every queued file has a remove button.

### Changed
- Receive page polish: consistent spacing between the picker and the queue, and a themed device-name field in dark mode.
- Release workflow: test releases no longer take the "latest" release spot (`make_latest: false`).

### Added
- New emerald glass app mark with the wedge opening up: adaptive background and foreground, monochrome themed icon, legacy and round mipmaps at every density, the Quick Settings tile glyph, the web favicon and the README logo.
- README visual assets: an animated UI walkthrough, a 2x2 feature showcase and a vector architecture diagram.

### Kept
- NFC HCE, QR 1, hotspot polling, the download ledger, the upload gate, the 0% ZIP, the feature tour and the web/server security guards are unchanged.

## [2.0.2] - 2026-12-22

### Changed
- Full English/Indonesian localization of the Android UI and of the web receiver page, which follows the browser's `Accept-Language` (q-values respected).
- File sizes on the web page use the language's decimal separator (`327.5 MB` vs `327,5 MB`).
- The ETA is structured data (`Eta.Span`) rendered from string resources; receive modes and hotspot failures carry resource ids, so their JVM tests need no Android context.
- The hidden Diagnostics panel keeps its English labels and log lines, with its five remaining Indonesian labels now in English.

### Kept
- NFC HCE, QR 1, hotspot polling, the download ledger, the upload gate, the 0% ZIP, the feature tour and the web/server security guards are unchanged.

## [2.0.0] - 2026-12-22

### Security
- Chunked upload endpoints now require an active Receive session **and** the receiver's approval (`403`/`409` otherwise).
- The upload batch is marked complete only after every file, not after the first.
- `JSONException` answers `400 Bad Request` instead of `500`.
- CI: `contents: read` at the top level, `contents: write` only on the release job; the temporary keystore is `chmod 600` and a `SHA256SUMS` file ships with the APK.

### Changed
- Text and link sharing removed: file transfer only.
- Receiver page for several files: compact summary instead of a large preview, real thumbnails with a vector fallback, per-row status that only appears on change, and a friendlier bottom bar.
- File sizes use decimal units (KB / MB / GB), matching Android's Download Manager and iOS Files.
- README and repository documents are in English; MIT license.

### Added
- Bounded LRU thumbnail cache, Wi-Fi/CPU locks on chunked uploads, ETA on the per-file path.
- Unit tests for the upload gate, the LRU cache, decimal sizes and the manifest AID group.

### Kept
- NFC HCE (Type 4 Tag v1.0 + v2.0), sharp Wi-Fi QR, SoftAP interface diff polling, interval-union download accounting, `HEAD`/`Range 206`, 15 s grace period, 0% ZIP (STORED), hidden Diagnostics panel.

## [1.19.0]
- Removed Text & Link transfer; receiver page rework; decimal size labels.

## [1.18.3]
- Unique covered bytes across parallel range downloads; progress clamped to the file size.

## [1.18.2]
- SoftAP interface found by polling the `NetworkInterface` diff up to 6 s; broader interface name filter.

## [1.18.1]
- SoftAP bound to the real interface (never the station `wlan0`); files count as finished only when the whole byte range was delivered.

## [1.18.0]
- SSDP hotspot signal, sharp Wi-Fi QR, hotspot failure diagnostics.

## [1.17.5]
- Type 4 Tag v1.0 AID fallback (`D2760000850100`) next to v2.0 (`D2760000850101`).

## [1.17.4]
- HCE preference re-claimed on every resume; `serviceAlive` in the diagnostics.

## [1.17.3]
- Card emulation diagnostics (AID registration, default AID, selection mode).

## [1.17.2]
- Passive mDNS hotspot auto-advance; ZIP-first iOS download UI.

## [1.17.1]
- Hidden self-test diagnostics; strict iPhone APDU simulator.

## [1.17.0]
- iOS Type 4 Tag hardening (`requireDeviceUnlock=false`, dual AID).

## [1.16.0]
- AirDrop-style UI polish, single auto-advancing QR card.

[2.4.0]: https://github.com/jackyjeky/airbridge-android/compare/v2.3.0...v2.4.0
[2.3.0]: https://github.com/jackyjeky/airbridge-android/compare/v2.2.0...v2.3.0
[2.2.0]: https://github.com/jackyjeky/airbridge-android/compare/v2.1.0...v2.2.0
[2.1.0]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.13...v2.1.0
[2.0.13]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.12...v2.0.13
[2.0.12]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.11...v2.0.12
[2.0.11]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.10...v2.0.11
[2.0.10]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.9...v2.0.10
[2.0.9]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.8...v2.0.9
[2.0.8]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.7...v2.0.8
[2.0.7]: https://github.com/jackyjeky/airbridge-android/compare/v2.0.6...v2.0.7
