# apps/android — native AuthX client (M3)

Kotlin + Jetpack Compose app for AuthX (`dev.xeroneon.authx`). Fully native — no WebView, no
Capacitor, no network permission (CAMERA + normal USE_BIOMETRIC/USE_FINGERPRINT only). See
[docs/PLAN.md](../../docs/PLAN.md) for the milestone plan and
[docs/build-apk.md](../../docs/build-apk.md) for builds and signed releases.

## What exists (M1 + M2 + M3)

- **Encrypted vault** at `filesDir/vault/authx.vault`: AES-256-GCM payload encrypted with a
  random 256-bit data key (DEK), DEK wrapped by a PBKDF2-HMAC-SHA256 passphrase key
  (210 000 iterations, per-vault salt). Atomic write, fresh IV every save.
- **Setup + unlock screens** (passphrase ≥ 8 chars, masked with eye toggle). No recovery —
  the passphrase is the only way to decrypt the vault.
- **Biometric unlock** (optional): the same DEK is wrapped by a per-use authenticated
  AES-256-GCM key in Android Keystore (`platform/BiometricVault.kt`); the wrapped key lives in
  `filesDir/vault/biometric.json` (salt-bound, invalidated by new biometric enrolments or a
  changed vault). Unlock screen auto-prompts + has an "Unlock with biometrics" button;
  passphrase always works. Available on API 28+ (biometric) and API 30+ (biometric or device
  credential). Enroll/turn off in Settings → Security.
- **Security settings** (Settings screen): biometric unlock, auto-lock delay
  (Immediately / 15 s / 1 min), change passphrase (re-wraps the DEK with a fresh salt; turns
  biometric unlock off), backup & restore.
- **Account list**: live 6/8-digit TOTP codes (SHA-1/256/512), per-second countdown bar,
  case-insensitive sort, bundled monogram badges + palette (no network), search field,
  folder chips, tap a card to copy (clipboard auto-clears after 30 s if unchanged), pencil
  button to edit, automatic-date-&-time warning when the device disables auto time.
- **Add / edit / delete**: manual entry (issuer, label, folder, Base32 secret, advanced
  algorithm/digits/period), paste an `otpauth://totp/...` link, or **scan a QR code**
  (CameraX + ZXing core); delete behind a confirm dialog.
- **Settings — Backup & restore**:
  - Export encrypted backup (`authx-backup-*.json`, backup passphrase, PBKDF2 + AES-256-GCM).
  - Export plain text (`authx-codes-*.txt`, `otpauth://` lines) behind a warning.
  - Import file: AuthX backup, **Ente Auth encrypted export** (Argon2id + libsodium
    secretstream v1) or otpauth text (Ente plain text / HTML or generic). Merges by
    (secret, issuer, label) and skips duplicates; reports counts.
- **Security**: `FLAG_SECURE` (no screenshots/recording), auto-lock when the app is stopped
  (immediately or after the configured grace period; suppressed only while our SAF file
  picker is in front), `allowBackup="false"`, permissions: `CAMERA` (QR) +
  `USE_BIOMETRIC`/`USE_FINGERPRINT` (normal, BiometricPrompt) — no INTERNET, no storage.
- **Back navigation** (system back) on forms, settings and scanner.

## Layout

```
app/src/main/java/dev/xeroneon/authx/
  MainActivity.kt          FragmentActivity entry; FLAG_SECURE; onStop -> onAppStopped; onResume -> onAppResumed
  AuthXController.kt       state machine: screens, vault ops, backup/import, biometric, passphrase, auto-lock timer
  platform/BiometricVault.kt  Android Keystore key + BiometricPrompt CryptoObject wrap/unwrap
  core/TotpEngine.kt       pure Kotlin HOTP/TOTP + Base32
  core/VaultCrypto.kt      envelope JSON + PBKDF2 + AES-256-GCM wrap/encrypt helpers
  core/VaultModels.kt      VaultAccount / VaultPayload, display + sort helpers
  core/VaultManager.kt     vault file lifecycle (create/unlock/unlockWithDek/changePassphrase/write)
  core/VaultBackup.kt      encrypted AuthX backup encode/decode
  core/BiometricBlob.kt    biometric.json format codec + validation
  core/AccountQuery.kt     search filter + folder listing
  core/IssuerBadges.kt     deterministic monogram + curated color index
  core/OtpAuthParser.kt    otpauth:// link parser
  core/Imports.kt          import detection, otpauth text import/export, merge logic
  core/EnteBackup.kt       Ente Auth encrypted export (Argon2id + secretstream)
  core/SecretStream.kt     libsodium crypto_secretstream_xchacha20poly1305 reader
  core/ChaCha20.kt         pure-Kotlin ChaCha20 / HChaCha20 primitives
  core/QrDecoder.kt        ZXing QR decode over a luminance plane
  core/CodeFormat.kt       code display formatting + Base32 secret normalization
  ui/AuthXApp.kt           screen navigation
  ui/screens/              Setup, Unlock, Vault, AccountForm, Settings, QrScanner
  ui/components/           Glyphs (Canvas), VaultMark, IssuerBadgeTile, PasswordField, PillToggle, GlyphButton
  ui/theme/                AuthX tokens + Material3 theme + IssuerPalette
```

## Build / test

```bash
cd apps/android
export ANDROID_HOME="$HOME/android-sdk" JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:testDebugUnitTest
flock /tmp/orb-gradle.lock ./gradlew --no-daemon :app:assembleDebug
# release is R8-minified (app/proguard-rules.pro) — see docs/build-apk.md
```

JVM tests: 112 (RFC 4226/6238 vectors, vault crypto round-trip + tamper detection, vault file
lifecycle + passphrase change + DEK unlock, otpauth parser, models/format, backup
round-trip/tamper, Ente export fixtures from libsodium/PyNaCl, text import/export + merge,
QR decode of generated QR images, search/folder filtering, issuer badges, biometric blob
codec).
