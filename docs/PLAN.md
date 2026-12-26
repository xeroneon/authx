# AuthX — Architecture & Plan

**Status:** v0.1 — **decisions locked 2026-12-25** · **M0 shipped 2026-12-25** · **M1 shipped 2026-12-25**
**Date:** 2026-12-25
**Working name:** AuthX (workspace `~/.t3/projects/authx`)

**Goal:** a private, fully native Android authenticator (TOTP/HOTP) that replaces Ente Auth
with an app we own — no account, no server, no Google services, no telemetry. Secrets live
encrypted on the phone and nowhere else.

**Architecture in one line:** one native Kotlin/Compose Android app with a local encrypted
vault (keystore-backed key), a pure Kotlin TOTP engine, and user-initiated encrypted
import/export — no backend, no network permission.

### Decisions locked (2026-12-25)

| # | Decision | Answer |
|---|---|---|
| D1 | Platform | **Fully native Android** — Kotlin + Jetpack Compose, Material 3, `dev.xeroneon.authx`, minSdk 26 / compile+target 36. No Capacitor, no WebView, no PWA. |
| D2 | Architecture | **Local-only vault.** No server, no account, no sync service. The app ships **no INTERNET permission**; seeds can only leave via a user-initiated export file. |
| D3 | Crypto at rest | Random 256-bit data key (DEK) encrypts the vault (AES-256-GCM, 128-bit tag, per-save random IV); the DEK is wrapped by a PBKDF2-HMAC-SHA256 passphrase key (210 000 iterations, 16-byte salt) in the vault envelope. Android Keystore + biometric unlock (`BiometricPrompt` with `CryptoObject`) wraps the same DEK in M3 — the passphrase stays the portable fallback. |
| D4 | Import / export | QR scan from camera (CameraX + ZXing core), `otpauth://` paste, and **Ente Auth export** import. Export: encrypted backup JSON (preferred) + plain `otpauth://` list behind an explicit warning. M1 ships `otpauth://totp` paste/import; `otpauth://hotp` links are rejected with a clear message for now (HOTP counter management is deferred). |
| D5 | Open source & distribution | AGPL-3.0 from day 1: Forgejo `xeroneon/authx` + public GitHub mirror. Signed APKs published to public Forgejo `xeroneon/authx-releases`, Obtainium-compatible (tag `android-v<semver>`, asset `authx-native-v<semver>.apk`, versionCode `major*10000+minor*100+patch`). |
| D6 | Third-party code | No Google/Play services, no Firebase, no analytics, no network stack (no OkHttp in the app). Only standard AndroidX + Compose + camera/ZXing libs where needed. |

### Build status

- **M0 — shipped 2026-12-25.** Workspace `~/.t3/projects/authx` added to T3 Code as **AuthX**;
  Forgejo `xeroneon/authx` (public) + GitHub `xeroneon/authx` mirror + public releases repo
  `xeroneon/authx-releases`; AGPL-3.0; Gradle 8.14.3 wrapper, pinned toolchain (AGP 8.13.0 /
  Kotlin 2.0.21 / Compose BOM 1.7.6); native Compose shell (`MainActivity` → `AuthXApp`,
  theme tokens); pure-Kotlin `core/TotpEngine.kt` (RFC 4226 HOTP + RFC 6238 TOTP, SHA-1/256/
  512, Base32) with RFC test vectors; adaptive launcher icon placeholder; release keystore
  + signing env prepared; build/release runbook in [build-apk.md](build-apk.md).
  Manifest is permission-free (not even INTERNET).

