# Contributing to AirBridge

Thanks for helping. AirBridge is a local file-transfer app: a wrong byte matters.

## Ground rules
- No hidden API, no `@SystemApi`, no `NsdManager`, no heavy new dependency.
- The NFC, QR, hotspot and download-accounting paths are proven on real devices. Do not change their contract without a physical test log.
- Keep the receiver side working without an app: the web page is the product.

## Setup
1. JDK 17 and the Android SDK (compileSdk 34).
2. `./gradlew testDebugUnitTest lintDebug assembleDebug`.
3. No Android SDK? Push a branch and let GitHub Actions run the same three commands.

## Before a pull request
- `testDebugUnitTest`, `lintDebug` and `assembleDebug` are green.
- New logic has a plain JVM unit test (no Robolectric dependency).
- The Diagnostics panel (5 quick taps on the device line) still opens and copies no token.

## Pull request
Fill the template, keep one topic per PR, and say how you tested it (unit test, CI, or a physical device with model and ROM).
