# AuthX

Private, **fully native** Android authenticator (TOTP) — a self-owned replacement for Ente
Auth. No account, no server, no cloud: the vault and every secret stay encrypted on the device.

- **App:** Kotlin + Jetpack Compose, Material 3, `dev.xeroneon.authx` — no Capacitor, no WebView.
- **Local-only by design:** the manifest requests **no INTERNET permission** (the only runtime
  permission is `CAMERA` for QR scanning). Seeds only leave the device through files the user
  explicitly exports.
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

M1 + M2 shipped:
- **Vault & codes:** passphrase setup/unlock, local AES-256-GCM vault, live TOTP codes with
  countdown, tap-to-copy (auto-clearing clipboard), add manual / `otpauth://` link / QR scan,
  edit/delete, auto-lock on background, screenshot blocking.
- **Import/export:** QR scanner (CameraX + ZXing), import Ente Auth encrypted exports
  (Argon2id + secretstream) and plain-text/HTML exports, encrypted AuthX backup (own backup
  passphrase), plain-text export behind a warning, restore with duplicate skipping.

M3 (biometric unlock, issuer icons, search/folders, …) is next — see [docs/PLAN.md](docs/PLAN.md).
