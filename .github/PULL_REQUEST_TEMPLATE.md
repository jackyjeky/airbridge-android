## What changed

<!-- One topic per PR. Link the issue if there is one. -->

## How it was tested
- [ ] `testDebugUnitTest` green
- [ ] `lintDebug` green
- [ ] `assembleDebug` green
- [ ] Physical device test (model + ROM + other device):

## Checklist
- [ ] I did not change the NFC / QR / hotspot / download-accounting contract without a physical test log.
- [ ] No hidden-API bypass library, no unguarded `@SystemApi`, no `NsdManager`, or heavy new dependency.
- [ ] No token, PIN, keystore or personal IP is printed in logs or committed.
- [ ] New logic has a JVM unit test.
- [ ] New user-facing strings are in `values/strings.xml` AND `values-in/strings.xml` (`StringsParityTest` green).
