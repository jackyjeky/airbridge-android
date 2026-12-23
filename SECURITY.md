# Security Policy

## Supported versions
The latest release and the current `main` receive fixes. Older releases are best effort.

## Reporting a vulnerability
Please use GitHub's **Private vulnerability reporting** on this repository (Security tab -> Report a vulnerability). Do not open a public issue for a security problem.

Include: AirBridge version, Android version and phone, the other device and browser, steps, and the Diagnostics panel export (it masks the session token and PIN).

## Architecture in one paragraph
AirBridge is an offline local server. The Android phone runs a Ktor CIO server under a random `/s/{token}` path and, when needed, its own `LocalOnlyHotspot`. The other device only loads that page in a browser. Nothing leaves the local network: no cloud, no account, no telemetry. It is **plain HTTP on the LAN** (no TLS): the token guards the URL, an optional 4-digit PIN is a speed bump, and incoming files need the Android side's approval. Use it on networks you trust.

## Verifying a download
Every release carries `AirBridge-vX.Y.Z.apk` and `SHA256SUMS.txt`:

```bash
sha256sum -c SHA256SUMS.txt
```

A mismatch means the file is not the one that was published: do not install it.

## Scope
The Ktor server routes, the token/PIN/Host checks, the upload approval gate, path handling, and the web page script are in scope. Issues that require a rooted device or a malicious installed app with the same permissions are usually out of scope.
