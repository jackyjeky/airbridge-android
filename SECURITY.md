# Security Policy

## Supported versions
The latest release and the current `main` receive fixes. Older releases are best effort.

## Reporting a vulnerability
Please use GitHub's **Private vulnerability reporting** on this repository (Security tab -> Report a vulnerability). Do not open a public issue for a security problem.

Include: AirBridge version, Android version and phone, the other device and browser, steps, and the Diagnostics panel export (it masks the session token and PIN).

## What AirBridge is (and is not)
- It serves **plain HTTP on the local network** (no TLS). The 16-character session token guards the URL, and an optional 4-digit PIN is a speed bump, not a lock. Use it on networks you trust.
- Incoming files need the approval of the Android side.
- No telemetry, no account, no cloud.

## Scope
The Ktor server routes, the token/PIN/Host checks, the upload approval gate, path handling, and the web page script are in scope. Issues that require a rooted device or a malicious installed app with the same permissions are usually out of scope.
