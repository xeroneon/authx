# AuthX

Private, **fully native** Android authenticator (TOTP / HOTP) — a self-owned replacement
for Ente Auth. No account, no server, no cloud: the vault and every secret stay encrypted
on the device.

- **App:** Kotlin + Jetpack Compose, Material 3, `dev.xeroneon.authx` — no Capacitor, no WebView.
- **Local-only by design:** the manifest requests **no INTERNET permission**. Seeds cannot
  leave the device except through a user-initiated export file.
- **License:** AGPL-3.0. Source on Forgejo (`xeroneon/authx`) + public GitHub mirror.
- **Releases:** signed APKs on `https://git.xeroneon.dev/xeroneon/authx-releases`
  (Obtainium-compatible).

Design and decisions: [docs/PLAN.md](docs/PLAN.md).
Building / signing an APK: [docs/build-apk.md](docs/build-apk.md).

## Repo layout

```
apps/android/    Native Android app (:app, Kotlin + Compose, minSdk 26 / target 36)
docs/            PLAN.md (source of truth), build-apk.md
```

## Status

M1 — encrypted vault + codes: passphrase setup/unlock, local AES-256-GCM vault, live TOTP
codes with countdown, tap-to-copy (auto-clearing clipboard), add manual or `otpauth://`
link, edit/delete, auto-lock on background, screenshot blocking. No network permission.
M2 (QR scan, Ente import, encrypted backup) is next — see [docs/PLAN.md](docs/PLAN.md).