- **M1 — shipped 2026-12-25.** Encrypted local vault + TOTP codes. Vault file
  `filesDir/vault/authx.vault` (envelope JSON: `kdf` = pbkdf2-sha256/210 000/16-byte salt,
  `key` = 256-bit DEK wrapped AES-256-GCM, `vault` = payload AES-256-GCM with fresh IV per
  save; AAD-bound, atomic tmp+rename write). Setup screen (create passphrase ≥8, confirm),
  unlock screen, account list sorted case-insensitively with live 6/8-digit codes, per-second
  countdown + progress bar, tap-to-copy (clipboard auto-clears after 30 s if unchanged),
  add account manual (issuer, label, Base32 secret, advanced algorithm/digits/period) or by
  pasting an `otpauth://totp/...` link, edit/delete with confirm dialog, lock button, and
  **auto-lock on app stop** (background/screen off wipes the DEK from memory); `FLAG_SECURE`
  blocks screenshots/screen recording. No new permissions (still no INTERNET/CAMERA).
  JVM tests: 52 total (7 TOTP + 11 vault crypto + 8 vault manager + 18 otpauth parser +
  8 models/format). E2E verified on an Android 14 (API 34) emulator: vault create, both
  accounts' codes matched an independent TOTP computation, tap-to-copy (clipboard content
  pasted back), `otpauth://` link import, edit, delete with confirm, lock, wrong-passphrase
  error, auto-lock on background; on-device vault file inspected (ciphertext only, no
  plaintext secret/issuer). **Released as Android v0.1.0** (`android-v0.1.0`, asset
  `authx-native-v0.1.0.apk`, 7,429,371 B, SHA-256
  `2aa299eafc88173043177ace077d641373668cfc49961e8ef865297713d626ae`, commit `8fce8ef`,
  release id 150 on `xeroneon/authx-releases`, verified anonymously).
- **Next: M2 — QR scan + Ente import + encrypted backup** (CameraX + ZXing, CAMERA
  permission, encrypted export/restore, plaintext export behind confirm).

### Milestone ladder

- **M1 — encrypted vault + codes.** DONE 2026-12-25 (see above).
- **M2 — QR scan + Ente import + backup.** CameraX + ZXing QR scanner, import Ente Auth
  export, encrypted export/restore + plaintext export behind a confirm, `CAMERA` permission
  added here (still no network permission).
- **M3 — daily-driver polish.** Android Keystore-wrapped DEK + biometric unlock
  (`BiometricPrompt` with `CryptoObject`), lock-on-background setting/timer, issuer icons
  (bundled set, no network fetch), search + folders/tags, sort, clock-skew warning,
  passphrase change. (`FLAG_SECURE` and clipboard auto-clear already shipped in M1.)
- **M4 — optional native integrations.** Android `AutofillService` for TOTP autofill into
  other apps + Quick Settings tile; user-chosen encrypted backup file location (SAF/SAF
  document). Any cloud sync is a **new** decision (would add a network permission).
- **Backlog:** Wear OS companion, iOS client, hardware-backed attestation notes.

### Invariants any AuthX change must keep

- **No secret or code in plaintext at rest, in logs, or in crash output.** Never `Log.d` a
  secret/code/URI; the vault file on disk is ciphertext only.
- **No INTERNET permission** unless a milestone explicitly adds a transport — and that is a
  product decision, not an implementation detail. The app must stay fully functional offline
  and with airplane mode on.
- **`core/` has no `android.*` imports** and is unit-tested on the JVM. Crypto, Base32,
  `otpauth://` parsing, formatting, models and the vault file manager (`java.io` only) live
  there; Android code only wraps them.
- **Release keystore is single and permanent** for `dev.xeroneon.authx`; never regenerate it
  (existing installs could not update otherwise). Secrets live outside the repo in
  `~/.secrets/`, chmod 600, never committed or logged.
- **Codes screen screenshots blocked** (`FLAG_SECURE` on the activity) and clipboard auto-cleared
  30 s after a copy if unchanged (both shipped in M1).
- **Device clock** drives TOTP. No code is ever generated on a server.
- **Honest QA:** JVM tests + local release build + APK badging/cert/sha256 checks on this
  host; device-only flows (camera, biometrics) are flagged as manual QA when no phone is
  attached.

### Environment facts

- Build host: Hermes VM; `ANDROID_HOME=~/android-sdk` (platform 36, build-tools 36.0.0),
  `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`, serialize Gradle with
  `flock /tmp/orb-gradle.lock`.
- Release signing: `~/.secrets/authx/authx.keystore` (PKCS12, alias `authx`) and
  `~/.secrets/xeroneon-authx-android-signing.env` (`AUTHX_*` vars).
- Releases repo: `xeroneon/authx-releases` on Forgejo; publish via Forgejo API with a token
  from the `origin` remote (never printed).
