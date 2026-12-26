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

M0 — foundations: workspace + T3 project, native shell, RFC-tested TOTP/HOTP engine,
signing keystore and release channel. Vault, codes and QR import land in M1/M2.
