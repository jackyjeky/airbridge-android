# Contributing to AirBridge

Thanks for helping. AirBridge is a local file-transfer app: a wrong byte matters.

## Ground rules
- No hidden-API bypass library, no unguarded `@SystemApi`, no `NsdManager`, no heavy new dependency.
- The NFC, QR, hotspot and download-accounting paths are proven on real devices. Do not change their contract without a physical test log.
- Keep the receiver side working without an app: the web page is the product.
- Any transfer-mechanism change needs a real benchmark (device, mode, file size, average and peak), not a guess.

## Workflow
1. Open an issue or pick an existing one.
2. Branch from `main` with a short name (`fix/...`, `feat/...`, `docs/...`).
3. Keep one topic per pull request.

## Setup
1. JDK 17 and the Android SDK (compileSdk 34).
2. `./gradlew testDebugUnitTest lintDebug assembleDebug`.
3. No Android SDK? Push a branch and let GitHub Actions run the same three commands.

## Before a pull request
- `testDebugUnitTest`, `lintDebug` and `assembleDebug` are green.
- New logic has a plain JVM unit test (no Robolectric dependency).
- **EN/ID parity:** every new user-facing string is added to BOTH `app/src/main/res/values/strings.xml` (English) and `values-in/strings.xml` (Indonesian), with the same format specifiers. `StringsParityTest` enforces it.
- The web page dictionary keeps the same keys in `en` and `id`, with no inline event handler.
- The Diagnostics panel (5 quick taps on the device line) still opens and copies no token.

## Pull request
Fill the template, keep one topic per PR, and say how you tested it (unit test, CI, or a physical device with model and ROM). See also [CHANGELOG.md](CHANGELOG.md), [SECURITY.md](SECURITY.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
