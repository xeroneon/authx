# AuthX — Architecture & Plan

**Status:** v0.1 — **decisions locked 2026-12-25** · **M0 shipped 2026-12-25**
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
| D3 | Crypto at rest | Random 256-bit data key encrypts the vault (AES-256-GCM); the data key is wrapped by an **Android Keystore** key, unlocked with device biometrics/PIN (`BiometricPrompt` with `CryptoObject`). A user passphrase (Argon2id or PBKDF2) is the portable fallback for restore/export. M1 detail — see invariants. |
| D4 | Import / export | QR scan from camera (CameraX + ZXing core), `otpauth://` paste, and **Ente Auth export** import. Export: encrypted backup JSON (preferred) + plain `otpauth://` list behind an explicit warning. |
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

### Milestone ladder

- **M1 — encrypted vault + codes.** Vault store in app-private storage (AES-256-GCM blob;
  Keystore-wrapped data key), first-run setup + unlock screen (passphrase first, then
  biometric), account list with live 6-digit codes + countdown, add account by manual
  secret / `otpauth://` paste, edit/delete, auto-lock timer, copy-with-clear. Unit tests:
  vault crypto round-trip + tamper detection, `otpauth://` parser, code formatting.
- **M2 — QR scan + Ente import + backup.** CameraX + ZXing QR scanner, import Ente Auth
  export, encrypted export/restore + plaintext export behind a confirm, `CAMERA` permission
  added here (still no network permission).
- **M3 — daily-driver polish.** Biometric unlock hardened (`CryptoObject`), lock on
  background, `FLAG_SECURE` on code screens, clipboard auto-clear, issuer icons (bundled
  set, no network fetch), search + folders/tags, sort, clock-skew warning, dark/light/system.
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
- **`core/` is pure Kotlin** (no `android.*` / no I/O) and unit-tested against RFC vectors.
  Crypto, Base32, `otpauth://` parsing and time-step math live there; Android code only
  wraps them.
- **Release keystore is single and permanent** for `dev.xeroneon.authx`; never regenerate it
  (existing installs could not update otherwise). Secrets live outside the repo in
  `~/.secrets/`, chmod 600, never committed or logged.
- **Codes screen screenshots blocked** (`FLAG_SECURE`) once M3 lands; clipboard cleared on
  a timer and on app background.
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
