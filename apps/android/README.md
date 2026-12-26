# apps/android — native AuthX client (M2)

Kotlin + Jetpack Compose app for AuthX (`dev.xeroneon.authx`). Fully native — no WebView, no
Capacitor, no network permission (CAMERA only, for QR scanning). See
[docs/PLAN.md](../../docs/PLAN.md) for the milestone plan and
[docs/build-apk.md](../../docs/build-apk.md) for builds and signed releases.

## What exists (M1 + M2)

- **Encrypted vault** at `filesDir/vault/authx.vault`: AES-256-GCM payload encrypted with a
  random 256-bit data key (DEK), DEK wrapped by a PBKDF2-HMAC-SHA256 passphrase key
  (210 000 iterations, per-vault salt). Atomic write, fresh IV every save.
- **Setup + unlock screens** (passphrase ≥ 8 chars, masked with eye toggle). No recovery —
  the passphrase is the only way to decrypt the vault.
- **Account list**: live 6/8-digit TOTP codes (SHA-1/256/512), per-second countdown bar,
  case-insensitive sort, tap a card to copy (clipboard auto-clears after 30 s if unchanged),
  pencil button to edit.
- **Add / edit / delete**: manual entry (issuer, label, Base32 secret, advanced
  algorithm/digits/period), paste an `otpauth://totp/...` link, or **scan a QR code**
  (CameraX + ZXing core); delete behind a confirm dialog.
- **Settings — Backup & restore**:
  - Export encrypted backup (`authx-backup-*.json`, backup passphrase, PBKDF2 + AES-256-GCM).
  - Export plain text (`authx-codes-*.txt`, `otpauth://` lines) behind a warning.
  - Import file: AuthX backup, **Ente Auth encrypted export** (Argon2id + libsodium
    secretstream v1) or otpauth text (Ente plain text / HTML or generic). Merges by
    (secret, issuer, label) and skips duplicates; reports counts.
- **Security**: `FLAG_SECURE` (no screenshots/recording), auto-lock when the app is stopped
  (home/recents/screen off) by zeroing the data key (suppressed only while our SAF file
  picker is in front), `allowBackup="false"`, permissions: `CAMERA` only — no INTERNET.
- **Back navigation** (system back) on forms, settings and scanner.

## Layout

```
app/src/main/java/dev/xeroneon/authx/
  MainActivity.kt          entry point; FLAG_SECURE; onStop -> lockIfAllowed; onResume -> onResumed
  AuthXController.kt       state machine: screens, vault ops, backup/import, clipboard timer
  core/TotpEngine.kt       pure Kotlin HOTP/TOTP + Base32
  core/VaultCrypto.kt      envelope JSON + PBKDF2 + AES-256-GCM wrap/encrypt helpers
  core/VaultModels.kt      VaultAccount / VaultPayload, display + sort helpers
  core/VaultManager.kt     vault file lifecycle (create/unlock/write, atomic replace)
  core/VaultBackup.kt      encrypted AuthX backup encode/decode
  core/OtpAuthParser.kt    otpauth:// link parser
  core/Imports.kt          import detection, otpauth text import/export, merge logic
  core/EnteBackup.kt       Ente Auth encrypted export (Argon2id + secretstream)
  core/SecretStream.kt     libsodium crypto_secretstream_xchacha20poly1305 reader
  core/ChaCha20.kt         pure-Kotlin ChaCha20 / HChaCha20 primitives
  core/QrDecoder.kt        ZXing QR decode over a luminance plane
  core/CodeFormat.kt       code display formatting + Base32 secret normalization
  ui/AuthXApp.kt           screen navigation
  ui/screens/              Setup, Unlock, Vault, AccountForm, Settings, QrScanner
  ui/components/           Glyphs (Canvas), VaultMark, PasswordField, PillToggle, GlyphButton
  ui/theme/                AuthX tokens + Material3 theme
```

## Build / test

```bash
cd apps/android
export ANDROID_HOME="$HOME/android-sdk" JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:testDebugUnitTest
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:assembleDebug
# release is R8-minified (app/proguard-rules.pro) — see docs/build-apk.md
```

JVM tests: 81 (RFC 4226/6238 vectors, vault crypto round-trip + tamper detection, vault file
lifecycle, otpauth parser, models/format, backup round-trip/tamper, Ente export fixtures from
libsodium/PyNaCl, text import/export + merge, QR decode of generated QR images).
